// The Android relay reads local position packets, Eden logs and optional gamepad events.
// It sends frames to HK Map over loopback.
package main

import (
	"bufio"
	"bytes"
	"context"
	"encoding/binary"
	"encoding/hex"
	"fmt"
	"image"
	"image/png"
	"io"
	"log"
	"math"
	"net"
	"os"
	"os/exec"
	"os/signal"
	"path/filepath"
	"strconv"
	"strings"
	"syscall"
	"time"
)

const (
	address         = "127.0.0.1:42681"
	positionAddress = "127.0.0.1:42682"
	directTimeout   = 500 * time.Millisecond
	gameHeader      = "0100633007D48000\t155C8506C654FB4DB14CC3AA668D029E\t"
	prefix          = "HKMAP/2\t" + gameHeader
	maxCaptureBytes = 1024 * 1024
	captureChunk    = 384
	directChunk     = 8 * captureChunk // One paced capture_drain per game frame.
	directHeader    = 24
	imageCacheSize  = 14
	areaZoneLimit   = 256 // This registry is for discovery logs only.
)

type position struct {
	room string
	x    float32
	y    float32
}

func logFields(line, marker string) []string {
	// Eden can flush several guest debug messages as one log line.
	index := strings.LastIndex(line, marker)
	if index < 0 {
		return nil
	}
	payload := line[index+len(marker):]
	if end := strings.IndexByte(payload, '\n'); end >= 0 {
		payload = payload[:end]
	}
	return strings.Fields(payload)
}

func validMapName(value string) bool {
	if len(value) == 0 || len(value) > 48 {
		return false
	}
	for _, char := range value {
		if (char < 'A' || char > 'Z') && (char < 'a' || char > 'z') &&
			(char < '0' || char > '9') && char != '_' {
			return false
		}
	}
	return true
}

func hexWord(value string) (uint32, bool) {
	if len(value) != 8 {
		return 0, false
	}
	word, err := strconv.ParseUint(value, 16, 32)
	return uint32(word), err == nil
}

func parsePosition(line string) (position, bool) {
	fields := logFields(line, "HKMAP-LIVE/1 ")
	if len(fields) != 3 || !validMapName(fields[2]) {
		return position{}, false
	}
	x, validX := hexWord(fields[0])
	y, validY := hexWord(fields[1])
	if !validX || !validY {
		return position{}, false
	}
	fx := math.Float32frombits(x)
	fy := math.Float32frombits(y)
	if !(math.Abs(float64(fx)) <= 10000 && math.Abs(float64(fy)) <= 10000) {
		return position{}, false
	}
	return position{fields[2], fx, fy}, true
}

// Field order from GameMap, matching the slot table in capture-region.c.
var tileNames = [...]string{"", "Ancient_Basin", "City_of_Tears", "Howling_Cliffs",
	"Forgotten_Crossroads", "Crystal_Peak", "Deepnest", "Fog_Canyon", "Fungal_Wastes",
	"Greenpath", "Kingdoms_Edge", "Queens_Gardens", "Resting_Grounds", "Dirtmouth", "Royal_Waterways"}

type vitals struct {
	health, maxHealth, base, blue, soul, maxSoul, reserve, maxReserve uint32
}

// The optional four words precede the original 23 layout fields.
// Keep routing usable if the game is still initializing its counters.
func readVitals(fields []string) vitals {
	var w [4]uint32
	for i := range w {
		n, ok := hexWord(fields[i])
		if !ok {
			return vitals{}
		}
		w[i] = n
	}
	hp, ok := hexWord(fields[14])
	v := vitals{hp, w[0] & 255, (w[0] >> 8) & 255, w[0] >> 16, w[1] >> 16, w[1] & 65535, w[2], w[3]}
	if !ok || v.base == 0 || v.base > 32 || v.maxHealth > 64 || v.health > 64 || v.blue > 255 ||
		v.maxSoul == 0 || v.maxSoul > 999 || v.soul > 999 || v.maxReserve > 999 || v.reserve > 999 {
		return vitals{}
	}
	return v
}

type mapSnapshot struct {
	geo       uint32
	hasGeo    bool
	vitals    vitals
	tile      uint32
	placement rect
	obs       observation
	life      uint32
	shade     string
	frame     uint32
	room      string
	area      string
	profile   uint32
	version   uint32
	owned     bool
	u         string
	v         string
	zone      uint32
	root      uint32
	epoch     uint32
}

func (snapshot mapSnapshot) sameOwnedMap(other mapSnapshot) bool {
	return snapshot.owned && other.owned && snapshot.identity() == other.identity() &&
		snapshot.profile == other.profile && snapshot.epoch == other.epoch && snapshot.version == other.version
}

