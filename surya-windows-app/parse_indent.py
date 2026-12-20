import re
import json

with open("raw_ocr_output.txt", "r", encoding="utf-8") as f:
    text = f.read()

lines = text.splitlines()

# Extract lines that look like reagent/lab item names
item_keywords = [
    "ERBA", "TULIP", "AGAPPE", "WIDAL", "ALBUMIN", "BILIRUBIN", "CALCIUM",
    "CHOLESTEROL", "CREATININE", "GLUCOSE", "SGOT", "SGPT", "UREA", "URIC",
    "TRIGLYCERIDES", "TOTAL PROTEIN", "AMYLASE", "LIPASE", "PHOSPHORUS",
    "ALKALINE", "DILUENT", "LYSE", "CLEAN", "CARDS", "KIT", "KITS", "STRIPS",
    "BLOOD GROUP", "HBA1C", "CRP", "RA", "ASO", "D-DIMER", "TROPONIN",
    "THYROID", "TSH", "T3", "T4", "HIV", "HBSAG", "HCV", "SYPHILIS", "VDRL",
    "DENGUE", "MALARIA", "URINE", "CONTAINER", "NEEDLE", "SYRINGE", "VACUTAINER",
    "TUBE", "EDTA", "CLOT", "FLUORIDE", "SODIUM", "POTASSIUM", "LANCE", "SWAB",
    "COTTON", "ALCOHOL", "CUPS", "TIPS", "MICRO", "PIPETTE", "GLASS", "SLIDE"
]

clean_items = set()

for line in lines:
    line_clean = line.strip().upper()
    if len(line_clean) < 4:
        continue
    # Filter lines containing keywords
    if any(kw in line_clean for kw in item_keywords):
        # Remove numbers at start/end if unwanted
        line_clean = re.sub(r'^[0-9.\-\s]+', '', line_clean)
        line_clean = re.sub(r'[\s\-\.]+$', '', line_clean)
        if len(line_clean) >= 4:
            clean_items.add(line_clean)

sorted_items = sorted(list(clean_items))

print(f"Extracted {len(sorted_items)} unique indent items from INDENT.mp4:")
for item in sorted_items[:30]:
    print("-", item)

with open("parsed_indent_items.json", "w", encoding="utf-8") as f:
    json.dump(sorted_items, f, indent=2)

print("\nSaved to parsed_indent_items.json")
