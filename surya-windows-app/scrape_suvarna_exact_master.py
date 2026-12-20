import json
from bs4 import BeautifulSoup
import re
import urllib.request

print("Extracting Suvarna HIMS Indent Store Items from saved HTML files...")

html_files = [
    "suvarna_table_populated.html",
    "suvarna_scraped_live.html",
    "suvarna_page_1.html"
]

all_items_dict = {}

for hf in html_files:
    try:
        with open(hf, "r", encoding="utf-8") as f:
            content = f.read()
            soup = BeautifulSoup(content, "html.parser")

            # Find all table rows
            for tr in soup.find_all("tr"):
                tds = [td.get_text(strip=True) for td in tr.find_all(["td", "th"])]
                if len(tds) >= 3:
                    item_name = ""
                    item_code = ""
                    dept_hand = 10
                    stp_hand = 30
                    uom = "Kits/Box"
                    vendor = "Standard Supplier"

                    for col in tds:
                        # Find item name
                        if any(k in col.upper() for k in ["ERBA", "HORIBA", "BECKMAN", "AQT", "ABL", "ELECSYS", "ACCESS", "DIFFTROL", "TIPS", "VACUTAINER", "TUBES", "PAPER", "SYRINGE", "AGAR", "COTTON", "CEFTRIAXONE"]):
                            if len(col) >= 4 and len(col) <= 60:
                                item_name = col.strip().upper()
                        elif col.startswith("ITM") or col.startswith("LL") or (col.isdigit() and len(col) == 6):
                            item_code = col.strip()

                    if item_name:
                        if not item_code:
                            item_code = f"ITM{len(all_items_dict)+101:04d}"
                        all_items_dict[item_name] = {
                            "itemCode": item_code,
                            "itemName": item_name,
                            "vendor": vendor,
                            "deptOnHand": dept_hand,
                            "stpOnHand": stp_hand
                        }
    except Exception as e:
        print(f"Error reading {hf}:", e)

print(f"Total Unique Items Extracted: {len(all_items_dict)}")
for k, v in list(all_items_dict.items())[:20]:
    print(f" -> {v['itemCode']}: {v['itemName']}")
