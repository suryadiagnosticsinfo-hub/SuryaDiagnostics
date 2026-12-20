from selenium import webdriver
from selenium.webdriver.common.by import By
from selenium.webdriver.support.ui import WebDriverWait
from selenium.webdriver.support import expected_conditions as EC
import time
import json
import urllib.request

print("Starting Suvarna HIMS Scraper...")

# Setup Headless Browser
options = webdriver.EdgeOptions()
options.add_argument('--headless')
options.add_argument('--disable-gpu')
options.add_argument('--no-sandbox')

driver = webdriver.Edge(options=options)

try:
    print("Connecting to Suvarna HIS Login Page...")
    driver.get("http://103.98.12.68/HIS/Default.aspx")
    time.sleep(2)

    # Fill User ID & Password
    user_input = driver.find_element(By.ID, "txtUserName")
    pass_input = driver.find_element(By.ID, "loginPassword")
    login_btn = driver.find_element(By.ID, "imgBtnLogin")

    user_input.clear()
    user_input.send_keys("SH3295")

    pass_input.clear()
    pass_input.send_keys("3232")

    print("Submitting login form...")
    login_btn.click()
    time.sleep(4)

    print("Current URL after login:", driver.current_url)

    # Access Material Requisition page
    target_url = "http://103.98.12.68/HIS/Private/Stores/MaterialRequesition.aspx?encrypt=1&ID=TWF0ZXJpYWwlMjBSZXF1aXNpdGlvbnM=&DOC_ID=MTEyMQ==&DOC_TYPE=UkVQT1JU&DOC_FORM_CD=U1RNUlE="
    print("Navigating to Material Requisition Table...")
    driver.get(target_url)
    time.sleep(5)

    # Save page source
    page_source = driver.page_source
    with open("suvarna_selenium_page.html", "w", encoding="utf-8") as f:
        f.write(page_source)

    print("Saved page source to suvarna_selenium_page.html")

    # Extract all rows from table
    rows = driver.find_elements(By.TAG_NAME, "tr")
    print(f"Found {len(rows)} table rows!")

    extracted_items = []
    for r in rows:
        text = r.text.strip()
        if text and len(text) > 5:
            extracted_items.append(text)

    print(f"Extracted {len(extracted_items)} non-empty rows.")
    for it in extracted_items[:10]:
        print(" ->", it)

finally:
    # LOGOUT IMMEDIATELY
    print("🔒 LOGGING OUT FROM SUVARNA HIS SECURELY...")
    try:
        driver.get("http://103.98.12.68/HIS/Logout.aspx")
        time.sleep(1)
    except Exception as e:
        pass
    driver.quit()
    print("Session terminated successfully!")
