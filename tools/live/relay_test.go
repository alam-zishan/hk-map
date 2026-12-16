package main

import (
	"bytes"
	"encoding/binary"
	"encoding/hex"
	"fmt"
	"image"
	"image/color"
	"image/png"
	"io"
	"os"
	"path/filepath"
	"strings"
	"testing"
)

const tramSample = "HKMAP-LIVE/1 41b76422 411687ac Room_Tram"

func TestParsePosition(t *testing.T) {
	sample, ok := parsePosition("[  7.01] Debug.Emulated <Info> " + tramSample)
	if !ok || sample.room != "Room_Tram" || sample.x < 22.92 || sample.x > 22.93 ||
		sample.y < 9.40 || sample.y > 9.41 {
		t.Fatalf("incorrect sample: %+v, %v", sample, ok)
	}
	if sample, ok := parsePosition(tramSample + "HKMAP-LIVE/1 41b76422 411687ac Abyss_03_c"); !ok ||
		sample.room != "Abyss_03_c" {
		t.Fatalf("missed latest combined sample: %+v, %v", sample, ok)
	}
	if _, ok := parsePosition(tramSample + "\nHKMAP-MAP/1 00000001 0000001d"); !ok {
		t.Fatal("a following map probe record hid the position")
	}
	for _, line := range []string{
		"HKMAP-LIVE/1 7fc00000 411687ac Room_Tram",
		"HKMAP-LIVE/1 41b76422 411687ac #invalid",
		"HKMAP-LIVE/1 41b76422 411687ac",
	} {
		if _, ok := parsePosition(line); ok {
			t.Fatalf("accepted invalid sample %q", line)
		}
	}
}

func TestRejectBlankImage(t *testing.T) {
	picture := image.NewNRGBA(image.Rect(0, 0, 16, 16))
	if hasVisibleDetails(picture) {
		t.Fatal("accepted an empty transparent render")
	}
	picture.SetNRGBA(8, 8, color.NRGBA{R: 255, G: 255, B: 255, A: 255})
	if !hasVisibleDetails(picture) {
		t.Fatal("rejected visible pixels against a transparent background")
	}
}

func TestObserveTruncatedImageTransfer(t *testing.T) {
	var receiver captureReceiver
	const owned = "HKMAP-CAPTURE/1 00000d70 Ancient_Basin Room_Tram 00000001 00000051 1 - -"
	const chunk = "HKMAP-PNG/1 00000d60 00000300 00009b21 0000"
	receiver.update(owned)
	if _, ok := receiver.update(chunk); ok || !receiver.imageProgress(chunk) {
		t.Fatal("a truncated Android log record should report transfer progress only")
	}
	if receiver.imageProgress(strings.Replace(chunk, "00000d60", "00000010", 1)) {
		t.Fatal("an older record should not keep the active map session alive")
	}
	receiver.update(strings.Replace(owned, "51 1 ", "51 0 ", 1))
	if receiver.imageProgress(chunk) {
		t.Fatal("an unowned map should not accept transfer progress")
	}
}

