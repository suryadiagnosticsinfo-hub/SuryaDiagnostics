import json

with open("all_raw_ocr_lines.json", "r", encoding="utf-8") as f:
    lines = json.load(f)

for i, l in enumerate(lines):
    print(f"[{i+1}] {l}")
