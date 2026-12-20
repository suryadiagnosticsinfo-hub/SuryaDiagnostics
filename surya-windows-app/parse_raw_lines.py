import json

with open("all_raw_ocr_lines.json", "r", encoding="utf-8") as f:
    lines = json.load(f)

print(f"Total raw lines: {len(lines)}")

# Exclude obvious non-item UI headers
skip_headers = [
    "Material Requisitions", "Status/Priority", "From Dept", "Item Code",
    "Qty Requested", "Dept On Hand", "STP OnHand", "Pending Qty",
    "Location", "Searching", "SRI HOUST", "HOSPITALS", "Req By Stock"
]

items = []

for line in lines:
    clean = line.strip()
    if any(h.lower() in clean.lower() for h in skip_headers):
        continue
    if len(clean) > 3:
        items.append(clean)

print(f"\nFiltered {len(items)} potential indent items:")
for i, item in enumerate(items):
    print(f"{i+1}. {item}")

with open("final_indent_master_items.json", "w", encoding="utf-8") as f:
    json.dump(items, f, indent=2)

print("\nSaved final list to final_indent_master_items.json")