func TestMapCapture(t *testing.T) {
	const snapshot = "HKMAP-CAPTURE/1 00000020 Ancient_Basin Room_Tram 00000001 00000051 1 3f000000 3e800000"
	var receiver captureReceiver
	update, ok := receiver.update(snapshot)
	if !ok || update.snapshot == nil || update.snapshot.u != "0.5" || update.snapshot.v != "0.25" {
		t.Fatalf("invalid capture state: %+v", update.snapshot)
	}
	if _, ok := receiver.update(strings.Replace(snapshot, "51 1 ", "51 0 ", 1)); ok {
		t.Fatal("accepted a position from an unowned map")
	}
	receiver.update(snapshot)
	picture := image.NewNRGBA(image.Rect(0, 0, 40, 32))
	for index := range picture.Pix {
		picture.Pix[index] = byte((index*index + index/19) % 251)
	}
	var pngBytes bytes.Buffer
	if err := png.Encode(&pngBytes, picture); err != nil {
		t.Fatal(err)
	}
	data := pngBytes.Bytes()
	chunk := func(frame, offset int, payload []byte) string {
		return fmt.Sprintf("HKMAP-PNG/1 %08x %08x %08x %s", frame, offset, len(data), hex.EncodeToString(payload))
	}
	if len(data) <= captureChunk {
		t.Fatal("test PNG fits into one chunk")
	}
	if _, ok := receiver.update(chunk(0x20, captureChunk, data[captureChunk:min(2*captureChunk, len(data))])); ok {
		t.Fatal("accepted missing first chunk")
	}
	if _, ok := receiver.update(chunk(0x21, 0, data[:captureChunk])); ok {
		t.Fatal("accepted a different frame")
	}
	newRoom := strings.NewReplacer("00000020", "00000028", "Room_Tram", "Abyss_03").Replace(snapshot)
	for _, replacement := range []string{
		strings.Replace(newRoom, "Ancient_Basin", "Deepnest", 1),
		strings.Replace(newRoom, "00000001", "00000002", 1),
		strings.Replace(newRoom, "00000051", "00000052", 1),
		strings.Replace(newRoom, "1 3f000000 3e800000", "0 - -", 1),
		strings.Replace(newRoom, "00000028", "00000001", 1),
	} {
		receiver.update(snapshot)
		receiver.update(chunk(0x20, 0, data[:captureChunk]))
		if _, ok := receiver.update(replacement); !ok || receiver.image != nil {
			t.Fatalf("did not discard the pending PNG after %q", replacement)
		}
	}
	receiver.update(snapshot)
	for offset := 0; offset < len(data); offset += captureChunk {
		end := min(offset+captureChunk, len(data))
		update, ok = receiver.update(chunk(0x20, offset, data[offset:end]))
		if ok != (end == len(data)) {
			t.Fatalf("reassembly completed at %d, expected %d", end, len(data))
		}
		if offset == 0 {
			receiver.update(newRoom)
		}
	}
	if !bytes.Equal(update.image, data) {
		t.Fatal("relay altered the PNG")
	}
	if update.snapshot == nil || update.snapshot.room != "Abyss_03" || update.snapshot.frame != 0x28 {
		t.Fatalf("image included old map state: %+v", update.snapshot)
	}
	var wire bytes.Buffer
	if err := sendSnapshot(&wire, "Live_1", *update.snapshot, buttons{l1: true}); err != nil {
		t.Fatal(err)
	}
	if err := sendImage(&wire, "Live_1", update.snapshot.key(), data); err != nil {
		t.Fatal(err)
	}
	lines := bytes.SplitN(wire.Bytes(), []byte{'\n'}, 3)
	if len(lines) != 3 || !bytes.Contains(lines[0], []byte("\tAncient_Basin\tAbyss_03\t0.5\t0.25\t1\t0\tLive_1\t51\t1\t0\t-\t-\t-")) ||
		!bytes.Contains(lines[1], []byte("\tLive_1\tAncient_Basin\t51\t")) || !bytes.Equal(lines[2], data) {
		t.Fatal("capture sent the wrong state or image framing")
	}
}

func TestNativeImageCache(t *testing.T) {
	first, ok := parseMapSnapshot([]string{"00000020", "Ancient_Basin", "Room_Tram", "00000001",
		"00000051", "1", "-", "-", "0000001d", "00000080", "00000001"})
	if !ok || first.zone != 29 || first.root != 0x80 || first.epoch != 1 {
		t.Fatalf("wrong native registration: %+v", first)
	}
	otherSave := first
	otherSave.epoch++
	if first.sameOwnedMap(otherSave) {
		t.Fatal("a new save session must discard images from the previous session")
	}
	basin := first.key()
	cache := make(imageCache, 0, imageCacheSize)
	cache.put(basin, []byte{1})
	for root := uint32(1); root < imageCacheSize; root++ {
		cache.put(regionKey{identity: areaIdentity{root: root}}, []byte{2})
	}
	if got := cache.get(basin); !bytes.Equal(got, []byte{1}) {
		t.Fatal("revisit must find its existing image")
	}
	cache.put(regionKey{identity: areaIdentity{root: 100}}, []byte{3})
	if cache.get(regionKey{identity: areaIdentity{root: 1}}) != nil || len(cache) != imageCacheSize {
		t.Fatal("the fifteenth image must evict the least recently used area")
	}
	newRevision := basin
	newRevision.version++
	cache.put(newRevision, []byte{4})
	if cache.get(basin) != nil || !bytes.Equal(cache.get(newRevision), []byte{4}) || len(cache) != imageCacheSize {
		t.Fatal("a bench revision must replace the previous image of that area")
	}
}

