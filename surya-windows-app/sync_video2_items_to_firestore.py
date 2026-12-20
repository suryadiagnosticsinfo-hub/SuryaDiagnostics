import json
import re
import urllib.request

with open("video_2_raw_ocr_lines.json", "r", encoding="utf-8") as f:
    lines = json.load(f)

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
    "CUTTING", "LOCKING", "CORTICAL", "MESH", "DRILL", "SUTURE", "IMPLANT", "ORTHO",
    "T3", "T4", "TSH", "THYROID", "D-DIMER", "CRP", "HBA1C", "MALARIA", "HIV", "HBSAG"
]

extracted_items = set()

for line in lines:
    clean = re.sub(r'[\r\n]+', ' ', line)
    clean = re.sub(r'[^\w\s\-\.\(\)\/]', ' ', clean)
    clean = re.sub(r'\s+', ' ', clean).strip()

    parts = re.split(r'(?<=\d)\s+(?=[A-Z])|(?<=[A-Z])\s+(?=\d{5,})', clean)

    for part in parts:
        part_upper = part.upper().strip()
        if len(part_upper) < 4:
            continue
        if any(kw in part_upper for kw in keywords):
            part_upper = re.sub(r'^(NAT|MATERIAL|REQUISITIONS|FROM|DEPT|ITEM|CODE|QTY|REQUESTED|ONHAND|PENDING|LOCATION|SEARCHING|STATUS|PRIORITY|PROD|CENTRAL|STORES|SRI|HOLISTIC|HOSPITALS)\s+', '', part_upper)
            part_upper = re.sub(r'\s+(PENDING|QTY|CODE|REAGENTS|LABORATORY|LAB|VENDOR|PACK|UOM|DATE|MRQ|UNITS)$', '', part_upper)
            if len(part_upper) >= 4 and not part_upper.startswith("01-CKE") and not part_upper.startswith("SCREENREC"):
                extracted_items.add(part_upper)

sorted_items = sorted(list(extracted_items))

print(f"Extracted {len(sorted_items)} clean items from INDENT 2.mp4 (Pages 18-33):")
for it in sorted_items[:30]:
    print(" ->", it)

# Format for Firestore
valid_items = []
for i, raw_str in enumerate(sorted_items):
    category = "General Reagents & Supplies"
    if any(k in raw_str for k in ["ERBA", "CHEM-7", "CHOLESTEROL", "CREATININE", "GLUCOSE", "UREA", "BILIRUBIN", "SGOT", "SGPT", "CALCIUM", "ALBUMIN"]):
        category = "Biochemistry (CHEM-7)"
    elif any(k in raw_str for k in ["HORIBA", "H360", "DIFFTROL", "LYSE", "DILUENT", "EOSIN", "BLOOD GROUP"]):
        category = "Hematology (Erba H360)"
    elif any(k in raw_str for k in ["ELECTROLYTE", "SENSA", "SODIUM", "POTASSIUM"]):
        category = "Electrolytes (Sensa Core)"
    elif any(k in raw_str for k in ["FINECARE", "FIA", "TROPONIN", "HBA1C", "TSH", "THYROID", "CRP", "ELECSYS"]):
        category = "Finecare FIA & Immunoassay"
    elif any(k in raw_str for k in ["SYRINGE", "NEEDLE", "VACUTAINER", "TUBE", "PAPER ROLL", "CUPS", "TIPS", "COTTON", "SWAB"]):
        category = "Consumables & Disposables"

    item_id = f"INDENT_P2_{i+1:04d}"

    valid_items.append({
        "id": item_id,
        "itemName": raw_str,
        "category": category,
        "stockCount": 10,
        "unit": "Kits/Box",
        "lastUpdated": 1795796354865
    })

# Upload to Firestore
firestore_url = "https://firestore.googleapis.com/v1/projects/suryadiagnostics-b490e/databases/(default)/documents/inventory?documentId="

success_count = 0

for item in valid_items:
    url = firestore_url + item["id"]
    payload = {
        "fields": {
            "id": {"stringValue": item["id"]},
            "itemName": {"stringValue": item["itemName"]},
            "category": {"stringValue": item["category"]},
            "stockCount": {"integerValue": str(item["stockCount"])},
            "unit": {"stringValue": item["unit"]},
            "lastUpdated": {"integerValue": str(item["lastUpdated"])}
        }
    }

    json_data = json.dumps(payload).encode('utf-8')
    req = urllib.request.Request(url, data=json_data, headers={'Content-Type': 'application/json'}, method='POST')

    try:
        with urllib.request.urlopen(req) as response:
            if response.status in [200, 201]:
                success_count += 1
    except Exception as e:
        patch_url = f"https://firestore.googleapis.com/v1/projects/suryadiagnostics-b490e/databases/(default)/documents/inventory/{item['id']}"
        req_patch = urllib.request.Request(patch_url, data=json_data, headers={'Content-Type': 'application/json'}, method='PATCH')
        try:
            with urllib.request.urlopen(req_patch) as response2:
                if response2.status in [200, 201]:
                    success_count += 1
        except Exception as e2:
            pass

print(f"\n✅ SUCCESSFULLY SYNCED {success_count} / {len(valid_items)} NEW INDENT ITEMS (PAGES 18-33) TO CLOUD FIRESTORE!")
