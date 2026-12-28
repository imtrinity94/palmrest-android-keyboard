(function () {
  'use strict';
  var $ = function (id) { return document.getElementById(id); };
  var device = $('device'), board = $('board'), screen = $('screen'), arrow = $('pointer'), feed = $('feed'), write = $('write'), toast = $('toast');
  var calm = matchMedia('(prefers-reduced-motion: reduce)').matches;

  /* ---- the layout, worked out the same way as in the app ---- */
  var ICON = {
    back: '<path d="M8 5h12v14H8l-6-7zM11 9.5l5 5M16 9.5l-5 5"/>', enter: '<path d="M20 5v8H4M8 9l-4 4 4 4"/>', shift: '<path d="M12 3l8 9h-4v7H8v-7H4z"/>',
    left: '<path d="M19 12H5M10 7l-5 5 5 5"/>', right: '<path d="M5 12h14M14 7l5 5-5 5"/>', up: '<path d="M12 19V5M7 10l5-5 5 5"/>', down: '<path d="M12 5v14M7 14l5 5 5-5"/>',
    smile: '<circle cx="12" cy="12" r="9"/><path d="M8 14c1.5 3 6.500 3 8 0M9 9.300v.1M15 9.300v.1"/>', clip: '<path d="M6 5h12v16H6zM9 4h6M9 11h6M9 15h6"/>', mic: '<rect x="9" y="3" width="6" height="11" rx="3"/><path d="M6 11c0 8 12 8 12 0M12 17.500V21"/>',
    gear: '<circle cx="12" cy="12" r="2.700"/><circle cx="12" cy="12" r="6.500"/><path d="M12 5.500V3M12 21v-2.500M5.500 12H3M21 12h-2.500M7.400 7.400L5.600 5.600M18.400 18.400l-1.800-1.800M16.600 7.400l1.800-1.800M5.600 18.400l1.800-1.800"/>',
    pad: '<rect x="3" y="4.500" width="18" height="15" rx="2.500"/><path d="M3 14.500h18M12 14.500v5"/>', up2: '<path d="M6 15l6-6 6 6"/>', down2: '<path d="M6 9l6 6 6-6"/>'
  };
  function svg(n) { return '<svg viewBox="0 0 24 24">' + ICON[n] + '</svg>'; }
  var HINT = { q: '%', w: '\\', e: '|', r: '=', t: '[', y: ']', u: '<', i: '>', o: '{', p: '}', a: '@', s: '#', d: '₹', f: '_', g: '&', h: '-', j: '+', k: '(', l: ')', z: '*', x: '"', c: "'", v: ':', b: ';', n: '!', m: '?', '/': '?', '-': '_', 1: '!', 2: '@', 3: '#', 4: '$', 5: '%', 6: '^', 7: '&', 8: '*', 9: '(', 0: ')' };
  var SYM = { q: '@', w: '#', e: '₹', r: '_', t: '&', y: '-', u: '+', i: '(', o: ')', p: '/', a: '%', s: '^', d: '=', f: '{', g: '}', h: '[', j: ']', k: '<', l: '>', z: '*', x: '"', c: "'", v: ':', b: ';', n: '!', m: '?', '-': '|', '/': '$' };

  // [id, width in key units]; the bar splits a row between two thumbs
  var WIDE = [
    '1:1 2:1 3:1 4:1 5:1 | 6:1 7:1 8:1 9:1 0:1 com:1', 'q:1 w:1 e:1 r:1 t:1 | y:1 u:1 i:1 o:1 p:1 -:1',
    'tab:.65 a:1 s:1 d:1 f:1 g:1 | h:1 j:1 k:1 l:1 enter:1.5', 'shift:1 z:1 x:1 c:1 v:1 | b:1 n:1 m:1 /:.75 up:.75 back:1.5', 'sym:1 ,:1 @:1 space:2.75 | space2:2 .:1 left:.75 down:.75 right:1.5'];
  var WIDE5 = 'sym:1 ,:1 @:1 space:4 .:1 left:.75 down:.75 right:1.5';   // the last row when the space bar is in one piece
  var TOOLS = 'smile:1 clip:1 cut:.8 copy:.8 paste:.8 mic:1 gear:1 pad:1 hide:1';
  var COVER = ['1:1 2:1 3:1 4:1 5:1 6:1 7:1 8:1 9:1 0:1', 'q:1 w:1 e:1 r:1 t:1 y:1 u:1 i:1 o:1 p:1', 'a:1 s:1 d:1 f:1 g:1 h:1 j:1 k:1 l:1',
    'shift:1.5 z:1 x:1 c:1 v:1 b:1 n:1 m:1 back:1.5', 'sym:1.25 smile:.9 ,:.9 @:.9 space:3.9 .:.9 enter:1.25'];
  // The cover screen's five rows, in dp: Gboard's proportions, as in BoardLayout.java at Normal height.
  var ROWS = [0, 49.96, 103.68, 157.4, 211.12, 267], SIDE = 1.9;
  var TOP = 'left:1 up:1 down:1 right:1 mic:1 swap:1 hide:1', LOW = 'clip:1 copy:1 paste:1 gear:1';
  function aside(s, W, d) { var n = 0; row(s).forEach(function (k) { n += k[1]; }); return Math.max(80 * d, (W - n * 72 * d) / 2); }   // a few tools stay together in the middle
  function row(s) { return s.split(' ').filter(function (x) { return x !== '|'; }).map(function (x) { var i = x.lastIndexOf(':'); return [x.slice(0, i), +x.slice(i + 1)]; }); }

  var NAMES = { sym: '?123', tab: 'Tab', com: '.com', cut: 'Cut', copy: 'Copy', paste: 'Paste' };
  var ICONS = { back: 'back', enter: 'enter', shift: 'shift', shift2: 'shift', left: 'left', right: 'right', up: 'up', down: 'down', smile: 'smile', clip: 'clip', mic: 'mic', gear: 'gear', pad: 'pad', swap: 'pad', hide: 'down2' };
  var keys = {}, pad, emos, d = 1, wide = true;
  var st = { pos: 2, shift: 0, sym: false, page: 'keys', cover: true, small: false, sx: null, sy: null };

  function el(tag, cls, html) { var e = document.createElement(tag); if (cls) e.className = cls; if (html) e.innerHTML = html; return e; }
  function build() {
    var ids = {};
    (WIDE.concat(TOOLS, COVER, TOP, LOW)).forEach(function (r) { row(r).forEach(function (k) { if (k[0] !== 'gap') ids[k[0]] = 1; }); });
    Object.keys(ids).forEach(function (id) {
      var b = el('button', 'k'); b.type = 'button'; b.tabIndex = -1; b.dataset.k = id;
      if (NAMES[id] || ICONS[id]) b.classList.add('fn');
      if (id === 'enter' || id === 'sym') b.classList.add(id);
      keys[id] = b; board.appendChild(b);
    });
    pad = el('div', 'pad', '<div class="strip">' + svg('up2') + svg('down2') + '</div><div class="grip"></div><div class="pbs"><button type="button" tabindex="-1" data-p="click">Click</button><button type="button" tabindex="-1" data-p="hold">Hold</button><button type="button" tabindex="-1" data-p="keys">Keys</button></div><i class="finger"></i>');
    board.appendChild(pad);
    emos = el('div', 'emos gone');
    '😀 😂 🤣 😊 😍 😘 😎 🤔 😅 🙂 😭 😢 😡 😱 😴 🙄 🥳 🤩 👍 👎 🙏 👏 💪 👌 🤝 👋 🤞 ❤️ 🔥 🎉 💯 ✅ 🚀 ⭐ 🎁 🐶 🦊 🐼 🦉 🐧 🍕 🥭 ☕ 🍰 🍜 🍉 ✈️ 🚲 🏔️ 🌙 ☀️ 🌧️ ⚽ 🎮 🎧 📷 💡 🔑 🔔 📌'.split(' ').forEach(function (x) { var b = el('button', '', x); b.type = 'button'; b.tabIndex = -1; b.dataset.e = x; emos.appendChild(b); });
    board.appendChild(emos);
  }
  function faces() {
    Object.keys(keys).forEach(function (id) {
      var b = keys[id], one = id.length === 1, letter = /^[a-z]$/.test(id);
      if (ICONS[id]) b.innerHTML = b.innerHTML || svg(ICONS[id]);
      else if (NAMES[id]) b.textContent = id === 'sym' && (st.sym || st.page === 'emoji') ? 'ABC' : NAMES[id];
      else if (one) { var c = st.sym && SYM[id] || (st.shift && letter ? id.toUpperCase() : id); b.textContent = c; if (!st.sym && HINT[id] && (wide || letter)) b.appendChild(el('small')).textContent = HINT[id]; }
      b.classList.toggle('on', id.indexOf('shift') === 0 && st.shift > 0 || id === 'swap' && st.cover);
    });
  }
  function place(b, l, t, r, bt) { if (!b) return; b.style.left = l + 'px'; b.style.top = t + 'px'; b.style.width = r - l + 'px'; b.style.height = bt - t + 'px'; b.classList.remove('gone'); }
  function line(list, l, r, t, b, units, tool) {
    var gx = (wide ? 2.5 : 2.7) * d, gy = (units === 10 ? 4.4 : 3) * d;
    var sum = 0; list.forEach(function (k) { sum += k[1]; });
    var u = (r - l) / Math.max(units, sum), x = l + (r - l - sum * u) / 2;
    list.forEach(function (k) { place(keys[k[0]], x + gx, t + gy, x + k[1] * u - gx, b - gy); if (keys[k[0]]) keys[k[0]].classList.toggle('tool', !!tool); x += k[1] * u; });
  }
  function layout(still) {
    var W = device.clientWidth;
    wide = W >= 560;
    d = W / (wide ? 832 : 411);   // 832 dp is the unfolded Fold 7 in the screenshot beside it
    device.style.setProperty('--d', d + 'px'); board.classList.toggle('slim', !wide);
    if (still) device.classList.add('still');
    Object.keys(keys).forEach(function (k) { keys[k].classList.add('gone'); });
    var H, low = (wide ? 56 : 50) * d, p = 5 * d, top = 6 * d, bt, emoji = st.page === 'emoji';
    if (wide) {
      H = (6 + 5 * 50 + 2) * d + low; bt = H - low - 2 * d;
      board.style.height = H + 'px';
      var pos = emoji && st.pos === 1 ? 2 : st.pos, gap = 14 * d, kl = p, kr = W - p, pl, pr;
      if (pos === 1) {
        var pw = .3 * W, u = (kr - kl - pw - 2 * gap) / 11.75, a = kl + 5.75 * u, b2 = kr - 6 * u; pl = a + gap; pr = b2 - gap;
        WIDE.forEach(function (r, i) {
          var h = r.split(' | '), t = top + i * 50 * d, L = row(h[0]), R = row(h[1]), x = kl, sum = 0;
          L.forEach(function (k) { place(keys[k[0]], x + 2.5 * d, t + 3 * d, x + k[1] * u - 2.5 * d, t + 47 * d); x += k[1] * u; });
          R.forEach(function (k) { sum += k[1]; }); x = kr - sum * u;
          R.forEach(function (k) { place(keys[k[0]], x + 2.5 * d, t + 3 * d, x + k[1] * u - 2.5 * d, t + 47 * d); x += k[1] * u; });
        });
      } else {
        var w = .36 * W;
        if (pos === 0) { pl = p; pr = w; kl = w + gap; } else { pl = W - w; pr = W - p; kr = pl - gap; }
        WIDE.forEach(function (r, i) {
          var t = top + i * 50 * d;
          if (emoji && i < 4) return;
          if (i === 4) r = WIDE5;
          line(row(r), kl, kr, t, t + 50 * d, 11);
        });
        if (!emoji) { var s = keys.space.style; place(keys.space2, parseFloat(s.left), parseFloat(s.top), parseFloat(s.left) + parseFloat(s.width), parseFloat(s.top) + parseFloat(s.height)); keys.space2.classList.add('gone'); }
      }
      line(row(TOOLS), aside(TOOLS, W, d), W - aside(TOOLS, W, d), H - low, H - 12 * d, 0, true);
      if (st.small) {
        Object.keys(keys).forEach(function (k) { keys[k].classList.add('gone'); });
        var sw = 320 * d, sh = 225 * d, x0 = st.sx === null ? W - sw - 10 * d : st.sx, y0 = st.sy === null ? H - sh - 14 * d : st.sy;
        st.sx = Math.max(6, Math.min(W - sw - 6, x0)); st.sy = Math.max(6 - screen.offsetHeight, Math.min(H - sh - 8, y0));
        place(pad, st.sx, st.sy, st.sx + sw, st.sy + sh);
      } else place(pad, pl, top, pr, bt);
      place(emos, kl, top, kr, top + 4 * 50 * d);
    } else {
      p = SIDE * d; H = (6 + 40 + ROWS[5] + 2) * d + low; bt = H - low - 2 * d;
      board.style.height = H + 'px';
      line(row(TOP), p, W - p, top, top + 40 * d, 0, true);
      var y = top + 40 * d;
      if (!st.cover) COVER.forEach(function (r, i) { if (!(emoji && i < 4)) line(row(r), p, W - p, y + ROWS[i] * d, y + ROWS[i + 1] * d, 10); });
      line(row(LOW), aside(LOW, W, d), W - aside(LOW, W, d), H - low, H - 8 * d, 0, true);
      place(pad, 5 * d, y + 4 * d, W - 5 * d, bt); pad.classList.toggle('gone', !st.cover);
      place(emos, p, y, W - p, y + ROWS[4] * d);
    }
    emos.classList.toggle('gone', !emoji || st.small || !wide && st.cover);
    pad.querySelector('[data-p=keys]').hidden = !(st.small && wide);
    faces();
    if (still) { void device.offsetWidth; requestAnimationFrame(function () { device.classList.remove('still'); }); }
    move(px, py);
  }

  /* ---- what the keys do ---- */
  var text = '', past = [], clip = 'Meet at 4 pm', timer;
  function show() { $('text').textContent = text; $('ph').hidden = !!text; write.scrollLeft = 9999; write.classList.add('act'); }
  function set(t) { if (t === text) return; past.push(text); text = t.slice(0, 60); show(); }
  function say(s) { toast.textContent = s; toast.classList.add('on'); clearTimeout(timer); timer = setTimeout(function () { toast.classList.remove('on'); }, 2600); }
  function done(t) { var li = document.querySelector('[data-t=' + t + ']'); if (li) li.classList.add('ok'); }
  function send() {
    if (!text.trim()) { say('Type something first'); return; }
    var p = el('p', 'me'); p.textContent = text; feed.appendChild(p); text = ''; past = []; show(); done('send');
    feed.scrollTo({ top: feed.scrollHeight, behavior: calm ? 'auto' : 'smooth' });
  }
  function put(c) { set(text + c); if (st.shift === 1) st.shift = 0; }
  function hit(id, hold) {
    if (id.length === 1) put(hold && HINT[id] ? HINT[id] : st.sym && SYM[id] || (st.shift && /[a-z]/.test(id) ? id.toUpperCase() : id));
    else if (id === 'space' || id === 'space2') put(' ');
    else if (id === 'com') put('.com');
    else if (id === 'tab') say('In the app, this moves to the next box');
    else if (id === 'back') set(Array.from(text).slice(0, -1).join(''));
    else if (id === 'enter') send();
    else if (id === 'shift' || id === 'shift2') st.shift = st.shift ? 0 : 1;
    else if (id === 'sym') { if (st.page === 'emoji') { st.page = 'keys'; layout(); } else st.sym = !st.sym; }
    else if (id === 'smile') { st.page = st.page === 'emoji' ? 'keys' : 'emoji'; if (!wide) st.cover = false; layout(); }
    else if (id === 'hide') say('On your phone, this hides the keyboard');
    else if (id === 'swap') { st.cover = !st.cover; layout(); }
    else if (id === 'pad') { st.small = true; st.page = 'keys'; layout(); say('Just the trackpad. Drag it by its bar, or press Keys'); }
    else if (id === 'copy') { if (text) { clip = text; say('Copied'); } }
    else if (id === 'cut') { if (text) { clip = text; set(''); say('Cut'); } }
    else if (id === 'paste') put(clip);
    else if (id === 'clip') { put(clip); say('In the app, this lists the last 12 things you copied'); }
    else if (id === 'gear') say('In the app, this opens the settings. Hold it for terminal mode');
    else if (id === 'mic') say('In the app, this starts your phone’s voice typing');
    faces();
  }
  function flash(b) { b.classList.add('down'); setTimeout(function () { b.classList.remove('down'); }, 130); }

  /* ---- the pointer ---- */
  var px = 0, py = 0, tx = 0, ty = 0, hov = null, raf = 0;
  // Worked out from positions, not elementFromPoint, so keys below the browser's fold can still be pressed.
  function over(e) {
    var r = e.getBoundingClientRect(), o = device.getBoundingClientRect(), x = o.left + device.clientLeft + px, y = o.top + device.clientTop + py;
    return r.width > 0 && !e.closest('.gone') && x >= r.left && x <= r.right && y >= r.top && y <= r.bottom;
  }
  function target() {
    var on = py < screen.offsetHeight ? screen.querySelectorAll('button,#write') : over(emos) ? emos.children : board.querySelectorAll('.k'), i;
    for (i = on.length - 1; i >= 0; i--) if (over(on[i])) return on[i];
    return null;
  }
  function move(x, y) {
    px = Math.max(0, Math.min(device.clientWidth - 6, x)); py = Math.max(0, Math.min(device.clientHeight - 8, y));
    arrow.style.transform = 'translate(' + px + 'px,' + py + 'px)';
    var t = target();
    if (t !== hov) { if (hov) hov.classList.remove('hov'); hov = t; if (t) t.classList.add('hov'); }
  }
  function glide() { raf = 0; var dx = tx - px, dy = ty - py; if (Math.abs(dx) + Math.abs(dy) < .5) { move(tx, ty); return; } move(px + dx * .38, py + dy * .38); raf = requestAnimationFrame(glide); }
  function to(x, y) { tx = Math.max(0, Math.min(device.clientWidth - 6, x)); ty = Math.max(0, Math.min(device.clientHeight - 8, y)); if (!raf) raf = requestAnimationFrame(glide); }
  function press(hold) {
    if (raf) { cancelAnimationFrame(raf); raf = 0; move(tx, ty); }
    arrow.classList.remove('tap'); void arrow.getBoundingClientRect(); arrow.classList.add('tap');
    var t = target();
    if (!t) return;
    if (t.dataset.k) { flash(t); hit(t.dataset.k, hold); done('type'); }
    else act(t);
  }
  function act(t) {
    if (t.dataset.e) put(t.dataset.e);
    else if (t.dataset.set) theme(t.dataset.set);
    else if (t.id === 'send') send();
    else if (t.id === 'write') show();
  }
  function scroll(dy, live) {
    var e = st.page === 'emoji' && !over(feed) && !emos.classList.contains('gone') ? emos : feed;
    e.scrollBy({ top: dy, behavior: live || calm ? 'auto' : 'smooth' }); if (e === feed) done('scroll');
  }
  function theme(n) {
    document.documentElement.dataset.theme = n;
    document.querySelectorAll('#themes button').forEach(function (b) { b.setAttribute('aria-pressed', b.dataset.set === n); });
    document.querySelector('meta[name=theme-color]').content = getComputedStyle(document.documentElement).getPropertyValue('--page').trim();
  }

  /* ---- fingers and mice on the pad ---- */
  function wire() {
    var finger = pad.querySelector('.finger'), grip = pad.querySelector('.grip'), strip = pad.querySelector('.strip'), pbs = pad.querySelector('.pbs');
    var on = {}, start = null, moved = false, most = 0, sum = 0, two = false;
    function dot(e) { var r = pad.getBoundingClientRect(); finger.style.left = e.clientX - r.left + 'px'; finger.style.top = e.clientY - r.top + 'px'; finger.classList.add('on'); }
    function own(e) { return e.target.closest('.grip,.strip,.pbs'); }
    // A mouse can't be lifted and put down again like a finger, so the pad stands for the whole screen.
    function map(e) { var r = pad.getBoundingClientRect(), m = 14; to((e.clientX - r.left - m) / (r.width - 2 * m - 36 * d) * device.clientWidth, (e.clientY - r.top - 32 * d) / (r.height - 90 * d) * device.clientHeight); }
    pad.addEventListener('pointermove', function (e) {
      if (e.pointerType === 'mouse') { if (own(e)) { finger.classList.remove('on'); return; } stop(); dot(e); map(e); done('move'); return; }
      var o = on[e.pointerId]; if (!o) return;
      var dx = e.clientX - o.x, dy = e.clientY - o.y; o.x = e.clientX; o.y = e.clientY;
      if (two) { sum += dy / 2; if (Math.abs(sum) > 7) moved = true; return; }
      dot(e);
      if (!moved && Math.hypot(e.clientX - start.x, e.clientY - start.y) < 6) return;
      moved = true;
      var v = Math.hypot(dx, dy) / Math.max(4, e.timeStamp - o.t); o.t = e.timeStamp;
      var g = 1.1 + 1.6 * Math.min(v, 1.4);
      move(px + dx * g, py + dy * g); tx = px; ty = py; done('move');
    });
    pad.addEventListener('pointerleave', function (e) { if (e.pointerType === 'mouse') finger.classList.remove('on'); });
    pad.addEventListener('pointerdown', function (e) {
      if (own(e)) return; stop(); e.preventDefault();
      if (e.pointerType === 'mouse') { finger.classList.add('on'); press(e.button === 2); return; }
      pad.setPointerCapture(e.pointerId);
      on[e.pointerId] = { x: e.clientX, y: e.clientY, t: e.timeStamp };
      var n = Object.keys(on).length;
      if (n === 1) { start = { x: e.clientX, y: e.clientY, t: e.timeStamp }; moved = two = false; sum = 0; most = 1; } else { two = true; most = n; }
      dot(e);
    });
    function lift(e) {
      if (!on[e.pointerId]) return; delete on[e.pointerId];
      if (Object.keys(on).length) return;
      finger.classList.remove('on');
      if (e.type === 'pointercancel') return;
      if (two && moved) scroll(-sum * 2.2);
      else if (!moved && e.timeStamp - start.t < 260) press(most > 1);
    }
    pad.addEventListener('pointerup', lift); pad.addEventListener('pointercancel', lift);
    pad.addEventListener('contextmenu', function (e) { e.preventDefault(); });
    pad.addEventListener('wheel', function (e) { e.preventDefault(); stop(); scroll(e.deltaY, true); }, { passive: false });

    var s0 = null;
    strip.addEventListener('pointerdown', function (e) { stop(); e.preventDefault(); strip.setPointerCapture(e.pointerId); s0 = e.clientY; strip.classList.add('down'); });
    strip.addEventListener('pointerup', function (e) { if (s0 !== null && Math.abs(e.clientY - s0) > 6) scroll(-(e.clientY - s0) * 2.2); s0 = null; strip.classList.remove('down'); });
    strip.addEventListener('pointercancel', function () { s0 = null; strip.classList.remove('down'); });

    var g0 = null;
    grip.addEventListener('pointerdown', function (e) { if (!wide) return; stop(); e.preventDefault(); grip.setPointerCapture(e.pointerId); g0 = { x: e.clientX, y: e.clientY, l: parseFloat(pad.style.left), t: parseFloat(pad.style.top) }; pad.classList.add('held'); });
    grip.addEventListener('pointermove', function (e) { if (!g0) return; pad.style.left = g0.l + e.clientX - g0.x + 'px'; if (st.small) pad.style.top = g0.t + e.clientY - g0.y + 'px'; });
    function drop(e) {
      if (!g0) return; var dx = e.clientX - g0.x, W = device.clientWidth; pad.classList.remove('held');
      if (st.small) { st.sx = g0.l + dx; st.sy = g0.t + e.clientY - g0.y; }
      else if (Math.abs(dx) < 8) st.pos = (st.pos + 1) % 3;
      else { var c = (parseFloat(pad.style.left) + parseFloat(pad.style.width) / 2) / W; st.pos = c < .36 ? 0 : c > .64 ? 2 : 1; }
      g0 = null; void pad.offsetWidth; layout(); done('place');
    }
    grip.addEventListener('pointerup', drop); grip.addEventListener('pointercancel', drop);
    pbs.addEventListener('click', function (e) { var p = e.target.dataset.p; stop(); if (p === 'keys') { st.small = false; layout(); } else if (p) press(p === 'hold'); });

    // Keys and the little screen also answer a direct tap, as on the phone.
    board.addEventListener('click', function (e) { var b = e.target.closest('button'); if (!b || pad.contains(b)) return; stop(); if (b.dataset.k) { flash(b); hit(b.dataset.k); } else act(b); });
    screen.addEventListener('click', function (e) { var b = e.target.closest('button,#write'); if (b) { stop(); act(b); } });
    addEventListener('keydown', function (e) { // a real keyboard types too, once the text box is in use
      if (!hands || !write.classList.contains('act') || e.ctrlKey || e.metaKey || e.altKey || /^(INPUT|A|SUMMARY)$/.test(document.activeElement.tagName)) return;
      var r = device.getBoundingClientRect(); if (r.bottom < 80 || r.top > innerHeight) return;
      if (e.key === 'Enter' && document.activeElement === document.body) { send(); } else if (e.key === 'Backspace') hit('back'); else if (e.key.length === 1 && (e.key !== ' ' || text)) { e.preventDefault(); put(e.key); faces(); }
    });
  }

  /* ---- once, on arrival: show how it works, unless someone is already using it ---- */
  var hands = false, show1 = [];
  function stop() { if (hands) return; hands = true; show1.forEach(clearTimeout); pad.querySelector('.finger').classList.remove('on'); }
  function mid(e) { var r = e.getBoundingClientRect(), o = device.getBoundingClientRect(); return [r.left - o.left + r.width / 2, r.top - o.top + r.height / 2]; }
  function sweep(e, ms, then) {
    var t0 = performance.now(), x0 = px, y0 = py, f = pad.querySelector('.finger');
    (function step(now) {
      if (hands) return;
      var m = mid(e), k = Math.min(1, Math.max(0, (now - t0) / ms)), s = k * k * (3 - 2 * k);
      move(x0 + (m[0] - x0) * s, y0 + (m[1] - y0) * s); tx = px; ty = py;
      f.classList.add('on'); f.style.left = 12 + 58 * px / device.clientWidth + '%'; f.style.top = 18 + 56 * py / device.clientHeight + '%';
      if (k < 1) requestAnimationFrame(step); else show1.push(setTimeout(function () { if (!hands) { press(); show1.push(setTimeout(then, 260)); } }, 90));
    })(t0);
  }
  function intro() {
    if (hands || calm) return;
    var list = wide ? [write, keys.h, keys.i] : [write], i = 0;
    (function next() { if (hands) return; if (i === list.length) { pad.querySelector('.finger').classList.remove('on'); document.querySelectorAll('.tasks .ok').forEach(function (x) { x.classList.remove('ok'); }); return; } sweep(list[i], i ? 620 : 1000, next); i++; })();
  }

  build(); wire(); layout(true);
  px = tx = device.clientWidth * (wide ? .3 : .5); py = ty = wide ? 120 : 90; move(px, py);
  if (!matchMedia('(hover: hover)').matches) $('hint').textContent = 'Slide a finger on the trackpad and tap to click. Tap the lit key for the keyboard.';
  if (wide && !matchMedia('(hover: hover)').matches) $('hint').textContent = 'Slide a finger on the trackpad and tap to click. The arrow is yours.';
  feed.scrollTop = feed.scrollHeight;
  var rs; addEventListener('resize', function () { clearTimeout(rs); rs = setTimeout(function () { var w = device.clientWidth; layout(true); }, 80); });
  if (document.fonts && document.fonts.ready) document.fonts.ready.then(function () { layout(true); feed.scrollTop = feed.scrollHeight; setTimeout(intro, 900); });

  /* ---- feature blocks: each plays once when it arrives, and again when asked ---- */
  document.querySelectorAll('.cap[data-a]').forEach(function (c) {
    function play() { if (calm || c.classList.contains('play')) return; c.classList.add('play'); setTimeout(function () { c.classList.remove('play'); }, 2300); }
    c.addEventListener('pointerenter', play); c.addEventListener('focus', play); c.addEventListener('click', play);
    if ('IntersectionObserver' in window) { var io = new IntersectionObserver(function (es) { if (es[0].isIntersecting) { io.disconnect(); play(); } }, { threshold: .7 }); io.observe(c); }
  });

  /* ---- the phone that folds: both layouts, drawn with the same key tables as the demo ---- */
  // The halves have the Fold 7's shape: a 9:21 cover screen, and two of them side by side when open.
  (function () {
    var stage = $('stage'), views = $('views'), HALF = 306, HIGH = 690, THICK = 12, CORNER = 22, now = 0, cover = 0, frame = 0;
    var body, swing, left, right, back, at = 1; // at: 0 is fully open, 1 is fully closed
    function mini(open, padOnly) {
      var W = open ? 600 : 294, u = W / (open ? 750 : 411), low = (open ? 56 : 50) * u, H = (open ? 258 : 48 + ROWS[5]) * u + low, b = el('div', 'board');
      b.style.setProperty('--d', u + 'px'); b.style.height = H + 'px';
      function put(node, l, t, r, bt) { node.style.cssText = 'left:' + l + 'px;top:' + t + 'px;width:' + (r - l) + 'px;height:' + (bt - t) + 'px'; b.appendChild(node); }
      function draw(s, l, r, t, bt, units, tool) {
        var list = row(s), sum = 0; list.forEach(function (k) { sum += k[1]; });
        var w = (r - l) / Math.max(units, sum), gx = (open ? 2.5 : 2.7) * u, gy = (units === 10 ? 4.4 : 3) * u, x = l + (r - l - sum * w) / 2;
        list.forEach(function (k) {
          if (k[0] === 'gap') { x += k[1] * w; return; }
          var id = k[0], n = el('span', 'k' + (NAMES[id] || ICONS[id] ? ' fn' : '') + (tool ? ' tool' : '') + (id === 'enter' || id === 'sym' ? ' ' + id : '') + (id === 'swap' && padOnly ? ' on' : ''));
          if (ICONS[id]) n.innerHTML = svg(ICONS[id]); else n.textContent = NAMES[id] || (id.indexOf('space') ? id : '');
          put(n, x + gx, t + gy, x + k[1] * w - gx, bt - gy); x += k[1] * w;
        });
      }
      var pad2 = el('div', 'pad', '<div class="strip">' + svg('up2') + svg('down2') + '</div><div class="grip"></div><div class="pbs"><button type="button" tabindex="-1">Click</button><button type="button" tabindex="-1">Hold</button></div>');
      if (open) {
        WIDE.forEach(function (r, i) { draw(i === 4 ? WIDE5 : r, 5 * u, W * .64 - 14 * u, (6 + i * 50) * u, (56 + i * 50) * u, 11); });
        draw(TOOLS, aside(TOOLS, W, u), W - aside(TOOLS, W, u), H - low, H - 12 * u, 0, true);
        put(pad2, W * .64, 6 * u, W - 5 * u, H - low - 2 * u);
      } else {
        draw(TOP, SIDE * u, W - SIDE * u, 6 * u, 46 * u, 0, true);
        if (padOnly) put(pad2, 5 * u, 50 * u, W - 5 * u, H - low - 2 * u);
        else COVER.forEach(function (r, i) { draw(r, SIDE * u, W - SIDE * u, (46 + ROWS[i]) * u, (46 + ROWS[i + 1]) * u, 10); });
        draw(LOW, aside(LOW, W, u), W - aside(LOW, W, u), H - low, H - 8 * u, 0, true);
      }
      return b;
    }
    function phone(v) {
      var f = el('div', 'fdev' + (v === 2 ? '' : ' one')), s = el('div', 'fscr', '<i class="fcam"></i><div class="fnote"><strong>Trip plan</strong>' +
        (v ? '<mark>Meet at the station at 4 pm.</mark>' : 'Meet at the station at 4 pm.') + ' Tickets are in the shared folder.<br>Bring the charger' + (v === 2 ? ' and the small tripod. Dinner is booked for eight, so there is time to drop the bags first.' : '.') + '</div>');
      if (v) { var a = el('div', '', '<svg class="fptr" viewBox="-2 -2 20 28" style="' + (v === 2 ? 'left:404px;top:140px' : 'left:206px;top:150px') + '"><path d="M0 0V20.6L4.8 16.3 8.2 24 11.5 22.6 8.4 14.9 14.6 14.6Z"/></svg>'); s.appendChild(a.firstChild); }
      s.appendChild(mini(v === 2, v === 1)); s.appendChild(el('div', 'fshade')); f.appendChild(s); return f;
    }
    function half(cls, v) { var h = el('div', 'fhalf ' + cls); h.appendChild(phone(v)); return h; }
    // Strips standing around the outline of one half give the phone its thickness. The left half is a mirror image.
    function edge(parent, mirror) {
      var pts = [[0, 0]], a, n;
      for (a = -90; a <= 0; a += 15) pts.push([HALF - CORNER + CORNER * Math.cos(a * Math.PI / 180), CORNER + CORNER * Math.sin(a * Math.PI / 180)]);
      for (a = 0; a <= 90; a += 15) pts.push([HALF - CORNER + CORNER * Math.cos(a * Math.PI / 180), HIGH - CORNER + CORNER * Math.sin(a * Math.PI / 180)]);
      pts.push([0, HIGH], [0, 0]);
      for (n = 1; n < pts.length; n++) {
        var x1 = pts[n - 1][0], y1 = pts[n - 1][1], x2 = pts[n][0], y2 = pts[n][1], e = el('div', 'fedge');
        if (mirror) { x1 = HALF - x1; x2 = HALF - x2; }
        e.style.width = Math.hypot(x2 - x1, y2 - y1) + .5 + 'px';
        e.style.transform = 'translate3d(' + x1 + 'px,' + y1 + 'px,0) rotateZ(' + Math.atan2(y2 - y1, x2 - x1) + 'rad) rotateX(-90deg)';
        parent.appendChild(e);
      }
    }
    function pose(c) {
      at = c;
      var w = stage.clientWidth, fit = Math.max(.72, Math.min(1, (innerHeight - 120) / HIGH)), so = Math.min(fit, w / 624), sc = Math.min(fit, w / 320, Math.max(so, .8)), s = so + (sc - so) * c, tilt = Math.sin(c * Math.PI);
      stage.style.height = Math.round(HIGH * Math.max(so, sc)) + 'px';
      body.style.transform = 'translateY(' + HIGH * (Math.max(so, sc) - s) / 2 + 'px) scale3d(' + s + ',' + s + ',' + s + ') translate3d(' + -HALF / 2 * c + 'px,0,' + -THICK * c + 'px)';
      swing.style.transform = 'rotateY(' + 180 * c + 'deg)';
      left.style.setProperty('--shade', .38 * tilt); back.style.setProperty('--shade', .3 * tilt); right.style.setProperty('--shade', .32 * c);
    }
    function pick(v) {
      if (v === now) return;
      if (v < 2 && v !== cover) { cover = v; var b = half('fcover', v); swing.replaceChild(b, back); back = b; }
      now = v;
      views.querySelectorAll('button').forEach(function (b) { b.setAttribute('aria-pressed', String(+b.dataset.v === v)); });
      var from = at, to = v === 2 ? 0 : 1, t0 = null;
      cancelAnimationFrame(frame);
      if (from === to) { pose(at); return; }
      frame = requestAnimationFrame(function step(t) {
        if (t0 === null) t0 = t;
        var k = Math.min(1, (t - t0) / 1200), e = k < .5 ? 4 * k * k * k : 1 - Math.pow(-2 * k + 2, 3) / 2;
        pose(from + (to - from) * e);
        if (k < 1) frame = requestAnimationFrame(step);
      });
    }
    body = el('div', 'fbody'); swing = el('div', 'fswing');
    var side = el('div', 'fside');
    left = half('fleft', 2); right = half('fright', 2); back = half('fcover', 0);
    side.appendChild(right); edge(side, false); swing.appendChild(left); swing.appendChild(back); edge(swing, true);
    [[92, 84], [196, 48]].forEach(function (x) { var b = el('i', 'fbtn'); b.style.top = x[0] + 'px'; b.style.height = x[1] + 'px'; side.appendChild(b); });
    body.appendChild(side); body.appendChild(swing); stage.appendChild(body); pose(1);
    addEventListener('resize', function () { pose(at); });
    // A press always plays the fold, even with "reduce motion" on: it is short, and the reader asked for it.
    var tour = [];
    views.addEventListener('click', function (e) { var b = e.target.closest('button'); if (!b) return; tour.forEach(clearTimeout); pick(+b.dataset.v); });
    // Once, on arrival, it goes through the three views by itself.
    if (!calm && 'IntersectionObserver' in window) {
      var io = new IntersectionObserver(function (es) {
        if (!es[0].isIntersecting) return; io.disconnect();
        tour = [setTimeout(function () { pick(1); }, 1500), setTimeout(function () { pick(2); }, 3200)];
      }, { threshold: .6 });
      io.observe(stage);
    }
  })();

  /* ---- the hero picture: the trackpad moves the pointer to Start, a click opens the menu, a click outside closes it ----
     Uses element.animate, so it also plays when the device asks for reduced motion; the Pause button stops it. */
  (function () {
    var act = $('act'), hold = $('hold'), menu = act.querySelector('.menu'), T = 11000, all = [], held = false, seen = true;
    if (!act.animate || !menu.decode) return;
    function at(x, y) { return 'translate(' + x + 'px,' + y + 'px)'; }
    // Each step is [time in ms, styles, easing towards the next step].
    function run(sel, steps) {
      all.push(act.querySelector(sel).animate(steps.map(function (s) {
        var k = { offset: s[0] / T, easing: s[2] || 'linear' }; for (var p in s[1]) k[p] = s[1][p]; return k;
      }), { duration: T, iterations: Infinity }));
    }
    var go = 'cubic-bezier(.45,.05,.2,1)', far = at(1500, 420), start = at(51, 910), list = at(470, 680), btn = at(1594, 1757);
    function begin() {
      run('.mouse', [[0, { transform: far }], [900, { transform: far }, go], [2300, { transform: start }], [4200, { transform: start }, go], [5200, { transform: list }], [7300, { transform: list }, go], [8500, { transform: far }], [T, { transform: far }]]);
      run('.finger', [
        [0, { transform: at(1990, 1300), opacity: 0 }], [500, { transform: at(1990, 1300), opacity: 0 }], [800, { transform: at(1990, 1300), opacity: 1 }], [900, { transform: at(1990, 1300), opacity: 1 }, go],
        [2300, { transform: at(1500, 1472), opacity: 1 }, 'ease-in-out'], [2650, { transform: btn, opacity: 1 }], [3150, { transform: btn, opacity: 1 }], [3350, { transform: btn, opacity: 0 }],
        [3700, { transform: at(1560, 1500), opacity: 0 }], [4000, { transform: at(1560, 1500), opacity: 1 }], [4200, { transform: at(1560, 1500), opacity: 1 }, go], [5200, { transform: at(1702, 1422), opacity: 1 }], [5500, { transform: at(1702, 1422), opacity: 0 }],
        [6800, { transform: at(1560, 1500), opacity: 0 }], [7100, { transform: at(1560, 1500), opacity: 1 }], [7300, { transform: at(1560, 1500), opacity: 1 }, go], [8500, { transform: at(1909, 1412), opacity: 1 }, 'ease-in-out'],
        [8950, { transform: btn, opacity: 1 }], [9450, { transform: btn, opacity: 1 }], [9700, { transform: btn, opacity: 0 }], [T, { transform: btn, opacity: 0 }]]);
      run('.press', [[0, { opacity: 0 }], [2750, { opacity: 0 }], [2830, { opacity: .55 }], [3000, { opacity: .55 }], [3250, { opacity: 0 }], [9050, { opacity: 0 }], [9130, { opacity: .55 }], [9300, { opacity: .55 }], [9550, { opacity: 0 }], [T, { opacity: 0 }]]);
      var small = { transform: 'scale(.2)', opacity: 0 }, big = { transform: 'scale(1.5)', opacity: 0 }, lit = { transform: 'scale(.2)', opacity: 1 };
      run('.ring', [[0, small], [2829, small], [2830, lit, 'ease-out'], [3300, big], [3301, small], [9129, small], [9130, lit, 'ease-out'], [9600, big], [T, big]]);
      var shut = { clipPath: 'inset(88% 0 0 0)', opacity: 0 }, mid = { clipPath: 'inset(88% 0 0 0)', opacity: 1 }, open = { clipPath: 'inset(0% 0 0 0)', opacity: 1 }, gone = { clipPath: 'inset(0% 0 0 0)', opacity: 0 };
      run('.menu', [[0, shut], [2849, shut], [2850, mid, 'cubic-bezier(.1,.8,.2,1)'], [3130, open], [9150, open], [9270, gone], [T, gone]]);
      hold.hidden = false;
      if ('IntersectionObserver' in window) new IntersectionObserver(function (es) { seen = es[0].isIntersecting; sync(); }).observe(act);
    }
    function sync() { all.forEach(function (a) { if (held || !seen) a.pause(); else a.play(); }); }
    hold.addEventListener('click', function () { held = !held; hold.textContent = held ? 'Play' : 'Pause'; sync(); });
    menu.decode().then(begin, function () {});
  })();

  /* ---- the taskbar: the time, and which part of the page is open ---- */
  function tick() { var n = new Date(); $('clock').textContent = n.toLocaleTimeString([], { hour: 'numeric', minute: '2-digit' }) + '\n' + n.toLocaleDateString(); }
  tick(); setInterval(tick, 5000);
  var tabs = [].slice.call(document.querySelectorAll('.apps a[href^="#"]'));
  function here() {
    var at = tabs[0];
    tabs.forEach(function (t) { if (document.querySelector(t.hash).getBoundingClientRect().top < innerHeight * .45) at = t; });
    tabs.forEach(function (t) { t.classList.toggle('here', t === at); if (t === at) t.setAttribute('aria-current', 'true'); else t.removeAttribute('aria-current'); });
  }
  addEventListener('scroll', here, { passive: true }); here();

  /* ---- point the buttons straight at the newest APK; the releases page is the fallback ---- */
  fetch('https://api.github.com/repos/imtrinity94/palmrest-android-keyboard/releases/latest').then(function (r) { return r.ok ? r.json() : null; }).then(function (j) {
    var a = j && (j.assets || []).filter(function (x) { return /\.apk$/.test(x.name); })[0];
    if (a) document.querySelectorAll('[data-apk]').forEach(function (l) { l.href = a.browser_download_url; });
    if (j && j.tag_name) document.querySelector('.req').textContent = 'Version ' + j.tag_name.replace(/^v/, '') + ', for Android 9 or later';
  }).catch(function () {});
})();
