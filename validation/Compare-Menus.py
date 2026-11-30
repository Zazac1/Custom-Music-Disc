"""Inspect real Minecraft captures and arrange matched views for visual review."""
import json
from pathlib import Path
from PIL import Image, ImageDraw, ImageFont, ImageStat

ROOT = Path(__file__).resolve().parent / 'menu-audit' / '2026-11-29'
FONT = ImageFont.truetype('C:/Windows/Fonts/arial.ttf', 20)
SMALL = ImageFont.truetype('C:/Windows/Fonts/arial.ttf', 15)
BEFORE = ROOT / 'before'
AFTER = ROOT / 'after'
OUT = ROOT / 'comparisons'
OUT.mkdir(parents=True, exist_ok=True)

records = json.loads((BEFORE / 'manifest.json').read_text(encoding='utf-8'))
errors = [r for r in records if 'error' in r]
if errors:
    raise RuntimeError(errors)

for row in records:
    path = BEFORE / (row['name'] + '.png')
    with Image.open(path) as im:
        im.load()
        assert im.size == (1920, 1080), (path, im.size)
        assert max(ImageStat.Stat(im.convert('RGB')).stddev) > 8, path

for group, title in [('cr', 'Custom Recipe'), ('clt', 'Custom Loot Tables'), ('mp3', 'Custom Music Disc - before')]:
    paths = sorted(BEFORE.glob(group + '-*.png'))
    width, height = 480, 300
    sheet = Image.new('RGB', (width * 4, 42 + height * ((len(paths) + 3) // 4)), '#172029')
    draw = ImageDraw.Draw(sheet)
    draw.text((12, 10), f'{title} - {len(paths)} real screens', font=FONT, fill='white')
    for i, path in enumerate(paths):
        x, y = (i % 4) * width, 42 + (i // 4) * height
        with Image.open(path) as im:
            sheet.paste(im.resize((480, 270), Image.Resampling.LANCZOS), (x, y))
        draw.text((x + 6, y + 274), path.stem, font=SMALL, fill='white')
    sheet.save(OUT / (group + '-overview.png'))

pairs = {
    '01-home': ['cr-01-config', 'clt-01-home', 'mp3-01-home'],
    '02-library': ['cr-03-custom-recipes', 'clt-03-library', 'mp3-02-library'],
    '03-library-selected': ['cr-19-library-selected', 'clt-04-library-selected', 'mp3-03-library-selected'],
    '04-editor': ['cr-04-recipe-builder', 'clt-06-edit-table', 'mp3-06-disc-editor'],
    '05-form': ['cr-10-rename-custom-item', 'clt-11-entry-editor', 'mp3-09-loot-placement'],
    '06-confirmation': ['cr-18-save-changes', 'clt-22-save-changes', 'mp3-10-save-confirmation'],
}
for name, stems in pairs.items():
    sheet = Image.new('RGB', (1280, 3 * 752), '#172029')
    draw = ImageDraw.Draw(sheet)
    for i, stem in enumerate(stems):
        y = i * 752
        draw.text((12, y + 5), stem, font=FONT, fill='white')
        with Image.open(BEFORE / (stem + '.png')) as im:
            sheet.paste(im.resize((1280, 720), Image.Resampling.LANCZOS), (0, y + 32))
    sheet.save(OUT / (name + '-before.png'))

if (AFTER / 'manifest.json').exists():
    after = json.loads((AFTER / 'manifest.json').read_text(encoding='utf-8'))
    assert not any('error' in r for r in after), after
    sheet = Image.new('RGB', (1920, 42 + 300 * ((len(after) + 3) // 4)), '#172029')
    draw = ImageDraw.Draw(sheet)
    draw.text((12, 10), 'Custom Music Disc - after', font=FONT, fill='white')
    for i, row in enumerate(after):
        x, y = (i % 4) * 480, 42 + (i // 4) * 300
        with Image.open(AFTER / (row['name'] + '.png')) as im:
            assert im.size == (1920, 1080), im.size
            sheet.paste(im.resize((480, 270), Image.Resampling.LANCZOS), (x, y))
        draw.text((x + 6, y + 274), row['name'], font=SMALL, fill='white')
    sheet.save(OUT / 'mp3-after-overview.png')
    for row in after:
        stem = row['name']
        if not (BEFORE / (stem + '.png')).exists():
            continue
        sheet = Image.new('RGB', (1920, 572), '#172029')
        draw = ImageDraw.Draw(sheet)
        for i, (folder, title) in enumerate([(BEFORE, 'Before'), (AFTER, 'After')]):
            draw.text((i * 960 + 12, 5), title + ' - ' + stem, font=FONT, fill='white')
            with Image.open(folder / (stem + '.png')) as im:
                sheet.paste(im.resize((960, 540), Image.Resampling.LANCZOS), (i * 960, 32))
        sheet.save(OUT / (stem + '-before-after.png'))

print(f'Validated {len(records)} source captures; comparison sheets: {OUT}')
