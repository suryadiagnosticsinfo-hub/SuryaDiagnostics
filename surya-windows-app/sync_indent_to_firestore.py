import json
import urllib.request
import urllib.error

with open("master_indent_items_cleaned.json", "r", encoding="utf-8") as f:
    items = json.load(f)

print(f"Loaded {len(items)} items to upload to Cloud Firestore Indent Store...")

valid_items = []
for i, raw in enumerate(items):
    raw_str = raw.strip()
    if len(raw_str) < 4 or len(raw_str) > 60:
        continue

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

    item_id = f"INDENT_{i+1:04d}"

    valid_items.append({
        "id": item_id,
        "itemName": raw_str,
        "category": category,
        "stockCount": 10,
        "unit": "Kits/Box",
        "lastUpdated": 1795796354865
    })

print(f"Cleaned {len(valid_items)} high quality Indent Store items.")

# Save as JavaScript master array into web portal so they are instantly built-in permanently!
js_array = json.dumps(valid_items, indent=2)

js_content = f"const INDENT_MASTER_ITEMS_FROM_VIDEO = {js_array};\n"

with open("indent_master_items.js", "w", encoding="utf-8") as f:
    f.write(js_content)

print("Saved JS master array to indent_master_items.js!")

# Upload to Firestore via POST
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
        # If document exists, use PATCH
        patch_url = f"https://firestore.googleapis.com/v1/projects/suryadiagnostics-b490e/databases/(default)/documents/inventory/{item['id']}"
        req_patch = urllib.request.Request(patch_url, data=json_data, headers={'Content-Type': 'application/json'}, method='PATCH')
        try:
            with urllib.request.urlopen(req_patch) as response2:
                if response2.status in [200, 201]:
                    success_count += 1
        except Exception as e2:
            pass

print(f"\n✅ SUCCESSFULLY SYNCED {success_count} / {len(valid_items)} INDENT ITEMS TO CLOUD FIRESTORE!")