func parseMapSnapshot(fields []string) (snapshot mapSnapshot, ok bool) {
	if (len(fields) != 8 && len(fields) != 10 && len(fields) != 11 && len(fields) != 34 && len(fields) != 38 && len(fields) != 39) || !validMapName(fields[1]) || !validMapName(fields[2]) ||
		(fields[5] != "0" && fields[5] != "1") {
		return mapSnapshot{}, false
	}
	frame, validFrame := hexWord(fields[0])
	profile, validProfile := hexWord(fields[3])
	version, validVersion := hexWord(fields[4])
	if !validFrame || !validProfile || !validVersion {
		return mapSnapshot{}, false
	}
	snapshot = mapSnapshot{frame: frame, room: fields[2], area: fields[1], profile: profile,
		version: version, owned: fields[5] == "1", u: "-", v: "-"}
	if len(fields) >= 10 {
		zone, validZone := hexWord(fields[8])
		root, validRoot := hexWord(fields[9])
		if !validZone || !validRoot || (snapshot.owned && root == 0) {
			return mapSnapshot{}, false
		}
		snapshot.zone, snapshot.root = zone, root
	}
	if len(fields) >= 34 {
		layout := fields[11:]
		if len(fields) == 39 {
			geo, valid := hexWord(layout[0])
			snapshot.geo, snapshot.hasGeo = geo, valid && geo <= 0x7fffffff
			layout = layout[1:]
		}
		if len(fields) >= 38 {
			snapshot.vitals = readVitals(layout)
			layout = layout[4:]
		}
		snapshot.tile, ok = hexWord(layout[14])
		if !ok || snapshot.tile > imageCacheSize {
			return mapSnapshot{}, false
		}
		if snapshot.tile != 0 {
			var v [6]float64
			for i, word := range layout[15:21] {
				w, ok := hexWord(word)
				if !ok {
					return mapSnapshot{}, false
				}
				v[i] = float64(math.Float32frombits(w))
			}
			snapshot.placement = worldRect(v[0], v[1], v[2], v[3], v[4], v[5])
		}
		snapshot.obs, ok = parseObservation(layout)
		if !ok {
			return mapSnapshot{}, false
		}
	}
	if len(fields) >= 11 {
		epoch, validEpoch := hexWord(fields[10])
		if !validEpoch {
			return mapSnapshot{}, false
		}
		snapshot.epoch = epoch
	}
	if fields[6] == "-" && fields[7] == "-" {
		return snapshot, true
	}
	u, validU := hexWord(fields[6])
	v, validV := hexWord(fields[7])
	x, y := math.Float32frombits(u), math.Float32frombits(v)
	if !snapshot.owned || !validU || !validV || !(x >= 0 && x <= 1 && y >= 0 && y <= 1) {
		return mapSnapshot{}, false
	}
	snapshot.u = strconv.FormatFloat(float64(x), 'f', -1, 32)
	snapshot.v = strconv.FormatFloat(float64(y), 'f', -1, 32)
	return snapshot, true
}

type guestUpdate struct {
	position      *position
	snapshot      *mapSnapshot
	direct        bool
	requestImage  func(uint32)
	image         []byte
	imageProgress bool
}

type captureReceiver struct {
	snapshot mapSnapshot
	frame    uint32
	image    []byte
}

func (receiver *captureReceiver) update(line string) (guestUpdate, bool) {
	if fields := logFields(line, "HKMAP-CAPTURE/1 "); len(fields) != 0 {
		snapshot, ok := parseMapSnapshot(fields)
		receiver.observe(snapshot)
		return guestUpdate{snapshot: &snapshot}, ok
	}
	if fields := logFields(line, "HKMAP-PNG/1 "); len(fields) != 0 {
		image := receiver.receivePNG(fields)
		snapshot := receiver.snapshot
		return guestUpdate{snapshot: &snapshot, image: image}, image != nil
	}
	sample, ok := parsePosition(line)
	return guestUpdate{position: &sample}, ok
}

func (receiver *captureReceiver) observe(next mapSnapshot) {
	previous := receiver.snapshot
	if next.frame < previous.frame || next.tile != previous.tile || !next.sameOwnedMap(previous) {
		receiver.image = nil
	}
	receiver.snapshot = next
}

// The game mirrors one burst of PNG bytes before publishing the next position.
// Never combine pieces from the file and UDP, even when the same frame is retried.
func (receiver *captureReceiver) receiveDirect(packet []byte) []byte {
	if len(packet) <= directHeader || string(packet[:4]) != "HMP2" {
		return nil
	}
	word := binary.LittleEndian.Uint32
	frame, offset, total := word(packet[4:]), word(packet[8:]), word(packet[12:])
	revision, generation := word(packet[16:]), word(packet[20:])
	slot := generation >> 24
	s := receiver.snapshot
	if !s.owned || slot == 0 || slot > imageCacheSize || revision != s.version ||
		generation&0xffffff != s.epoch || (s.tile != 0 && slot != s.tile) ||
		(s.tile == 0 && s.root != 0x78+8*slot) || offset%directChunk != 0 ||
		total < 33 || total > maxCaptureBytes || offset >= total ||
		len(packet)-directHeader != min(directChunk, int(total-offset)) {
		return nil
	}
	return receiver.appendPNG(frame, offset, total, packet[directHeader:])
}

func (receiver *captureReceiver) receivePNG(fields []string) []byte {
	if len(fields) != 4 || !receiver.snapshot.owned || len(fields[3]) == 0 || len(fields[3]) > 2*captureChunk {
		return nil
	}
	frame, validFrame := hexWord(fields[0])
	offset, validOffset := hexWord(fields[1])
	total, validTotal := hexWord(fields[2])
	if !validFrame || !validOffset || !validTotal ||
		total < 33 || total > maxCaptureBytes || offset >= total {
		return nil
	}
	chunk, err := hex.DecodeString(fields[3])
	if err != nil || len(chunk) != min(captureChunk, int(total-offset)) {
		return nil
	}
	return receiver.appendPNG(frame, offset, total, chunk)
}

