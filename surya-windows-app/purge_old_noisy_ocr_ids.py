import urllib.request

print("Purging old noisy OCR document IDs from Firestore...")

noisy_ids = [f"INDENT_{i:04d}" for i in range(1, 703)] + \
            [f"INDENT_P2_{i:04d}" for i in range(1, 400)] + \
            [f"SUVARNA_ITM_{i:04d}" for i in range(1, 20)]

deleted_count = 0

for nid in noisy_ids:
    url = f"https://firestore.googleapis.com/v1/projects/suryadiagnostics-b490e/databases/(default)/documents/inventory/{nid}"
    req = urllib.request.Request(url, method='DELETE')
    try:
        with urllib.request.urlopen(req) as resp:
            if resp.status == 200:
                deleted_count += 1
    except Exception as e:
        pass

print(f"✅ SUCCESSFULLY PURGED {deleted_count} NOISY OCR ITEMS FROM CLOUD FIRESTORE!")
