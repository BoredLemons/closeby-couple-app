Drop newly generated 16:9 diorama JPG or PNG files into this folder (exact filenames listed in SCENE_GENERATION_HANDOFF.md), then run:

    python android/tools/process_scenes.py

The script automatically converts them to 1920x1080 WebP and builds the matching pixel-aligned Warm Lamp Night versions (with glowing laptop screens, café pendant lamp glow, warm wall fill, and starry twilight window sky) directly inside:

    android/app/src/main/res/drawable-nodpi/
