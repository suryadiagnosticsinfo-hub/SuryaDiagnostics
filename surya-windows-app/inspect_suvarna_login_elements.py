from selenium import webdriver
from selenium.webdriver.common.by import By
from selenium.webdriver.chrome.service import Service
from webdriver_manager.chrome import ChromeDriverManager
import time

options = webdriver.ChromeOptions()
options.add_argument('--headless')
options.add_argument('--no-sandbox')

driver = webdriver.Chrome(service=Service(ChromeDriverManager().install()), options=options)

try:
    driver.get("http://103.98.12.68/HIS/Default.aspx")
    time.sleep(3)

    print("Title:", driver.title)
    inputs = driver.find_elements(By.TAG_NAME, "input")
    print("Found Input Elements:")
    for inp in inputs:
        print(f" -> id: '{inp.get_attribute('id')}', name: '{inp.get_attribute('name')}', type: '{inp.get_attribute('type')}'")

    iframes = driver.find_elements(By.TAG_NAME, "iframe")
    print(f"Found {len(iframes)} IFrames:")
    for f in iframes:
        print(" -> iframe id/src:", f.get_attribute('id'), f.get_attribute('src'))

finally:
    driver.quit()