func (receiver *captureReceiver) appendPNG(frame, offset, total uint32, chunk []byte) []byte {
	if offset == 0 {
		if frame != receiver.snapshot.frame {
			return nil
		}
		receiver.frame = frame
		receiver.image = make([]byte, 0, total)
	}
	if frame != receiver.frame {
		return nil
	}
	if int(offset) != len(receiver.image) || int(total) != cap(receiver.image) {
		receiver.image = nil
		return nil
	}
	receiver.image = append(receiver.image, chunk...)
	if len(receiver.image) != int(total) {
		return nil
	}
	image := receiver.image
	receiver.image = nil
	config, err := png.DecodeConfig(bytes.NewReader(image))
	if err != nil || config.Width > 2048 || config.Height > 2048 || config.Width*config.Height > 2_097_152 {
		return nil
	}
	picture, err := png.Decode(bytes.NewReader(image))
	if err != nil || !hasVisibleDetails(picture) {
		return nil
	}
	return image
}

func (receiver *captureReceiver) imageProgress(line string) bool {
	fields := logFields(line, "HKMAP-PNG/1 ")
	if len(fields) != 4 || !receiver.snapshot.owned {
		return false
	}
	frame, validFrame := hexWord(fields[0])
	offset, validOffset := hexWord(fields[1])
	total, validTotal := hexWord(fields[2])
	return validFrame && validOffset && validTotal && total >= 33 && total <= maxCaptureBytes &&
		offset < total && offset%captureChunk == 0 &&
		math.Abs(float64(frame)-float64(receiver.snapshot.frame)) <= 32
}

func hasVisibleDetails(picture image.Image) bool {
	bounds := picture.Bounds()
	red, green, blue, alpha := picture.At(bounds.Min.X, bounds.Min.Y).RGBA()
	for y := bounds.Min.Y; y < bounds.Max.Y; y++ {
		for x := bounds.Min.X; x < bounds.Max.X; x++ {
			r, g, b, a := picture.At(x, y).RGBA()
			if a != 0 && (r != red || g != green || b != blue || a != alpha) {
				return true
			}
		}
	}
	return false
}

func watchPositions(ctx context.Context, updates, images chan<- guestUpdate) {
	listener, err := net.ListenPacket("udp4", positionAddress)
	if err != nil {
		log.Printf("Eden position socket: %v", err)
		return
	}
	defer listener.Close()
	cancelClose := context.AfterFunc(ctx, func() { listener.Close() })
	defer cancelClose()
	var buffer [directHeader + directChunk + 1]byte // Reject oversized datagrams even when truncated.
	var receiver captureReceiver
	var peer *net.UDPAddr
	for {
		length, source, err := listener.ReadFrom(buffer[:])
		if err != nil {
			if ctx.Err() == nil {
				log.Printf("Eden position socket: %v", err)
			}
			return
		}
		addr := source.(*net.UDPAddr)
		if bytes.HasPrefix(buffer[:length], []byte("HMP2")) {
			if peer != nil && addr.AddrPort() == peer.AddrPort() {
				if image := receiver.receiveDirect(buffer[:length]); image != nil {
					// An image never advances the player or refreshes a stale position.
					snapshot := receiver.snapshot
					select {
					case images <- guestUpdate{snapshot: &snapshot, image: image, direct: true}:
					case <-ctx.Done():
						return
					}
				}
			}
			continue
		}
		payload, prefixed := bytes.CutPrefix(buffer[:length], []byte("\nHKMAP-CAPTURE/1 "))
		if length >= 512 || !prefixed {
			continue
		}
		next, ok := parseMapSnapshot(strings.Fields(string(payload)))
		if !ok {
			continue
		}
		if peer == nil || addr.AddrPort() != peer.AddrPort() {
			receiver = captureReceiver{}
			peer = addr
		}
		receiver.observe(next)
		select {
		case updates <- guestUpdate{snapshot: &next, direct: true, requestImage: func(frame uint32) {
			var request [8]byte
			copy(request[:], "HMP1")
			binary.LittleEndian.PutUint32(request[4:], frame)
			listener.WriteTo(request[:], source)
		}}:
		case <-ctx.Done():
			return
		}
	}
}

func watchGame(ctx context.Context, updates chan<- guestUpdate, done chan<- struct{}) {
	defer close(done)
	for ctx.Err() == nil {
		if err := readLogcat(ctx, updates); err != nil && ctx.Err() == nil {
			log.Printf("Eden logcat: %v", err)
		}
		select {
		case <-ctx.Done():
			return
		case <-time.After(time.Second):
		}
	}
}

func readLogcat(ctx context.Context, updates chan<- guestUpdate) error {
	started := float64(time.Now().UnixMilli()) / 1000
	command := exec.CommandContext(ctx, "/system/bin/logcat",
		"-b", "main", "-T", "1", "-v", "epoch", "YuzuNative:I", "*:S")
	pipe, err := command.StdoutPipe()
	if err != nil {
		return err
	}
	if err := command.Start(); err != nil {
		return err
	}
	scanner := bufio.NewScanner(pipe)
	var receiver captureReceiver
	for scanner.Scan() {
		line := scanner.Text()
		// -T 1 may first replay one sample from an earlier game session.
		stamp, _, _ := strings.Cut(strings.TrimSpace(line), " ")
		epoch, err := strconv.ParseFloat(stamp, 64)
		if err != nil || epoch < started {
			continue
		}
		update, ok := receiver.update(line)
		if !ok {
			if !receiver.imageProgress(line) {
				continue
			}
			// Logcat can truncate a PNG record while the game is still sending it.
			update = guestUpdate{imageProgress: true}
		}
		select {
		case updates <- update:
		case <-ctx.Done():
			pipe.Close()
			return command.Wait()
		}
	}
	pipe.Close()
	waitError := command.Wait()
	if err := scanner.Err(); err != nil {
		return err
	}
	return waitError
}

