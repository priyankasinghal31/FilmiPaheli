// Renders the 15 second promo video: node tools/promo/render.js
// Needs Node with 'playwright' and ffmpeg. Output: store/promo-15s.mp4 (1080x1920, 30 fps, with the game's sound effects).
const { chromium } = require('playwright');
const { execFileSync } = require('child_process');
const fs = require('fs');
const path = require('path');

const FPS = 30, SECONDS = 15;
const out = process.argv[2] || 'store/promo-15s.mp4';
const work = process.argv[3] || fs.mkdtempSync(path.join(require('os').tmpdir(), 'promo-'));
fs.mkdirSync(work, { recursive: true });

(async () => {
  const b = await chromium.launch();
  const p = await b.newPage({ viewport: { width: 1080, height: 1920 } });
  await p.goto('file://' + path.resolve('tools/promo/index.html'), { waitUntil: 'networkidle' });
  await p.evaluate(() => document.fonts.ready);
  const total = FPS * SECONDS;
  for (let i = 0; i < total; i++) {
    await p.evaluate(t => window.seek(t), i / FPS);
    await p.screenshot({ path: path.join(work, `f${String(i).padStart(4, '0')}.jpg`), type: 'jpeg', quality: 92 });
    if (i % 90 === 0) console.log(`frame ${i}/${total}`);
  }
  await b.close();

  // sound: the game's own effects at the moments things happen on screen
  const sfx = f => path.resolve('app/src/main/res/raw', f);
  const ev = [['sfx_tap', 3.35], ['sfx_correct', 4.0], ['sfx_tap', 3.98], ['sfx_correct', 4.5], ['sfx_tap', 4.48],
              ['sfx_wrong', 5.0], ['sfx_correct', 5.5], ['sfx_tap', 5.48], ['sfx_correct', 6.0], ['sfx_tap', 5.98],
              ['sfx_correct', 6.5], ['sfx_tap', 6.48], ['sfx_correct', 7.0], ['sfx_win', 8.05], ['sfx_correct', 11.7],
              ['sfx_tap', 13.0]];
  const args = ['-y', '-framerate', String(FPS), '-i', path.join(work, 'f%04d.jpg')];
  ev.forEach(([f]) => args.push('-i', sfx(f + '.wav')));
  const filters = ev.map(([, t], i) => `[${i + 1}:a]adelay=${Math.round(t * 1000)}|${Math.round(t * 1000)},volume=0.9[a${i}]`);
  const mix = ev.map((_, i) => `[a${i}]`).join('') + `amix=inputs=${ev.length}:duration=longest:normalize=0,apad,atrim=0:${SECONDS}[aout]`;
  args.push('-filter_complex', filters.concat(mix).join(';'),
            '-map', '0:v', '-map', '[aout]', '-t', String(SECONDS),
            '-c:v', 'libx264', '-pix_fmt', 'yuv420p', '-crf', '18', '-preset', 'medium',
            '-c:a', 'aac', '-b:a', '160k', '-movflags', '+faststart', out);
  execFileSync('ffmpeg', args, { stdio: 'inherit' });
  console.log('wrote', out);
})();