func TestLiveAtlas(t *testing.T) {
	// A mapped room, centered compass and a Shade in the same room.
	row := strings.Fields("00000020 Crystal_Peak Mines_18 00000001 00000051 1 3f000000 3f000000 0000000e 000000a0 00000001 " +
		"3f000000 3f000000 3d800000 3e000000 00000000 00000000 00000000 00000000 3f800000 3f800000 " +
		"00000007 00000001 00000000 00000000 00000009 3f000000 3f000000 3d800000 3e000000 00000000 00000000 Mines_23 Mines_23")
	s, ok := parseMapSnapshot(row)
	if !ok || s.obs.room != "Mines_23" || s.placement != (rect{-8, -4, 8, 4}) || s.tile != 9 || !s.obs.bounds.contains(.5, .5) {
		t.Fatalf("bad layout: %+v", s)
	}
	a := newAtlas([]crossing{{1, s.root, "Mines_18", "Mines_23"}, {1, s.root, "Mines_18", "Hidden"}, {2, s.root, "Mines_23", "Mines_18"}})
	absent := "-\t-\t-"
	if a.shade(s) != absent {
		t.Fatal("Shade cannot reveal a hidden room")
	}
	a.update(mapSnapshot{}, s)
	if !strings.HasPrefix(a.shade(s), "Mines_23\t0.5000000") {
		t.Fatalf("missing Shade: %q", a.shade(s))
	}
	s.obs.room = "Mines_18"
	a.update(s, s)
	var output bytes.Buffer
	if err := a.send(&output, "Test", s, false); err != nil || !strings.Contains(output.String(), "Mines_18\tMines_23\n") || strings.Contains(output.String(), "Hidden") || strings.Contains(output.String(), "Mines_23\tMines_18") {
		t.Fatalf("layout leaked other saves or hidden paths: %s", output.String())
	}
	s.obs.dead = true
	a.update(s, s)
	if a.shade(s) != absent {
		t.Fatal("showed a route before respawn")
	}
	s.obs.dead = false
	a.update(s, s)
	a.update(s, s)
	if a.life != 1 {
		t.Fatal("death must advance one life")
	}
	s.obs.limited = false
	if a.shade(s) != absent {
		t.Fatal("recovered Shade still visible")
	}
	s.obs.limited = true
	s.version++
	if a.shade(s) != absent {
		t.Fatal("old revision leaked")
	}
	row[25] = "0000000f"
	if _, ok := parseMapSnapshot(row); ok {
		t.Fatal("out-of-range area slot")
	}
}

func TestRecordedCrossing(t *testing.T) {
	first := "HKMAP-CAPTURE/1 00000020 Crystal_Peak Mines_18 00000001 00000051 1 3f000000 3f000000 0000000e 000000a0 00000001"
	second := strings.NewReplacer("00000020", "00000028", "Mines_18", "Mines_11", "3f000000", "3f010000").Replace(first)
	var data bytes.Buffer
	if err := learn(strings.NewReader(first+"\n"+second+"\n"+first+"\n"+second+"\n"), &data); err != nil {
		t.Fatal(err)
	}
	if data.String() != "\x01\xa0\x08\x08Mines_18Mines_11" {
		t.Fatalf("expected a single forward crossing: %q", data.Bytes())
	}
	for _, skip := range []string{"00000028 00000048", "3f010000 3e800000", "Mines_11 Room_Tram", "00000051 00000052", "00000001 00000002"} {
		parts := strings.Fields(skip)
		data.Reset()
		if err := learn(strings.NewReader(first+"\n"+strings.ReplaceAll(second, parts[0], parts[1])), &data); err != nil || data.Len() != 0 {
			t.Fatalf("unsafe inferred crossing %q", skip)
		}
	}
}

