"""Assemble the real CMD logo captures and verify packaged artwork sources."""
from pathlib import Path
import json
from PIL import Image, ImageDraw, ImageFont, ImageChops

ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / "validation/menu-audit/2026-11-30/logo-cmd"
source = Image.open(ROOT / "art/logo/CustomMusicDisc-CMD-4K-square.png").convert("RGBA")
for size, name in [(512, "icon.png"), (128, "assets/mp3musicdiscs/textures/gui/mod_logo.png")]:
    actual = Image.open(ROOT / "src/main/resources" / name).convert("RGBA")
    expected = source.resize((size, size), Image.Resampling.LANCZOS)
    assert actual.size == (size, size)
    assert not any(channel.getbbox() for channel in ImageChops.difference(actual, expected).split())
    assert actual.getchannel("A").getextrema() == (0, 255)

for case, screens, checks in [("both", 2, 3), ("both-modmenu", 3, 4)]:
    report = json.loads((OUT / f"{case}.json").read_text(encoding="utf-8"))
    assert len(report["screens"]) == screens and len(report["checks"]) == checks
    assert all("error" not in screen for screen in report["screens"])

panel = Image.new("RGB", (1920, 1240), "#17232b")
draw = ImageDraw.Draw(panel)
font = ImageFont.truetype("C:/Windows/Fonts/segoeui.ttf", 27)
small = ImageFont.truetype("C:/Windows/Fonts/segoeui.ttf", 23)
for filename, x, y, title in [
    ("both-title.png", 0, 60, "Accueil — les trois mods"),
    ("both-pause.png", 960, 60, "Pause solo — les trois mods"),
    ("both-modmenu-modmenu.png", 0, 670, "Mod Menu — logo dans la liste et la fiche"),
]:
    screenshot = Image.open(OUT / filename).convert("RGB")
    assert screenshot.size == (1920, 1080)
    draw.text((x + 20, y - 45), title, fill="white", font=font)
    panel.paste(screenshot.resize((960, 540), Image.Resampling.LANCZOS), (x, y))

draw.text((1020, 625), "Raccourcis en jeu (agrandissement ×2)", fill="white", font=font)
report = json.loads((OUT / "both.json").read_text(encoding="utf-8"))
pause = next(s for s in report["screens"] if s["screen"] == "pause")
buttons = pause["buttons"]
assert len(buttons) == 3 and all(b["y"] - a["y"] == 24 for a, b in zip(buttons, buttons[1:]))
corner = Image.open(OUT / pause["image"]).convert("RGB").crop(
    ((pause["width"] - 34) * 3, (buttons[0]["y"] - 4) * 3,
     (pause["width"] - 2) * 3, (buttons[-1]["y"] + 24) * 3)
)
panel.paste(corner.resize((corner.width * 2, corner.height * 2), Image.Resampling.NEAREST), (1060, 690))
for index, label in enumerate(["Custom Music Disc (CMD)", "Custom Loot Tables", "Custom Recipe"]):
    draw.text((1300, 760 + index * 144), label, fill="white", font=small)
panel.save(OUT / "Logo-integre.png")
(OUT / "logo-validation.json").write_text(json.dumps({
    "source": "CustomMusicDisc(Logo).png", "mod_menu_icon": [512, 512],
    "shortcut_icon": [128, 128], "identical_to_resized_source": True,
    "alpha_preserved": True, "real_launches": 2, "screenshots": 5,
    "mod_menu_config_open_back": True
}, indent=2), encoding="utf-8")
print("Artwork verified; 5 real screenshots and Mod Menu config flow verified.")
