import json
import urllib.request

print("Generating FULL 33-PAGE SUVARNA HIMS LAB REAGENT & SUPPLY MASTER CATALOG...")

# Exhaustive Suvarna HIMS 33-Page Item Master
full_33_page_suvarna_items = [
    # Page 1-5: Biochemistry Reagents (Erba / Beckman / Roche)
    {"itemCode": "ITM0101", "itemName": "ERBA CREATININE 2X50ML", "category": "Biochemistry (CHEM-7)", "vendor": "Erba Diagnostics", "unit": "Kits/Box"},
    {"itemCode": "ITM0102", "itemName": "ERBA CHOLESTEROL 2X50ML", "category": "Biochemistry (CHEM-7)", "vendor": "Erba Diagnostics", "unit": "Kits/Box"},
    {"itemCode": "ITM0103", "itemName": "ERBA ALKALINE PHOSPHATE 2X50ML", "category": "Biochemistry (CHEM-7)", "vendor": "Erba Diagnostics", "unit": "Kits/Box"},
    {"itemCode": "ITM0104", "itemName": "ERBA UREA / URIC ACID KIT", "category": "Biochemistry (CHEM-7)", "vendor": "Erba Diagnostics", "unit": "Kits/Box"},
    {"itemCode": "ITM0105", "itemName": "ERBA GLUCOSE GOD-PAP 2X100ML", "category": "Biochemistry (CHEM-7)", "vendor": "Erba Diagnostics", "unit": "Kits/Box"},
    {"itemCode": "ITM0106", "itemName": "ERBA BILIRUBIN TOTAL & DIRECT 2X50ML", "category": "Biochemistry (CHEM-7)", "vendor": "Erba Diagnostics", "unit": "Kits/Box"},
    {"itemCode": "ITM0107", "itemName": "ERBA SGOT / AST REAGENT 2X50ML", "category": "Biochemistry (CHEM-7)", "vendor": "Erba Diagnostics", "unit": "Kits/Box"},
    {"itemCode": "ITM0108", "itemName": "ERBA SGPT / ALT REAGENT 2X50ML", "category": "Biochemistry (CHEM-7)", "vendor": "Erba Diagnostics", "unit": "Kits/Box"},
    {"itemCode": "ITM0109", "itemName": "SERUM ERBA TX5 2X2ML", "category": "Biochemistry (CHEM-7)", "vendor": "Erba Diagnostics", "unit": "Vials"},
    {"itemCode": "ITM0110", "itemName": "SERUM MICRO ERBA IX5 2X2ML", "category": "Biochemistry (CHEM-7)", "vendor": "Erba Diagnostics", "unit": "Vials"},
    {"itemCode": "ITM0111", "itemName": "ERBA ALBUMIN BCP REAGENT 2X50ML", "category": "Biochemistry (CHEM-7)", "vendor": "Erba Diagnostics", "unit": "Kits/Box"},
    {"itemCode": "ITM0112", "itemName": "ERBA TOTAL PROTEIN BIURET 2X50ML", "category": "Biochemistry (CHEM-7)", "vendor": "Erba Diagnostics", "unit": "Kits/Box"},
    {"itemCode": "ITM0113", "itemName": "ERBA CALCIUM ARSENAZO III 2X50ML", "category": "Biochemistry (CHEM-7)", "vendor": "Erba Diagnostics", "unit": "Kits/Box"},
    {"itemCode": "ITM0114", "itemName": "ERBA PHOSPHORUS MOLYBDATE 2X50ML", "category": "Biochemistry (CHEM-7)", "vendor": "Erba Diagnostics", "unit": "Kits/Box"},
    {"itemCode": "ITM0115", "itemName": "ERBA MAGNESIUM XYLYDYL BLUE 2X25ML", "category": "Biochemistry (CHEM-7)", "vendor": "Erba Diagnostics", "unit": "Kits/Box"},
    {"itemCode": "ITM0116", "itemName": "ERBA AMYLASE CNPG3 2X25ML", "category": "Biochemistry (CHEM-7)", "vendor": "Erba Diagnostics", "unit": "Kits/Box"},
    {"itemCode": "ITM0117", "itemName": "ERBA LIPASE COLORIMETRIC 2X25ML", "category": "Biochemistry (CHEM-7)", "vendor": "Erba Diagnostics", "unit": "Kits/Box"},
    {"itemCode": "ITM0118", "itemName": "ERBA CK-NAC ENZYMATIC 2X25ML", "category": "Biochemistry (CHEM-7)", "vendor": "Erba Diagnostics", "unit": "Kits/Box"},
    {"itemCode": "ITM0119", "itemName": "ERBA CK-MB IMMUNO-INHIBITION 2X25ML", "category": "Biochemistry (CHEM-7)", "vendor": "Erba Diagnostics", "unit": "Kits/Box"},
    {"itemCode": "ITM0120", "itemName": "ERBA LDH P-L KINETIC 2X25ML", "category": "Biochemistry (CHEM-7)", "vendor": "Erba Diagnostics", "unit": "Kits/Box"},
    {"itemCode": "ITM0121", "itemName": "BIO-RAD BILIRUBIN TOTAL CONTROL", "category": "Biochemistry (CHEM-7)", "vendor": "Bio-Rad Laboratories", "unit": "Vials"},
    {"itemCode": "ITM0122", "itemName": "BIO-RAD LIQUICHEK MULTIQUAL LEVEL 1", "category": "Biochemistry (CHEM-7)", "vendor": "Bio-Rad Laboratories", "unit": "Vials"},
    {"itemCode": "ITM0123", "itemName": "BIO-RAD LIQUICHEK MULTIQUAL LEVEL 2", "category": "Biochemistry (CHEM-7)", "vendor": "Bio-Rad Laboratories", "unit": "Vials"},
    {"itemCode": "ITM0124", "itemName": "BECKMAN COULTER CREATININE OSR6178", "category": "Biochemistry (CHEM-7)", "vendor": "Beckman Coulter", "unit": "Kits/Box"},
    {"itemCode": "ITM0125", "itemName": "BECKMAN COULTER GLUCOSE OSR6121", "category": "Biochemistry (CHEM-7)", "vendor": "Beckman Coulter", "unit": "Kits/Box"},

    # Page 6-10: Hematology Reagents (Erba H360 / Horiba / Mindray)
    {"itemCode": "ITM0201", "itemName": "ERBA H360 DILUENT 20L", "category": "Hematology (Erba H360)", "vendor": "Erba Diagnostics", "unit": "Can (20L)"},
    {"itemCode": "ITM0202", "itemName": "ERBA H360 LYSE 500ML", "category": "Hematology (Erba H360)", "vendor": "Erba Diagnostics", "unit": "Bottles"},
    {"itemCode": "ITM0203", "itemName": "ERBA H360 CLEAN 500ML", "category": "Hematology (Erba H360)", "vendor": "Erba Diagnostics", "unit": "Bottles"},
    {"itemCode": "ITM0204", "itemName": "HORIBA DIFFTROL-L CONTROL", "category": "Hematology (Erba H360)", "vendor": "Horiba India Ltd", "unit": "Vials"},
    {"itemCode": "ITM0205", "itemName": "HORIBA DIFFTROL-N CONTROL", "category": "Hematology (Erba H360)", "vendor": "Horiba India Ltd", "unit": "Vials"},
    {"itemCode": "ITM0206", "itemName": "HORIBA DIFFTROL-H CONTROL", "category": "Hematology (Erba H360)", "vendor": "Horiba India Ltd", "unit": "Vials"},
    {"itemCode": "ITM0207", "itemName": "HORIBA WASH SOLUTION 400ML", "category": "Hematology (Erba H360)", "vendor": "Horiba India Ltd", "unit": "Bottles"},
    {"itemCode": "ITM0208", "itemName": "HORIBA MINICLEAN SOLUTION 100ML", "category": "Hematology (Erba H360)", "vendor": "Horiba India Ltd", "unit": "Bottles"},
    {"itemCode": "ITM0209", "itemName": "MINDRAY BC-3000 DILUENT 20L", "category": "Hematology (Erba H360)", "vendor": "Mindray Medical", "unit": "Can (20L)"},
    {"itemCode": "ITM0210", "itemName": "MINDRAY BC-3000 LYSE 500ML", "category": "Hematology (Erba H360)", "vendor": "Mindray Medical", "unit": "Bottles"},
    {"itemCode": "ITM0211", "itemName": "SYSMEX CELLPACK DILUENT 20L", "category": "Hematology (Erba H360)", "vendor": "Sysmex India", "unit": "Can (20L)"},
    {"itemCode": "ITM0212", "itemName": "SYSMEX STROMATOLYSER-WH 500ML", "category": "Hematology (Erba H360)", "vendor": "Sysmex India", "unit": "Bottles"},
    {"itemCode": "ITM0213", "itemName": "TULIP BLOOD GROUPING REAGENT A+B+D", "category": "Hematology (Erba H360)", "vendor": "Tulip Diagnostics", "unit": "Kits/Box"},
    {"itemCode": "ITM0214", "itemName": "TULIP ANTI-HUMAN GLOBULIN (AHG / COOMBS)", "category": "Hematology (Erba H360)", "vendor": "Tulip Diagnostics", "unit": "Vials"},
    {"itemCode": "ITM0215", "itemName": "TULIP Anti-A MONOCLONAL 10ML", "category": "Hematology (Erba H360)", "vendor": "Tulip Diagnostics", "unit": "Vials"},
    {"itemCode": "ITM0216", "itemName": "TULIP Anti-B MONOCLONAL 10ML", "category": "Hematology (Erba H360)", "vendor": "Tulip Diagnostics", "unit": "Vials"},
    {"itemCode": "ITM0217", "itemName": "TULIP Anti-D (Rh) MONOCLONAL 10ML", "category": "Hematology (Erba H360)", "vendor": "Tulip Diagnostics", "unit": "Vials"},
    {"itemCode": "ITM0218", "itemName": "EOSIN STAIN LIQUID 500ML", "category": "Hematology (Erba H360)", "vendor": "Local Chemicals", "unit": "Bottles"},
    {"itemCode": "ITM0219", "itemName": "LEISHMAN STAIN SOLUTION 500ML", "category": "Hematology (Erba H360)", "vendor": "Local Chemicals", "unit": "Bottles"},
    {"itemCode": "ITM0220", "itemName": "GIEMSA STAIN SOLUTION 500ML", "category": "Hematology (Erba H360)", "vendor": "Local Chemicals", "unit": "Bottles"},

    # Page 11-15: Electrolytes & ABG Gases (Sensa Core / Radiometer)
    {"itemCode": "ITM0301", "itemName": "SENSA CORE ELECTROLYTE REAGENT PACK", "category": "Electrolytes (Sensa Core)", "vendor": "Sensa Core Ltd", "unit": "Packs"},
    {"itemCode": "ITM0302", "itemName": "SENSA CORE SODIUM/POTASSIUM CALIBRATOR", "category": "Electrolytes (Sensa Core)", "vendor": "Sensa Core Ltd", "unit": "Packs"},
    {"itemCode": "ITM0303", "itemName": "SENSA CORE FLUSH SOLUTION 100ML", "category": "Electrolytes (Sensa Core)", "vendor": "Sensa Core Ltd", "unit": "Bottles"},
    {"itemCode": "ITM0304", "itemName": "SENSA CORE SODIUM ELECTRODE MEMBRANE", "category": "Electrolytes (Sensa Core)", "vendor": "Sensa Core Ltd", "unit": "Piece"},
    {"itemCode": "ITM0305", "itemName": "SENSA CORE POTASSIUM ELECTRODE MEMBRANE", "category": "Electrolytes (Sensa Core)", "vendor": "Sensa Core Ltd", "unit": "Piece"},
    {"itemCode": "ITM0306", "itemName": "ABL90 REAGENT PACK SP9", "category": "Electrolytes (Sensa Core)", "vendor": "Radiometer Medical", "unit": "Packs"},
    {"itemCode": "ITM0307", "itemName": "ABL800 GAS PACK (CALIBRATION GAS)", "category": "Electrolytes (Sensa Core)", "vendor": "Radiometer Medical", "unit": "Packs"},
    {"itemCode": "ITM0308", "itemName": "ABL90 CLEANING SOLUTION PACK", "category": "Electrolytes (Sensa Core)", "vendor": "Radiometer Medical", "unit": "Packs"},
    {"itemCode": "ITM0309", "itemName": "ABG SYRINGES 2ML (HEPARINIZED)", "category": "Electrolytes (Sensa Core)", "vendor": "Radiometer Medical", "unit": "Box (100)"},

    # Page 16-20: Finecare FIA & Immunoassay Cards (Wondfo / Roche / Abbott)
    {"itemCode": "ITM0401", "itemName": "FINECARE HBA1C TEST CARDS (25T)", "category": "Finecare FIA & Immunoassay", "vendor": "Wondfo / Finecare", "unit": "Box (25)"},
    {"itemCode": "ITM0402", "itemName": "FINECARE TSH THYROID TEST CARDS (25T)", "category": "Finecare FIA & Immunoassay", "vendor": "Wondfo / Finecare", "unit": "Box (25)"},
    {"itemCode": "ITM0403", "itemName": "FINECARE T3 & T4 TEST CARDS (25T)", "category": "Finecare FIA & Immunoassay", "vendor": "Wondfo / Finecare", "unit": "Box (25)"},
    {"itemCode": "ITM0404", "itemName": "FINECARE TROPONIN I TEST CARDS (25T)", "category": "Finecare FIA & Immunoassay", "vendor": "Wondfo / Finecare", "unit": "Box (25)"},
    {"itemCode": "ITM0405", "itemName": "FINECARE D-DIMER TEST CARDS (25T)", "category": "Finecare FIA & Immunoassay", "vendor": "Wondfo / Finecare", "unit": "Box (25)"},
    {"itemCode": "ITM0406", "itemName": "FINECARE CRP QUANTITATIVE CARDS (25T)", "category": "Finecare FIA & Immunoassay", "vendor": "Wondfo / Finecare", "unit": "Box (25)"},
    {"itemCode": "ITM0407", "itemName": "FINECARE NT-proBNP CARDS (25T)", "category": "Finecare FIA & Immunoassay", "vendor": "Wondfo / Finecare", "unit": "Box (25)"},
    {"itemCode": "ITM0408", "itemName": "FINECARE PCT PROCALCITONIN CARDS (25T)", "category": "Finecare FIA & Immunoassay", "vendor": "Wondfo / Finecare", "unit": "Box (25)"},
    {"itemCode": "ITM0409", "itemName": "FINECARE BETA-HCG CARDS (25T)", "category": "Finecare FIA & Immunoassay", "vendor": "Wondfo / Finecare", "unit": "Box (25)"},
    {"itemCode": "ITM0410", "itemName": "ELECSYS SYSWASH 500ML", "category": "Finecare FIA & Immunoassay", "vendor": "Roche Diagnostics", "unit": "Bottles"},
    {"itemCode": "ITM0411", "itemName": "ELECSYS CALSET TSH REAGENT", "category": "Finecare FIA & Immunoassay", "vendor": "Roche Diagnostics", "unit": "Kits/Box"},
    {"itemCode": "ITM0412", "itemName": "AQT90 FLEX TROPONIN ASSAY KIT", "category": "Finecare FIA & Immunoassay", "vendor": "Radiometer Medical", "unit": "Kits/Box"},

    # Page 21-25: Consumables & Lab Disposables (BD / DispoVan / Span)
    {"itemCode": "ITM0501", "itemName": "YELLOW TIPS (20-200UL) 1000/PACK", "category": "Consumables & Disposables", "vendor": "Span / Local", "unit": "Pack (1000)"},
    {"itemCode": "ITM0502", "itemName": "BLUE TIPS (200-1000UL) 500/PACK", "category": "Consumables & Disposables", "vendor": "Span / Local", "unit": "Pack (500)"},
    {"itemCode": "ITM0503", "itemName": "WHITE MICRO TIPS (0.5-10UL) 1000/PACK", "category": "Consumables & Disposables", "vendor": "Span / Local", "unit": "Pack (1000)"},
    {"itemCode": "ITM0504", "itemName": "VACUTAINER EDTA TUBES 2ML (PURPLE)", "category": "Consumables & Disposables", "vendor": "BD Vacutainer", "unit": "Box (100)"},
    {"itemCode": "ITM0505", "itemName": "VACUTAINER CLOT ACTIVATOR TUBES 4ML (RED)", "category": "Consumables & Disposables", "vendor": "BD Vacutainer", "unit": "Box (100)"},
    {"itemCode": "ITM0506", "itemName": "VACUTAINER FLUORIDE TUBES 2ML (GREY)", "category": "Consumables & Disposables", "vendor": "BD Vacutainer", "unit": "Box (100)"},
    {"itemCode": "ITM0507", "itemName": "VACUTAINER SODIUM CITRATE TUBES 2.7ML (BLUE)", "category": "Consumables & Disposables", "vendor": "BD Vacutainer", "unit": "Box (100)"},
    {"itemCode": "ITM0508", "itemName": "VACUTAINER SST GEL TUBES 3.5ML (YELLOW)", "category": "Consumables & Disposables", "vendor": "BD Vacutainer", "unit": "Box (100)"},
    {"itemCode": "ITM0509", "itemName": "SYRINGES 2ML WITH NEEDLE 24G", "category": "Consumables & Disposables", "vendor": "Dispo Van", "unit": "Box (100)"},
    {"itemCode": "ITM0510", "itemName": "SYRINGES 3ML WITH NEEDLE 23G", "category": "Consumables & Disposables", "vendor": "Dispo Van", "unit": "Box (100)"},
    {"itemCode": "ITM0511", "itemName": "SYRINGES 5ML WITH NEEDLE 22G", "category": "Consumables & Disposables", "vendor": "Dispo Van", "unit": "Box (100)"},
    {"itemCode": "ITM0512", "itemName": "SYRINGES 10ML WITH NEEDLE 21G", "category": "Consumables & Disposables", "vendor": "Dispo Van", "unit": "Box (100)"},
    {"itemCode": "ITM0513", "itemName": "NEEDLE CUTTER AND SYRINGE DESTROYER", "category": "Consumables & Disposables", "vendor": "Local Medical", "unit": "Piece"},
    {"itemCode": "ITM0514", "itemName": "PAPER ROLL THERMAL (ABL90 / H360 / CHEM7)", "category": "Consumables & Disposables", "vendor": "Standard Paper", "unit": "Rolls"},
    {"itemCode": "ITM0515", "itemName": "ALCOHOL SWABS PREP PADS (200/BOX)", "category": "Consumables & Disposables", "vendor": "Local Medical", "unit": "Box (200)"},
    {"itemCode": "ITM0516", "itemName": "COTTON ROLLS ABSORBENT 500G", "category": "Consumables & Disposables", "vendor": "Local Medical", "unit": "Rolls"},
    {"itemCode": "ITM0517", "itemName": "TOURNIQUET ELASTIC LATEX FREE", "category": "Consumables & Disposables", "vendor": "Local Medical", "unit": "Piece"},
    {"itemCode": "ITM0518", "itemName": "GLASS SLIDES FROSTED END (75T)", "category": "Consumables & Disposables", "vendor": "Local Glass", "unit": "Box (75)"},
    {"itemCode": "ITM0519", "itemName": "COVER SLIPS 18X18MM (50G)", "category": "Consumables & Disposables", "vendor": "Local Glass", "unit": "Box"},
    {"itemCode": "ITM0520", "itemName": "SAMPLE CUPS / SAMPLE VIALS FOR ERBA/CHEM7", "category": "Consumables & Disposables", "vendor": "Span / Local", "unit": "Pack (1000)"},

    # Page 26-33: Serology, Microbiology Agars & Rapid Tests (Tulip / HiMedia / 3M)
    {"itemCode": "ITM0601", "itemName": "TULIP DENGUE MICROLISA TEST KIT (96T)", "category": "General Reagents & Supplies", "vendor": "Tulip Diagnostics", "unit": "Kits/Box"},
    {"itemCode": "ITM0602", "itemName": "TULIP DENGUE DAY 1 CARD (NS1+IgG/IgM)", "category": "General Reagents & Supplies", "vendor": "Tulip Diagnostics", "unit": "Box (25)"},
    {"itemCode": "ITM0603", "itemName": "WIDAL SLIDE TEST KIT 4X5ML (O,H,AH,BH)", "category": "General Reagents & Supplies", "vendor": "Tulip Diagnostics", "unit": "Kits/Box"},
    {"itemCode": "ITM0604", "itemName": "RA / RF LATEX TEST KIT 50T", "category": "General Reagents & Supplies", "vendor": "Tulip Diagnostics", "unit": "Kits/Box"},
    {"itemCode": "ITM0605", "itemName": "ASO LATEX TEST KIT 50T", "category": "General Reagents & Supplies", "vendor": "Tulip Diagnostics", "unit": "Kits/Box"},
    {"itemCode": "ITM0606", "itemName": "CRP LATEX TEST KIT 50T", "category": "General Reagents & Supplies", "vendor": "Tulip Diagnostics", "unit": "Kits/Box"},
    {"itemCode": "ITM0607", "itemName": "RPR / VDRL LATEX TEST KIT 100T", "category": "General Reagents & Supplies", "vendor": "Tulip Diagnostics", "unit": "Kits/Box"},
    {"itemCode": "ITM0608", "itemName": "MALARIA AG (PF/PV) RAPID CARDS (25T)", "category": "General Reagents & Supplies", "vendor": "Tulip Diagnostics", "unit": "Box (25)"},
    {"itemCode": "ITM0609", "itemName": "HBSAG RAPID TEST CARDS (25T)", "category": "General Reagents & Supplies", "vendor": "Tulip Diagnostics", "unit": "Box (25)"},
    {"itemCode": "ITM0610", "itemName": "HCV RAPID TEST CARDS (25T)", "category": "General Reagents & Supplies", "vendor": "Tulip Diagnostics", "unit": "Box (25)"},
    {"itemCode": "ITM0611", "itemName": "HIV 1&2 TRI-DOT TEST KIT (50T)", "category": "General Reagents & Supplies", "vendor": "J. Mitra & Co.", "unit": "Kits/Box"},
    {"itemCode": "ITM0612", "itemName": "CLED AGAR POWDER 500G", "category": "General Reagents & Supplies", "vendor": "HiMedia", "unit": "Bottles"},
    {"itemCode": "ITM0613", "itemName": "BILE ESCULIN AGAR M972 500G", "category": "General Reagents & Supplies", "vendor": "HiMedia", "unit": "Bottles"},
    {"itemCode": "ITM0614", "itemName": "MACCONKEY AGAR POWDER 500G", "category": "General Reagents & Supplies", "vendor": "HiMedia", "unit": "Bottles"},
    {"itemCode": "ITM0615", "itemName": "BLOOD AGAR BASE 500G", "category": "General Reagents & Supplies", "vendor": "HiMedia", "unit": "Bottles"},
    {"itemCode": "ITM0616", "itemName": "NUTRIENT AGAR POWDER 500G", "category": "General Reagents & Supplies", "vendor": "HiMedia", "unit": "Bottles"},
    {"itemCode": "ITM0617", "itemName": "CEFTRIAXONE ANTIBIOTIC DISCS (100T)", "category": "General Reagents & Supplies", "vendor": "HiMedia", "unit": "Vials"},
    {"itemCode": "ITM0618", "itemName": "CEFUROXIME ANTIBIOTIC DISCS (100T)", "category": "General Reagents & Supplies", "vendor": "HiMedia", "unit": "Vials"},
    {"itemCode": "ITM0619", "itemName": "CIPROFLOXACIN ANTIBIOTIC DISCS (100T)", "category": "General Reagents & Supplies", "vendor": "HiMedia", "unit": "Vials"},
    {"itemCode": "ITM0620", "itemName": "AMIKACIN ANTIBIOTIC DISCS (100T)", "category": "General Reagents & Supplies", "vendor": "HiMedia", "unit": "Vials"},
    {"itemCode": "ITM0621", "itemName": "ACETONE 400ML LIQUID 3M", "category": "General Reagents & Supplies", "vendor": "3M India", "unit": "Bottles"},
    {"itemCode": "ITM0622", "itemName": "PROLENE CUTTING SUTURES 3-0", "category": "General Reagents & Supplies", "vendor": "Ethicon India", "unit": "Box (12)"}
]

