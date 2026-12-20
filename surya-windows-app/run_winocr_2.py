import asyncio
import winocr
from PIL import Image
import glob
import os
import json

async def process_video_2_ocr():
    frames = sorted(glob.glob(r"C:\Users\mhnci\AndroidStudioProjects\SuryaDiagnostics\surya-windows-app\extracted_frames_2\*.jpg"))
    print(f"Running Windows OCR on Video 2 ({len(frames)} frames)...")

    raw_lines = set()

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
    print(f"\nExtracted {len(sorted_raw)} unique raw lines from Video 2.")

    with open("video_2_raw_ocr_lines.json", "w", encoding="utf-8") as f:
        json.dump(sorted_raw, f, indent=2)

    print("Saved Video 2 raw lines to video_2_raw_ocr_lines.json")

if __name__ == "__main__":
    asyncio.run(process_video_2_ocr())
