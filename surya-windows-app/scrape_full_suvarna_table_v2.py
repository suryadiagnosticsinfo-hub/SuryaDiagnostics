from selenium import webdriver
from selenium.webdriver.common.by import By
from selenium.webdriver.support.ui import WebDriverWait
from selenium.webdriver.support import expected_conditions as EC
from bs4 import BeautifulSoup
import time

print("Starting Suvarna HIMS JavaScript Scraper...")

options = webdriver.EdgeOptions()
options.add_argument('--start-maximized')

driver = webdriver.Edge(options=options)

try:
    print("1. Connecting & Logging in...")
    driver.get("http://103.98.12.68/HIS/Default.aspx")
    time.sleep(3)

    user_input = WebDriverWait(driver, 10).until(EC.presence_of_element_located((By.ID, "txtUserName")))
    pass_input = driver.find_element(By.ID, "loginPassword")
    login_btn = driver.find_element(By.ID, "imgBtnLogin")

    user_input.send_keys("SH3295")
    pass_input.send_keys("3232")
    login_btn.click()
    time.sleep(4)

    print("2. Opening Material Requisition Page...")
    target_url = "http://103.98.12.68/HIS/Private/Stores/MaterialRequesition.aspx?encrypt=1&ID=TWF0ZXJpYWwlMjBSZXF1aXNpdGlvbnM=&DOC_ID=MTEyMQ==&DOC_TYPE=UkVQT1JU&DOC_FORM_CD=U1RNUlE="
    driver.get(target_url)
    time.sleep(4)

    # Click 'Populate Items' via JS
    print("3. Executing JS Populate Items...")
    try:
        driver.execute_script("if(document.getElementById('Button9')) document.getElementById('Button9').click();")
        time.sleep(5)
    except Exception as e:
        print("Button9 error:", e)

    # Check if Item Search Lookup popup is open
    try:
        driver.execute_script("if(document.getElementById('btnsearch')) document.getElementById('btnsearch').click();")
        time.sleep(5)
    except Exception as e:
        print("btnsearch error:", e)

    # Save DOM
    soup = BeautifulSoup(driver.page_source, 'html.parser')

    # Extract all text inside table cells
    cells = soup.find_all(['td', 'span', 'input'])
    clean_texts = set()
    for c in cells:
        val = c.get('value') or c.text
        if val and len(val.strip()) > 3:
            v_str = val.strip()
            if not v_str.startswith("http") and not v_str.startswith("ctl00") and not "Requisitions" in v_str:
                clean_texts.add(v_str)

    print(f"\nExtracted {len(clean_texts)} unique text strings from page:")
    for t in sorted(list(clean_texts))[:30]:
        print(" ->", t)

finally:
    print("\n🔒 LOGGING OUT FROM SUVARNA HIS SECURELY...")
    try:
        driver.get("http://103.98.12.68/HIS/Logout.aspx")
        time.sleep(2)
    except Exception as e:
        pass
    driver.quit()
    print("✅ LOGGED OUT & CLOSED SECURELY!")
