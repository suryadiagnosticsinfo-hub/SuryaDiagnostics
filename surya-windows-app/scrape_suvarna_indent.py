import requests
from bs4 import BeautifulSoup
import json
import urllib.request
import re

session = requests.Session()
session.headers.update({
    'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36'
})

base_url = "http://103.98.12.68/HIS/"
target_url = "http://103.98.12.68/HIS/Private/Stores/MaterialRequesition.aspx?encrypt=1&ID=TWF0ZXJpYWwlMjBSZXF1aXNpdGlvbnM=&DOC_ID=MTEyMQ==&DOC_TYPE=UkVQT1JU&DOC_FORM_CD=U1RNUlE="

print("Connecting to Suvarna HIMS Server...")

# Step 1: Get login page ViewState
resp = session.get(base_url)
soup = BeautifulSoup(resp.text, 'html.parser')

viewstate = soup.find('input', {'id': '__VIEWSTATE'})
viewstate_val = viewstate['value'] if viewstate else ''

generator = soup.find('input', {'id': '__VIEWSTATEGENERATOR'})
generator_val = generator['value'] if generator else ''

validation = soup.find('input', {'id': '__EVENTVALIDATION'})
validation_val = validation['value'] if validation else ''

# Step 2: Post Login credentials
login_data = {
    '__VIEWSTATE': viewstate_val,
    '__VIEWSTATEGENERATOR': generator_val,
    '__EVENTVALIDATION': validation_val,
    'txtUserName': 'SH3295',
    'loginPassword': '3232',
    'imgBtnLogin.x': '30',
    'imgBtnLogin.y': '15'
}

print("Authenticating credentials (SH3295)...")
login_resp = session.post(base_url + "Default.aspx", data=login_data)

print(f"Login Response Status: {login_resp.status_code}")

# Step 3: Fetch Target Material Requisition Page
print("Accessing Material Requisition 33 Pages Table...")
req_resp = session.get(target_url)

req_soup = BeautifulSoup(req_resp.text, 'html.parser')
page_title = req_soup.title.text.strip() if req_soup.title else "No Title"
print("Loaded Page Title:", page_title)

# Save page HTML to inspect tables
with open("suvarna_page_1.html", "w", encoding="utf-8") as f:
    f.write(req_resp.text)

print("Saved HTML to suvarna_page_1.html for parsing.")

# Check for table rows
tables = req_soup.find_all('table')
print(f"Found {len(tables)} tables on the page.")

extracted_items = []

for table in tables:
    rows = table.find_all('tr')
    for row in rows:
        cols = row.find_all(['td', 'th'])
        col_texts = [c.text.strip() for c in cols if c.text.strip()]
        if len(col_texts) >= 3:
            extracted_items.append(col_texts)

print(f"Extracted {len(extracted_items)} table row entries from Page 1.")
if len(extracted_items) > 0:
    print("Sample Row 0:", extracted_items[0])
    print("Sample Row 1:", extracted_items[1]) if len(extracted_items) > 1 else None

# Logout call at end
logout_url = base_url + "Logout.aspx"
session.get(logout_url)
print("🔒 LOGGED OUT SECURELY FROM SUVARNA HIS!")
