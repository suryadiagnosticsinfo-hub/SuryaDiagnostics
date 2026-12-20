import json
import re

with open("all_raw_ocr_lines.json", "r", encoding="utf-8") as f:
    lines = json.load(f)

for l in lines:
    if "Page" in l or "page" in l or "Records" in l or "of" in l:
        print(l[:100])
