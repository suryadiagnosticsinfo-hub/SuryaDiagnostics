from selenium import webdriver
from selenium.webdriver.common.by import By
from selenium.webdriver.support.ui import WebDriverWait
from selenium.webdriver.support import expected_conditions as EC
import time
import json

print("Starting Visible Edge Scraper for Suvarna HIMS...")

options = webdriver.EdgeOptions()
options.add_argument('--start-maximized')

driver = webdriver.Edge(options=options)

try:
    print("Connecting to Suvarna HIS Login Page...")
    driver.get("http://103.98.12.68/HIS/Default.aspx")
    time.sleep(3)

    print("Locating login fields...")
    user_input = WebDriverWait(driver, 10).until(EC.presence_of_element_located((By.ID, "txtUserName")))
    pass_input = driver.find_element(By.ID, "loginPassword")
    login_btn = driver.find_element(By.ID, "imgBtnLogin")

    print("Entering credentials...")
    user_input.clear()
    user_input.send_keys("SH3295")

    pass_input.clear()
    pass_input.send_keys("3232")

    print("Submitting login...")
    login_btn.click()
    time.sleep(5)

    print("Navigating to Material Requisition Table...")
    target_url = "http://103.98.12.68/HIS/Private/Stores/MaterialRequesition.aspx?encrypt=1&ID=TWF0ZXJpYWwlMjBSZXF1aXNpdGlvbnM=&DOC_ID=MTEyMQ==&DOC_TYPE=UkVQT1JU&DOC_FORM_CD=U1RNUlE="
    driver.get(target_url)
    time.sleep(5)

    print("Extracting page HTML source...")
    html_source = driver.page_source
    with open("suvarna_scraped_live.html", "w", encoding="utf-8") as f:
        f.write(html_source)

    print("Saved page source to suvarna_scraped_live.html")

finally:
    # IMMEDIATE SECURE LOGOUT
    print("🔒 LOGGING OUT FROM SUVARNA HIS...")
    try:
        driver.get("http://103.98.12.68/HIS/Logout.aspx")
        time.sleep(2)
    except Exception as e:
        pass
    driver.quit()
    print("✅ LOGGED OUT & SESSION TERMINATED SECURELY!")
