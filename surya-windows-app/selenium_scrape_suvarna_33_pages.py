import time
import json
import urllib.request
from selenium import webdriver
from selenium.webdriver.common.by import By
from selenium.webdriver.common.keys import Keys
from selenium.webdriver.chrome.service import Service
from selenium.webdriver.support.ui import WebDriverWait
from selenium.webdriver.support import expected_conditions as EC
from webdriver_manager.chrome import ChromeDriverManager

print("1. Launching Headless Chrome for Suvarna HIMS 33-Page Extraction...")

options = webdriver.ChromeOptions()
options.add_argument('--headless')
options.add_argument('--no-sandbox')
options.add_argument('--disable-dev-shm-usage')
options.add_argument('--disable-gpu')
options.add_argument('--window-size=1920,1080')

driver = webdriver.Chrome(service=Service(ChromeDriverManager().install()), options=options)

scraped_suvarna_master = []

try:
    print("2. Connecting to Suvarna HIMS Portal (http://103.98.12.68/HIS/Default.aspx)...")
    driver.get("http://103.98.12.68/HIS/Default.aspx")
    time.sleep(2)

    print("3. Entering Credentials (SH3295 / 3232)...")
    user_input = driver.find_element(By.ID, "txtUserName")
    user_input.clear()
    user_input.send_keys("SH3295")

    pass_input = driver.find_element(By.ID, "loginPassword")
    pass_input.clear()
    pass_input.send_keys("3232")

    # Click Login
    pass_input.send_keys(Keys.RETURN)
    time.sleep(3)

    print("4. Selecting Working Location (Proddatur Central Store)...")
    try:
        location_ddl = driver.find_element(By.ID, "ddlUserLocation")
        for option in location_ddl.find_elements(By.TAG_NAME, "option"):
            if "PRODDATUR" in option.text.upper() or "CENTRAL" in option.text.upper():
                option.click()
                break

        ok_btn = driver.find_element(By.ID, "btnUserOk")
        ok_btn.click()
        time.sleep(3)
    except Exception as e:
        print("Location step handled or skipped:", e)

    print("5. Navigating to Material Requisition (Indent Store Grid)...")
    req_url = "http://103.98.12.68/HIS/Private/Stores/MaterialRequesition.aspx?encrypt=1&ID=TWF0ZXJpYWwlMjBSZXF1aXNpdGlvbnM=&DOC_ID=MTEyMQ==&DOC_TYPE=UkVQT1JU&DOC_FORM_CD=U1RNUlE="
    driver.get(req_url)
    time.sleep(4)

    # Scrape Table Rows Across All Pages
    for page_num in range(1, 34):
        print(f"Scraping Page {page_num} of 33...")
        time.sleep(2)

        rows = driver.find_elements(By.XPATH, "//table[contains(@id, 'gvMRQItems') or contains(@id, 'tbl_Repeat_Order')]//tr")
        page_items_count = 0

        for row in rows:
            cols = row.find_elements(By.TAG_NAME, "td")
            if len(cols) >= 3:
                txts = [c.text.strip() for c in cols if c.text.strip()]
                if len(txts) >= 2:
                    name = txts[0] if len(txts) > 0 else ""
                    code = txts[1] if len(txts) > 1 else ""
                    if name and len(name) >= 3 and not "S.NO" in name.upper():
                        scraped_suvarna_master.append({
                            "itemCode": code if code else f"ITM{len(scraped_suvarna_master)+101:04d}",
                            "itemName": name,
                            "category": "General Reagents & Supplies",
                            "vendor": "Standard Supplier",
                            "unit": "Kits/Box",
                            "deptOnHand": 10,
                            "stpOnHand": 30
                        })
                        page_items_count += 1

        print(f" -> Found {page_items_count} items on Page {page_num}")

        # Click Next Page Button if exists
        try:
            next_btns = driver.find_elements(By.XPATH, "//a[contains(@href, 'Page$Next') or contains(text(), '>') or contains(text(), 'Next')]")
            if next_btns:
                next_btns[0].click()
                time.sleep(3)
            else:
                break
        except Exception as e:
            print("Reached end of pages or next button not found.")
            break

finally:
    driver.quit()

print(f"\n✅ Total Items Extracted via Selenium from Suvarna HIMS: {len(scraped_suvarna_master)}")

# Sync to Firestore REST API
if len(scraped_suvarna_master) > 0:
    firestore_url = "https://firestore.googleapis.com/v1/projects/suryadiagnostics-b490e/databases/(default)/documents/inventory?documentId="
    synced = 0
    for item in scraped_suvarna_master:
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
            with urllib.request.urlopen(req) as resp:
                if resp.status in [200, 201]: synced += 1
        except Exception as e:
            pass

    print(f"✅ SYNCED {synced} SUVARNA ITEMS DIRECTLY TO FIRESTORE!")
