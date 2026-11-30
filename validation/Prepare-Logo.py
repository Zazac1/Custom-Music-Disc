"""Resize the approved CMD artwork for Mod Menu and its menu shortcuts."""
from pathlib import Path
from PIL import Image

ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / "art/logo/CustomMusicDisc-CMD-4K-square.png"
image = Image.open(SOURCE).convert("RGBA")
assert image.width == image.height and image.getchannel("A").getextrema() == (0, 255)
for size, relative in [
    (512, "icon.png"),
    (128, "assets/mp3musicdiscs/textures/gui/mod_logo.png"),
]:
    target = ROOT / "src/main/resources" / relative
    target.parent.mkdir(parents=True, exist_ok=True)
    image.resize((size, size), Image.Resampling.LANCZOS).save(target)
    print(f"{relative}: {size}x{size}, RGBA")
