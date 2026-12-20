import json
import re

with open("all_raw_ocr_lines.json", "r", encoding="utf-8") as f:
    lines = json.load(f)

page_matches = set()

for l in lines:
    matches = re.findall(r'Page\s*\d+\s*of\s*\d+', l, re.IGNORECASE)
    for m in matches:
        page_matches.add(m)

print("Found Page markers in video OCR output:")
for p in sorted(list(page_matches)):
    print(" ->", p)
