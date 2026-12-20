import asyncio
import winocr
from PIL import Image
import os
import glob
import re

async def ocr_frame(img_path):
    try:
        img = Image.open(img_path)
        result = await winocr.recognize_pil(img, 'en')
        return result['text']
    except Exception as e:
        return ""

async def main():
    frames_dir = r"C:\Users\mhnci\AndroidStudioProjects\SuryaDiagnostics\surya-windows-app\extracted_frames"
    frame_files = sorted(glob.glob(os.path.join(frames_dir, "*.jpg")))

    all_extracted_text = []

    print(f"Running Windows OCR on {len(frame_files)} frames...")

    # Process in batches of 10
    for i in range(0, len(frame_files), 10):
        batch = frame_files[i:i+10]
        tasks = [ocr_frame(f) for f in batch]
        results = await asyncio.gather(*tasks)
        for res in results:
            if res.strip():
                all_extracted_text.append(res)
        print(f"Processed {min(i+10, len(frame_files))}/{len(frame_files)} frames...")

    combined_text = "\n".join(all_extracted_text)

    with open("raw_ocr_output.txt", "w", encoding="utf-8") as f:
        f.write(combined_text)

    print("Saved raw OCR output to raw_ocr_output.txt")

if __name__ == "__main__":
    asyncio.run(main())
