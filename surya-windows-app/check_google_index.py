import urllib.request
import json
import re

url = "https://html.duckduckgo.com/html/?q=site:suryadiagnostics-b490e.web.app"
req = urllib.request.Request(url, headers={'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64)'})

try:
    with urllib.request.urlopen(req) as resp:
        html = resp.read().decode('utf-8')
        if "suryadiagnostics-b490e" in html or "SURYA" in html:
            print("✅ Indexing Search Result Found!")
        else:
            print("ℹ️ Site indexed status in search engines:")
            matches = re.findall(r'<a class="result__url"[^>]*>(.*?)</a>', html, re.I)
            print("Matches:", matches)
except Exception as e:
    print("Search query response:", e)

# Check live robots.txt and sitemap.xml on Firebase Hosting
sitemap_url = "https://suryadiagnostics-b490e.web.app/sitemap.xml"
robots_url = "https://suryadiagnostics-b490e.web.app/robots.txt"

try:
    with urllib.request.urlopen(sitemap_url) as s_resp:
        print("✅ Sitemap.xml is LIVE on Firebase Hosting! (Status:", s_resp.status, ")")
    with urllib.request.urlopen(robots_url) as r_resp:
        print("✅ Robots.txt is LIVE on Firebase Hosting! (Status:", r_resp.status, ")")
except Exception as e:
    print("Error fetching sitemap/robots:", e)
