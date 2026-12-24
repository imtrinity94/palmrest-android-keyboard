#!/usr/bin/env python3
"""Makes app/src/main/assets/words.txt from the English word lists of Android's own keyboard (Apache License 2.0).

Usage: words.py en_US_wordlist.combined.gz en_GB_wordlist.combined.gz
Both are in dictionaries/ of https://github.com/LineageOS/android_packages_inputmethods_LatinIME
Each line is a word, a space and how common it is, on a logarithmic scale up to 222.
"""
import gzip, re, sys

best = {}
for name in sys.argv[1:]:
    for line in gzip.open(name, 'rt', encoding='utf-8'):
        m = re.match(r" word=([A-Za-z']+),f=(\d+),flags=([^,]*)", line)
        if not m or 'possibly_offensive' in line or 'offensive' in m[3]: continue
        word, f, flags = m[1], int(m[2]), m[3]
        if len(word) > 20 or len(word) == 1 and word not in 'aI': continue
        if f < (90 if 'abbreviation' in flags else 1 if 'hand' in flags else 34): continue
        best[word] = max(f, best.get(word, 0))
key = lambda w: w.lower().replace("'", '')
with open('app/src/main/assets/words.txt', 'w') as out:
    for w in sorted(best, key=lambda w: (key(w), -best[w], w)): out.write('%s %d\n' % (w, best[w]))
print(len(best), 'words')
