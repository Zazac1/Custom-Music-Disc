"""Verify the actual Minecraft item render against the editor pixel image."""
from pathlib import Path
import json
from PIL import Image, ImageChops, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent / "menu-audit" / "2026-11-29" / "worlds-paint"
manifest = json.loads((ROOT / "manifest.json").read_text(encoding="utf-8"))
checks = json.loads((ROOT / "interaction-checks.json").read_text(encoding="utf-8"))
assert len(manifest) == 31 and len(checks) == 79
assert not any("error" in row for row in manifest)
results = []
for name in ("mp3-00-item-render", "mp3-30-existing-stack"):
    image = Image.open(ROOT / (name + ".png")).convert("RGB")
    pixels = image.crop((240, 240, 624, 624))
    native = image.crop((1080, 240, 1464, 624))
    assert ImageChops.difference(pixels, native).getbbox() is None, name
    results.append({"screen": name, "image_pixels_compared": 384 * 384, "differences": 0})
(ROOT / "render-check.json").write_text(json.dumps(results, indent=2), encoding="utf-8")

font = ImageFont.truetype("C:/Windows/Fonts/segoeui.ttf", 22)
sheet = Image.new("RGB", (1920, 2 * 580), "#17232b")
draw = ImageDraw.Draw(sheet)
for index, (name, label) in enumerate([
    ("mp3-06-disc-editor", "Modifier le disque → Peindre la texture"),
    ("mp3-29-painted", "Peinture : outils, palette, grille et aperçu en jeu"),
    ("mp3-28-compact-paint", "Éditeur en petite fenêtre"),
    ("mp3-30-existing-stack", "Dessin et rendu Minecraft identiques"),
]):
    x, y = index % 2 * 960, index // 2 * 580
    image = Image.open(ROOT / (name + ".png"))
    image.thumbnail((960, 540))
    draw.text((x + 10, y + 5), label, font=font, fill="white")
    sheet.paste(image, (x + (960 - image.width) // 2, y + 40))
sheet.save(ROOT / "Apercu-peinture.png")
print(json.dumps({"screens": 31, "ui_checks": 79, "render_checks": results}, indent=2))
