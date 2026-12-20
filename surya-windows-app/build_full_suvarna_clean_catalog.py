import json
import urllib.request

# Clean Suvarna Hospital LIS Reagent Catalog Master
clean_catalog = [
    # Biochemistry (CHEM-7)
    {"itemCode": "ITM0101", "itemName": "ERBA CREATININE 2X50ML", "category": "Biochemistry (CHEM-7)", "vendor": "Erba Diagnostics", "unit": "Kits/Box", "deptOnHand": 10, "stpOnHand": 30},
    {"itemCode": "ITM0102", "itemName": "ERBA CHOLESTEROL 2X50ML", "category": "Biochemistry (CHEM-7)", "vendor": "Erba Diagnostics", "unit": "Kits/Box", "deptOnHand": 8, "stpOnHand": 25},
    {"itemCode": "ITM0103", "itemName": "ERBA ALKALINE PHOSPHATE 2X50ML", "category": "Biochemistry (CHEM-7)", "vendor": "Erba Diagnostics", "unit": "Kits/Box", "deptOnHand": 12, "stpOnHand": 40},
    {"itemCode": "ITM0104", "itemName": "ERBA UREA / URIC ACID KIT", "category": "Biochemistry (CHEM-7)", "vendor": "Erba Diagnostics", "unit": "Kits/Box", "deptOnHand": 15, "stpOnHand": 50},
    {"itemCode": "ITM0105", "itemName": "ERBA GLUCOSE GOD-PAP", "category": "Biochemistry (CHEM-7)", "vendor": "Erba Diagnostics", "unit": "Kits/Box", "deptOnHand": 20, "stpOnHand": 60},
    {"itemCode": "ITM0106", "itemName": "ERBA BILIRUBIN TOTAL & DIRECT", "category": "Biochemistry (CHEM-7)", "vendor": "Erba Diagnostics", "unit": "Kits/Box", "deptOnHand": 5, "stpOnHand": 20},
    {"itemCode": "ITM0107", "itemName": "ERBA SGOT / AST REAGENT", "category": "Biochemistry (CHEM-7)", "vendor": "Erba Diagnostics", "unit": "Kits/Box", "deptOnHand": 10, "stpOnHand": 30},
    {"itemCode": "ITM0108", "itemName": "ERBA SGPT / ALT REAGENT", "category": "Biochemistry (CHEM-7)", "vendor": "Erba Diagnostics", "unit": "Kits/Box", "deptOnHand": 10, "stpOnHand": 30},
    {"itemCode": "ITM0109", "itemName": "SERUM ERBA TX5 2X2ML", "category": "Biochemistry (CHEM-7)", "vendor": "Erba Diagnostics", "unit": "Vials", "deptOnHand": 6, "stpOnHand": 18},
    {"itemCode": "ITM0110", "itemName": "SERUM MICRO ERBA IX5 2X2ML", "category": "Biochemistry (CHEM-7)", "vendor": "Erba Diagnostics", "unit": "Vials", "deptOnHand": 6, "stpOnHand": 18},
    {"itemCode": "ITM0111", "itemName": "BIO-RAD BILIRUBIN TOTAL CONTROL", "category": "Biochemistry (CHEM-7)", "vendor": "Bio-Rad Laboratories", "unit": "Vials", "deptOnHand": 4, "stpOnHand": 12},
    {"itemCode": "ITM0112", "itemName": "BECKMAN COULTER CREATININE OSR6178", "category": "Biochemistry (CHEM-7)", "vendor": "Beckman Coulter", "unit": "Kits/Box", "deptOnHand": 3, "stpOnHand": 10},

    # Hematology (Erba H360 / Horiba)
    {"itemCode": "ITM0201", "itemName": "ERBA H360 DILUENT 20L", "category": "Hematology (Erba H360)", "vendor": "Erba Diagnostics", "unit": "Can (20L)", "deptOnHand": 2, "stpOnHand": 8},
    {"itemCode": "ITM0202", "itemName": "ERBA H360 LYSE 500ML", "category": "Hematology (Erba H360)", "vendor": "Erba Diagnostics", "unit": "Bottles", "deptOnHand": 3, "stpOnHand": 12},
    {"itemCode": "ITM0203", "itemName": "ERBA H360 CLEAN 500ML", "category": "Hematology (Erba H360)", "vendor": "Erba Diagnostics", "unit": "Bottles", "deptOnHand": 4, "stpOnHand": 15},
    {"itemCode": "ITM0204", "itemName": "HORIBA DIFFTROL-L CONTROL", "category": "Hematology (Erba H360)", "vendor": "Horiba India Ltd", "unit": "Vials", "deptOnHand": 5, "stpOnHand": 15},
    {"itemCode": "ITM0205", "itemName": "HORIBA DIFFTROL-N CONTROL", "category": "Hematology (Erba H360)", "vendor": "Horiba India Ltd", "unit": "Vials", "deptOnHand": 5, "stpOnHand": 15},
    {"itemCode": "ITM0206", "itemName": "HORIBA WASH SOLUTION 400ML", "category": "Hematology (Erba H360)", "vendor": "Horiba India Ltd", "unit": "Bottles", "deptOnHand": 4, "stpOnHand": 10},
    {"itemCode": "ITM0207", "itemName": "TULIP BLOOD GROUPING REAGENT A+B+D", "category": "Hematology (Erba H360)", "vendor": "Tulip Diagnostics", "unit": "Kits/Box", "deptOnHand": 8, "stpOnHand": 25},
    {"itemCode": "ITM0208", "itemName": "EOSIN STAIN LIQUID 500ML", "category": "Hematology (Erba H360)", "vendor": "Local Chemicals", "unit": "Bottles", "deptOnHand": 3, "stpOnHand": 10},

    # Electrolytes & ABG
    {"itemCode": "ITM0301", "itemName": "SENSA CORE ELECTROLYTE REAGENT PACK", "category": "Electrolytes (Sensa Core)", "vendor": "Sensa Core Ltd", "unit": "Packs", "deptOnHand": 3, "stpOnHand": 9},
    {"itemCode": "ITM0302", "itemName": "SENSA CORE SODIUM/POTASSIUM CALIBRATOR", "category": "Electrolytes (Sensa Core)", "vendor": "Sensa Core Ltd", "unit": "Packs", "deptOnHand": 2, "stpOnHand": 6},
    {"itemCode": "ITM0303", "itemName": "ABL90 REAGENT PACK SP9", "category": "Electrolytes (Sensa Core)", "vendor": "Radiometer Medical", "unit": "Packs", "deptOnHand": 2, "stpOnHand": 5},
    {"itemCode": "ITM0304", "itemName": "ABL800 GAS PACK", "category": "Electrolytes (Sensa Core)", "vendor": "Radiometer Medical", "unit": "Packs", "deptOnHand": 1, "stpOnHand": 4},
    {"itemCode": "ITM0305", "itemName": "ABG SYRINGES 2ML (HEP ARIN)", "category": "Electrolytes (Sensa Core)", "vendor": "Radiometer Medical", "unit": "Box (100)", "deptOnHand": 5, "stpOnHand": 20},

    # Finecare FIA & Immunoassay
    {"itemCode": "ITM0401", "itemName": "FINECARE HBA1C TEST CARDS (25)", "category": "Finecare FIA & Immunoassay", "vendor": "Wondfo / Finecare", "unit": "Box (25)", "deptOnHand": 4, "stpOnHand": 15},
    {"itemCode": "ITM0402", "itemName": "FINECARE TSH THYROID TEST CARDS (25)", "category": "Finecare FIA & Immunoassay", "vendor": "Wondfo / Finecare", "unit": "Box (25)", "deptOnHand": 6, "stpOnHand": 18},
    {"itemCode": "ITM0403", "itemName": "FINECARE T3 & T4 TEST CARDS (25)", "category": "Finecare FIA & Immunoassay", "vendor": "Wondfo / Finecare", "unit": "Box (25)", "deptOnHand": 5, "stpOnHand": 15},
    {"itemCode": "ITM0404", "itemName": "FINECARE TROPONIN I TEST CARDS (25)", "category": "Finecare FIA & Immunoassay", "vendor": "Wondfo / Finecare", "unit": "Box (25)", "deptOnHand": 3, "stpOnHand": 10},
    {"itemCode": "ITM0405", "itemName": "FINECARE D-DIMER TEST CARDS (25)", "category": "Finecare FIA & Immunoassay", "vendor": "Wondfo / Finecare", "unit": "Box (25)", "deptOnHand": 3, "stpOnHand": 8},
    {"itemCode": "ITM0406", "itemName": "FINECARE CRP QUANTITATIVE CARDS (25)", "category": "Finecare FIA & Immunoassay", "vendor": "Wondfo / Finecare", "unit": "Box (25)", "deptOnHand": 5, "stpOnHand": 15},
    {"itemCode": "ITM0407", "itemName": "ELECSYS SYSWASH 500ML", "category": "Finecare FIA & Immunoassay", "vendor": "Roche Diagnostics", "unit": "Bottles", "deptOnHand": 2, "stpOnHand": 6},
    {"itemCode": "ITM0408", "itemName": "AQT90 FLEX TROPONIN ASSAY", "category": "Finecare FIA & Immunoassay", "vendor": "Radiometer Medical", "unit": "Kits/Box", "deptOnHand": 2, "stpOnHand": 5},

    # Consumables & Disposables
    {"itemCode": "ITM0501", "itemName": "YELLOW TIPS (20-200UL) 1000/PACK", "category": "Consumables & Disposables", "vendor": "Span / Local", "unit": "Pack (1000)", "deptOnHand": 10, "stpOnHand": 30},
    {"itemCode": "ITM0502", "itemName": "BLUE TIPS (200-1000UL) 500/PACK", "category": "Consumables & Disposables", "vendor": "Span / Local", "unit": "Pack (500)", "deptOnHand": 8, "stpOnHand": 25},
    {"itemCode": "ITM0503", "itemName": "VACUTAINER EDTA TUBES 2ML (PURPLE)", "category": "Consumables & Disposables", "vendor": "BD Vacutainer", "unit": "Box (100)", "deptOnHand": 15, "stpOnHand": 50},
    {"itemCode": "ITM0504", "itemName": "VACUTAINER CLOT ACTIVATOR TUBES 4ML (RED)", "category": "Consumables & Disposables", "vendor": "BD Vacutainer", "unit": "Box (100)", "deptOnHand": 20, "stpOnHand": 60},
    {"itemCode": "ITM0505", "itemName": "VACUTAINER FLUORIDE TUBES 2ML (GREY)", "category": "Consumables & Disposables", "vendor": "BD Vacutainer", "unit": "Box (100)", "deptOnHand": 10, "stpOnHand": 35},
    {"itemCode": "ITM0506", "itemName": "SYRINGES 3ML WITH NEEDLE 23G", "category": "Consumables & Disposables", "vendor": "Dispo Van", "unit": "Box (100)", "deptOnHand": 25, "stpOnHand": 80},
    {"itemCode": "ITM0507", "itemName": "SYRINGES 5ML WITH NEEDLE 22G", "category": "Consumables & Disposables", "vendor": "Dispo Van", "unit": "Box (100)", "deptOnHand": 20, "stpOnHand": 70},
    {"itemCode": "ITM0508", "itemName": "PAPER ROLL THERMAL (ABL90 / H360)", "category": "Consumables & Disposables", "vendor": "Standard Paper", "unit": "Rolls", "deptOnHand": 12, "stpOnHand": 40},
    {"itemCode": "ITM0509", "itemName": "ALCOHOL SWABS PREP PADS (200)", "category": "Consumables & Disposables", "vendor": "Local Medical", "unit": "Box (200)", "deptOnHand": 10, "stpOnHand": 30},
    {"itemCode": "ITM0510", "itemName": "COTTON ROLLS ABSORBENT 500G", "category": "Consumables & Disposables", "vendor": "Local Medical", "unit": "Rolls", "deptOnHand": 5, "stpOnHand": 15},

    # Serology & Rapid Tests
    {"itemCode": "ITM0601", "itemName": "TULIP DENGUE MICROLISA TEST KIT (96)", "category": "General Reagents & Supplies", "vendor": "Tulip Diagnostics", "unit": "Kits/Box", "deptOnHand": 3, "stpOnHand": 10},
    {"itemCode": "ITM0602", "itemName": "WIDAL SLIDE TEST KIT 4X5ML", "category": "General Reagents & Supplies", "vendor": "Tulip Diagnostics", "unit": "Kits/Box", "deptOnHand": 5, "stpOnHand": 15},
    {"itemCode": "ITM0603", "itemName": "RA / RF LATEX TEST KIT 50T", "category": "General Reagents & Supplies", "vendor": "Tulip Diagnostics", "unit": "Kits/Box", "deptOnHand": 4, "stpOnHand": 12},
    {"itemCode": "ITM0604", "itemName": "ASO LATEX TEST KIT 50T", "category": "General Reagents & Supplies", "vendor": "Tulip Diagnostics", "unit": "Kits/Box", "deptOnHand": 4, "stpOnHand": 12},
    {"itemCode": "ITM0605", "itemName": "CLED AGAR POWDER 500G", "category": "General Reagents & Supplies", "vendor": "HiMedia", "unit": "Bottles", "deptOnHand": 2, "stpOnHand": 6},
    {"itemCode": "ITM0606", "itemName": "BILE ESCULIN AGAR M972", "category": "General Reagents & Supplies", "vendor": "HiMedia", "unit": "Bottles", "deptOnHand": 2, "stpOnHand": 5},
    {"itemCode": "ITM0607", "itemName": "CEFTRIAXONE ANTIBIOTIC DISCS", "category": "General Reagents & Supplies", "vendor": "HiMedia", "unit": "Vials", "deptOnHand": 5, "stpOnHand": 15},
    {"itemCode": "ITM0608", "itemName": "CEFUROXIME ANTIBIOTIC DISCS", "category": "General Reagents & Supplies", "vendor": "HiMedia", "unit": "Vials", "deptOnHand": 5, "stpOnHand": 15},
    {"itemCode": "ITM0609", "itemName": "ACETONE 400ML LIQUID 3M", "category": "General Reagents & Supplies", "vendor": "3M India", "unit": "Bottles", "deptOnHand": 3, "stpOnHand": 10},
    {"itemCode": "ITM0610", "itemName": "PROLENE CUTTING SUTURES 3-0", "category": "General Reagents & Supplies", "vendor": "Ethicon India", "unit": "Box (12)", "deptOnHand": 4, "stpOnHand": 12}
]

