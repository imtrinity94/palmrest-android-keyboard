"""Plays a scene with a real finger on the emulator's touch screen, so that Android draws the touches.

Usage: finger.py WIDTH HEIGHT SCENE   (the size set with "wm size"; the scene is a list of lines)
  wait S | tap X Y [X Y ...] | swipe X Y X2 Y2 MS | curve X Y DX DY R MS
"""
import math, os, re, socket, subprocess, sys, time

W, H = int(sys.argv[1]), int(sys.argv[2])
real = re.search(r'Physical size: (\d+)x(\d+)', subprocess.check_output(['adb', 'shell', 'wm', 'size'], text=True))
PW, PH = int(real[1]), int(real[2])
scale = min(PW / W, PH / H)                      # Android fits the chosen size in the middle of the real screen
left, top = (PW - W * scale) / 2, (PH - H * scale) / 2

con = socket.create_connection(('localhost', 5554), timeout=10)
def ask(line):
    con.sendall(line.encode() + b'\n')
def answer():
    got = b''
    while not re.search(rb'(OK|KO[^\r\n]*)\r?\n', got): got += con.recv(4096)
    return got.decode().strip().splitlines()[-1]
answer()
ask('auth ' + open(os.path.expanduser('~/.emulator_console_auth_token')).read().strip()); print('auth', answer())

def touch(x, y, down):
    ask('event mouse %d %d 0 %d' % (round(left + x * scale), round(top + y * scale), down)); a = answer()
    if a != 'OK': print(a)

start = time.time()
def follow(at, ms):
    """A finger along at(0..1), about 60 points a second."""
    t0 = time.time(); n = 0
    touch(*at(0), 1)
    while (t := (time.time() - t0) * 1000 / ms) < 1:
        touch(*at(t), 1); n += 1; time.sleep(max(0, t0 + n / 60 - time.time()))
    touch(*at(1), 1); touch(*at(1), 0)
    print('%.3f %.3f %d points' % (t0 - start, time.time() - start, n))

for line in open(sys.argv[3]):
    if not line.split(): continue
    what, *v = line.split(); v = [float(i) for i in v]
    if what != 'wait': print(what, end=' ')
    if what == 'wait': time.sleep(v[0])
    elif what == 'tap':
        print('%.3f' % (time.time() - start))
        for x, y in zip(v[::2], v[1::2]):
            touch(x, y, 1); time.sleep(.1); touch(x, y, 0); time.sleep(.2)
    elif what == 'type':                            # fast taps: MS between keys, each held for half of that
        print('%.3f' % (time.time() - start)); gap = v[0] / 1000; n = 0; t0 = time.time()
        for x, y in zip(v[1::2], v[2::2]):
            time.sleep(max(0, t0 + n * gap - time.time())); touch(x, y, 1)
            time.sleep(max(0, t0 + (n + .5) * gap - time.time())); touch(x, y, 0); n += 1
    elif what == 'swipe':
        x, y, x2, y2, ms = v
        follow(lambda t: (x + (x2 - x) * t, y + (y2 - y) * t), ms)
    elif what == 'rest':                            # the finger lies still for 0.9 s, then slides
        x, y, x2, y2 = v
        follow(lambda t: (x + (x2 - x) * max(0, t * 2 - 1), y + (y2 - y) * max(0, t * 2 - 1)), 1800)
    elif what == 'glide':                           # from key to key, slowing down at each one and cutting the corners a little
        ms, v = v[0], v[1:]; p = list(zip(v[::2], v[1::2])); n = len(p) - 1
        def raw(t):
            t = min(max(t, 0), 1) * n; i = min(int(t), n - 1); e = t - i; e = e * e * (3 - 2 * e)
            return p[i][0] + (p[i + 1][0] - p[i][0]) * e, p[i][1] + (p[i + 1][1] - p[i][1]) * e
        def at(t):
            q = [raw(t + k * .012 / 1) for k in (-2, -1, 0, 1, 2)] if 0 < t < 1 else [raw(t)]
            return sum(a for a, b in q) / len(q), sum(b for a, b in q) / len(q)
        follow(at, ms)
    elif what == 'curve':
        x, y, dx, dy, r, ms = v
        def at(t):
            e = t * t * (3 - 2 * t); a = 2 * math.pi * e
            return x + dx * e + r * math.sin(a), y + dy * e + r * .6 * (1 - math.cos(a))
        follow(at, ms)
