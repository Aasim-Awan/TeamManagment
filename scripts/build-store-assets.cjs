// Builds the Play Store images from real app screens (StoreScreenshotTest). Drawn by Google Chrome, no packages needed.
const fs = require('fs');
const os = require('os');
const path = require('path');
const { spawn } = require('child_process');
const { pathToFileURL } = require('url');

const root = path.resolve(__dirname, '..');
const output = path.join(root, 'store-assets');
const chrome = process.env.CHROME || '/Applications/Google Chrome.app/Contents/MacOS/Google Chrome';
const work = fs.mkdtempSync(path.join(os.tmpdir(), 'squadtally-store-'));
const board = '#20231E', lime = '#D5F58A', paper = '#F3F4F1', spent = '#4A5043';
const url = file => pathToFileURL(path.join(root, file)).href;

const screens = [
  ['01-team', 'See who has paid<br>and <b>who still owes</b>', 'Light and dark theme: team screen with $100 in the fund, $105 to collect, and five players who still owe, each with a Mark paid button.'],
  ['02-remind', 'The reminder<br>is <b>already written</b>', 'Light and dark theme: reminder for one player listing each charge, the total and where to pay, with a button to open the chat.'],
  ['03-split', '<b>Split a cost</b><br>in seconds', 'Cost form with $120 for the ground, shared by everyone. Eight players are charged $15 each.'],
  ['04-share', '<b>One picture</b><br>for the whole team', 'Picture to share showing the fund, what each player owes and who is paid up.'],
  ['05-player', 'Every charge<br><b>has a reason</b>', 'Player screen with $28 to pay, the three charges behind it and an earlier payment.'],
  ['06-match', 'The score and<br><b>the cost</b> together', 'Match result, 168/5 to 142/8, with the money to collect and the costs of that match.'],
  ['07-totals', 'See where<br><b>the money went</b>', 'Totals for money in, money out and the fund, with spending by category.'],
  ['08-backup', '<b>No account.</b><br>Back up to one file', 'Settings in the dark theme with dues, season, kit, message language, back up and restore.'],
];

const font = (weight, file) => `@font-face{font-family:Barlow;font-weight:${weight};src:url("${url(`app/src/main/res/font/${file}.ttf`)}")}`;
const page = (background, body) => `<!doctype html><meta charset="utf-8"><style>${font(600, 'barlow_semibold')}${font(500, 'barlow_medium')}
*{box-sizing:border-box;margin:0}body{font-family:Barlow;background:${background};overflow:hidden;position:relative}html,body{width:100%;height:100%}
.pegs{display:flex}.pegs i{flex:1;border-radius:6px}</style>${body}`;
const pegs = (filled, on, off, height, gap) =>
  `<div class="pegs" style="gap:${gap}px">${screens.map((_, i) => `<i style="height:${height}px;background:${i < filled ? on : off}"></i>`).join('')}</div>`;

// A slim phone frame around a real screen; the first two images show light in front of dark.
const inBothThemes = ['01-team', '02-remind'];
const phone = (name, left, top, width) =>
  `<img src="${url(`store-assets/raw/${name}.png`)}" style="position:absolute;left:${left}px;top:${top}px;width:${width}px;height:${width * 2}px;box-sizing:content-box;border:14px solid #0E100D;border-radius:58px;outline:3px solid #6B7263">`;
const phones = name => inBothThemes.includes(name) ? phone(`${name}-dark`, 62, 520, 600) + phone(name, 330, 400, 660) : phone(name, 156, 400, 740);

// The tally in the app icon: four filled strokes and one slash drawn as a line.
function tally() {
  const xml = fs.readFileSync(path.join(root, 'app/src/main/res/drawable/ic_app_logo_foreground.xml'), 'utf8');
  const get = (tag, name) => (tag.match(new RegExp(`android:${name}="([^"]+)"`)) || [])[1];
  const paths = [...xml.matchAll(/<path[^>]*\/>/g)].map(([tag]) => get(tag, 'strokeColor')
    ? `<path fill="none" stroke="${get(tag, 'strokeColor')}" stroke-width="${get(tag, 'strokeWidth')}" stroke-linecap="round" d="${get(tag, 'pathData')}"/>`
    : `<path fill="${get(tag, 'fillColor')}" d="${get(tag, 'pathData')}"/>`).join('');
  if (!paths) throw Error('App icon paths not found');
  return paths;
}

