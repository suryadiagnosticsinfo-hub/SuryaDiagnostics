import cv2
import os

video_path = r"C:\Users\mhnci\Pictures\INDENT.mp4"
output_dir = r"C:\Users\mhnci\AndroidStudioProjects\SuryaDiagnostics\surya-windows-app\extracted_frames"

if not os.path.exists(output_dir):
    os.makedirs(output_dir)

cap = cv2.VideoCapture(video_path)

if not cap.isOpened():
    print("Error: Could not open video file:", video_path)
    exit(1)

fps = cap.get(cv2.CAP_PROP_FPS)
total_frames = int(cap.get(cv2.CAP_PROP_FRAME_COUNT))
duration = total_frames / fps if fps > 0 else 0

print(f"Video Info: FPS={fps:.2f}, Total Frames={total_frames}, Duration={duration:.2f}s")

# Extract 1 frame every 1 second or detected scene change
extracted_count = 0
frame_idx = 0

step = int(fps) if fps > 0 else 30 # every 1 second

while True:
    ret, frame = cap.read()
    if not ret:
        break

    if frame_idx % step == 0:
        frame_file = os.path.join(output_dir, f"frame_{extracted_count:03d}.jpg")
        cv2.imwrite(frame_file, frame)
        extracted_count += 1

    frame_idx += 1

cap.release()
print(f"Extracted {extracted_count} frames to {output_dir}")
