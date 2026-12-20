from selenium import webdriver
from selenium.webdriver.common.by import By
import time

options = webdriver.EdgeOptions()
options.add_argument('--headless')
options.add_argument('--window-size=1920,1080')
options.add_argument('user-agent=Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36')

driver = webdriver.Edge(options=options)

try:
    print("Loading HIS page with 1920x1080 viewport...")
    driver.get("http://103.98.12.68/HIS/Default.aspx")
    time.sleep(3)

    inputs = driver.find_elements(By.TAG_NAME, "input")
    print(f"Found {len(inputs)} input tags:")
    for i in inputs[:10]:
        print(" -> input id:", i.get_attribute('id'), "name:", i.get_attribute('name'), "type:", i.get_attribute('type'))

finally:
    driver.quit()
