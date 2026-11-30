"""Rank only explicit Minecraft/loader labels in the supplied Custom Recipe export."""
import argparse
import collections
import csv
import hashlib
import io
import json
from pathlib import Path
import re

parser = argparse.ArgumentParser()
parser.add_argument("csv", type=Path)
parser.add_argument("--output", type=Path, required=True)
args = parser.parse_args()
raw = args.csv.read_bytes()
totals = collections.defaultdict(lambda: {"downloads": 0, "playtime_seconds": 0})
excluded_downloads = excluded_rows = total_downloads = 0
for row in csv.DictReader(io.StringIO(raw.decode("utf-8-sig"))):
    downloads = int(row["Downloads"])
    total_downloads += downloads
    label = row["Project version"]
    match = re.fullmatch(r"[^-]+-(\d[^()]*)-\((Fabric|Forge|NeoForge)\)", label)
    if not match:
        excluded_downloads += downloads
        excluded_rows += 1
        continue
    target = (match[1], match[2])
    totals[target]["downloads"] += downloads
    totals[target]["playtime_seconds"] += int(row["Playtime (seconds)"])
ranking = sorted(
    ({"minecraft": version, "loader": loader, **values}
     for (version, loader), values in totals.items()),
    key=lambda row: (-row["downloads"], row["minecraft"], row["loader"]),
)
assert sum(row["downloads"] for row in ranking) + excluded_downloads == total_downloads
result = {
    "source": "Custom Recipe analytics export supplied by the project owner",
    "period": {"from": "2026-05-03", "to": "2026-11-30"},
    "csv_sha256": hashlib.sha256(raw).hexdigest(),
    "method": "Sum Downloads across mod releases and Loader rows using the explicit Minecraft and loader in Project version. Loader=Unknown still counts when that version label is explicit. Opaque version IDs are excluded. These are downloads, not unique users or an estimate of Custom Music Disc demand.",
    "total_downloads": total_downloads,
    "excluded_opaque_version_downloads": excluded_downloads,
    "excluded_opaque_version_rows": excluded_rows,
    "ranking": ranking,
    "first_batch": [
        {"minecraft": "1.21.11", "loader": "Fabric"},
        {"minecraft": "26.2", "loader": "Fabric"},
    ],
    "scope": "First two additional Fabric targets, from Custom Music Disc 1.1.2 / fabric/26.3 at 2f4e908. Other loader ports remain separate work.",
}
args.output.parent.mkdir(parents=True, exist_ok=True)
args.output.write_text(json.dumps(result, indent=2) + "\n", encoding="utf-8")
print(json.dumps(result, indent=2))
