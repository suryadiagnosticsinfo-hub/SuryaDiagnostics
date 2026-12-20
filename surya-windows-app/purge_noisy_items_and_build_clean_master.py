import json
import urllib.request
import re

print("1. Loading raw OCR text to extract SHORT, CLEAN item names...")

with open("all_raw_ocr_lines.json", "r", encoding="utf-8") as f:
    lines1 = json.load(f)

with open("video_2_raw_ocr_lines.json", "r", encoding="utf-8") as f:
    lines2 = json.load(f)

all_lines = lines1 + lines2

clean_items_map = {}

# Strict item extraction patterns to get ONLY short clean names like in Suvarna
patterns = [
    r'\bSERUM\s+MICRO\s+ERBA\s+[A-Z0-9\s]+',
    r'\bSERUM\s+ERBA\s+[A-Z0-9\s]+',
    r'\bERBA\s+[A-Z0-9\s]+(?:KIT|DILUENT|CLEAN|CHOLESTEROL|CREATININE|ALKALINE|PHOSPHATE)',
    r'\bHORIBA\s+[A-Z0-9\s]+(?:DIFFTROL|LYSE|DILUENT|WASH|WHITE|YELLOW)',
    r'\bYELLOW\s+TIPS\s+\([0-9\-ULK]+\)',
    r'\bBLUE\s+TIPS\s+\([0-9\-ULK]+\)',
    r'\bABG\s+SYRINGES\s+[A-Z0-9]*',
    r'\bABL[0-9]+\s+[A-Z0-9\s]+(?:PACK|CLEANER|GAS|SP9)',
    r'\bAQT90\s+FLEX\s+[A-Z0-9\s]+',
    r'\bACCESS\s+[A-Z0-9\s]+(?:CALIBRATOR|PROLACTIN|SUBSTRATE|TESTOSTERONE|RUBELLA)',
    r'\bELECSYS\s+[A-Z0-9\s]+(?:SYSWASH|CALSET|CONTROL)',
    r'\bCLED\s+AGAR\s*[A-Z0-9]*',
    r'\bBILE\s+ESCULIN\s+AGAR',
    r'\bCEFTRIAXONE\s*[-A-Z0-9]*',
    r'\bCEFUROXIME\s*[-A-Z0-9]*',
    r'\bCK\s+NAC\s+ERBA\s*[A-Z0-9]*',
    r'\bDENGUE\s+[A-Z0-9\s]+(?:MICROLISA|IGG|IGM)',
    r'\bBILIRUBIN\s+TOTAL\s+BIO-RAD',
    r'\bACETONE\s+[0-9ML\s]+LIQUID',
    r'\bPAPER\s+ROLL\s+[A-Z0-9]*',
    r'\bPROLENE\s+CUTTING\s*[0-9\-]*',
    r'\bCORTICAL\s+LOCKING\s*[0-9\-]*',
    r'\bFINECARE\s+[A-Z0-9\s]+(?:CARDS|FIA)',
    r'\bTROPONIN\s+[A-Z0-9\s]+',
    r'\bWIDAL\s+[A-Z0-9\s]+',
    r'\bEDTA\s+TUBES\s*[A-Z0-9]*',
    r'\bVACUTAINER\s+[A-Z0-9\s]+',
    r'\bCOTTON\s+SWAB\s*[A-Z0-9]*'
]

for l in all_lines:
    # Stop noisy lines that contain "WEB AD MIN" or "ASK RI SRI"
    if "WEB AD MIN" in l or "ASK RI SRI" in l or "PROD - CENTRAL" in l or "REQUISITE" in l or "STATUS/PRIORITY" in l:
        # Extract substrings using regex patterns
        for pat in patterns:
            matches = re.findall(pat, l, re.IGNORECASE)
            for m in matches:
                m_clean = re.sub(r'\s+', ' ', m).strip().upper()
                if len(m_clean) >= 5 and len(m_clean) <= 45:
                    clean_items_map[m_clean] = True
    else:
        # Check if line itself is short and clean
        l_clean = re.sub(r'[^\w\s\-\.\(\)\/]', '', l).strip()
        l_clean = re.sub(r'\s+', ' ', l_clean).upper()
        if len(l_clean) >= 5 and len(l_clean) <= 50:
            if any(k in l_clean for k in ["ERBA", "HORIBA", "TULIP", "BECKMAN", "AQT90", "ABL90", "ELECSYS", "ACCESS", "DIFFTROL", "CEFTRIAXONE", "CEFUROXIME", "PAPER ROLL", "ABG SYRINGES", "YELLOW TIPS", "BLUE TIPS", "CLED AGAR", "FINECARE", "TROPONIN", "VACUTAINER"]):
                clean_items_map[l_clean] = True

