// Turns your real phone screenshots into Play Store screenshots with a caption, in English and Hindi.
//
// 1. Take screenshots on your phone and put them in store/screens-raw/ named 01-..., 02-..., and so on.
//      01 puzzle   02 home with packs   03 daily puzzle   04 spin wheel   05 a puzzle in Hindi   06 achievements
// 2. Run from the repo root:  node tools/make_screenshots.js
//    Or with other folders:   node tools/make_screenshots.js <inputFolder> <outputFolder>
// 3. Upload the files from store/screenshots/en (and store/screenshots/hi for the Hindi listing).
//
// Output is 1080 x 1920 (9:16), which Play accepts for phones. Needs Node with the 'playwright' package.
const { chromium } = require('playwright');
const fs = require('fs');
const path = require('path');

const inDir = process.argv[2] || 'store/screens-raw';
const outDir = process.argv[3] || 'store/screenshots';

const CAPTIONS = {
  en: ['Guess the film from emoji clues', '500+ Bollywood films in 15 packs', 'A new daily puzzle and a streak to keep',
       'Spin the wheel for free coins', 'Play with Hindi clues', 'Earn achievements and rewards'],
  hi: ['इमोजी सुराग से फ़िल्म पहचानिए', '15 पैक में 500+ बॉलीवुड फ़िल्में', 'रोज़ नई पहेली और लड़ी बनाए रखें',
       'चक्र घुमाएँ, मुफ़्त सिक्के पाएँ', 'हिंदी सुरागों के साथ खेलिए', 'उपलब्धियाँ और इनाम पाइए'],
};

const page = (caption, dataUri) => `<!doctype html><meta charset="utf-8">
<link rel="stylesheet" href="https://fonts.googleapis.com/css2?family=Rozha+One&display=swap">
<style>
 *{box-sizing:border-box;margin:0}
 body{width:1080px;height:1920px;overflow:hidden;position:relative;
  background:radial-gradient(1200px 900px at 20% -5%,#3B2272 0%,#170E2B 62%)}
 h1{position:absolute;left:70px;right:70px;top:96px;text-align:center;font-family:'Rozha One','Noto Serif Devanagari',serif;
  font-weight:400;font-size:70px;line-height:1.18;color:#FFB224;text-wrap:balance}
 .phone{position:absolute;left:120px;top:330px;width:840px;border:14px solid #05030D;border-radius:70px;overflow:hidden;
  box-shadow:0 0 0 3px #2a2046,0 50px 90px -20px rgba(0,0,0,.8);background:#000}
 .phone img{display:block;width:100%}
</style>
<h1>${caption}</h1><div class="phone"><img src="${dataUri}"></div>`;

(async () => {
  if (!fs.existsSync(inDir)) { console.error(`Folder not found: ${inDir}. Put your phone screenshots there first.`); process.exit(1); }
  const files = fs.readdirSync(inDir).filter(f => /\.(png|jpe?g)$/i.test(f)).sort();
  if (files.length === 0) { console.error(`No screenshots in ${inDir}.`); process.exit(1); }

  const b = await chromium.launch();
  for (const lang of ['en', 'hi']) {
    fs.mkdirSync(path.join(outDir, lang), { recursive: true });
    for (let i = 0; i < files.length; i++) {
      const m = files[i].match(/^(\d+)/);
      const idx = m ? Math.max(0, parseInt(m[1], 10) - 1) : i;
      const caption = CAPTIONS[lang][idx] || CAPTIONS[lang][i % CAPTIONS[lang].length];
      const buf = fs.readFileSync(path.join(inDir, files[i]));
      const mime = /\.jpe?g$/i.test(files[i]) ? 'image/jpeg' : 'image/png';
      const p = await b.newPage({ viewport: { width: 1080, height: 1920 } });
      await p.setContent(page(caption, `data:${mime};base64,${buf.toString('base64')}`), { waitUntil: 'networkidle' });
      const name = path.basename(files[i]).replace(/\.\w+$/, '') + '.png';
      await p.screenshot({ path: path.join(outDir, lang, name) });
      await p.close();
    }
  }
  await b.close();
  console.log(`Made ${files.length} screenshots in each of ${path.join(outDir, 'en')} and ${path.join(outDir, 'hi')}`);
})();