func watchImageLog(ctx context.Context, path string, images chan<- guestUpdate, resume bool) {
	for ctx.Err() == nil {
		err := followImageLog(ctx, path, images, resume)
		resume = false
		if err != nil && ctx.Err() == nil {
			log.Printf("Eden image log: %v", err)
		}
		select {
		case <-ctx.Done():
		case <-time.After(time.Second):
		}
	}
}

func followImageLog(ctx context.Context, path string, images chan<- guestUpdate, resume bool) error {
	info, err := os.Stat(path)
	if err != nil {
		return err
	}
	// Android's tail -n 0 can replay the current file. Start after its last byte.
	start := "+" + strconv.FormatInt(info.Size()+1, 10)
	// Explicit hot restart within the current Eden session only. The live
	// snapshot must match before an image can enter the RAM cache.
	if resume {
		start = "+1"
	}
	command := exec.CommandContext(ctx, "/system/bin/toybox", "tail", "-c", start, "-F", "-s", "0.05", "--", path)
	pipe, err := command.StdoutPipe()
	if err != nil {
		return err
	}
	if err := command.Start(); err != nil {
		return err
	}
	var receiver captureReceiver
	scanner := bufio.NewScanner(pipe)
	for scanner.Scan() {
		line := scanner.Bytes()
		if !bytes.Contains(line, []byte("HKMAP-CAPTURE/1 ")) && !bytes.Contains(line, []byte("HKMAP-PNG/1 ")) {
			continue
		}
		update, ok := receiver.update(string(line))
		if !ok || update.image == nil {
			continue
		}
		select {
		case images <- update:
		case <-ctx.Done():
			pipe.Close()
			return command.Wait()
		}
	}
	pipe.Close()
	waitError := command.Wait()
	if err := scanner.Err(); err != nil {
		return err
	}
	return waitError
}

type buttons struct {
	l1 bool
	l3 bool
}

const (
	buttonL1 = 310 // Linux BTN_TL
	buttonL3 = 317 // Linux BTN_THUMBL
)

func gamepadKeys(keys []byte) bool {
	// ARM64 sysfs lists 64-bit capability words, highest word first.
	words := strings.Fields(string(keys))
	for _, code := range []int{buttonL1, buttonL3} {
		index := len(words) - 1 - code/64
		if index < 0 {
			return false
		}
		word, err := strconv.ParseUint(words[index], 16, 64)
		if err != nil || word&(1<<(code%64)) == 0 {
			return false
		}
	}
	return true
}

func controllerPath(root, selection string) (string, error) {
	entries, err := os.ReadDir(root)
	if err != nil {
		return "", err
	}
	var candidate string
	var multiple bool
	for _, entry := range entries {
		node := entry.Name()
		number, ok := strings.CutPrefix(node, "event")
		if !ok || (selection != "" && selection != "auto" && selection != node) {
			continue
		}
		if _, err := strconv.ParseUint(number, 10, 32); err != nil {
			continue
		}
		device := filepath.Join(root, node, "device")
		path := filepath.Join("/dev/input", node)
		// Keep the built-in pad preferred even if its capabilities are unreadable.
		name, _ := os.ReadFile(filepath.Join(device, "name"))
		if strings.TrimSpace(string(name)) == "Odin Controller" {
			return path, nil
		}
		keys, err := os.ReadFile(filepath.Join(device, "capabilities", "key"))
		if err != nil || !gamepadKeys(keys) {
			continue
		}
		multiple = candidate != ""
		candidate = path
	}
	if multiple {
		return "", fmt.Errorf("multiple gamepads found, set HK_MAP_CONTROLLER to the desired event number (eventN)")
	}
	if candidate == "" {
		return "", fmt.Errorf("no compatible gamepad found for HK_MAP_CONTROLLER=%q", selection)
	}
	return candidate, nil
}

func watchController(selection string, states chan<- buttons) {
	if selection == "off" {
		log.Print("Controller input disabled")
		return
	}
	var lastError string
	for {
		path, err := controllerPath("/sys/class/input", selection)
		if err == nil {
			err = readController(path, states)
		}
		if err != nil && err.Error() != lastError {
			lastError = err.Error()
			log.Printf("Controller unavailable (%s). Atlas can still open by touch.", lastError)
		}
		time.Sleep(time.Second)
	}
}

func readController(path string, states chan<- buttons) error {
	file, err := os.Open(path)
	if err != nil {
		return err
	}
	defer file.Close()
	log.Printf("Reading controller at %s", path)
	var event [24]byte // Linux input_event on 64-bit ARM.
	var state buttons
	defer func() {
		if state != (buttons{}) {
			states <- buttons{}
		}
	}()
	for {
		if _, err := io.ReadFull(file, event[:]); err != nil {
			return err
		}
		eventType := binary.LittleEndian.Uint16(event[16:18])
		code := binary.LittleEndian.Uint16(event[18:20])
		value := binary.LittleEndian.Uint32(event[20:24])
		if eventType != 1 || value > 1 {
			continue
		}
		switch code {
		case buttonL1:
			state.l1 = value == 1
		case buttonL3:
			state.l3 = value == 1
		default:
			continue
		}
		states <- state
	}
}