func TestVitals(t *testing.T) {
	row := strings.Fields("00000020 Crystal_Peak Mines_18 00000001 00000051 1 3f000000 3f000000 0000000e 000000a0 00000001 " +
		"00020709 002c0042 0000000d 00000021 " +
		"3f000000 3f000000 3d800000 3e000000 00000000 00000000 00000000 00000000 3f800000 3f800000 " +
		"00000007 00000001 00000000 00000000 00000009 3f000000 3f000000 3d800000 3e000000 00000000 00000000 Mines_23 Mines_23")
	s, ok := parseMapSnapshot(row)
	if !ok || s.vitals != (vitals{7, 9, 7, 2, 44, 66, 13, 33}) || s.tile != 9 || s.obs.shade != "Mines_23" || s.obs.dead {
		t.Fatal(s)
	}
	var output bytes.Buffer
	if err := sendSnapshot(&output, "Live_1_1", s, buttons{}); err != nil || !strings.HasPrefix(output.String(), "HKMAP/4\t") ||
		!strings.HasSuffix(output.String(), "\t7\t9\t7\t2\t44\t66\t13\t33\n") {
		t.Fatal(output.String(), err)
	}
	for _, money := range []string{"00000000", "0000001d", "ffffffff"} {
		sample := append([]string{}, row[:11]...)
		sample = append(append(sample, money), row[11:]...)
		wallet, ok := parseMapSnapshot(sample)
		if !ok || wallet.vitals != s.vitals || wallet.obs.shade != "Mines_23" {
			t.Fatal(wallet)
		}
		output.Reset()
		if err := sendSnapshot(&output, "Live_1_1", wallet, buttons{}); err != nil {
			t.Fatal(err)
		}
		if money == "ffffffff" {
			if !strings.HasPrefix(output.String(), "HKMAP/4\t") {
				t.Fatal("invalid Geo fallback")
			}
		} else if !strings.HasPrefix(output.String(), "HKMAP/5\t") ||
			!strings.HasSuffix(output.String(), map[string]string{"00000000": "\t0\n", "0000001d": "\t29\n"}[money]) {
			t.Fatal(output.String())
		}
	}
	row[25] = "00000000"
	if s, ok := parseMapSnapshot(row); !ok || !s.obs.dead || s.vitals.health != 0 {
		t.Fatal("zero HP must register")
	}
	row[12] = "ffffffff"
	if s, ok := parseMapSnapshot(row); !ok || s.vitals != (vitals{}) || s.tile != 9 {
		t.Fatal("bad status must not break routing")
	}
	if _, ok := parseMapSnapshot(row[:37]); ok {
		t.Fatal("truncated sample")
	}
}

func TestSnapshotWriter(t *testing.T) {
	var w snapshotWriter
	s := mapSnapshot{area: "Crystal_Peak", room: "Mines_18", u: "0.5", v: "0.4", owned: true, life: 1,
		vitals: vitals{health: 7, maxHealth: 7}, hasGeo: true, geo: 29}
	var got, want bytes.Buffer
	send := func(session string, b buttons) {
		t.Helper()
		if err := w.send(&got, session, s, b); err != nil {
			t.Fatal(err)
		}
		if err := sendSnapshot(&want, session, s, b); err != nil {
			t.Fatal(err)
		}
		if !bytes.Equal(got.Bytes(), want.Bytes()) {
			t.Fatal("changed wire output", got.String())
		}
	}
	send("Live_1_1", buttons{})
	s.frame++
	s.obs.room = "Mines_14"
	s.tile = 1
	send("Live_1_1", buttons{})
	s.u = "0.6"
	send("Live_1_1", buttons{})
	s.vitals.health--
	send("Live_1_1", buttons{})
	s.geo++
	send("Live_1_1", buttons{})
	s.shade = "Mines_23\t0.65\t0.38"
	send("Live_1_1", buttons{})
	send("Live_1_1", buttons{l1: true})
	send("Live_1_1", buttons{l1: true, l3: true})
	send("Live_1_1", buttons{})
	s.room = "Mines_11"
	send("Live_1_1", buttons{})
	s.life++
	send("Live_1_1", buttons{})
	send("Live_2_1", buttons{})
}

