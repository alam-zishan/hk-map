#!/usr/bin/env python3
"""Reduce a pinned, local vanilla transition list to directed scene pairs."""
import hashlib
import json
from pathlib import Path
import sys

source = Path(sys.argv[1]).read_bytes()
if hashlib.sha256(source).hexdigest() != 'e61a1d9ecfefd6c09dbdd82d10df0536184c5e18dfe8c7940ecbd8823620a2ab':
    sys.exit('Expected RandomizerMod cad3d5a7 transitions.json')
records = json.loads(source)
links = {}
for row in records.values():
    target = row['VanillaTarget']
    if not target or row['IsMapAreaTransition']:
        continue
    start, end = row['SceneName'], records[target]['SceneName']
    if start != end:
        links.setdefault(start, set()).add(end)

print('# Directed scene adjacency derived on 2026-12-14 by HK Map from RandomizerMod')
print('# https://github.com/homothetyhk/RandomizerMod/blob/cad3d5a7b73ed3ddf4af43795b20c23ced14bb4c/RandomizerMod/Resources/Data/transitions.json')
print('# RandomizerMod contributors, LGPL-2.1. See LICENSE-RandomizerMod.txt.')
for start in sorted(links):
    print(start, *sorted(links[start]))
