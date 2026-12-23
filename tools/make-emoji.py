#!/usr/bin/env python3
"""Writes app/src/main/assets/emoji.txt from the npm package unicode-emoji-json (MIT).
usage: make-emoji.py path/to/data-by-group.json
One category per line, in Unicode's own order. A trailing ~ means the emoji comes in skin tones."""
import json, sys
g = json.load(open(sys.argv[1], encoding='utf-8'))
g = g if isinstance(g, list) else [{'emojis': v} for v in g.values()]
with open('app/src/main/assets/emoji.txt', 'w', encoding='utf-8') as f:
    for a in g:
        f.write(' '.join(e['emoji'] + ('~' if e['skin_tone_support'] else '') for e in a['emojis']) + '\n')