func flag(value bool) int {
	if value {
		return 1
	}
	return 0
}

type areaIdentity struct {
	root       uint32
	legacyName string
}

type areaZone struct {
	root uint32
	zone uint32
}

func (snapshot mapSnapshot) identity() areaIdentity {
	if snapshot.root != 0 {
		return areaIdentity{root: snapshot.root}
	}
	return areaIdentity{legacyName: snapshot.area}
}

type regionKey struct {
	area     string
	version  uint32
	identity areaIdentity
}

func (snapshot mapSnapshot) key() regionKey {
	return regionKey{snapshot.area, snapshot.version, snapshot.identity()}
}

func sendTile(output io.Writer, session string, tile cachedImage, w rect) error {
	if _, err := fmt.Fprintf(output, "HKMAP/TILE\t%s%s\t%s\t%x\t%d\t0\t0\t%g\t%g\t%g\t%g\n",
		gameHeader, session, tile.key.area, tile.key.version, len(tile.png), w.left, w.top, w.right, w.bottom); err != nil {
		return err
	}
	_, err := output.Write(tile.png)
	return err
}

type cachedImage struct {
	key regionKey
	png []byte
}

// The front is the least recently used area. A bench revision replaces its image.
type imageCache []cachedImage

func removeImage(cache imageCache, index int) imageCache {
	copy(cache[index:], cache[index+1:])
	cache[len(cache)-1] = cachedImage{}
	return cache[:len(cache)-1]
}

func (cache *imageCache) get(key regionKey) []byte {
	for i, entry := range *cache {
		if entry.key == key {
			if i != len(*cache)-1 {
				*cache = append(removeImage(*cache, i), entry)
			}
			return entry.png
		}
	}
	return nil
}

func (cache *imageCache) put(key regionKey, image []byte) {
	for i, entry := range *cache {
		if entry.key.identity == key.identity {
			*cache = removeImage(*cache, i)
			break
		}
	}
	if len(*cache) == imageCacheSize {
		*cache = removeImage(*cache, 0)
	}
	*cache = append(*cache, cachedImage{key, image})
}

// Coordinates are in the game's map units until projected into a PNG.
// Room rectangles come only from active sprites in PlayerData.scenesMapped.
type rect struct{ left, top, right, bottom float64 }

func (r rect) contains(x, y float64) bool {
	return x >= r.left && x <= r.right && y >= r.top && y <= r.bottom
}

type observation struct {
	world, bounds rect
	room, shade   string
	sx, sy        float64
	dead, limited bool
}

func worldRect(u, y, dx, dy, ax, ay float64) rect {
	if !(dx >= .001 && dx <= 10 && dy >= .001 && dy <= 10 && math.Abs(ax) < 100 && math.Abs(ay) < 100 &&
		math.Abs(u) < 10 && math.Abs(y) < 10) {
		return rect{}
	}
	return rect{ax - u/dx, -ay - (1-y)/dy, ax + (1-u)/dx, -ay + y/dy}
}

func parseObservation(fields []string) (observation, bool) {
	var words [14]uint32
	var v [14]float64
	for i := range words {
		w, ok := hexWord(fields[i])
		if !ok {
			return observation{}, false
		}
		words[i] = w
		v[i] = float64(math.Float32frombits(w))
		if !(math.Abs(v[i]) <= 10000) {
			return observation{}, false
		}
	}
	o := observation{dead: words[10] == 0, limited: words[11] == 1, shade: fields[21]}
	if !validMapName(o.shade) {
		o.shade = ""
	}
	if !o.limited {
		o.shade = ""
	}
	u, y, dx, dy, ax, ay := v[0], v[1], v[2], v[3], v[4], v[5]
	if dx == 0 && dy == 0 {
		return o, true
	} // awaiting a capture
	if dx < .001 || dy < .001 || dx > 10 || dy > 10 {
		return observation{}, false
	}
	o.world = worldRect(u, y, dx, dy, ax, ay)
	o.sx, o.sy = u+(v[12]-ax)*dx, 1-y-(v[13]-ay)*dy
	if validMapName(fields[22]) && v[8] > 0 && v[9] > 0 {
		x, y := u+v[6]*dx, 1-y-v[7]*dy
		o.bounds = rect{max(0, x-v[8]*dx), max(0, y-v[9]*dy), min(1, x+v[8]*dx), min(1, y+v[9]*dy)}
		if o.bounds.left < o.bounds.right && o.bounds.top < o.bounds.bottom {
			o.room = fields[22]
		}
	}
	return o, true
}

type crossing struct {
	Profile, Root uint32
	From, To      string
}

// A recorded crossing is evidence only in the direction walked. Exclude
// interiors, long jumps (including respawns), missing samples and stale state.
func walked(a, b mapSnapshot) (crossing, bool) {
	if !a.sameOwnedMap(b) || a.root == 0 || a.room == b.room || b.frame <= a.frame || b.frame-a.frame > 8 ||
		a.u == "-" || b.u == "-" || a.obs.dead || b.obs.dead || a.obs.shade != b.obs.shade ||
		strings.HasPrefix(a.room, "Room_") || strings.HasPrefix(b.room, "Room_") {
		return crossing{}, false
	}
	x, _ := strconv.ParseFloat(a.u, 64)
	y, _ := strconv.ParseFloat(a.v, 64)
	u, _ := strconv.ParseFloat(b.u, 64)
	v, _ := strconv.ParseFloat(b.v, 64)
	if math.Hypot((u-x)*1920, (v-y)*1080) > 72 {
		return crossing{}, false
	}
	return crossing{a.profile, a.root, a.room, b.room}, true
}

