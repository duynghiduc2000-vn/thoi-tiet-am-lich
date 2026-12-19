import math, random, os, sys
RES = sys.argv[1]
DRAW = os.path.join(RES, 'drawable'); LAY = os.path.join(RES, 'layout')
os.makedirs(DRAW, exist_ok=True); os.makedirs(LAY, exist_ok=True)
W = H = 360.0
HEAD = ('<?xml version="1.0" encoding="utf-8"?>\n'
        '<!-- Khung hình hiệu ứng thời tiết (tạo tự động bởi gen_fx.py) -->\n'
        '<vector xmlns:android="http://schemas.android.com/apk/res/android"\n'
        '    xmlns:aapt="http://schemas.android.com/aapt"\n'
        '    android:width="360dp" android:height="360dp"\n'
        '    android:viewportWidth="360" android:viewportHeight="360">\n')
def f(v): return ('%.1f' % v).rstrip('0').rstrip('.') if '.' in ('%.1f' % v) else '%.1f' % v
def hexa(a): return '%02X' % max(0, min(255, int(round(a * 255))))
def write(name, body):
    with open(os.path.join(DRAW, name + '.xml'), 'w', encoding='utf-8') as fh:
        fh.write(HEAD + body + '</vector>\n')
def stroke_path(d, width, color, alpha):
    return ('  <path android:pathData="%s" android:strokeWidth="%s" android:strokeColor="#%s%s" '
            'android:strokeLineCap="round" />\n' % (d, f(width), hexa(alpha), color))
def fill_path(d, color, alpha):
    return '  <path android:pathData="%s" android:fillColor="#%s%s" />\n' % (d, hexa(alpha), color)
def circle(cx, cy, r):
    return 'M%s,%s a%s,%s 0 1,0 %s,0 a%s,%s 0 1,0 -%s,0 z' % (f(cx - r), f(cy), f(r), f(r), f(2 * r), f(r), f(r), f(2 * r))
def ellipse(cx, cy, rx, ry):
    return 'M%s,%s a%s,%s 0 1,0 %s,0 a%s,%s 0 1,0 -%s,0 z' % (f(cx - rx), f(cy), f(rx), f(ry), f(2 * rx), f(rx), f(ry), f(2 * rx))
def layout(effect, n, interval):
    kids = ''.join('    <ImageView android:layout_width="match_parent" android:layout_height="match_parent" '
                   'android:scaleType="centerCrop" android:src="@drawable/fx_%s_%d" />\n' % (effect, k) for k in range(n))
    xml = ('<?xml version="1.0" encoding="utf-8"?>\n'
           '<!-- Hiệu ứng thời tiết "%s": %d khung hình xoay vòng mỗi %d ms (ViewFlipper chạy trong launcher). -->\n'
           '<ViewFlipper xmlns:android="http://schemas.android.com/apk/res/android"\n'
           '    android:layout_width="match_parent" android:layout_height="match_parent"\n'
           '    android:autoStart="true" android:flipInterval="%d"\n'
           '    android:importantForAccessibility="no">\n%s</ViewFlipper>\n' % (effect, n, interval, interval, kids))
    with open(os.path.join(LAY, 'widget_fx_%s.xml' % effect), 'w', encoding='utf-8') as fh:
        fh.write(xml)

# ---------------- mưa / mưa phùn / dông ----------------
def rain(effect, n, interval, layers, seed, flash=None, slant=0.20):
    rnd = random.Random(seed)
    streaks = []
    for L in layers:
        for _ in range(L['count']):
            streaks.append((L, rnd.uniform(-slant * H, W), rnd.uniform(0, H), rnd.uniform(*L['len'])))
    for k in range(n):
        body = ''
        if flash and k in flash:
            body += fill_path('M0,0 H360 V360 H0 z', 'FFFFFF', flash[k])
        for L in layers:
            d = ''
            for (LL, xs, p0, ln) in streaks:
                if LL is not L: continue
                p = (p0 + k * L['mult'] * H / n) % H
                if p - ln >= 0:
                    y1 = p - ln
                    d += 'M%s,%s L%s,%s ' % (f(xs + slant * y1), f(y1), f(xs + slant * p), f(p))
                else:
                    d += 'M%s,0 L%s,%s ' % (f(xs), f(xs + slant * p), f(p))
                    y1 = H + p - ln
                    d += 'M%s,%s L%s,%s ' % (f(xs + slant * y1), f(y1), f(xs + slant * H), f(H))
            body += stroke_path(d.strip(), L['w'], L['color'], L['alpha'])
        write('fx_%s_%d' % (effect, k), body)
    layout(effect, n, interval)

RAIN_C = 'DCE9FF'
rain('rain', 8, 100, [dict(count=55, len=(12, 20), w=1.0, alpha=0.30, color=RAIN_C, mult=1),
                      dict(count=22, len=(24, 36), w=1.8, alpha=0.50, color=RAIN_C, mult=2)], 11)
