import os, sys
from PIL import Image, ImageDraw, ImageFont

OUT = sys.argv[1]
SS = 16  # supersample factor for the big master

FRAME = (214, 178, 122, 255)   # parchment tan, the vanilla map border
FRAME_DK = (158, 124, 78, 255) # tan shadow
GROUND = (74, 122, 63, 255)    # grass green
GROUND_DK = (56, 94, 48, 255)
LETTER = (246, 237, 214, 255)  # cream

FONTS = [
    r"C:\Windows\Fonts\arialbd.ttf",
    r"C:\Windows\Fonts\seguisb.ttf",
    r"C:\Windows\Fonts\segoeuib.ttf",
]

def font_for(px):
    for p in FONTS:
        if os.path.isfile(p):
            return ImageFont.truetype(p, px)
    raise SystemExit("no bold font found")

def render(size):
    S = size * SS
    im = Image.new("RGBA", (S, S), (0, 0, 0, 0))
    d = ImageDraw.Draw(im)
    r = int(S * 0.16)
    # tan frame
    d.rounded_rectangle([0, 0, S - 1, S - 1], radius=r, fill=FRAME)
    # frame inner shadow line
    f = int(S * 0.115)
    d.rounded_rectangle([f - S * 0.03, f - S * 0.03, S - 1 - f + S * 0.03, S - 1 - f + S * 0.03],
                        radius=int(r * 0.7), fill=FRAME_DK)
    # green ground
    d.rounded_rectangle([f, f, S - 1 - f, S - 1 - f], radius=int(r * 0.6), fill=GROUND)
    # a darker band low-right so it reads as terrain, not a plain tile
    d.rounded_rectangle([f, int(S * 0.66), S - 1 - f, S - 1 - f], radius=int(r * 0.6), fill=GROUND_DK)
    d.rectangle([f, int(S * 0.66), S - 1 - f, int(S * 0.78)], fill=GROUND_DK)

    # the B
    fs = int(S * 0.70)
    fnt = font_for(fs)
    text = "B"
    bbox = d.textbbox((0, 0), text, font=fnt)
    w = bbox[2] - bbox[0]
    h = bbox[3] - bbox[1]
    x = (S - w) / 2 - bbox[0]
    y = (S - h) / 2 - bbox[1] - S * 0.01
    d.text((x, y), text, font=fnt, fill=LETTER)
    return im.resize((size, size), Image.LANCZOS)

sizes = [256, 128, 64, 48, 32, 16]
imgs = [render(s) for s in sizes]
imgs[0].save(OUT, format="ICO", sizes=[(s, s) for s in sizes], append_images=imgs[1:])
print("wrote", OUT, os.path.getsize(OUT), "bytes")

# preview sheet
sheet = Image.new("RGBA", (16 + 32 + 48 + 64 + 40, 80), (255, 255, 255, 255))
x = 8
for s in (16, 32, 48, 64):
    sheet.paste(render(s), (x, 8), render(s))
    x += s + 8
sheet.save(OUT.replace(".ico", "-preview.png"))
