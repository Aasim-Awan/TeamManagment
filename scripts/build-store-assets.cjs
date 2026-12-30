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
  ['01-team', ['Who still', 'owes?'], 'Team screen, half in the light and half in the dark theme, with $100 in the fund, $105 to collect, and five players who still owe, each with a Mark paid button.'],
  ['02-remind', ['Already', 'written.'], 'Reminder for one player listing each charge, the total and where to pay, with a button to open the chat.'],
  ['03-split', ['Split it', 'in seconds.'], 'Cost form with $120 for the ground, shared by everyone. Eight players are charged $15 each.'],
  ['04-share', ['One picture,', 'whole team.'], 'Picture to share showing the fund, what each player owes and who is paid up.'],
  ['05-player', ['Every charge', 'has a reason.'], 'Player screen with $28 to pay, the three charges behind it and an earlier payment.'],
  ['06-match', ['The score.', 'The cost.'], 'Match result, 168/5 to 142/8, with the money to collect and the costs of that match.'],
  ['07-totals', ['Where the', 'money went.'], 'Totals for money in, money out and the fund, with spending by category.'],
  ['08-backup', ['No account.', 'One backup.'], 'Settings in the dark theme with dues, season, kit, message language, back up and restore.'],
];

const font = (weight, file) => `@font-face{font-family:Barlow;font-weight:${weight};src:url("${url(`app/src/main/res/font/${file}.ttf`)}")}`;
const condensed = `@font-face{font-family:Condensed;font-weight:600;src:url("${url('app/src/main/res/font/barlow_condensed_semibold.ttf')}")}`;
const page = (background, body) => `<!doctype html><meta charset="utf-8"><style>${font(600, 'barlow_semibold')}${font(500, 'barlow_medium')}
*{box-sizing:border-box;margin:0}body{font-family:Barlow;background:${background};overflow:hidden;position:relative}html,body{width:100%;height:100%}
.pegs{display:flex}.pegs i{flex:1;border-radius:6px}</style>${body}`;
const pegs = (filled, on, off, height, gap) =>
  `<div class="pegs" style="gap:${gap}px">${screens.map((_, i) => `<i style="height:${height}px;background:${i < filled ? on : off}"></i>`).join('')}</div>`;

// Each image is one stroke of a tally. A slash runs across four images side by side, as in the app icon.
function screenshot([name, [first, second]], index) {
  const place = index % 4, onLime = index > 3, odd = place % 2 === 1, back = onLime ? lime : board;
  const slash = `M${-60 - place * 1080} 1660L${4380 - place * 1080} 560`;
  const screen = (file, style = '') => `<img src="${url(`store-assets/raw/${file}.png`)}" style="${style}">`;
  // The first screen is cut by the same slash: light above, dark below.
  const inDark = index === 0 ? `${screen(`${name}-dark`, 'clip-path:polygon(0 66%,100% 53%,100% 100%,0 100%)')}<svg width="700" height="1400"><path d="M-20 929L720 737" stroke="${lime}" stroke-width="16"/></svg>` : '';
  return page(back, `<style>${condensed}h1{position:absolute;left:84px;top:70px;font:600 178px/.9 Condensed;letter-spacing:-.015em;white-space:nowrap;color:${onLime ? board : '#fff'}}h1 span{display:block;color:${onLime ? board : lime}}
    svg{position:absolute;left:0;top:0}.phone{position:absolute;left:${odd ? 296 : 84}px;top:440px;width:700px;height:1400px;border-radius:54px;overflow:hidden;box-shadow:0 0 0 14px #0E100D,0 0 0 17px #6B7263}.phone img{position:absolute;left:0;top:0;width:700px;height:1400px}</style>
    <svg width="1080" height="1920" stroke-linecap="round"><path d="M${odd ? 150 : 930} 560V1720" stroke="${onLime ? board : paper}" stroke-width="104"/><path d="${slash}" stroke="${back}" stroke-width="150"/><path d="${slash}" stroke="${onLime ? '#fff' : lime}" stroke-width="96"/></svg>
    <h1>${first}<span>${second}</span></h1><div class="phone">${screen(name)}${inDark}</div>`);
}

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
  for (const raw of [...screens.map(([name]) => name), '01-team-dark']) {
    if (!fs.existsSync(path.join(output, 'raw', `${raw}.png`))) throw Error(`Missing raw/${raw}.png. Run StoreScreenshotTest with the record flag first.`);
  }
  screens.forEach((entry, index) => jobs.push([`screenshots/${entry[0]}.png`, 1080, 1920, screenshot(entry, index)]));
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
