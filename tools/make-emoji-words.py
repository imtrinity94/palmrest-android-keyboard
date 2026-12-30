#!/usr/bin/env python3
"""Writes app/src/main/assets/emoji-words.txt, what each emoji can be found by.
usage: make-emoji-words.py emojilib/emoji-en-US.json unicode-emoji-json/data-by-emoji.json cldr/annotations.json
One emoji per line: emoji, tab, its name, tab, Unicode's words, tab, emojilib's words. The most used ones come first, then an empty line, then the rest."""
import json, re, sys
TOP = ('❤️ 😂 🤣 👍 😭 🙏 😘 🥰 😍 😊 🎉 😁 🎂 💕 🥺 😅 🔥 🤦 🤷 🙄 😆 🤗 😉 🤔 👏 🙂 😳 🥳 😎 👌 💜 😔 💪 ✨ 💖 👀 😋 😏 😢 👉 🎁 💯 🌹 '
       '🎈 💙 😃 😡 💐 😜 🙈 🤞 😄 🤤 🙌 🤪 😀 💋 💀 👇 💔 😌 💓 🤩 🙃 😬 😱 😴 🤭 😐 🌞 😇 🌸 😈 🎶 ✌️ 🎊 🥵 😞 💚 ☀️ 🖤 💰 👑 💥 🙋 ☹️ 😑 🥴 👈 💩 ✅ 👋 '
       '🤮 😤 🤢 🌟 ❗ 😥 🌈 💛 😝 😫 😲 🌻 🤯 💃 👊 🤬 🏃 😕 ⚡ ☕ 🍀 💦 ⭐ 🦋 😹 🤘 💤 🤝 🐶 🐱 😓 🍻 🍕 🍔 🍰 🚗 ✈️ 🏠 📞 📱 💻 📅 ⏰ 📍 🎵 ⚽ 🏏 🌧️ ❄️ '
       '🌙 🙊 🎓 💍 👶 🐟 🍎 🍌 🍺 🍷 🍫 🍦 🌍 🚀 🛒 📷 🎬 🔒 🔑 ❌ ❓').split()
bare = lambda s: s.replace('\ufe0f', '')
lib = {bare(k): v for k, v in json.load(open(sys.argv[1], encoding='utf-8')).items()}
names = {bare(k): v['name'] for k, v in json.load(open(sys.argv[2], encoding='utf-8')).items()}
cldr = json.load(open(sys.argv[3], encoding='utf-8'))['annotations']['annotations']
cldr = {bare(k): v.get('default', []) for k, v in cldr.items()}
clean = lambda s: re.sub(r'[^a-z0-9+ ]+', ' ', s.lower().replace('_', ' ').replace('’', '').replace("'", '').replace('ñ', 'n').replace('é', 'e').replace('ã', 'a').replace('ç', 'c').replace('å', 'a').replace('ô', 'o').replace('í', 'i')).split()
every = [s.rstrip('~') for l in open('app/src/main/assets/emoji.txt', encoding='utf-8') for s in l.split()]
SKIP = {'a', 'an', 'the', 'of', 'and', 'or', 'in', 'on', 'to', 'for', 'is', 'it', 's', 'with', 'at'}
def line(e):
    b = bare(e); name = clean(names[b]); out = []; seen = set(name) | SKIP
    for src in (cldr.get(b, []), lib.get(b, [])):
        words = []
        for w in src:
            for x in clean(w):
                if x not in seen: seen.add(x); words.append(x)
        out.append(' '.join(words))
    return '\t'.join([e, ' '.join(name)] + out) + '\n'
top = [e for t in TOP for e in every if bare(e) == bare(t)]
missing = [t for t in TOP if bare(t) not in {bare(e) for e in every}]
if missing: sys.exit('not in emoji.txt: ' + ' '.join(missing))
with open('app/src/main/assets/emoji-words.txt', 'w', encoding='utf-8') as f:
    f.writelines(line(e) for e in top); f.write('\n'); f.writelines(line(e) for e in every if e not in top)
