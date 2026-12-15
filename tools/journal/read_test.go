package main

import (
	"os"
	"path/filepath"
	"strings"
	"testing"
)

func TestJournal(t *testing.T) {
	dir := t.TempDir()
	path := filepath.Join(dir, "user1.dat")
	save := "{\"playerData\":{\"profileID\":1,\"version\":\"1.3.2.9\",\"name\":\"secret\",\"geo\":0,\"hasDash\":false,\"statue\":{\"won\":true},\"other\":42}}"
	write := func(s string) {
		t.Helper()
		if err := os.WriteFile(path, []byte(s), 0600); err != nil {
			t.Fatal(err)
		}
	}
	write(save)
	request := "1 geo hasDash missing name statue.won\n"
	result, err := readJournal(dir, strings.NewReader(request))
	if err != nil || !strings.HasPrefix(result, "HKJ1 1 ") ||
		!strings.HasSuffix(result, "\ngeo 0\nhasDash false\nstatue.won true\n.\n") {
		t.Fatal(result, err)
	}
	for _, bad := range []string{"2 geo\n", "0 geo\n", "../ geo\n", "1 bad!\n", "1 geo", "1 " + strings.Repeat("a", 33000) + "\n"} {
		if _, err := readJournal(dir, strings.NewReader(bad)); err == nil {
			t.Fatal("invalid request accepted")
		}
	}
	for _, bad := range []string{save[:len(save)-2], save + save, strings.Replace(save, ":1,", ":2,", 1), strings.Replace(save, "1.3.2.9", "0.0", 1), strings.Repeat(" ", maxSave+1)} {
		write(bad)
		if _, err := readJournal(dir, strings.NewReader(request)); err == nil {
			t.Fatal("invalid save accepted")
		}
	}
}
