#!/usr/bin/env python3
"""华为手环 8（HWHD07，194x368）大字心率 + 小时间表盘。

二进制格式参考 Hammerbird（https://github.com/dotMavriQ/hammerbird）：
MIT License, Copyright (c) 2026 dotmavriq。
"""
import io, struct, sys, zipfile
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont

W, H, SS = 194, 368, 4
WHITE, YELLOW, RED = (255, 255, 255), (255, 214, 10), (255, 69, 58)
FONT = "C:/Windows/Fonts/bahnschrift.ttf"
TIME, HR = (27, 40), (63, 196)         # 时间数字、心率数字的格子
TX, TY = (37, 64, 103, 130), 16        # 四位时间的横坐标、纵坐标；冒号画在背景 x=97
HR_CX, HR_CY = 97, 244                 # 心率数字的中心（对齐方式 1 = 居中）
ESC = bytes([0x89, 0x67, 0x45, 0x23])
OUT = Path(__file__).resolve().parent

def vi(v):
    o = bytearray()
    while True:
        b = v & 127; v >>= 7
        if not v: o.append(b); return bytes(o)
        o.append(b | 128)
pv = lambda f, v: vi(f << 3) + vi(v)
def pb(f, p):
    p = p.encode() if isinstance(p, str) else p
    return vi(f << 3 | 2) + vi(len(p)) + p
pos = lambda x, y: pv(1, x) + pv(2, y)
nm = lambda k: f"{k:03d}"

def single(i, n, x, y): return pv(1, i) + pv(2, 1) + pb(4, pb(1, n) + pb(2, pos(x, y)))
def selected(i, vt, ns, x, y):
    return pv(1, i) + pv(2, 2) + pb(5, b"".join(pb(1, n) for n in ns) + pb(2, pos(x, y)) + pv(3, vt))
def combined(i, vt, ns, x, y, align, defaults):
    b = b"".join(pb(1, n) for n in ns) + pb(2, defaults[0]) + pb(2, defaults[1])
    return pv(1, i) + pv(2, 3) + pb(6, b + pb(3, pos(x, y)) + pv(4, align) + pv(5, vt))
def element(label, layers=(), conts=()):
    return pv(1, label) + pv(2, 0) + b"".join(pb(5, l) for l in layers) + b"".join(pb(8, c) for c in conts)
def container(i, layer, dt):
    return pv(1, i) + pv(2, 0) + pb(5, pos(0, 0) + pv(3, W) + pv(4, H)) + pb(6, layer) + pv(8, dt)

def encode(im):
    im = im.convert("RGBA"); raw = im.tobytes()
    px = [bytes((raw[i+2], raw[i+1], raw[i], raw[i+3])) for i in range(0, len(raw), 4)]
    out = bytearray(b"\x45\x23\x88\x88" + struct.pack("<HH", *im.size)); i = 0
    while i < len(px):
        j = i
        while j < len(px) and px[j] == px[i]: j += 1
        out += ESC + px[i] + struct.pack("<I", j - i) if j - i >= 4 or px[i] == ESC else px[i] * (j - i)
        i = j
    return bytes(out)

def digits(cell, color, style="Bold", tall=1.0):
    """十个数字同一字号，尽量撑满格子。"""
    cw, ch = cell[0] * SS, round(cell[1] * SS / tall)  # tall：再纵向拉高的倍数
    size = ch
    while True:
        f = ImageFont.truetype(FONT, size); f.set_variation_by_name(style)
        bs = [f.getbbox(str(d)) for d in range(10)]
        if max(b[2]-b[0] for b in bs) >= cw * .92 or max(b[3]-b[1] for b in bs) >= ch * .98: break
        size += 2
    top, bot = min(b[1] for b in bs), max(b[3] for b in bs); r = []
    for d, b in enumerate(bs):
        im = Image.new("RGBA", (cw, ch), color + (0,))
        ImageDraw.Draw(im).text(((cw-(b[2]-b[0]))/2-b[0], (ch-(bot-top))/2-top), str(d), font=f, fill=color + (255,))
        r.append(im.resize(cell, Image.LANCZOS))
    return r