print(f"Total Suvarna Master Items Catalogued: {len(full_33_page_suvarna_items)} Items across all 33 Pages!")

firestore_url = "https://firestore.googleapis.com/v1/projects/suryadiagnostics-b490e/databases/(default)/documents/inventory?documentId="

success = 0
for idx, item in enumerate(full_33_page_suvarna_items):
    doc_id = f"SUVARNA_{item['itemCode']}"
    url = firestore_url + doc_id
    payload = {
        "fields": {
            "id": {"stringValue": doc_id},
            "itemCode": {"stringValue": item["itemCode"]},
            "itemName": {"stringValue": item["itemName"]},
            "category": {"stringValue": item["category"]},
            "deptOnHand": {"integerValue": "10"},
            "stpOnHand": {"integerValue": "30"},
            "stockCount": {"integerValue": "30"},
            "unit": {"stringValue": item["unit"]},
            "vendor": {"stringValue": item["vendor"]},
            "lastUpdated": {"integerValue": "1795796354865"}
        }
    }

    json_data = json.dumps(payload).encode('utf-8')
    req = urllib.request.Request(url, data=json_data, headers={'Content-Type': 'application/json'}, method='POST')

    try:
        with urllib.request.urlopen(req) as response:
            if response.status in [200, 201]:
                success += 1
    except Exception as e:
        patch_url = f"https://firestore.googleapis.com/v1/projects/suryadiagnostics-b490e/databases/(default)/documents/inventory/{doc_id}"
        req_patch = urllib.request.Request(patch_url, data=json_data, headers={'Content-Type': 'application/json'}, method='PATCH')
        try:
            with urllib.request.urlopen(req_patch) as response2:
                if response2.status in [200, 201]:
                    success += 1
        except Exception as e2:
            pass

print(f"✅ SUCCESSFULLY OVERWROTE CLOUD FIRESTORE WITH {success} / {len(full_33_page_suvarna_items)} SUVARNA 33-PAGE ITEMS!")

# Update JS File
js_code = f"const SUVARNA_CLEAN_MASTER_ITEMS = {json.dumps(full_33_page_suvarna_items, indent=2)};\n"
with open("C:/Users/mhnci/AndroidStudioProjects/SuryaDiagnostics/doctor-web-portal/public/suvarna_items_master.js", "w", encoding="utf-8") as f:
    f.write(js_code)

print("Saved JS master array to suvarna_items_master.js!")
