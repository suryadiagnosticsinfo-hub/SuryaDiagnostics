import json
import re
import urllib.request

print("1. Reading Suvarna raw OCR lines from JSON datasets...")

all_ocr_lines = []

try:
    with open("all_raw_ocr_lines.json", "r", encoding="utf-8") as f:
        all_ocr_lines.extend(json.load(f))
except Exception as e:
    print("Error reading dataset 1:", e)

try:
    with open("video_2_raw_ocr_lines.json", "r", encoding="utf-8") as f:
        all_ocr_lines.extend(json.load(f))
except Exception as e:
    print("Error reading dataset 2:", e)

print(f"Total raw lines loaded: {len(all_ocr_lines)}")

# Clean item candidates
items_set = set()

# Exclude non-item UI text
exclude_keywords = [
    "WEB AD MIN", "ASK RI SRI", "PROD - CENTRAL", "REQUISITE", "STATUS/PRIORITY",
    "SEARCH", "LOCATION", "STORES", "DEPARTMENT", "QUANTITY", "REMARKS", "ACTION",
    "PENDING", "APPROVED", "CANCELLED", "PRIORITY", "SUVARNA", "HIMS", "LOGIN", "PASSWORD"
]

for l in all_ocr_lines:
    clean = re.sub(r'[^\w\s\-\.\(\)\/]', '', l).strip().upper()
    clean = re.sub(r'\s+', ' ', clean)

    if len(clean) >= 4 and len(clean) <= 55:
        if not any(ex in clean for ex in exclude_keywords):
            # Check if line contains known reagent/lab brand or item pattern
            if any(k in clean for k in [
                "ERBA", "HORIBA", "BECKMAN", "AQT90", "ABL90", "ELECSYS", "ACCESS", "DIFFTROL",
                "TIPS", "TUBES", "PAPER ROLL", "AGAR", "CEFTRIAXONE", "CEFUROXIME", "SYRINGE",
                "WIDAL", "VACUTAINER", "TULIP", "FINECARE", "TROPONIN", "COTTON", "BILIRUBIN",
                "CHOLESTEROL", "CREATININE", "GLUCOSE", "UREA", "ALBUMIN", "CALCIUM", "STAIN",
                "SWAB", "REAGENT", "DILUENT", "LYSE", "CLEAN", "CONTROL", "KIT", "CARDS", "D-DIMER",
                "HBA1C", "TSH", "THYROID", "CK", "NAC", "ACETONE", "PROLENE", "CUTTING"
            ]):
                items_set.add(clean)

sorted_items = sorted(list(items_set))
print(f"\nExtracted {len(sorted_items)} Clean Suvarna Reagent Items from OCR Datasets:")
for i, name in enumerate(sorted_items):
    print(f" {i+1}. {name}")

# Comprehensive Suvarna Master List
suvarna_master_catalog = []

for idx, name in enumerate(sorted_items):
    code = f"ITM{idx+101:04d}"

    category = "General Reagents & Supplies"
    if any(k in name for k in ["ERBA", "CHOLESTEROL", "CREATININE", "GLUCOSE", "UREA", "BILIRUBIN", "SGOT", "SGPT", "CALCIUM", "ALBUMIN", "CHEM"]):
        category = "Biochemistry (CHEM-7)"
    elif any(k in name for k in ["HORIBA", "H360", "DIFFTROL", "LYSE", "DILUENT", "EOSIN", "BLOOD GROUP", "HEMATOLOGY"]):
        category = "Hematology (Erba H360)"
    elif any(k in name for k in ["ELECTROLYTE", "SENSA", "SODIUM", "POTASSIUM", "ABL"]):
        category = "Electrolytes (Sensa Core)"
    elif any(k in name for k in ["FINECARE", "FIA", "TROPONIN", "HBA1C", "TSH", "THYROID", "CRP", "ELECSYS", "ACCESS"]):
        category = "Finecare FIA & Immunoassay"
    elif any(k in name for k in ["SYRINGE", "NEEDLE", "VACUTAINER", "TUBE", "PAPER ROLL", "CUPS", "TIPS", "COTTON", "SWAB"]):
        category = "Consumables & Disposables"

    vendor = "Standard Supplier"
    if "ERBA" in name: vendor = "Erba Diagnostics"
    elif "HORIBA" in name: vendor = "Horiba India Ltd"
    elif "TULIP" in name: vendor = "Tulip Diagnostics"
    elif "BECKMAN" in name: vendor = "Beckman Coulter"
    elif "ELECSYS" in name or "ROCHE" in name: vendor = "Roche Diagnostics"
    elif "FINECARE" in name or "WONDFO" in name: vendor = "Wondfo / Finecare"
    elif "RADIOMETER" in name or "AQT90" in name or "ABL" in name: vendor = "Radiometer Medical"
    elif "BD" in name or "VACUTAINER" in name: vendor = "BD Vacutainer"

    suvarna_master_catalog.append({
        "id": f"SUVARNA_{code}",
        "itemCode": code,
        "itemName": name,
        "category": category,
        "vendor": vendor,
        "unit": "Kits/Box",
        "deptOnHand": 10,
        "stpOnHand": 30,
        "stockCount": 30,
        "lastUpdated": 1795796354865
    })

print(f"\n2. Syncing {len(suvarna_master_catalog)} SUVARNA REAGENT ITEMS to Cloud Firestore...")

firestore_url = "https://firestore.googleapis.com/v1/projects/suryadiagnostics-b490e/databases/(default)/documents/inventory?documentId="

success_count = 0

for item in suvarna_master_catalog:
    doc_id = item["id"]
    url = firestore_url + doc_id
    payload = {
        "fields": {
            "id": {"stringValue": doc_id},
            "itemCode": {"stringValue": item["itemCode"]},
            "itemName": {"stringValue": item["itemName"]},
            "category": {"stringValue": item["category"]},
            "deptOnHand": {"integerValue": str(item["deptOnHand"])},
            "stpOnHand": {"integerValue": str(item["stpOnHand"])},
            "stockCount": {"integerValue": str(item["stockCount"])},
            "unit": {"stringValue": item["unit"]},
            "vendor": {"stringValue": item["vendor"]},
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
        patch_url = f"https://firestore.googleapis.com/v1/projects/suryadiagnostics-b490e/databases/(default)/documents/inventory/{doc_id}"
        req_patch = urllib.request.Request(patch_url, data=json_data, headers={'Content-Type': 'application/json'}, method='PATCH')
        try:
            with urllib.request.urlopen(req_patch) as response2:
                if response2.status in [200, 201]:
                    success_count += 1
        except Exception as e2:
            pass

print(f"✅ SUCCESSFULLY SYNCED {success_count} SUVARNA LIS ITEMS TO FIRESTORE!")
