import sys
from pathlib import Path
from PIL import Image, ImageDraw

out = Path(__file__).parent
screens = [Image.open(path).convert("RGB") for path in sys.argv[1:]]

width = 360
gap = 40
margin = 48
phones = []
for screen in screens:
	phone = screen.resize((width, round(screen.height * width / screen.width)), Image.LANCZOS)
	mask = Image.new("L", phone.size, 0)
	ImageDraw.Draw(mask).rounded_rectangle((0, 0, phone.width - 1, phone.height - 1), radius=36, fill=255)
	phones.append((phone, mask))

height = max(phone.height for phone, _ in phones)
canvas = Image.new("RGB", (margin * 2 + width * len(phones) + gap * (len(phones) - 1), margin * 2 + height), (236, 238, 243))
for index, (phone, mask) in enumerate(phones):
	x = margin + index * (width + gap)
	border = Image.new("L", (phone.width + 4, phone.height + 4), 0)
	ImageDraw.Draw(border).rounded_rectangle((0, 0, border.width - 1, border.height - 1), radius=38, fill=255)
	canvas.paste((194, 199, 207), (x - 2, margin - 2), border)
	canvas.paste(phone, (x, margin), mask)
canvas.save(out / "screens.png", optimize=True)

size = 512
icon = Image.new("RGBA", (size, size), (0, 0, 0, 0))
draw = ImageDraw.Draw(icon)
draw.rounded_rectangle((0, 0, size - 1, size - 1), radius=112, fill=(47, 98, 140))
scale = size / 24
stroke = round(2 * scale * 0.5)
def box(x1, y1, x2, y2):
	return tuple(round(12 * scale + (value - 12) * scale * 0.5) for value in (x1, y1, x2, y2))
draw.rounded_rectangle(box(5, 11, 19, 21), radius=round(2 * scale * 0.5), outline="white", width=stroke)
draw.arc(box(8, 3, 16, 11), start=180, end=360, fill="white", width=stroke)
draw.line([box(8, 7, 8, 11)[0:2], box(8, 7, 8, 11)[2:4]], fill="white", width=stroke)
draw.line([box(16, 7, 16, 11)[0:2], box(16, 7, 16, 11)[2:4]], fill="white", width=stroke)
icon.save(out / "icon.png", optimize=True)