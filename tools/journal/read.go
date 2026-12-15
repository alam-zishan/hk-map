// Read a projection of one explicit Switch save. The companion never needs
// player names, scene lists, raw saves or write access to Eden's storage.
package main

import (
	"bufio"
	"bytes"
	"encoding/json"
	"fmt"
	"io"
	"os"
	"path/filepath"
	"regexp"
	"strings"
)

const maxSave = 4 << 20

var fieldName = regexp.MustCompile("^[A-Za-z][A-Za-z0-9_]{0,72}([.][A-Za-z][A-Za-z0-9_]{0,48})?$")

func readJournal(dir string, input io.Reader) (string, error) {
	line, err := bufio.NewReader(io.LimitReader(input, 32768)).ReadString('\n')
	keys := strings.Fields(line)
	if err != nil || len(keys) < 2 || len(keys) > 1024 || len(keys[0]) != 1 || keys[0] < "1" || keys[0] > "4" {
		return "", fmt.Errorf("bad request")
	}
	slot := keys[0]
	path := filepath.Join(dir, "user"+slot+".dat")
	before, err := os.Lstat(path)
	if err != nil || !before.Mode().IsRegular() || before.Size() <= 0 || before.Size() > maxSave {
		return "", fmt.Errorf("missing or invalid slot")
	}
	file, err := os.Open(path)
	if err != nil {
		return "", err
	}
	defer file.Close()
	raw, err := io.ReadAll(io.LimitReader(file, maxSave+1))
	after, statErr := os.Stat(path)
	if err != nil || statErr != nil || !os.SameFile(before, after) || !before.ModTime().Equal(after.ModTime()) ||
		int64(len(raw)) != before.Size() || after.Size() != before.Size() {
		return "", fmt.Errorf("save changed during read")
	}
	var save struct{ PlayerData map[string]any }
	dec := json.NewDecoder(bytes.NewReader(raw))
	dec.UseNumber()
	if dec.Decode(&save) != nil || dec.Decode(new(any)) != io.EOF {
		return "", fmt.Errorf("incomplete save")
	}
	p := save.PlayerData
	if p["profileID"] != json.Number(slot) || p["version"] != "1.3.2.9" {
		return "", fmt.Errorf("wrong slot or version")
	}
	var result strings.Builder
	fmt.Fprintf(&result, "HKJ1 %s %d\n", slot, before.ModTime().Unix())
	for _, key := range keys[1:] {
		if !fieldName.MatchString(key) {
			return "", fmt.Errorf("invalid field")
		}
		parent, sub, nested := strings.Cut(key, ".")
		value := p[parent]
		if nested {
			obj, _ := value.(map[string]any)
			value = obj[sub]
		}
		switch n := value.(type) {
		case json.Number:
			if len(n) <= 32 {
				fmt.Fprintf(&result, "%s %s\n", key, n)
			}
		case bool:
			fmt.Fprintf(&result, "%s %t\n", key, n)
		}
	}
	result.WriteString(".\n")
	return result.String(), nil
}