// Compact, optional, local record of previous crossings. No PNGs or saves.
func learn(input io.Reader, output io.Writer) error {
	scanner := bufio.NewScanner(input)
	seen := map[crossing]bool{}
	var prev mapSnapshot
	for scanner.Scan() {
		fields := logFields(scanner.Text(), "HKMAP-CAPTURE/1 ")
		if len(fields) == 0 {
			continue
		}
		next, ok := parseMapSnapshot(fields)
		if !ok {
			prev = mapSnapshot{}
			continue
		}
		if edge, ok := walked(prev, next); ok && !seen[edge] {
			seen[edge] = true
			if _, err := output.Write(append([]byte{byte(edge.Profile), byte(edge.Root), byte(len(edge.From)), byte(len(edge.To))}, edge.From+edge.To...)); err != nil {
				return err
			}
		}
		prev = next
	}
	return scanner.Err()
}

func loadWalks(path string) []crossing {
	if path == "" {
		return nil
	}
	f, err := os.Open(path)
	if err != nil {
		log.Print(err)
		return nil
	}
	defer f.Close()
	var result []crossing
	for len(result) < 4096 {
		var h [4]byte
		if _, err := io.ReadFull(f, h[:]); err == io.EOF {
			return result
		} else if err != nil {
			return nil
		}
		size := int(h[2])
		buf := make([]byte, size+int(h[3]))
		if _, err := io.ReadFull(f, buf); err != nil {
			return nil
		}
		edge := crossing{uint32(h[0]), uint32(h[1]), string(buf[:size]), string(buf[size:])}
		if !validMapName(edge.From) || !validMapName(edge.To) || edge.From == edge.To {
			return nil
		}
		result = append(result, edge)
	}
	return result
}

type layout struct {
	version uint32
	world   rect
	rooms   map[string]rect
	dirty   bool
}

type atlas struct {
	areas map[areaIdentity]*layout
	paths map[crossing]bool
	life  uint32
	dying bool
}

func newAtlas(seed []crossing) *atlas {
	a := &atlas{areas: make(map[areaIdentity]*layout), paths: make(map[crossing]bool)}
	for _, edge := range seed {
		a.paths[edge] = true
	}
	return a
}

func (a *atlas) update(prev, next mapSnapshot) {
	if next.obs.dead {
		a.dying = true
	} else if a.dying {
		a.life++
		a.dying = false
	}
	if !next.owned || next.obs.world == (rect{}) {
		return
	}
	id := next.identity()
	area := a.areas[id]
	if area == nil || area.world != next.obs.world || area.version != next.version {
		area = &layout{world: next.obs.world, rooms: make(map[string]rect), dirty: true, version: next.version}
		a.areas[id] = area
	}
	if name := next.obs.room; name != "" && area.rooms[name] != next.obs.bounds && len(area.rooms) < 256 {
		area.rooms[name] = next.obs.bounds
		area.dirty = true
	}
	if edge, ok := walked(prev, next); ok && !a.paths[edge] && len(a.paths) < 4096 {
		a.paths[edge] = true
		area.dirty = true
	}
}

func (a *atlas) shade(s mapSnapshot) string {
	o := s.obs
	area := a.areas[s.identity()]
	if s.owned && !o.dead && o.limited && o.shade != "" && area != nil && area.version == s.version &&
		area.world == o.world && area.rooms[o.shade] != (rect{}) && area.rooms[o.shade].contains(o.sx, o.sy) {
		return fmt.Sprintf("%s\t%.7f\t%.7f", o.shade, o.sx, o.sy)
	}
	return "-\t-\t-"
}

func (a *atlas) send(output io.Writer, session string, s mapSnapshot, force bool) error {
	area := a.areas[s.identity()]
	if area == nil || area.version != s.version || (!force && !area.dirty) {
		return nil
	}
	var body bytes.Buffer
	for room, r := range area.rooms {
		fmt.Fprintf(&body, "%s\t%g\t%g\t%g\t%g\n", room, r.left, r.top, r.right, r.bottom)
	}
	count := 0
	for e := range a.paths {
		if e.Profile == s.profile && e.Root == s.root && area.rooms[e.From] != (rect{}) && area.rooms[e.To] != (rect{}) && count < 1024 {
			fmt.Fprintf(&body, "%s\t%s\n", e.From, e.To)
			count++
		}
	}
	w := area.world
	if _, err := fmt.Fprintf(output, "HKMAP/LAYOUT\t%s%s\t%s\t%x\t0\t%d\t%d\t%g\t%g\t%g\t%g\n",
		gameHeader, session, s.area, s.version, len(area.rooms), count, w.left, w.top, w.right, w.bottom); err != nil {
		return err
	}
	if _, err := body.WriteTo(output); err != nil {
		return err
	}
	log.Printf("Layout %s revision %x: %d mapped rooms, %d crossings, shade=%s", s.area, s.version, len(area.rooms), count, a.shade(s))
	area.dirty = false
	return nil
}