function draw(file, width, height, html) {
  const name = file.replace(/\W/g, '_'), source = path.join(work, `${name}.html`), target = path.join(output, file);
  fs.writeFileSync(source, html);
  fs.rmSync(target, { force: true });
  return new Promise((resolve, reject) => {
    const run = spawn(chrome, ['--headless=new', '--disable-gpu', '--hide-scrollbars', '--force-device-scale-factor=1', '--allow-file-access-from-files',
      `--user-data-dir=${path.join(work, name)}`, `--window-size=${width},${height}`, `--screenshot=${target}`, pathToFileURL(source).href], { stdio: 'ignore' });
    const limit = setTimeout(() => run.kill(), 25000);
    run.on('error', reject);
    run.on('close', () => {
      clearTimeout(limit);
      if (!fs.existsSync(target)) return reject(Error(`Chrome did not draw ${file}`));
      const png = fs.readFileSync(target), size = [png.readUInt32BE(16), png.readUInt32BE(20)];
      // Play refuses screenshots and feature graphics with an alpha channel (colour type 2 has none).
      if (size[0] !== width || size[1] !== height || png[25] !== 2) return reject(Error(`${file} is ${size.join('x')}, colour type ${png[25]}`));
      console.log(`${file}: ${size.join('x')}, ${Math.round(png.length / 1024)} KB`);
      resolve();
    });
  });
}

async function main() {
  fs.mkdirSync(path.join(output, 'screenshots'), { recursive: true });
  const mark = tally();
  const icon = `<svg xmlns="http://www.w3.org/2000/svg" width="512" height="512" viewBox="0 0 512 512"><rect width="512" height="512" fill="${board}"/><g transform="translate(-26 -26) scale(5.22)">${mark}</g></svg>`;
  fs.writeFileSync(path.join(output, 'icon-source.svg'), icon);

  const jobs = [['play-icon-512.png', 512, 512, page(board, icon)]];
  screens.forEach(([name, title], index) => {
    for (const raw of inBothThemes.includes(name) ? [name, `${name}-dark`] : [name]) {
      if (!fs.existsSync(path.join(output, 'raw', `${raw}.png`))) throw Error(`Missing raw/${raw}.png. Run StoreScreenshotTest with the record flag first.`);
    }
    const onLime = index % 2 === 1, [box, word] = onLime ? [board, lime] : [lime, board];
    jobs.push([`screenshots/${name}.png`, 1080, 1920, page(onLime ? lime : board, `<style>b{font-weight:600;background:${box};color:${word};padding:0 18px 6px;margin:0 -6px;border-radius:16px}</style><div style="position:absolute;left:84px;right:60px;top:72px">
      ${pegs(index + 1, onLime ? board : lime, onLime ? '#B5D26F' : spent, 26, 10)}
      <h1 style="margin-top:34px;font-size:92px;line-height:1.22;font-weight:600;letter-spacing:-1px;color:${onLime ? board : '#fff'}">${title}</h1></div>
      ${phones(name)}`)]);
  });
  jobs.push(['feature-graphic-1024x500.png', 1024, 500, page(board, `<div style="position:absolute;left:64px;top:104px;width:500px">
    <div style="display:flex;align-items:center;gap:16px;color:#fff;font-size:30px;font-weight:600"><svg width="60" height="46" viewBox="22 28 66 50">${mark}</svg>SquadTally</div>
    <h1 style="margin:34px 0 38px;font-size:62px;line-height:1.06;font-weight:600;letter-spacing:-1px;color:#fff">Who has paid.<br>Who still owes.</h1>
    ${pegs(5, lime, spent, 30, 8)}</div>
    <img src="${url('store-assets/raw/01-team.png')}" style="position:absolute;left:648px;top:56px;width:312px;border-radius:14px 14px 0 0">`)]);

  while (jobs.length) await Promise.all(jobs.splice(0, 4).map(job => draw(...job)));
  await draw('preview.png', 1560, 1352, page('#E2E6DD', screens.map(([name], i) =>
    `<img src="${url(`store-assets/screenshots/${name}.png`)}" style="position:absolute;width:360px;height:640px;left:${(i % 4) * 384 + 24}px;top:${Math.floor(i / 4) * 664 + 24}px">`).join('')));

  fs.writeFileSync(path.join(output, 'asset-manifest.json'), JSON.stringify({
    generatedFrom: 'Real app screens with fictional Northside Cricket records',
    icon: 'play-icon-512.png',
    featureGraphic: 'feature-graphic-1024x500.png',
    featureAlt: 'SquadTally with the words Who has paid, who still owes, and the team screen.',
    screenshots: screens.map(([name, , alt]) => ({ file: `screenshots/${name}.png`, width: 1080, height: 1920, alt })),
  }, null, 2) + '\n');
}

main().catch(error => { console.error(error.message); process.exitCode = 1; }).finally(() => fs.rmSync(work, { recursive: true, force: true, maxRetries: 5 }));