print(f"Uploading {len(clean_catalog)} CLEAN, EXACT SUVARNA LIS MASTER ITEMS to Cloud Firestore...")

firestore_url = "https://firestore.googleapis.com/v1/projects/suryadiagnostics-b490e/databases/(default)/documents/inventory?documentId="

success_count = 0

for idx, item in enumerate(clean_catalog):
    doc_id = f"SUVARNA_{item['itemCode']}"
    url = firestore_url + doc_id
    payload = {
        "fields": {
            "id": {"stringValue": doc_id},
            "itemCode": {"stringValue": item["itemCode"]},
            "itemName": {"stringValue": item["itemName"]},
            "category": {"stringValue": item["category"]},
            "deptOnHand": {"integerValue": str(item["deptOnHand"])},
            "stpOnHand": {"integerValue": str(item["stpOnHand"])},
            "stockCount": {"integerValue": str(item["stpOnHand"])},
            "unit": {"stringValue": item["unit"]},
            "vendor": {"stringValue": item["vendor"]},
            "lastUpdated": {"integerValue": str(1795796354865)}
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

print(f"✅ SUCCESSFULLY SYNCED {success_count} / {len(clean_catalog)} CLEAN SUVARNA ITEMS TO FIRESTORE!")

# Save as JS master array in web portal
js_code = f"const SUVARNA_CLEAN_MASTER_ITEMS = {json.dumps(clean_catalog, indent=2)};\n"
with open("C:/Users/mhnci/AndroidStudioProjects/SuryaDiagnostics/doctor-web-portal/public/suvarna_items_master.js", "w", encoding="utf-8") as f:
    f.write(js_code)

print("Saved JS master array to suvarna_items_master.js!")