func sendSnapshot(output io.Writer, session string, mapState mapSnapshot, buttons buttons) error {
	if mapState.shade == "" {
		mapState.shade = "-\t-\t-"
	}
	version, extra := "HKMAP/3", ""
	if v := mapState.vitals; v != (vitals{}) {
		version = "HKMAP/4"
		extra = fmt.Sprintf("\t%d\t%d\t%d\t%d\t%d\t%d\t%d\t%d", v.health, v.maxHealth, v.base, v.blue, v.soul, v.maxSoul, v.reserve, v.maxReserve)
		if mapState.hasGeo {
			version = "HKMAP/5"
			extra += fmt.Sprintf("\t%d", mapState.geo)
		}
	}
	_, err := fmt.Fprintf(output, "%s\t%s%s\t%s\t%s\t%s\t%d\t%d\t%s\t%x\t%d\t%d\t%s%s\n",
		version, gameHeader, mapState.area, mapState.room, mapState.u, mapState.v, flag(buttons.l1), flag(buttons.l3),
		session, mapState.version, flag(mapState.owned), mapState.life, mapState.shade, extra)
	return err
}

func sendImage(output io.Writer, session string, key regionKey, image []byte) error {
	if _, err := fmt.Fprintf(output, "HKMAP/IMAGE\t%s%s\t%s\t%x\t%d\t0\t0\n",
		gameHeader, session, key.area, key.version, len(image)); err != nil {
		return err
	}
	n, err := output.Write(image)
	if err == nil && n != len(image) {
		return io.ErrShortWrite
	}
	return err
}

// The game can report a different observed room on every frame even at
// rest. Reuse identical encoded frames, but send every heartbeat on time.
type snapshotWriter struct {
	buffer  bytes.Buffer
	last    mapSnapshot
	session string
	buttons buttons
}

func (w *snapshotWriter) send(output io.Writer, session string, s mapSnapshot, state buttons) error {
	// The caller already applied observations to the layout and Shade.
	s.frame, s.tile, s.obs, s.placement = 0, 0, observation{}, rect{}
	if w.buffer.Len() == 0 || s != w.last || session != w.session || state != w.buttons {
		w.buffer.Reset()
		if err := sendSnapshot(&w.buffer, session, s, state); err != nil {
			return err
		}
		w.last, w.session, w.buttons = s, session, state
	}
	n, err := output.Write(w.buffer.Bytes())
	if err == nil && n != w.buffer.Len() {
		return io.ErrShortWrite
	}
	return err
}

