#!/usr/bin/env python3
"""Compare one relay session's captures with an unmodified Switch save on stdin."""
import argparse
import json
import re
import sys
from pathlib import Path

# In GameMap field order, from 0x80 through 0xe8 on 1.3.2.9.
AREAS = {
    "Abyss": "Ancient_Basin", "City": "City_of_Tears", "Cliffs": "Howling_Cliffs",
    "Crossroads": "Forgotten_Crossroads", "Mines": "Crystal_Peak", "Deepnest": "Deepnest",
    "FogCanyon": "Fog_Canyon", "FungalWastes": "Fungal_Wastes", "Greenpath": "Greenpath",
    "Outskirts": "Kingdoms_Edge", "RoyalGardens": "Queens_Gardens",
    "RestingGrounds": "Resting_Grounds", "Dirtmouth": "Dirtmouth", "Waterways": "Royal_Waterways",
}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("relay_log", type=Path)
    args = parser.parse_args()
    player = json.load(sys.stdin)["playerData"]
    if player["version"] != "1.3.2.9":
        sys.exit("Unexpected Switch version")
    owned = {area for key, area in AREAS.items() if player["map" + key]}
    roots = {name: 0x80 + 8 * i for i, name in enumerate(AREAS.values())}
    images = {}
    revision = None
    profile = None
    # Setup appends to the same log across restarts. Old releases may lack roots.
    lines = args.relay_log.read_text().splitlines()
    start = next((i for i in reversed(range(len(lines)))
                  if "HK Map relay started" in lines[i] or "New map session" in lines[i]), 0)
    for line in lines[start:]:
        registration = re.search(r"Registered area=.* profile=(\d+) epoch=(\d+)", line)
        if registration:
            if registration.groups() != profile:
                images.clear()
            profile = registration.groups()
        capture = re.search(r"Received (\w+) map revision (\w+) \((\d+) bytes\)(?: root=(0x[0-9a-f]+))?", line)
        if capture:
            area, version, size, root = capture.groups()
            if root is None or roots.get(area) != int(root, 16):
                sys.exit(f"Missing or incorrect image root for {area} ({root}). Check the patch and relay.")
            if revision != version:
                images.clear()
                revision = version
            images[area] = int(size)
    if not profile or int(profile[0]) != player["profileID"] or not images:
        sys.exit("No matching profile and completed captures")
    print(f"Profile {profile[0]}, revision {revision}, {len(images)} captures, "
          f"{sum(images.values()) / 1048576:.2f} MiB compressed")
    for area in AREAS.values():
        print(f"{area:24} {('owned' if area in owned else 'unowned'):9} {images.get(area, 0):7} bytes")
    if set(images) != owned:
        sys.exit(f"Missing {sorted(owned - images.keys())}, unexpected {sorted(images.keys() - owned)}")
    print("Capture set matches the save. Verify placement, labels and transitions on both screens.")


if __name__ == "__main__":
    main()
