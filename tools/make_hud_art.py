# Draws the launcher's HD font and skull icon into tools/launcher_fx/graphics/lfx.
# Run from the repository root: python3 tools/make_hud_art.py
import os
from PIL import Image, ImageDraw, ImageFont

OUT = 'tools/launcher_fx/graphics/lfx'
FONTS = ['/usr/share/texmf/fonts/opentype/public/tex-gyre/texgyreheroscn-bold.otf',
         '/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf']
SIZE, EDGE, HEIGHT = 52, 4, 64

font = ImageFont.truetype(next(f for f in FONTS if os.path.exists(f)), SIZE)
ascent, descent = font.getmetrics()
top = (HEIGHT - (ascent + descent)) // 2
os.makedirs(OUT + '/font', exist_ok=True)
for code in range(33, 127):
    text = chr(code)
    width = int(font.getlength(text) + 0.5) + EDGE * 2
    glyph = Image.new('RGBA', (width, HEIGHT), (0, 0, 0, 0))
    ImageDraw.Draw(glyph).text((EDGE, top), text, font=font, fill=(255, 255, 255, 255),
                               stroke_width=EDGE, stroke_fill=(0, 0, 0, 235))
    glyph.save('%s/font/%d.png' % (OUT, code))

# skull, drawn four times as big and scaled down
S = 4
skull = Image.new('RGBA', (128 * S, 128 * S), (0, 0, 0, 0))
d = ImageDraw.Draw(skull)
def box(x0, y0, x1, y1): return [x0 * S, y0 * S, x1 * S, y1 * S]
dark, white = (0, 0, 0, 235), (255, 255, 255, 255)
for grow, colour in ((6, dark), (0, white)):
    d.ellipse(box(14 - grow, 8 - grow, 114 + grow, 100 + grow), fill=colour)
    d.rounded_rectangle(box(36 - grow, 74 - grow, 92 + grow, 120 + grow), radius=12 * S, fill=colour)
d.ellipse(box(30, 46, 58, 76), fill=dark)
d.ellipse(box(70, 46, 98, 76), fill=dark)
d.polygon([(64 * S, 72 * S), (55 * S, 90 * S), (73 * S, 90 * S)], fill=dark)
for x in (50, 64, 78):
    d.rectangle(box(x - 2, 100, x + 2, 120), fill=dark)
skull.resize((128, 128), Image.LANCZOS).save(OUT + '/skull.png')
