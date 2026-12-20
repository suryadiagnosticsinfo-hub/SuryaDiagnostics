from selenium import webdriver
from selenium.webdriver.common.by import By
from selenium.webdriver.support.ui import WebDriverWait
from selenium.webdriver.support import expected_conditions as EC
from bs4 import BeautifulSoup
import time
import json
import urllib.request
import re

print("1. Connecting to Suvarna HIMS to get 100% exact clean items...")

options = webdriver.EdgeOptions()
options.add_argument('--start-maximized')

driver = webdriver.Edge(options=options)

raw_scraped_rows = []

try:
    print("Logging in with SH3295...")
    driver.get("http://103.98.12.68/HIS/Default.aspx")
    time.sleep(3)

    user_input = WebDriverWait(driver, 10).until(EC.presence_of_element_located((By.ID, "txtUserName")))
    pass_input = driver.find_element(By.ID, "loginPassword")
    login_btn = driver.find_element(By.ID, "imgBtnLogin")

    user_input.send_keys("SH3295")
    pass_input.send_keys("3232")
    login_btn.click()
    time.sleep(4)

    print("Opening Material Requisition Form...")
    target_url = "http://103.98.12.68/HIS/Private/Stores/MaterialRequesition.aspx?encrypt=1&ID=TWF0ZXJpYWwlMjBSZXF1aXNpdGlvbnM=&DOC_ID=MTEyMQ==&DOC_TYPE=UkVQT1JU&DOC_FORM_CD=U1RNUlE="
    driver.get(target_url)
    time.sleep(4)

    # Click Populate / Show via JS or click search lookup
    print("Clicking Populate / Show Items...")
    try:
        driver.execute_script("if(typeof PopulateItems === 'function') PopulateItems();")
        driver.execute_script("if(document.getElementById('Button9')) document.getElementById('Button9').click();")
        time.sleep(4)
    except Exception as e:
        print("Populate error:", e)

    soup = BeautifulSoup(driver.page_source, 'html.parser')

    # Save source
    with open("suvarna_clean_source.html", "w", encoding="utf-8") as f:
        f.write(driver.page_source)

finally:
    print("🔒 Logging out securely...")
    try:
        driver.get("http://103.98.12.68/HIS/Logout.aspx")
        time.sleep(1)
    except Exception as e:
        pass
    driver.quit()

print("Processing extracted items...")
