import asyncio
import winocr
from PIL import Image
import glob
import os
import json

async def process_all_frames():
    frames = sorted(glob.glob(r"C:\Users\mhnci\AndroidStudioProjects\SuryaDiagnostics\surya-windows-app\extracted_frames\*.jpg"))
    print(f"Processing {len(frames)} frames with Windows OCR...")

    raw_lines = set()

    # Process all frames
    for i, frame_file in enumerate(frames):
        try:
            img = Image.open(frame_file)
            res = await winocr.recognize_pil(img, 'en')
            if res and hasattr(res, 'text') and res.text.strip():
                lines = res.text.splitlines()
                for line in lines:
                    line_clean = line.strip()
                    if len(line_clean) > 3:
                        raw_lines.add(line_clean)
        except Exception as e:
            pass
        if i % 30 == 0:
            print(f"Frame {i}/{len(frames)} processed...")

    sorted_raw = sorted(list(raw_lines))
    print(f"\nExtracted {len(sorted_raw)} unique raw lines across all 315 frames.")

    with open("all_raw_ocr_lines.json", "w", encoding="utf-8") as f:
        json.dump(sorted_raw, f, indent=2)

    print("Saved all raw lines to all_raw_ocr_lines.json")

if __name__ == "__main__":
    asyncio.run(process_all_frames())
