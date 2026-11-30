"""Check real screenshot pixels and build the button alignment comparison."""
from pathlib import Path
import json
from PIL import Image, ImageDraw, ImageFont

BASE = Path(__file__).resolve().parent / "menu-audit" / "2026-11-29"
BEFORE = BASE / "worlds-polish-before"
AFTER = BASE / "worlds-polish-after"
OUT = BASE / "button-polish"
OUT.mkdir(exist_ok=True)
FONT = ImageFont.truetype("C:/Windows/Fonts/segoeui.ttf", 22)
manifest = json.loads((AFTER / "manifest.json").read_text(encoding="utf-8"))
assert len(manifest) == 26 and not any("error" in row for row in manifest)
checks = json.loads((AFTER / "interaction-checks.json").read_text(encoding="utf-8"))
assert len(checks) == 66


def record(name, before=False):
    rows = json.loads(((BEFORE if before else AFTER) / "manifest.json").read_text(encoding="utf-8"))
    return next(row for row in rows if row["name"] == name)


def cross_pixels(name, before=False):
    row = record(name, before)
    widget = next(w for w in row["widgets"] if w["y"] == 30 and w["width"] <= 20)
    image = Image.open((BEFORE if before else AFTER) / (name + ".png")).convert("RGB")
    scale = image.width / row["width"]
    assert scale == 3
    crop = image.crop(tuple(round(v * scale) for v in (
        widget["x"], widget["y"], widget["x"] + widget["width"], widget["y"] + widget["height"])))
    mask = Image.new("L", crop.size)
    mask.putdata([255 if r > 140 and r > g * 1.8 and r > b * 1.8 else 0 for r, g, b in crop.get_flattened_data()])
    bounds = mask.getbbox()
    assert bounds is not None
    dx = (bounds[0] + bounds[2] - crop.width) / (2 * scale)
    dy = (bounds[1] + bounds[3] - crop.height) / (2 * scale)
    if not before:
        assert abs(dx) <= .5 and abs(dy) <= .5, (name, dx, dy)
    return crop, {"screen": name, "x_offset_gui_pixels": dx, "y_offset_gui_pixels": dy}


measurements = [cross_pixels("mp3-02-library", True)[1]]
for name in ("mp3-02-library", "mp3-13-global-library", "mp3-19-compact-library", "mp3-25-clear-hover"):
    measurements.append(cross_pixels(name)[1])
focused = record("mp3-26-delete-focus")
assert any(w.get("focused") and w["label"] == "Supprimer" for w in focused["widgets"])

canvas = Image.new("RGB", (1920, 9 * 394), "#17232b")
draw = ImageDraw.Draw(canvas)
for i, row in enumerate(manifest):
    image = Image.open(AFTER / (row["name"] + ".png")).convert("RGB")
    assert image.size in ((1920, 1080), (960, 720))
    image.thumbnail((640, 360))
    x, y = i % 3 * 640, i // 3 * 394
    draw.text((x + 8, y + 4), row["name"], font=FONT, fill="white")
    canvas.paste(image, (x + (640 - image.width) // 2, y + 34))
canvas.save(OUT / "Tous-les-controles.png")

comparison = Image.new("RGB", (1920, 1050), "#17232b")
draw = ImageDraw.Draw(comparison)
for column, before in enumerate((True, False)):
    x = column * 960
    draw.text((x + 20, 10), "Avant" if before else "AprÃ¨s", font=FONT, fill="white")
    cross, measurement = cross_pixels("mp3-02-library", before)
    cross = cross.resize((cross.width * 4, cross.height * 4), Image.Resampling.NEAREST)
    comparison.paste(cross, (x + 30, 60))
    draw.text((x + 300, 105), f"Croix : dÃ©calage horizontal {measurement['x_offset_gui_pixels']:+g} px", font=FONT, fill="white")
    root = BEFORE if before else AFTER
    image = Image.open(root / "mp3-06-disc-editor.png")
    comparison.paste(image.crop((624, 984, 1296, 1080)), (x + 30, 330))
    draw.text((x + 30, 295), "Boutons : icÃ´ne + texte centrÃ©s ensemble", font=FONT, fill="white")
    image = Image.open(root / "mp3-10-save-confirmation.png")
    comparison.paste(image.crop((525, 390, 1395, 690)), (x + 30, 505))
    draw.text((x + 30, 465), "Confirmation : libellÃ©s complets", font=FONT, fill="white")
    image = Image.open(root / "mp3-02-library.png")
    comparison.paste(image.crop((0, 993, 1920, 1080)).resize((900, 41), Image.Resampling.LANCZOS), (x + 30, 900))
    draw.text((x + 30, 855), "Pied de page : mÃªme hauteur pour les boutons", font=FONT, fill="white")
comparison.save(OUT / "Avant-apres.png")
(OUT / "pixel-checks.json").write_text(json.dumps(measurements, ensure_ascii=False, indent=2), encoding="utf-8")
print(json.dumps({"screens": len(manifest), "ui_checks": len(checks), "pixel_checks": measurements}, ensure_ascii=False, indent=2))
