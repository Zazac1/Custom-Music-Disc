"""Build a contact sheet and focused comparisons from real game captures."""
from pathlib import Path
import json
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent / "menu-audit" / "2026-11-29"
FINAL = ROOT / "worlds-fr"
OUT = ROOT / "world-comparisons"
OUT.mkdir(exist_ok=True)
FONT = ImageFont.truetype("C:/Windows/Fonts/segoeui.ttf", 22)


def sheet(files, path, columns=2, tile_width=960):
    tile_height = tile_width * 9 // 16
    rows = (len(files) + columns - 1) // columns
    canvas = Image.new("RGB", (columns * tile_width, rows * (tile_height + 34)), "#18222b")
    draw = ImageDraw.Draw(canvas)
    for index, (label, source) in enumerate(files):
        with Image.open(source) as image:
            assert image.size == (1920, 1080), source
            x, y = index % columns * tile_width, index // columns * (tile_height + 34)
            draw.text((x + 10, y + 2), label, font=FONT, fill="white")
            canvas.paste(image.resize((tile_width, tile_height), Image.Resampling.LANCZOS), (x, y + 34))
    canvas.save(path)


manifest = json.loads((FINAL / "manifest.json").read_text(encoding="utf-8"))
assert len(manifest) == 18 and not any("error" in item for item in manifest)
sheet([(item["title"], FINAL / (item["name"] + ".png")) for item in manifest],
      OUT / "Tous-les-menus.png", columns=3, tile_width=640)
preview = [
    ("Accueil et monde choisi", "mp3-01-home"),
    ("Sélection du monde", "mp3-14-world-selector"),
    ("Bibliothèque du monde", "mp3-03-library-selected"),
    ("Import du MP3", "mp3-04-import"),
]
sheet([(label, FINAL / (name + ".png")) for label, name in preview], OUT / "Apercu.png")
for name in ["mp3-04-import", "mp3-07-colour-picker", "mp3-09-loot-placement", "mp3-06-disc-editor"]:
    sheet([("Avant cette reprise", ROOT / "after" / (name + ".png")),
           ("Après — version française", FINAL / (name + ".png"))], OUT / (name + "-comparaison.png"))
print(OUT.resolve())