rain('drizzle', 8, 150, [dict(count=40, len=(8, 14), w=0.9, alpha=0.28, color=RAIN_C, mult=1),
                         dict(count=12, len=(14, 20), w=1.3, alpha=0.38, color=RAIN_C, mult=1)], 12, slant=0.10)
rain('storm', 20, 100, [dict(count=70, len=(14, 22), w=1.1, alpha=0.32, color=RAIN_C, mult=2),
                        dict(count=34, len=(28, 42), w=2.0, alpha=0.55, color=RAIN_C, mult=4)], 13,
     flash={12: 0.38, 13: 0.16, 15: 0.22}, slant=0.26)

# ---------------- tuyết ----------------
def snow():
    n = 16; rnd = random.Random(21)
    flakes = []
    for L in [dict(r=(1.0, 1.8), a=0.60, mult=1, cnt=26, A=(4, 9)), dict(r=(2.2, 3.4), a=0.85, mult=2, cnt=16, A=(6, 14))]:
        for _ in range(L['cnt']):
            flakes.append((L, rnd.uniform(10, 350), rnd.uniform(0, H), rnd.uniform(*L['r']), rnd.uniform(*L['A']),
                           rnd.choice([1, 2]), rnd.uniform(0, 6.283)))
    for k in range(n):
        body = ''
        for key, L in enumerate([dict(a=0.60, mult=1), dict(a=0.85, mult=2)]):
            d = ''
            for (LL, x0, y0, r, A, c, ph) in flakes:
                if LL['mult'] != L['mult']: continue
                y = (y0 + k * L['mult'] * H / n) % H
                x = x0 + A * math.sin(2 * math.pi * c * k / n + ph)
                d += circle(x, y, r) + ' '
            body += fill_path(d.strip(), 'FFFFFF', L['a'])
        write('fx_snow_%d' % k, body)
    layout('snow', n, 170)
snow()

# ---------------- mây & sương mù ----------------
def drifting(effect, n, interval, items, shape, seed):
    rnd = random.Random(seed)
    for k in range(n):
        body = ''
        for grp in items:
            d = ''
            for (cx0, cy, sc) in grp['pos']:
                cx = (cx0 + grp['dir'] * k * grp['mult'] * W / n) % W
                for off in (-W, 0, W):
                    d += shape(cx + off, cy, sc) + ' '
            body += fill_path(d.strip(), grp['color'], grp['alpha'])
        write('fx_%s_%d' % (effect, k), body)
    layout(effect, n, interval)
def cloud_shape(cx, cy, s):
    parts = [(0, 0, 26), (30, -10, 22), (-30, -6, 19), (8, -22, 22), (-12, 8, 20), (34, 8, 16)]
    return ' '.join(circle(cx + dx * s, cy + dy * s, r * s) for dx, dy, r in parts)
drifting('cloud', 72, 200, [
    dict(pos=[(40, 70, 1.0), (250, 130, 0.8), (150, 300, 0.9)], mult=1, dir=1, color='FFFFFF', alpha=0.12),
    dict(pos=[(300, 40, 1.5), (90, 200, 1.7), (320, 270, 1.4)], mult=2, dir=1, color='FFFFFF', alpha=0.16)], cloud_shape, 31)
def fog_shape(cx, cy, s):
    return ellipse(cx, cy, 150 * s, 22 * s)
drifting('fog', 24, 200, [
    dict(pos=[(90, 80, 1.0), (260, 190, 1.1), (60, 300, 0.9)], mult=1, dir=1, color='F2F6FA', alpha=0.08),
    dict(pos=[(250, 30, 1.2), (110, 140, 1.0), (280, 250, 1.2)], mult=1, dir=-1, color='F2F6FA', alpha=0.06)], fog_shape, 32)

# ---------------- nắng (ban ngày) ----------------
def sun():
    n = 12; cx, cy = 300.0, 110.0
    rays = ''
    for i in range(12):
        a = math.radians(i * 30)
        L = 520.0; hw = math.radians(5.5)
        rays += 'M%s,%s L%s,%s L%s,%s z ' % (f(cx), f(cy), f(cx + L * math.cos(a - hw)), f(cy + L * math.sin(a - hw)),
                                             f(cx + L * math.cos(a + hw)), f(cy + L * math.sin(a + hw)))
    for k in range(n):
        pulse = 0.5 + 0.5 * math.sin(2 * math.pi * k / n)
        ga = 0.30 + 0.14 * pulse
        body = ('  <path android:pathData="%s">\n    <aapt:attr name="android:fillColor">\n'
                '      <gradient android:type="radial" android:centerX="%s" android:centerY="%s" android:gradientRadius="190">\n'
                '        <item android:offset="0" android:color="#%sFFD27A" />\n'
                '        <item android:offset="1" android:color="#00FFD27A" />\n'
                '      </gradient>\n    </aapt:attr>\n  </path>\n') % (circle(cx, cy, 190), f(cx), f(cy), hexa(ga))
        body += ('  <group android:pivotX="%s" android:pivotY="%s" android:rotation="%s">\n  ' % (f(cx), f(cy), f(k * 30.0 / n)) +
                 fill_path(rays.strip(), 'FFE9A8', 0.05 + 0.03 * pulse) + '  </group>\n')
        write('fx_sun_%d' % k, body)
    layout('sun', n, 250)