func BenchmarkHeartbeat(b *testing.B) {
	s := mapSnapshot{area: "Crystal_Peak", room: "Mines_18", u: "0.49004427", v: "0.47773814",
		owned: true, life: 1, vitals: vitals{health: 7, maxHealth: 7}, hasGeo: true, geo: 29,
		shade: "Mines_23\t0.65\t0.38"}
	b.Run("format", func(b *testing.B) {
		for i := 0; i < b.N; i++ {
			s.frame++
			if err := sendSnapshot(io.Discard, "Live_1_1", s, buttons{}); err != nil {
				b.Fatal(err)
			}
		}
	})
	b.Run("reuse", func(b *testing.B) {
		var w snapshotWriter
		for i := 0; i < b.N; i++ {
			s.frame++
			if err := w.send(io.Discard, "Live_1_1", s, buttons{}); err != nil {
				b.Fatal(err)
			}
		}
	})
}

func TestControllerDiscovery(t *testing.T) {
	root := t.TempDir()
	add := func(node, name, keys string) {
		t.Helper()
		device := filepath.Join(root, node, "device")
		if err := os.MkdirAll(filepath.Join(device, "capabilities"), 0700); err != nil {
			t.Fatal(err)
		}
		if err := os.WriteFile(filepath.Join(device, "name"), []byte(name+"\n"), 0600); err != nil {
			t.Fatal(err)
		}
		if keys != "" {
			if err := os.WriteFile(filepath.Join(device, "capabilities", "key"), []byte(keys), 0600); err != nil {
				t.Fatal(err)
			}
		}
	}
	check := func(selection, want string) {
		t.Helper()
		path, err := controllerPath(root, selection)
		if path != want || (err != nil) != (want == "") {
			t.Fatalf("controller %q returned %q, %v, want %q", selection, path, err, want)
		}
	}
	check("auto", "")
	add("event1", "Keyboard", "ffff ffffffff\n")
	add("event2", "L1 only", "40000000000000 0 0 0 0\n")
	add("event3", "Bad capabilities", "badinput 0 0 0 0\n")
	add("eventx", "Odin Controller", "")
	check("", "")
	const gamepad = "10000 0 2040000000000000 0 0 0 0\n"
	add("event12", "External pad", gamepad)
	check("", "/dev/input/event12")
	check("auto", "/dev/input/event12")
	check("event1", "")
	check("../event12", "")
	check("off", "")
	add("event4", "Second pad", gamepad)
	check("auto", "")
	check("event12", "/dev/input/event12")
	add("event9", "Odin Controller", "")
	check("auto", "/dev/input/event9")
	check("event4", "/dev/input/event4")
}

func TestControllerEvents(t *testing.T) {
	var data []byte
	event := func(kind, code uint16, value uint32) {
		var record [24]byte
		binary.LittleEndian.PutUint16(record[16:], kind)
		binary.LittleEndian.PutUint16(record[18:], code)
		binary.LittleEndian.PutUint32(record[20:], value)
		data = append(data, record[:]...)
	}
	event(3, 310, 1) // Not EV_KEY.
	event(1, 310, 1)
	event(1, 310, 2) // Auto-repeat.
	event(1, 311, 1)
	event(1, 317, 1)
	event(1, 310, 0)
	path := filepath.Join(t.TempDir(), "event12")
	if err := os.WriteFile(path, data, 0600); err != nil {
		t.Fatal(err)
	}
	states := make(chan buttons, 8)
	if err := readController(path, states); err != io.EOF {
		t.Fatal(err)
	}
	want := []buttons{{l1: true}, {l1: true, l3: true}, {l3: true}, {}} // Disconnect releases L3.
	if len(states) != len(want) {
		t.Fatalf("got %d button states", len(states))
	}
	for _, expected := range want {
		if state := <-states; state != expected {
			t.Fatalf("got %+v, want %+v", state, expected)
		}
	}
}

