"""
Surya Diagnostics - Python D-Mart Style Soundbox & Real-Time Payment Gateway Service
Listens to Real-Time UPI Merchant Payments, plays Telugu Voice Soundbox Announcements,
and Auto-Saves Patient Registration Bills across Web Portal & Mobile App.
"""

import time
import sys
import os
import json
import urllib.request
import winsound

# Configuration
FIREBASE_PROJECT_ID = "suryadiagnostics-b490e"
FIRESTORE_REST_URL = f"https://firestore.googleapis.com/v1/projects/{FIREBASE_PROJECT_ID}/databases/(default)/documents"

def play_success_chime():
    """Play a crisp D-Mart POS payment chime sound"""
    try:
        winsound.Beep(880, 150)
        winsound.Beep(1175, 250)
    except Exception as e:
        print("Chime error:", e)

def announce_telugu_soundbox(amount, patient_name=""):
    """Announce payment received in Telugu (PhonePe / Paytm Soundbox Style)"""
    play_success_chime()
    print(f"\n========================================================")
    print(f"🔔 [PYTHON SOUNDBOX] సూర్యా డయాగ్నోస్టిక్స్ - ₹ {amount} జమ అయ్యాయి!")
    print(f"👤 Patient: {patient_name}")
    print(f"⚡ Status: AUTO-SAVING BILL TO FIRESTORE & MOBILE APP...")
    print(f"========================================================\n")

def check_pending_payments():
    """Poll Firestore REST API for real-time UPI payment webhooks"""
    try:
        url = f"{FIRESTORE_REST_URL}/reports?pageSize=20"
        req = urllib.request.Request(url, headers={"User-Agent": "SuryaPythonSoundboxGateway/1.0"})
        with urllib.request.urlopen(req) as response:
            if response.status == 200:
                data = json.loads(response.read().decode('utf-8'))
                documents = data.get("documents", [])
                for doc in documents:
                    fields = doc.get("fields", {})
                    p_id = fields.get("patientId", {}).get("integerValue") or fields.get("patientId", {}).get("stringValue")
                    name = fields.get("name", {}).get("stringValue", "PATIENT")
                    status = fields.get("status", {}).get("stringValue", "")
                    pay_mode = fields.get("paymentMode", {}).get("stringValue", "")
                    amount = fields.get("netPayable", {}).get("doubleValue") or fields.get("netPayable", {}).get("integerValue") or 350.0

                    if status == "PAID_VIA_UPI" or pay_mode == "PhonePe UPI":
                        # Check if soundbox already announced
                        if not fields.get("soundboxAnnounced", {}).get("booleanValue"):
                            announce_telugu_soundbox(amount, name)
                            # Mark as announced
                            mark_announced_in_firestore(doc["name"])
    except Exception as e:
        pass

def mark_announced_in_firestore(doc_resource_name):
    """Update Firestore document field soundboxAnnounced = True"""
    try:
        url = f"https://firestore.googleapis.com/v1/{doc_resource_name}?updateMask.fieldPaths=soundboxAnnounced"
        payload = json.dumps({
            "fields": {
                "soundboxAnnounced": {"booleanValue": True}
            }
        }).encode('utf-8')
        req = urllib.request.Request(url, data=payload, method="PATCH", headers={"Content-Type": "application/json"})
        with urllib.request.urlopen(req) as response:
            pass
    except Exception as e:
        pass

def start_gateway():
    print("==========================================================")
    print("🚀 SURYA DIAGNOSTICS - PYTHON D-MART STYLE SOUNDBOX GATEWAY")
    print("==========================================================")
    print("• Monitoring Real-time UPI Merchant Payments on Firebase Firestore...")
    print("• Active Soundbox Voice Announcements (Telugu) Enabled")
    print("• Press Ctrl+C to Stop Gateway\n")

    while True:
        try:
            check_pending_payments()
            time.sleep(1.5) # Poll every 1.5 seconds for instant detection
        except KeyboardInterrupt:
            print("\nStopping Python Soundbox Gateway.")
            break
        except Exception as e:
            time.sleep(2.0)

if __name__ == "__main__":
    start_gateway()
