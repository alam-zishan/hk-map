#!/usr/bin/env python3
import argparse
import re
import socket
import struct
import time
import uuid
import zlib


TITLE = "0100633007D48000\t155C8506C654FB4DB14CC3AA668D029E"
ROOMS = {
    "Entry": (0.04, 0.35, 0.22, 0.65),
    "Upper": (0.31, 0.12, 0.67, 0.34),
    "Middle": (0.31, 0.39, 0.67, 0.61),
    "Lower": (0.31, 0.66, 0.67, 0.88),
    "Exit": (0.76, 0.32, 0.94, 0.67),
}


def picture(rooms):
    width, height = 384, 216

    def chunk(tag, payload):
        return (struct.pack(">I", len(payload)) + tag + payload
                + struct.pack(">I", zlib.crc32(tag + payload)))

    pixels = bytearray()
    for y in range(height):
        pixels.append(0)
        for x in range(width):
            color = (27, 25, 32)
            for left, top, right, bottom in rooms.values():
                distance = min(x / width - left, right - x / width,
                               y / height - top, bottom - y / height)
                if distance >= 0:
                    color = (229, 193, 135) if distance < 0.012 else (128, 105, 81)
                    break
            pixels.extend(color)
    header = struct.pack(">IIBBBBB", width, height, 8, 2, 0, 0, 0)
    return (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", header)
            + chunk(b"IDAT", zlib.compress(pixels)) + chunk(b"IEND", b""))


def regional(connection, area):
    session = uuid.uuid4().hex
    rooms = {name: bounds for name, bounds in ROOMS.items() if name != "Upper"}
    revision = 1
    artwork = picture(rooms)
    shade_room, shade_x, shade_y = "-", "-", "-"
    for tick in range(650):
        owned = not 430 <= tick < 480
        active_area = area if owned else "Unmapped"
        life = int(tick >= 200)
        if tick == 200:
            shade_room, shade_x, shade_y = "Exit", "0.85", "0.5"
        if tick == 500:
            shade_room, shade_x, shade_y = "-", "-", "-"
        if tick == 250:
            revision = 2
            rooms, artwork = ROOMS, picture(ROOMS)
        # After the death the Knight returns to Entry, then crosses Middle again.
        step = tick if life == 0 else max(0, tick - 260)
        if step < 30:
            room, x = "Entry", 0.09 + step * 0.0035
        elif step < 140:
            room, x = "Middle", 0.34 + (step % 40) * 0.007
        else:
            room, x = "Exit", 0.80 + (step % 30) * 0.003
        l1, l3 = int(10 <= tick < 32), int(tick in {24, 635})
        values = (room, f"{x:.3f}", "0.5", shade_room, shade_x, shade_y) if owned else ("Unknown",) + ("-",) * 5
        current, map_x, map_y, shade, sx, sy = values
        frame = (f"HKMAP/3\t{TITLE}\t{active_area}\t{current}\t{map_x}\t{map_y}\t{l1}\t{l3}\t"
                 f"{session}\t{revision}\t{int(owned)}\t{life}\t{shade}\t{sx}\t{sy}\n")
        connection.sendall(frame.encode("ascii"))
        if tick in {0, 250}:
            branches = [room for room in rooms if room not in {"Entry", "Exit"}]
            passages = [(source, target) for branch in branches
                        for source, target in (("Entry", branch), (branch, "Exit"), (branch, "Entry"))]
            header = (f"HKMAP/IMAGE\t{TITLE}\t{session}\t{area}\t{revision}\t"
                      f"{len(artwork)}\t{len(rooms)}\t{len(passages)}\n")
            layout = "\n".join("\t".join(map(str, (room, *bounds))) for room, bounds in rooms.items())
            edges = "\n".join(f"{start}\t{end}" for start, end in passages)
            connection.sendall(f"{header}{layout}\n{edges}\n".encode("ascii") + artwork)
        time.sleep(0.1)


def main():
    parser = argparse.ArgumentParser(description="Send sample positions to the HK Map companion.")
    parser.add_argument("--area", default="Crossroads")
    parser.add_argument("--regional", action="store_true", help="Send a generated region, a death, and a map revision.")
    parser.add_argument("--port", type=int, default=42681)
    args = parser.parse_args()
    if not args.area.strip() or not re.fullmatch(r"[A-Za-z0-9_ -]{1,48}", args.area):
        parser.error("Use 1 to 48 letters, numbers, spaces, hyphens, or underscores for the area.")

    with socket.create_connection(("127.0.0.1", args.port), timeout=2) as connection:
        if args.regional:
            regional(connection, args.area)
            return
        for tick in range(145):
            position = 0.15 + 0.7 * tick / 144
            l1 = int(10 <= tick < 32)
            l3 = int(tick in {24, 130})
            frame = (
                f"HKMAP/1\t{TITLE}\t"
                f"{args.area}\t{'Room1' if tick < 72 else 'Room2'}\t{position:.3f}\t0.500\t{l1}\t{l3}\n"
            )
            connection.sendall(frame.encode("ascii"))
            time.sleep(0.1)


if __name__ == "__main__":
    main()