func TestBenchUpdateWithoutDiskLog(t *testing.T) {
	// A bench advanced the mapped-room list while the game kept running.
	s := mapSnapshot{area: "Resting_Grounds", room: "RestingGrounds_09",
		root: 0xd8, owned: true, epoch: 1, profile: 1, version: 0x51, frame: 0x100}
	var receiver captureReceiver
	receiver.observe(s)
	before := s
	s.version++
	s.frame += 8
	receiver.observe(s)

	picture := image.NewNRGBA(image.Rect(0, 0, 96, 64))
	for i := range picture.Pix {
		picture.Pix[i] = byte((i*i + i/19) % 251)
	}
	var raw bytes.Buffer
	encoder := png.Encoder{CompressionLevel: png.NoCompression}
	if err := encoder.Encode(&raw, picture); err != nil {
		t.Fatal(err)
	}
	data := raw.Bytes()
	if len(data) <= 2*directChunk || len(data)%directChunk == 0 {
		t.Fatal("fixture must exercise a partial final packet")
	}
	packet := func(offset int) []byte {
		payload := data[offset:min(offset+directChunk, len(data))]
		p := make([]byte, directHeader+len(payload))
		copy(p, "HMP2")
		for i, value := range []uint32{s.frame, uint32(offset), uint32(len(data)), s.version, 12<<24 | s.epoch} {
			binary.LittleEndian.PutUint32(p[4+i*4:], value)
		}
		copy(p[directHeader:], payload)
		return p
	}
	var cache imageCache
	cache.put(before.key(), []byte("earlier revision"))
	if cache.get(s.key()) != nil {
		t.Fatal("the old map cannot stand in for the updated map")
	}
	var img []byte
	for offset := 0; offset < len(data); offset += directChunk {
		if offset > 0 {
			next := s
			next.frame += uint32(offset / directChunk)
			next.room = "RestingGrounds_05"
			receiver.observe(next)
		}
		img = receiver.receiveDirect(packet(offset))
		if offset+directChunk < len(data) && img != nil {
			t.Fatal("published an incomplete capture")
		}
	}
	if !bytes.Equal(img, data) || receiver.snapshot.room != "RestingGrounds_05" {
		t.Fatal("a direct image must keep its bytes and the latest position")
	}
	cache.put(s.key(), img)
	if cache.get(before.key()) != nil || !bytes.Equal(cache.get(s.key()), data) {
		t.Fatal("the new revision did not replace the stale image")
	}

	// The same slot can be prefetched while standing in another area.
	tile := s
	tile.root, tile.tile, tile.area = 0xa0, 12, "Crystal_Peak"
	receiver.observe(tile)
	for offset := 0; offset < len(data); offset += directChunk {
		img = receiver.receiveDirect(packet(offset))
	}
	if !bytes.Equal(img, data) {
		t.Fatal("the background map did not arrive")
	}

	// A late chunk cannot complete a capture across these boundaries.
	for _, change := range []func(*mapSnapshot){
		func(n *mapSnapshot) { n.profile++ }, func(n *mapSnapshot) { n.epoch++ },
		func(n *mapSnapshot) { n.version++ }, func(n *mapSnapshot) { n.owned = false },
		func(n *mapSnapshot) { n.root = 0xa0 }, func(n *mapSnapshot) { n.tile = 1 },
		func(n *mapSnapshot) { n.frame-- },
	} {
		receiver.observe(s)
		receiver.receiveDirect(packet(0))
		other := s
		change(&other)
		receiver.observe(other)
		if receiver.image != nil {
			t.Fatal("partial image survived a map or save change")
		}
	}
	receiver.observe(s)
	for _, index := range []int{0, 4, 8, 15, 16, 20, 23} {
		p := packet(0)
		p[index] ^= 1
		if receiver.receiveDirect(p) != nil || receiver.image != nil {
			t.Fatalf("accepted a mismatched header at byte %d", index)
		}
	}
	for _, short := range [][]byte{nil, packet(0)[:20], packet(0)[:directHeader+2], append(packet(0), 1)} {
		if receiver.receiveDirect(short) != nil || receiver.image != nil {
			t.Fatal("accepted a truncated or oversize packet")
		}
	}
	receiver.receiveDirect(packet(0))
	wrongLength := packet(directChunk)
	wrongLength[12] ^= 1
	receiver.receiveDirect(wrongLength)
	if receiver.image != nil {
		t.Fatal("received inconsistent image lengths")
	}
	receiver.receiveDirect(packet(0))
	receiver.receiveDirect(packet(2 * directChunk))
	if receiver.image != nil {
		t.Fatal("a missing packet must discard the partial image")
	}
	for offset := 0; offset < len(data); offset += directChunk {
		p := packet(offset)
		if offset == directChunk {
			p[directHeader] ^= 1
		}
		if receiver.receiveDirect(p) != nil {
			t.Fatal("accepted a corrupt PNG")
		}
	}
}
