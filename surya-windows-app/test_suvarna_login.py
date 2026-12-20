import requests
from bs4 import BeautifulSoup

session = requests.Session()
session.headers.update({
    'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36'
})

url = "http://103.98.12.68/HIS/Default.aspx"

r1 = session.get(url)
soup1 = BeautifulSoup(r1.text, 'html.parser')

def get_val(id_name):
    el = soup1.find('input', {'id': id_name})
    return el['value'] if el and 'value' in el.attrs else ''

login_payload = {
    '__LASTFOCUS': '',
    '__EVENTTARGET': '',
    '__EVENTARGUMENT': '',
    '__VIEWSTATE': get_val('__VIEWSTATE'),
    '__VIEWSTATEGENERATOR': get_val('__VIEWSTATEGENERATOR'),
    '__SCROLLPOSITIONX': '0',
    '__SCROLLPOSITIONY': '0',
    'txtUserName': 'SH3295',
    'loginPassword': '3232',
    'imgBtnLogin.x': '30',
    'imgBtnLogin.y': '15',
    'hdnTimeZone': '330',
    'hdnTimeZoneId': 'India Standard Time'
}

r2 = session.post(url, data=login_payload, allow_redirects=True)
print("Post Status:", r2.status_code)

# Check if logged in by accessing home/dashboard or material requisition page
target_url = "http://103.98.12.68/HIS/Private/Stores/MaterialRequesition.aspx?encrypt=1&ID=TWF0ZXJpYWwlMjBSZXF1aXNpdGlvbnM=&DOC_ID=MTEyMQ==&DOC_TYPE=UkVQT1JU&DOC_FORM_CD=U1RNUlE="
r3 = session.get(target_url)
soup3 = BeautifulSoup(r3.text, 'html.parser')
title3 = soup3.title.text.strip() if soup3.title else "No Title"
print("Target Page Title:", title3)

# Print all text in body of r2.text to see if there is any message
print("\nLogin Response Body Snippet:")
lines = [l.strip() for l in r2.text.splitlines() if l.strip()]
for l in lines:
    if any(k in l.lower() for k in ['invalid', 'incorrect', 'password', 'user', 'welcome', 'location', 'select', 'success', 'window.location', 'redirect']):
        print(" ->", l[:200])