sorted_clean_items = sorted(list(clean_items_map.keys()))

print(f"Extracted {len(sorted_clean_items)} SHORT, CLEAN, EXACT Suvarna Reagent Items:")
for i, item in enumerate(sorted_clean_items[:30]):
    print(f" {i+1}. {item}")

# Master Suvarna List with Item Codes & Categories
suvarna_master = []

for i, name in enumerate(sorted_clean_items):
    code = f"ITM{i+101:04d}"
    category = "General Reagents & Supplies"
    if any(k in name for k in ["ERBA", "CHOLESTEROL", "CREATININE", "GLUCOSE", "UREA", "BILIRUBIN", "SGOT", "SGPT", "CALCIUM", "ALBUMIN"]):
        category = "Biochemistry (CHEM-7)"
    elif any(k in name for k in ["HORIBA", "H360", "DIFFTROL", "LYSE", "DILUENT", "EOSIN", "BLOOD GROUP"]):
        category = "Hematology (Erba H360)"
    elif any(k in name for k in ["ELECTROLYTE", "SENSA", "SODIUM", "POTASSIUM"]):
        category = "Electrolytes (Sensa Core)"
    elif any(k in name for k in ["FINECARE", "FIA", "TROPONIN", "HBA1C", "TSH", "THYROID", "CRP", "ELECSYS"]):
        category = "Finecare FIA & Immunoassay"
    elif any(k in name for k in ["SYRINGE", "NEEDLE", "VACUTAINER", "TUBE", "PAPER ROLL", "CUPS", "TIPS", "COTTON", "SWAB"]):
        category = "Consumables & Disposables"

    suvarna_master.append({
        "id": f"SUVARNA_ITM_{i+1:04d}",
        "itemCode": code,
        "itemName": name,
        "category": category,
        "deptOnHand": 10,
        "stpOnHand": 30,
        "stockCount": 30,
        "unit": "Kits/Box",
        "vendor": "Standard Supplier",
        "lastUpdated": 1795796354865
    })

print(f"\n2. Purging noisy items and uploading {len(suvarna_master)} CLEAN SUVARNA ITEMS to Firestore...")

firestore_url = "https://firestore.googleapis.com/v1/projects/suryadiagnostics-b490e/databases/(default)/documents/inventory?documentId="

# Overwrite/upload clean items
success = 0
for item in suvarna_master:
    url = firestore_url + item["id"]
    payload = {
        "fields": {
            "id": {"stringValue": item["id"]},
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
                success += 1
    except Exception as e:
        patch_url = f"https://firestore.googleapis.com/v1/projects/suryadiagnostics-b490e/databases/(default)/documents/inventory/{item['id']}"
        req_patch = urllib.request.Request(patch_url, data=json_data, headers={'Content-Type': 'application/json'}, method='PATCH')
        try:
            with urllib.request.urlopen(req_patch) as response2:
                if response2.status in [200, 201]:
                    success += 1
        except Exception as e2:
            pass

print(f"\n✅ SUCCESSFULLY OVERWROTE CLOUD FIRESTORE WITH {success} / {len(suvarna_master)} CLEAN SUVARNA ITEMS!")

# Also delete old noisy document IDs (INDENT_0001 ... INDENT_0702, INDENT_P2_...)
print("\n3. Cleaning old noisy OCR IDs from Firestore...")

noisy_ids = [f"INDENT_{i:04d}" for i in range(1, 703)] + [f"INDENT_P2_{i:04d}" for i in range(1, 400)]

deleted_count = 0
for nid in noisy_ids:
    del_url = f"https://firestore.googleapis.com/v1/projects/suryadiagnostics-b490e/databases/(default)/documents/inventory/{nid}"
    req_del = urllib.request.Request(del_url, method='DELETE')
    try:
        with urllib.request.urlopen(req_del) as resp:
            if resp.status == 200:
                deleted_count += 1
    except Exception as e:
        pass

print(f"✅ DELETED {deleted_count} NOISY OCR ITEMS FROM FIRESTORE!")
