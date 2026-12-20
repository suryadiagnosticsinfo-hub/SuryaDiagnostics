import cv2
import sys

video_path = r"C:\Users\mhnci\Pictures\error syntax.mp4"
cap = cv2.VideoCapture(video_path)

if not cap.isOpened():
    print("Error opening video")
    sys.exit(1)

total_frames = int(cap.get(cv2.CAP_PROP_FRAME_COUNT))
fps = cap.get(cv2.CAP_PROP_FPS)

print(f"Total frames: {total_frames}, FPS: {fps}")

frames_to_extract = [
    int(total_frames * 0.1),
    int(total_frames * 0.5),
    int(total_frames * 0.9)
]

for i, frame_no in enumerate(frames_to_extract):
    cap.set(cv2.CAP_PROP_POS_FRAMES, frame_no)
    ret, frame = cap.read()
    if ret:
        output_path = rf"C:\Users\mhnci\AndroidStudioProjects\SuryaDiagnostics\frame_{i}.jpg"
        cv2.imwrite(output_path, frame)
        print(f"Saved frame_{i}.jpg")
    else:
        print(f"Failed to read frame {frame_no}")

cap.release()