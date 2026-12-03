# morning_handjob generator

Rebuilds `animation.jenny.morning_handjob_cw/ccw` from Sol's staging (`sol/sol.animation.json`).

What it changes vs Sol's clip:
- Working arm: two-bone IK in world space against the cock axis, baked to keys. The forearm block encloses the shaft
  (axis passes through the block, wrist aligned) instead of hovering beside it.
- Support arm: Sol's effective pose with the Euler wrap removed (his `lowerArmR` Z ran 0 -> -359 -> 0 = full windmill, twice).
- `query.sexmod.morningstroke` / `morningexcited` are baked into plain keys (stroke tempo, amplitude and centre live in
  `rig/gen.py`: `TEMPO`, `AMP`, `CENT`, `EXC`). No runtime queries are needed anymore.
- Everything else (staging, eyes, mouth, camera bone, climax effects, sound cues) is copied from Sol's clip unchanged.
- `_ccw` is an exact mirror of `_cw` (same L/R swap + Y/Z sign flip that Sol's own ccw uses).

Layout expected (run from this folder, `SP=.`):
    jenny_extract/assets/sexmod/geo/jenny/jennynude.geo.json   <- unzip the Jenny pack here
    sol/sol.animation.json
    rig/*.py

Pipeline:
    python3 -I rig/bake.py .                                   # solve IK + secondary motion -> rig/frames.pkl
    python3 -I rig/build_json.py . out.animation.json           # bake to Bedrock JSON, simplify, mirror
    python3 -I rig/verify.py . out.animation.json               # molang-left, jumps, contact, cadence, verbatim check
    python3 -I rig/qa.py .                                      # per-frame rotation steps + forearm interpenetration

Requires numpy and Pillow. Conventions (Euler order/sign, x-flip) were matched against Sol's own hand contact, not against a live Blockbench.

Preview video (flat-shaded, needs ffmpeg to encode):
    python3 -I rig/video.py . out.animation.json vframes cw && ffmpeg -framerate 30 -i vframes/f_%04d.png -c:v libx264 -pix_fmt yuv420p preview.mp4
