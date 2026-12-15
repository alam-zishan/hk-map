// ADB shell helper for the Thor. Only the installed companion UID can query it.
package main

import (
	"fmt"
	"io"
	"log"
	"net"
	"os"
	"strconv"
	"syscall"
	"time"
)

func serve(c *net.UnixConn, dir string, uid uint32) {
	defer c.Close()
	c.SetDeadline(time.Now().Add(3 * time.Second))
	raw, err := c.SyscallConn()
	if err != nil {
		return
	}
	var allowed bool
	if raw.Control(func(fd uintptr) {
		cred, err := syscall.GetsockoptUcred(int(fd), syscall.SOL_SOCKET, syscall.SO_PEERCRED)
		allowed = err == nil && cred.Uid == uid
	}) != nil || !allowed {
		return
	}
	reply, err := readJournal(dir, c)
	if err != nil {
		reply = "UNAVAILABLE\n"
	}
	io.WriteString(c, reply)
}

func main() {
	if len(os.Args) != 3 {
		log.Fatal("Usage: hk-map-journal SAVE_DIRECTORY APP_UID")
	}
	id, err := strconv.ParseUint(os.Args[2], 10, 32)
	if err != nil || id < 10000 {
		log.Fatal("Invalid companion UID")
	}
	l, err := net.ListenUnix("unix", &net.UnixAddr{Name: fmt.Sprintf("@hk-map-journal-%d", id), Net: "unix"})
	if err != nil {
		log.Fatal(err)
	}
	defer l.Close()
	log.Print("Ready for HK Map journal")
	for {
		conn, err := l.AcceptUnix()
		if err != nil {
			log.Fatal(err)
		}
		serve(conn, os.Args[1], uint32(id))
	}
}
