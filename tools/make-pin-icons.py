import os, sys, math
from PIL import Image, ImageDraw

OUT = sys.argv[1]
os.makedirs(OUT, exist_ok=True)
S = 24          # final size
F = 16          # supersample
BORDER = (28, 32, 38, 255)
GLYPH  = (255, 255, 255, 255)

def badge(d, size, colour):
    r = int(size * 0.26)
    d.rounded_rectangle([0, 0, size - 1, size - 1], radius=r, fill=BORDER)
    i = int(size * 0.085)
    d.rounded_rectangle([i, i, size - 1 - i, size - 1 - i], radius=int(r * 0.85), fill=colour)

def poly(d, size, pts, fill=GLYPH):
    d.polygon([(x * size, y * size) for x, y in pts], fill=fill)

def rect(d, size, x0, y0, x1, y1, fill=GLYPH):
    d.rectangle([x0 * size, y0 * size, x1 * size, y1 * size], fill=fill)

def ell(d, size, x0, y0, x1, y1, fill=GLYPH):
    d.ellipse([x0 * size, y0 * size, x1 * size, y1 * size], fill=fill)

def town(d, s):
    # left house
    poly(d, s, [(.14, .52), (.32, .34), (.50, .52)])
    rect(d, s, .19, .52, .45, .82)
    rect(d, s, .28, .64, .36, .82, fill=BORDER)
    # right tower
    poly(d, s, [(.50, .44), (.66, .26), (.82, .44)])
    rect(d, s, .54, .44, .78, .82)
    rect(d, s, .62, .54, .70, .64, fill=BORDER)

def temple(d, s):
    poly(d, s, [(.50, .20), (.84, .44), (.16, .44)])
    rect(d, s, .20, .46, .80, .54)
    for x in (.26, .44, .62):
        rect(d, s, x, .56, x + .12, .74)
    rect(d, s, .16, .76, .84, .83)

def monument(d, s):
    poly(d, s, [(.50, .16), (.66, .64), (.34, .64)])
    rect(d, s, .22, .66, .78, .74)
    rect(d, s, .16, .76, .84, .83)

def portal(d, s):
    ell(d, s, .24, .18, .76, .82)
    ell(d, s, .36, .32, .64, .68, fill=(0, 0, 0, 0))

def base(d, s):
    poly(d, s, [(.50, .16), (.88, .50), (.12, .50)])
    rect(d, s, .22, .50, .78, .82)
    rect(d, s, .42, .60, .58, .82, fill=BORDER)

def farm(d, s):
    for x in (.22, .44, .66):
        rect(d, s, x, .30, x + .12, .78)
        poly(d, s, [(x - .05, .34), (x, .22), (x + .17, .34)])
    rect(d, s, .14, .80, .86, .86)

def mine(d, s):
    # a pickaxe: curved head across the top, handle down to the right
    d.arc([.12 * s, .18 * s, .88 * s, .74 * s], start=200, end=340,
          fill=GLYPH, width=max(2, int(s * .11)))
    d.line([(.50 * s, .30 * s), (.50 * s, .84 * s)], fill=GLYPH, width=max(2, int(s * .11)))

def shop(d, s):
    rect(d, s, .18, .40, .82, .80)
    poly(d, s, [(.14, .40), (.26, .20), (.74, .20), (.86, .40)])
    rect(d, s, .40, .54, .60, .80, fill=BORDER)

def rail(d, s):
    rect(d, s, .30, .16, .38, .84)
    rect(d, s, .62, .16, .70, .84)
    for y in (.26, .46, .66):
        rect(d, s, .20, y, .80, y + .08)

def danger(d, s):
    poly(d, s, [(.50, .16), (.90, .82), (.10, .82)])
    rect(d, s, .455, .36, .545, .62, fill=BORDER)
    rect(d, s, .455, .66, .545, .75, fill=BORDER)

def treasure(d, s):
    rect(d, s, .16, .42, .84, .80)
    poly(d, s, [(.16, .42), (.28, .24), (.72, .24), (.84, .42)])
    rect(d, s, .44, .42, .56, .66, fill=BORDER)

def pin(d, s):
    ell(d, s, .28, .18, .72, .62)
    poly(d, s, [(.36, .54), (.64, .54), (.50, .86)])
    ell(d, s, .42, .32, .58, .48, fill=BORDER)

ICONS = {
    "town":     ((86, 142, 206, 255), town),
    "temple":   ((198, 160, 74, 255), temple),
    "monument": ((150, 150, 160, 255), monument),
    "portal":   ((150, 92, 196, 255), portal),
    "base":     ((76, 160, 96, 255), base),
    "farm":     ((140, 176, 70, 255), farm),
    "mine":     ((120, 112, 104, 255), mine),
    "shop":     ((214, 140, 60, 255), shop),
    "rail":     ((96, 160, 176, 255), rail),
    "danger":   ((198, 72, 72, 255), danger),
    "treasure": ((204, 170, 64, 255), treasure),
    "pin":      ((190, 84, 140, 255), pin),
}

sheet = Image.new("RGBA", (len(ICONS) * (S * 3 + 8) + 8, S * 3 + 16), (245, 245, 245, 255))
x = 8
for name, (colour, glyph) in ICONS.items():
    big = S * F
    im = Image.new("RGBA", (big, big), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    badge(d, big, colour)
    glyph(d, big)
    small = im.resize((S, S), Image.LANCZOS)
    small.save(os.path.join(OUT, name + ".png"))
    sheet.paste(small.resize((S * 3, S * 3), Image.NEAREST), (x, 8), small.resize((S * 3, S * 3), Image.NEAREST))
    x += S * 3 + 8
sheet.save(os.path.join(OUT, "_preview.png"))
print("wrote", len(ICONS), "icons to", OUT)
