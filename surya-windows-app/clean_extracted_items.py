import json
import re

with open("all_raw_ocr_lines.json", "r", encoding="utf-8") as f:
    lines = json.load(f)

# Master keywords for lab & hospital inventory
keywords = [
    "ERBA", "HORIBA", "TULIP", "BECKMAN", "COULTER", "RADIOMETER", "ROCHE",
    "BIO-RAD", "ABBOTT", "MEDTRONIC", "ETHICON", "BARD", "BIOMERIEUX", "FINECARE",
    "AQT90", "ABL90", "ABL800", "ELECSYS", "ACCESS", "DIFFTROL", "CLED AGAR",
    "BILE ESCULIN", "CEFTRIAXONE", "CEFUROXIME", "PAPER ROLL", "ABG SYRINGES",
    "REAGENT", "CLEANER", "DILUENT", "LYSE", "CARDS", "SOLUTION", "SAMPLE CUPS",
    "SUBSTRATE", "TESTOSTERONE", "PROLACTIN", "RUBELLA", "IGG", "IGM", "WIDAL",
    "CREATININE", "CHOLESTEROL", "ALKALINE", "PHOSPHATE", "BILIRUBIN", "TROPONIN",
    "ACETONE", "DENGUE", "MICROLISA", "URINE", "CONTAINER", "NEEDLE", "SYRINGE",
    "VACUTAINER", "TUBE", "EDTA", "CLOT", "FLUORIDE", "SODIUM", "POTASSIUM", "LANCE",
    "SWAB", "COTTON", "ALCOHOL", "CUPS", "TIPS", "MICRO", "PIPETTE", "GLASS", "SLIDE",
    "CUTTING", "LOCKING", "CORTICAL", "MESH", "DRILL", "SUTURE", "IMPLANT", "ORTHO"
]

extracted_items = set()

for line in lines:
    # Clean text
    clean = re.sub(r'[\r\n]+', ' ', line)
    clean = re.sub(r'[^\w\s\-\.\(\)\/]', ' ', clean) # keep alphanumeric, parens, hyphens
    clean = re.sub(r'\s+', ' ', clean).strip()

    # Split long combined OCR lines by spaces or numbers
    parts = re.split(r'(?<=\d)\s+(?=[A-Z])|(?<=[A-Z])\s+(?=\d{5,})', clean)

    for part in parts:
        part_upper = part.upper().strip()
        if len(part_upper) < 4:
            continue

        # Check if part contains lab keywords
        if any(kw in part_upper for kw in keywords):
            # Clean unwanted prefixes/suffixes
            part_upper = re.sub(r'^(NAT|MATERIAL|REQUISITIONS|FROM|DEPT|ITEM|CODE|QTY|REQUESTED|ONHAND|PENDING|LOCATION|SEARCHING|STATUS|PRIORITY|PROD|CENTRAL|STORES|SRI|HOLISTIC|HOSPITALS)\s+', '', part_upper)
            part_upper = re.sub(r'\s+(PENDING|QTY|CODE|REAGENTS|LABORATORY|LAB|VENDOR|PACK|UOM|DATE|MRQ|UNITS)$', '', part_upper)

            if len(part_upper) >= 4 and not part_upper.startswith("01-CKE") and not part_upper.startswith("SCREENREC"):
                extracted_items.add(part_upper)

sorted_items = sorted(list(extracted_items))

print(f"Extracted {len(sorted_items)} clean master indent items!")
print("\nTop 40 Extracted Lab/Hospital Indent Items:")
for i, item in enumerate(sorted_items[:40]):
    print(f"{i+1}. {item}")

with open("master_indent_items_cleaned.json", "w", encoding="utf-8") as f:
    json.dump(sorted_items, f, indent=2)

print("\nSaved to master_indent_items_cleaned.json")
