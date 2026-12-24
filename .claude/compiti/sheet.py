import sys
from PIL import Image
out, width, *names = sys.argv[1:]
width = int(width)
pics = [Image.open(n).convert("RGB") for n in names]
h = max(p.height * width // p.width for p in pics)
sheet = Image.new("RGB", (width * len(pics) + 6 * (len(pics) - 1), h), "white")
for i, p in enumerate(pics):
    sheet.paste(p.resize((width, p.height * width // p.width)), (i * (width + 6), 0))
sheet.save(out)
print(out, sheet.size)