func main() {
	if len(os.Args) == 2 && os.Args[1] == "--learn" {
		if err := learn(os.Stdin, os.Stdout); err != nil {
			log.Fatal(err)
		}
		return
	}
	seed := loadWalks(os.Getenv("HK_MAP_WALKS"))
	atlas := newAtlas(seed)
	log.Printf("HK Map relay started with %d recorded crossings", len(seed))
	debugRelay := os.Getenv("HK_MAP_RELAY_DEBUG") == "1"
	controller := make(chan buttons, 16)
	go watchController(os.Getenv("HK_MAP_CONTROLLER"), controller)
	ctx, stop := signal.NotifyContext(context.Background(), os.Interrupt, syscall.SIGTERM)
	defer stop()
	updates := make(chan guestUpdate, 1)
	logReaderDone := make(chan struct{})
	go watchGame(ctx, updates, logReaderDone)
	completedImages := make(chan guestUpdate, 1)
	go watchPositions(ctx, updates, completedImages)
	imageLog := os.Getenv("HK_MAP_EDEN_IMAGE_LOG")
	resume := os.Getenv("HK_MAP_RESUME_IMAGES") == "1"
	if imageLog != "" && !resume {
		go watchImageLog(ctx, imageLog, completedImages, false)
	}

	var sample position
	var snapshot mapSnapshot
	var lastSample, lastSnapshot, lastDirect, lastImageProgress, retryAfter time.Time
	var state buttons
	var frames snapshotWriter
	pin := os.Getenv("HK_MAP_PIN") == "1"
	var client net.Conn
	var session string
	var sent regionKey
	sentTiles := make(map[areaIdentity]regionKey)
	var pinnedSession string
	images := make(imageCache, 0, imageCacheSize)
	areaZones := make(map[areaZone]struct{})
	var missingSince time.Time
	for {
		var newImage []byte
		var source mapSnapshot
		transport := "logcat"
		select {
		case <-ctx.Done():
			<-logReaderDone
			return
		case state = <-controller:
			if debugRelay {
				log.Printf("Controller edge: L1=%t L3=%t", state.l1, state.l3)
			}
			// Send the edge immediately using the latest position.
		case update := <-completedImages:
			transport = "file"
			if update.direct {
				transport = "udp"
			}
			if snapshot.sameOwnedMap(*update.snapshot) {
				newImage = update.image
				source = *update.snapshot
			}
		case update := <-updates:
			now := time.Now()
			if update.direct {
				lastDirect = now
				if debugRelay {
					log.Printf("Direct position %08x %s %s %s", update.snapshot.frame,
						update.snapshot.room, update.snapshot.u, update.snapshot.v)
				}
			}
			if update.imageProgress {
				lastImageProgress = now
				if now.Sub(lastDirect) <= directTimeout {
					continue
				}
			} else if update.position != nil {
				if update.position.room != sample.room {
					log.Printf("Entered %s", update.position.room)
				}
				sample, lastSample = *update.position, now
				if now.Sub(lastDirect) <= directTimeout {
					continue
				}
			} else if !update.direct && now.Sub(lastDirect) <= directTimeout {
				// A buffered log record can have an older position than the socket.
				if update.image == nil || !snapshot.sameOwnedMap(*update.snapshot) {
					continue
				}
				newImage = update.image
				source = *update.snapshot
			} else {
				next := *update.snapshot
				if next.frame < snapshot.frame || !next.sameOwnedMap(snapshot) {
					lastImageProgress = time.Time{}
				}
				if session == "" || next.frame < snapshot.frame || next.profile != snapshot.profile || next.epoch != snapshot.epoch {
					session = fmt.Sprintf("Live_%d_%d", now.UnixNano(), next.profile)
					clear(images)
					images = images[:0]
					clear(areaZones)
					clear(sentTiles)
					atlas = newAtlas(seed)
					missingSince = time.Time{}
					sent = regionKey{}
				}
				if next.root != 0 && len(areaZones) < areaZoneLimit {
					pair := areaZone{next.root, next.zone}
					if _, seen := areaZones[pair]; !seen {
						areaZones[pair] = struct{}{}
						log.Printf("Registered area=%s root=%#x zone=%d room=%s profile=%d epoch=%d version=%x owned=%t",
							next.area, next.root, next.zone, next.room, next.profile, next.epoch, next.version, next.owned)
					}
				}
				if next.owned {
					image := images.get(next.key())
					if !next.sameOwnedMap(snapshot) || missingSince.IsZero() {
						if !next.sameOwnedMap(snapshot) {
							result := "miss"
							if image != nil {
								result = "hit"
							}
							log.Printf("Map cache %s: %s room=%s revision=%x", result, next.area, next.room, next.version)
						}
						missingSince = now
					} else if image == nil && next.root != 0 && update.requestImage != nil &&
						now.Sub(missingSince) > 8*time.Second {
						update.requestImage(next.frame)
						missingSince = now
					}
				} else {
					missingSince = time.Time{}
				}
				previous := snapshot
				if now.Sub(lastSnapshot) > 1500*time.Millisecond {
					previous = mapSnapshot{}
				}
				atlas.update(previous, next)
				snapshot, lastSnapshot = next, now
				if resume && imageLog != "" && next.owned && update.direct {
					resume = false
					go watchImageLog(ctx, imageLog, completedImages, true)
				}
				newImage = update.image
				source = *update.snapshot
			}
		}
		if newImage != nil {
			key := source.key()
			if source.tile != 0 {
				if source.placement == (rect{}) {
					continue
				}
				key.area = tileNames[source.tile]
				key.identity = areaIdentity{root: 0x78 + source.tile*8}
			}
			// A delayed second copy must not wipe learned rooms or redraw the guide.
			if bytes.Equal(images.get(key), newImage) {
				continue
			}
			if source.tile != 0 {
				atlas.areas[key.identity] = &layout{world: source.placement, version: key.version, rooms: make(map[string]rect)}
			} else {
				sent = regionKey{}
			}
			images.put(key, newImage)
			delete(sentTiles, key.identity)
			log.Printf("Received %s map revision %x (%d bytes) root=%#x via=%s", key.area, key.version, len(newImage), key.identity.root, transport)
		}
		now := time.Now()
		regional := session != ""
		if regional {
			// The room sample can arrive before the regional state on a room transition.
			// A room-only packet here would reset the app's regional pin and image cache.
			if (now.Sub(lastDirect) > directTimeout && snapshot.room != sample.room) ||
				(now.Sub(lastSnapshot) > time.Second && now.Sub(lastImageProgress) > 500*time.Millisecond) {
				continue
			}
		} else if now.Sub(lastSample) > time.Second {
			continue
		}
		if client == nil {
			if now.Before(retryAfter) {
				continue
			}
			connection, err := net.DialTimeout("tcp4", address, 100*time.Millisecond)
			if err != nil {
				retryAfter = now.Add(400 * time.Millisecond)
				continue
			}
			client = connection
			clear(sentTiles)
			sent = regionKey{}
			log.Print("Connected to HK Map")
		}
		client.SetWriteDeadline(now.Add(150 * time.Millisecond))
		var err error
		if regional {
			snapshot.life = atlas.life
			snapshot.shade = atlas.shade(snapshot)
			if pin && snapshot.owned && pinnedSession != session && !state.l1 && !state.l3 {
				err = sendSnapshot(client, session, snapshot, buttons{l1: true})
				if err == nil {
					err = sendSnapshot(client, session, snapshot, buttons{l1: true, l3: true})
				}
				if err == nil {
					pinnedSession = session
				}
			}
			if err == nil {
				err = frames.send(client, session, snapshot, state)
			}
			key := snapshot.key()
			image := images.get(key)
			force := key != sent
			if err == nil && snapshot.owned && force && image != nil {
				err = sendImage(client, session, key, image)
				if err == nil {
					sent = key
				}
			}
			if err == nil && snapshot.owned && image != nil {
				err = atlas.send(client, session, snapshot, force)
				sentTiles[key.identity] = key
				// At most one extra PNG per position, including after reconnect.
				for _, tile := range images {
					k := tile.key
					area := atlas.areas[k.identity]
					if err == nil && k.version == key.version && k != sentTiles[k.identity] && area != nil && area.version == k.version {
						err = sendTile(client, session, tile, area.world)
						sentTiles[k.identity] = k
						break
					}
				}
			}
		} else {
			_, err = fmt.Fprintf(client, "%s%s\t%s\t%.5f\t%.5f\t%d\t%d\n",
				prefix, sample.room, sample.room, sample.x, sample.y, flag(state.l1), flag(state.l3))
		}
		if err != nil {
			client.Close()
			client = nil
		}
	}
}
