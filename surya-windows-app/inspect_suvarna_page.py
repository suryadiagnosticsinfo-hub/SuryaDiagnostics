from bs4 import BeautifulSoup

with open("suvarna_scraped_live.html", "r", encoding="utf-8") as f:
    html = f.read()

soup = BeautifulSoup(html, 'html.parser')

print("Buttons found:")
for btn in soup.find_all(['button', 'input']):
    btype = btn.get('type', '')
    bvalue = btn.get('value', '')
    bid = btn.get('id', '')
    if btype in ['button', 'submit', 'image'] or 'btn' in bid.lower() or 'show' in bvalue.lower() or 'get' in bvalue.lower():
        print(f" -> ID: {bid}, Type: {btype}, Value: {bvalue}")

print("\nSelect / Dropdowns found:")
for sel in soup.find_all('select'):
    print(f" -> ID: {sel.get('id')}, Name: {sel.get('name')}")

print("\nIframes found:")
for iframe in soup.find_all('iframe'):
    print(f" -> Src: {iframe.get('src')}, ID: {iframe.get('id')}")
