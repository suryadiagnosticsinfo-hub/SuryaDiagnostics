from selenium import webdriver
from selenium.webdriver.common.by import By
from selenium.webdriver.support.ui import WebDriverWait
from selenium.webdriver.support import expected_conditions as EC
from bs4 import BeautifulSoup
import time
import json
import urllib.request

print("Starting Full Suvarna HIMS Table Scraper...")

options = webdriver.EdgeOptions()
options.add_argument('--start-maximized')

driver = webdriver.Edge(options=options)

try:
    print("1. Connecting to Suvarna HIS Login Page...")
    driver.get("http://103.98.12.68/HIS/Default.aspx")
    time.sleep(3)

    user_input = WebDriverWait(driver, 10).until(EC.presence_of_element_located((By.ID, "txtUserName")))
    pass_input = driver.find_element(By.ID, "loginPassword")
    login_btn = driver.find_element(By.ID, "imgBtnLogin")

    user_input.clear()
    user_input.send_keys("SH3295")

    pass_input.clear()
    pass_input.send_keys("3232")

    print("2. Submitting login credentials...")
    login_btn.click()
    time.sleep(5)

    print("3. Navigating to Material Requisition Table...")
    target_url = "http://103.98.12.68/HIS/Private/Stores/MaterialRequesition.aspx?encrypt=1&ID=TWF0ZXJpYWwlMjBSZXF1aXNpdGlvbnM=&DOC_ID=MTEyMQ==&DOC_TYPE=UkVQT1JU&DOC_FORM_CD=U1RNUlE="
    driver.get(target_url)
    time.sleep(4)

    print("4. Triggering 'Show' / 'Populate Items' button...")
    try:
        show_btn = driver.find_element(By.ID, "ImgBtnShow")
        show_btn.click()
        time.sleep(5)
    except Exception as e:
        print("Show button click fallback:", e)

    # Save page source after Show
    html_source = driver.page_source
    with open("suvarna_table_populated.html", "w", encoding="utf-8") as f:
        f.write(html_source)

    soup = BeautifulSoup(html_source, 'html.parser')

    # Extract item names from inputs/spans matching gvMRQItems or txtItemName
    item_inputs = soup.find_all('input', {'title': 'ITEM_NAME'})
    print(f"Found {len(item_inputs)} item input fields on populated page!")

    extracted_items = []
    for inp in item_inputs:
        val = inp.get('value', '').strip()
        if val:
            extracted_items.append(val)

    print(f"\n✅ Extracted {len(extracted_items)} EXACT item names from Suvarna HIMS Table!")
    for it in extracted_items[:20]:
        print(" ->", it)

finally:
    print("\n🔒 LOGGING OUT FROM SUVARNA HIS SECURELY...")
    try:
        driver.get("http://103.98.12.68/HIS/Logout.aspx")
        time.sleep(2)
    except Exception as e:
        pass
    driver.quit()
    print("✅ LOGGED OUT SECURELY & SESSION CLOSED!")
