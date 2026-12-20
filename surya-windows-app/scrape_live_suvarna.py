import requests
from bs4 import BeautifulSoup
import json
import urllib.request

session = requests.Session()
session.headers.update({
    'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36',
    'Content-Type': 'application/json; charset=utf-8'
})

login_url = "http://103.98.12.68/HIS/Default.aspx"

# Get ASP.NET page
r1 = session.get(login_url)
soup1 = BeautifulSoup(r1.text, 'html.parser')

def get_val(id_name):
    el = soup1.find('input', {'id': id_name})
    return el['value'] if el and 'value' in el.attrs else ''

# Call WebService CheckCredentials
ws_url = "http://103.98.12.68/HIS/Default.aspx/CheckCredentials"
ws_payload = {
    "UserName": "SH3295",
    "PassWord": "3232",
    "GroupID": "0",
    "SystemTime": "2026-12-06"
}

print("Logging into Suvarna HIMS WebService...")
ws_res = session.post(ws_url, json=ws_payload)
print("WS Response:", ws_res.status_code, ws_res.text[:300])

# Post ASP.NET form to login
post_payload = {
    '__LASTFOCUS': '',
    '__EVENTTARGET': 'btnUserOk',
    '__EVENTARGUMENT': '',
    '__VIEWSTATE': get_val('__VIEWSTATE'),
    '__VIEWSTATEGENERATOR': get_val('__VIEWSTATEGENERATOR'),
    'txtUserName': 'SH3295',
    'loginPassword': '3232',
    'ddlUserLocation': '1', # Proddatur Central Store
    'hdnTimeZone': '330',
    'hdnTimeZoneId': 'India Standard Time'
}

r2 = session.post(login_url, data=post_payload, headers={'Content-Type': 'application/x-www-form-urlencoded'})
print("Post Login Status:", r2.status_code)

# Fetch Suvarna Material Requisition Page
requisition_url = "http://103.98.12.68/HIS/Private/Stores/MaterialRequesition.aspx?encrypt=1&ID=TWF0ZXJpYWwlMjBSZXF1aXNpdGlvbnM=&DOC_ID=MTEyMQ==&DOC_TYPE=UkVQT1JU&DOC_FORM_CD=U1RNUlE="
r3 = session.get(requisition_url)
print("Requisition Page Status:", r3.status_code)

soup3 = BeautifulSoup(r3.text, 'html.parser')

# Find all input fields / select dropdowns / grid tables in Suvarna
tables = soup3.find_all('table')
print(f"Found {len(tables)} tables on Suvarna Material Requisition Page")

extracted_items = []
for t_idx, t in enumerate(tables):
    rows = t.find_all('tr')
    print(f"Table {t_idx+1} has {len(rows)} rows")
    for r in rows:
        cols = [c.text.strip() for c in r.find_all(['td', 'th'])]
        if len(cols) >= 3:
            row_str = " | ".join(cols)
            if any(k in row_str.upper() for k in ["ERBA", "HORIBA", "TIPS", "TUBES", "REAGENT", "KIT", "DILUENT", "CLEAN", "LYSE", "CONTROL"]):
                extracted_items.append(cols)

print(f"\nScraped {len(extracted_items)} items directly from Suvarna HIMS Live Portal!")
for idx, item in enumerate(extracted_items[:20]):
    print(f" {idx+1}. {item}")
