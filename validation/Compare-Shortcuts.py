"""Show the actual five installed combinations, with enlarged unmodified corner crops."""
from pathlib import Path
from zipfile import ZipFile, ZIP_DEFLATED
import json
from PIL import Image, ImageDraw, ImageFont

ROOT = Path(__file__).resolve().parent / "menu-audit" / "2026-11-30" / "shortcuts"
FONT = ImageFont.truetype("C:/Windows/Fonts/segoeui.ttf", 25)
SMALL = ImageFont.truetype("C:/Windows/Fonts/segoeui.ttf", 21)
CASES = {
    "none": "Custom Music Disc seul",
    "recipes": "Custom Music Disc + Custom Recipes",
    "loot": "Custom Music Disc + Custom Loot Tables",
    "both": "Les trois mods ensemble",
    "both-modmenu": "Les trois mods avec Mod Menu",
}
summary = []
with ZipFile(ROOT / "Captures-compatibilite.zip", "w", ZIP_DEFLATED) as archive:
    for case, label in CASES.items():
        report = json.loads((ROOT / (case + ".json")).read_text(encoding="utf-8"))
        assert len(report["screens"]) == 2 and len(report["checks"]) == 3
        panel = Image.new("RGB", (1920, 1100), "#17232b")
        draw = ImageDraw.Draw(panel)
        draw.text((20, 4), label, font=FONT, fill="white")
        for column, capture in enumerate(report["screens"]):
            assert "error" not in capture
            buttons = capture["buttons"]
            assert buttons[0]["label"] == "Custom Music Disc"
            assert all(b["y"] - a["y"] == 24 for a, b in zip(buttons, buttons[1:]))
            name = capture["image"]
            image = Image.open(ROOT / name).convert("RGB")
            assert image.size == (1920, 1080)
            archive.write(ROOT / name, name)
            x = column * 960
            draw.text((x + 20, 40), "Accueil" if column == 0 else "Menu pause en solo", font=SMALL, fill="white")
            panel.paste(image.resize((960, 540), Image.Resampling.LANCZOS), (x, 75))
            left, top = (capture["width"] - 34) * 3, (buttons[0]["y"] - 4) * 3
            right, bottom = (capture["width"] - 2) * 3, (buttons[-1]["y"] + 24) * 3
            crop = image.crop((left, top, right, bottom))
            crop = crop.resize((crop.width * 2, crop.height * 2), Image.Resampling.NEAREST)
            panel.paste(crop, (x + 100, 635))
            for button in buttons:
                center = 635 + ((button["y"] + 10) * 3 - top) * 2
                text = button["label"].replace("Ouvrir ", "")
                draw.text((x + 320, center - 15), text, font=FONT, fill="white")
        panel.save(ROOT / (case + "-comparatif.png"))
        archive.write(ROOT / (case + "-comparatif.png"), case + "-comparatif.png")
        summary.append({"case": case, "label": label, "mods": report["loaded_mods"], "checks": report["checks"]})
(ROOT / "verified-matrix.json").write_text(json.dumps(summary, ensure_ascii=False, indent=2), encoding="utf-8")
print("Five actual combinations verified; ten original screenshots and five comparison panels saved.")
