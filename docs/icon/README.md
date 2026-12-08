# SimpleHomes icon

## The icon

`docs/icon/icon.png` is the current icon. Its SHA-256 is `fb3476a01d78cc2e736a4f2815c18fdfff7063965bb9c17ff9a72b46ee7740d3`.

## Making the icon

The icon is a deterministic Pillow rescale of the shipped capture frame. Its regeneration reads only native_scale.py and frames/simplehomes-home-wide-full.png. The committed output scene or metadata is kept when the render writes one. Files for rejected candidates, earlier icons, capture harnesses, verification runs and duplicate round-3 copies were removed because this render does not read them.

## Regenerating

```sh
cd docs/icon/provenance && python3 native_scale.py
```

Compare the regenerated pixels with the committed icon. Blender renders in this repository were run headless on CPU.
