import urllib.request
import re

url = "http://103.98.12.68/HIS/"

try:
    req = urllib.request.Request(url, headers={'User-Agent': 'Mozilla/5.0'})
    with urllib.request.urlopen(req, timeout=10) as resp:
        html = resp.read().decode('utf-8', errors='ignore')
        print("Page Title:", re.findall(r'<title>(.*?)</title>', html, re.I))
        inputs = re.findall(r'<input[^>]*id=["\']?([^"\'\s>]+)["\']?[^>]*>', html, re.I)
        print("Input IDs found on login page:", inputs)
except Exception as e:
    print("Error connecting to HIS server:", e)