sun()

# ---------------- sao (ban đêm trời quang) ----------------
def stars():
    n = 12; rnd = random.Random(41)
    pts = [(rnd.uniform(8, 352), rnd.uniform(8, 352), rnd.uniform(0.8, 2.0), rnd.uniform(0, 6.283), rnd.choice([1, 1, 2])) for _ in range(44)]
    for k in range(n):
        body = ('  <path android:pathData="%s">\n    <aapt:attr name="android:fillColor">\n'
                '      <gradient android:type="radial" android:centerX="300" android:centerY="110" android:gradientRadius="170">\n'
                '        <item android:offset="0" android:color="#40CFE0FF" />\n'
                '        <item android:offset="1" android:color="#00CFE0FF" />\n'
                '      </gradient>\n    </aapt:attr>\n  </path>\n') % circle(300, 110, 170)
        for (x, y, r, ph, c) in pts:
            a = 0.30 + 0.70 * (0.5 + 0.5 * math.sin(2 * math.pi * c * k / n + ph))
            body += fill_path(circle(x, y, r), 'FFFFFF', a)
        write('fx_stars_%d' % k, body)
    layout('stars', n, 300)
stars()

# ---------------- trăng theo ngày âm (ban đêm, trời quang / ít mây) ----------------
# fx_moon_D (D = ngày âm 1..30): ngày 1 = trăng non (chỉ còn vầng mờ), ngày 15 = trăng tròn,
# nửa đầu tháng phần sáng nằm bên phải (trăng lớn dần), nửa sau nằm bên trái (trăng khuyết dần).
def moon():
    cx, cy, R = 300.0, 100.0, 24.0
    for d in range(1, 31):
        p = (d - 0.5) / 29.53   # tuổi trăng lúc tối của ngày âm d
        th = 2 * math.pi * p
        c = math.cos(th)
        waxing = p < 0.5
        body = ''
        body += fill_path(circle(cx, cy, R), 'FFFFFF', 0.12)
        rx = max(abs(c) * R, 0.01)
        if not (c > 0 and rx > R - 0.4):  # trăng non gần như không còn phần sáng
            outer = 1 if waxing else 0
            crescent = c > 0
            term = (0 if crescent else 1) if waxing else (1 if crescent else 0)
            pd = 'M%s,%s A%s,%s 0 0,%d %s,%s A%s,%s 0 0,%d %s,%s Z' % (
                f(cx), f(cy - R), f(R), f(R), outer, f(cx), f(cy + R), f(rx), f(R), term, f(cx), f(cy - R))
            body += fill_path(pd, 'FFF4D6', 0.95)
        write('fx_moon_%d' % d, body)
    lay = ('<?xml version=\"1.0\" encoding=\"utf-8\"?>\n'
           '<!-- Trăng theo ngày âm: WeatherFx.attach() đặt hình fx_moon_N bằng setImageViewResource. -->\n'
           '<ImageView xmlns:android=\"http://schemas.android.com/apk/res/android\"\n'
           '    android:id=\"@+id/fx_moon\"\n'
           '    android:layout_width=\"match_parent\" android:layout_height=\"match_parent\"\n'
           '    android:scaleType=\"centerCrop\" android:src=\"@drawable/fx_moon_15\"\n'
           '    android:importantForAccessibility=\"no\" />\n')
    with open(os.path.join(LAY, 'widget_fx_moon.xml'), 'w', encoding='utf-8') as fh:
        fh.write(lay)
moon()

# ---------------- vầng sáng trăng (nằm dưới hình trăng, sáng lên rồi dịu xuống) ----------------
def moonglow():
    n = 12; cx, cy = 300.0, 100.0
    for k in range(n):
        pulse = 0.5 + 0.5 * math.sin(2 * math.pi * k / n)
        body = ''
        for (r, a) in ((115.0, 0.05 + 0.05 * pulse), (62.0, 0.15 + 0.13 * pulse)):
            body += ('  <path android:pathData=\"%s\">\n    <aapt:attr name=\"android:fillColor\">\n'
                     '      <gradient android:type=\"radial\" android:centerX=\"%s\" android:centerY=\"%s\" android:gradientRadius=\"%s\">\n'
                     '        <item android:offset=\"0\" android:color=\"#%sFFF1CF\" />\n'
                     '        <item android:offset=\"1\" android:color=\"#00FFF1CF\" />\n'
                     '      </gradient>\n    </aapt:attr>\n  </path>\n') % (circle(cx, cy, r), f(cx), f(cy), f(r), hexa(a))
        write('fx_moonglow_%d' % k, body)
    layout('moonglow', n, 250)
moonglow()
print('ok')
