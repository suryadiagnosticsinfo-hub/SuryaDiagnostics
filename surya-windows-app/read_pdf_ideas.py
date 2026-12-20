import os
import winocr
from PIL import Image
import fitz # PyMuPDF if installed or test pypdf/winocr
import asyncio

pdf_path = r"C:\Users\mhnci\Documents\NEW IDEA.pdf"

print("Checking PDF file:", pdf_path)
if os.path.exists(pdf_path):
    print("PDF File Size:", os.path.getsize(pdf_path), "bytes")

# Try reading via PyMuPDF or pypdf or pdfplumber
try:
    import pypdf
    reader = pypdf.PdfReader(pdf_path)
    print("Total PDF Pages:", len(reader.pages))
    full_text = ""
    for idx, page in enumerate(reader.pages):
        txt = page.extract_text()
        print(f"--- Page {idx+1} ---")
        print(txt)
        full_text += txt + "\n"

    with open("pdf_extracted_text.txt", "w", encoding="utf-8") as f:
        f.write(full_text)
except Exception as e:
    print("pypdf error:", e)
