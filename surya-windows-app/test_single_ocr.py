import asyncio
import winocr
from PIL import Image
import glob
import os

async def main():
    frames = glob.glob(r"C:\Users\mhnci\AndroidStudioProjects\SuryaDiagnostics\surya-windows-app\extracted_frames\*.jpg")
    print(f"Found {len(frames)} frames")
    for f in frames[15:25]:
        img = Image.open(f)
        res = await winocr.recognize_pil(img, 'en')
        print(f"--- Frame {os.path.basename(f)} ---")
        print("RESULT TYPE:", type(res))
        print("RESULT DICT/ATTRS:", res)
        if hasattr(res, 'text'):
            print("TEXT:", res.text)
        elif isinstance(res, dict) and 'text' in res:
            print("TEXT:", res['text'])

if __name__ == "__main__":
    asyncio.run(main())
