# Play Store graphics

| File | Where it goes in Play Console | Size |
|---|---|---|
| `icon-512.png` | App icon | 512 x 512 |
| `feature-graphic-1024x500.png` | Feature graphic (English listing) | 1024 x 500 |
| `feature-graphic-1024x500-hi.png` | Feature graphic (Hindi listing) | 1024 x 500 |
| `screenshots/en/*.png` | Phone screenshots (English listing) | 1080 x 1920 |
| `screenshots/hi/*.png` | Phone screenshots (Hindi listing) | 1080 x 1920 |
| `listing.md` | Store listing text, English and Hindi | |

The icon and feature graphics are already made. The screenshots are made from your real phone screenshots:

1. Put your screenshots in `store/screens-raw/` (names are in the README.txt there).
2. Run `node tools/make_screenshots.js` from the repo root.
3. Upload the files in `store/screenshots/en` and `store/screenshots/hi`.

To change the icon or feature graphics, edit `tools/make_store_graphics.js` and run `node tools/make_store_graphics.js`. Both scripts need Node and the `playwright` package.

Play also accepts tablet screenshots and a promo video. They are optional.