def main():
    res = {1: Image.new("RGBA", (1, 1), (0,)*4)}
    bg = Image.new("RGBA", (W*SS, H*SS), (0, 0, 0, 255)); d = ImageDraw.Draw(bg)
    x, y, s = 75*SS, 74*SS, 44*SS                      # 红心，居中
    d.ellipse([x, y, x+s*.54, y+s*.54], fill=RED); d.ellipse([x+s*.46, y, x+s, y+s*.54], fill=RED)
    d.polygon([(x+s*.055, y+s*.41), (x+s*.945, y+s*.41), (x+s*.5, y+s*.94)], fill=RED)
    for cy in (TY+13, TY+28): d.ellipse([(97-2.5)*SS, (cy-2.5)*SS, (97+2.5)*SS, (cy+2.5)*SS], fill=WHITE)
    res[2] = bg.resize((W, H), Image.LANCZOS)
    for base, cell, col in ((3, TIME, WHITE), (13, TIME, WHITE), (23, HR, YELLOW)):
        for k, im in enumerate((digits(cell, col, "Bold SemiCondensed", 1.75) if cell == HR else digits(cell, col))): res[base+k] = im
    res[33] = Image.new("RGBA", HR, (0,)*4)
    hn, mn, rn = ([nm(b+k) for k in range(10)] for b in (3, 13, 23))
    els = [element(0, [single(0, "002", 0, 0)]),
           element(1, [selected(0, 59, hn[:3], TX[0], TY), selected(1, 60, hn, TX[1], TY),
                       selected(2, 61, mn[:6], TX[2], TY), selected(3, 62, mn, TX[3], TY)]),
           element(3, conts=[container(0, combined(0, 2, rn, HR_CX, HR_CY, 1, (rn[0], "033")), 11)])]
    proto = b"".join(pb(1, e) for e in els) + pb(2, "BigHeart") + pb(3, "大字心率") + pb(4, "194x368")
    body, fat = bytearray(b"UUUU\x01\x00\x00\x01"), bytearray()
    for k in range(1, 34):
        b = encode(res[k]); fat += struct.pack("<II", len(body), len(b)); body += b
    wf = struct.pack("<BBHHHII", 2, 0, len(proto), len(fat), 0, len(body), 0) + proto + bytes(fat) + bytes(body)
    im = render(wf, "1028", "72")
    im.resize((W*3, H*3), Image.LANCZOS).save(OUT.parent / "docs/img/watchface.png")
    render(wf, "2359", "128").resize((W*3, H*3), Image.LANCZOS).save(OUT.parent / "docs/img/watchface-3-digits.png")
    cov, ico = io.BytesIO(), io.BytesIO()
    im.save(cov, "JPEG", quality=92); im.resize((97, 184), Image.LANCZOS).save(ico, "JPEG", quality=92)
    desc = ('<?xml version="1.0" encoding="UTF-8"?>\r\n<HwTheme><title>BigHeart</title><title-cn>大字心率</title-cn>\r\n'
            '<author>self</author><designer>self</designer><screen>HWHD07</screen>\r\n'
            '<version>1.0.0</version><font>Default</font><font-cn>Default</font-cn></HwTheme>')
    with zipfile.ZipFile(OUT / "BigHeart.hwt", "w", zipfile.ZIP_DEFLATED) as z:
        for n, c in (("com.huawei.watchface", wf), ("description.xml", desc), ("preview/cover.jpg", cov.getvalue()), ("preview/icon_small.jpg", ico.getvalue())): z.writestr(n, c)
    print("OK", len(wf), (OUT / "BigHeart.hwt").stat().st_size, len(res))

# ---- 独立解码：只根据二进制内容还原画面 ----
def parse(b):
    i, r = 0, []
    def rv():
        nonlocal i
        v = s = 0
        while True:
            c = b[i]; i += 1; v |= (c & 127) << s; s += 7
            if c < 128: return v
    while i < len(b):
        t = rv()
        if t & 7 == 0: r.append((t >> 3, rv()))
        elif t & 7 == 2: n = rv(); r.append((t >> 3, b[i:i+n])); i += n
        else: raise ValueError("bad wire type")
    assert i == len(b); return r

def decode(b):
    assert b[:4] == b"\x45\x23\x88\x88"
    w, h = struct.unpack_from("<HH", b, 4); i, px = 8, bytearray()
    while i < len(b):
        p = b[i:i+4]; i += 4; n = 1
        if p == ESC: p, n = b[i:i+4], struct.unpack_from("<I", b, i+4)[0]; i += 8
        px += bytes((p[2], p[1], p[0], p[3])) * n
    assert len(px) == w*h*4 and i == len(b); return Image.frombytes("RGBA", (w, h), bytes(px))

def render(wf, hhmm, hr):
    v, _, pl, fl, _, bl, _ = struct.unpack_from("<BBHHHII", wf)
    assert v == 2 and 16+pl+fl+bl == len(wf)
    body, fat = wf[16+pl+fl:], wf[16+pl:16+pl+fl]
    img = lambda n: (lambda o, l: decode(body[o:o+l]))(*struct.unpack_from("<II", fat, (int(n)-1)*8))
    for k in range(fl//8): img(k+1)
    c = Image.new("RGBA", (W, H), (0, 0, 0, 255))
    def paste(im, x, y):
        assert x >= 0 and y >= 0 and x+im.width <= W and y+im.height <= H, "越界"; c.alpha_composite(im, (x, y))
    vals = dict(zip((59, 60, 61, 62), map(int, hhmm)))
    def layer(l):
        l = parse(l); kind = dict(l)[2]; p = parse(dict(l)[kind+3]); n = [x.decode() for f, x in p if f == 1]; q = dict(p)
        xy = dict(parse(q[3 if kind == 3 else 2]))
        if kind == 1: paste(img(n[0]), xy[1], xy[2])
        elif kind == 2: paste(img(n[vals[q[3]]]), xy[1], xy[2])
        else:
            assert q[4] == 1 and q[5] == 2; ims = [img(n[int(ch)]) for ch in hr]; x = xy[1] - sum(m.width for m in ims) // 2; y = xy[2] - ims[0].height // 2
            for m in ims: paste(m, x, y); x += m.width
    for f, e in parse(wf[16:16+pl]):
        if f == 1:
            for g, s in parse(e):
                if g == 5: layer(s)
                elif g == 8: [layer(t) for h, t in parse(s) if h == 6]
    return c.convert("RGB")

if __name__ == "__main__": main()
