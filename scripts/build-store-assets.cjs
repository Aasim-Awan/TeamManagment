// Rebuild Play assets from real Compose captures. No customer data or downloaded artwork.
const fs = require('fs');
const path = require('path');
const sharp = require(process.env.TEAMFUND_SHARP_MODULE || 'sharp');
const root = path.resolve(__dirname, '..');
const output = path.join(root, 'store-assets');
const raw = path.join(output, 'raw');
const charcoal = '#20231E', lime = '#D5F58A', paper = '#F3F4F1';
const escape = value => value.replaceAll('&', '&amp;').replaceAll('<', '&lt;').replaceAll('>', '&gt;');
const svg = (width, height, body) => Buffer.from(`<svg xmlns="http://www.w3.org/2000/svg" width="${width}" height="${height}" viewBox="0 0 ${width} ${height}">${body}</svg>`);
const text = (x, y, value, size, weight = 600, color = charcoal) => `<text x="${x}" y="${y}" font-family="Arial, sans-serif" font-size="${size}" font-weight="${weight}" fill="${color}">${escape(value)}</text>`;
const screens = [
  ['01-home', ['See who has paid', 'and who still owes.'], 'One tap marks a player as paid.', 'Team screen with the fund balance, the amount to collect and players who still owe, each with a Mark paid button.'],
  ['02-players', ['Every player,', 'every charge.'], 'What they owe, and what it is for.', 'Player screen with the amount still to pay, the charges behind it and earlier payments.'],
  ['03-matches', ['Fixtures', 'and results.'], 'Dates, grounds and scores by season.', 'Match list with two upcoming fixtures and one result.'],
  ['04-reports', ['Where the money', 'went.'], 'Totals by category, with CSV export.', 'History totals with money in, money out, the fund balance and spending by category.'],
  ['05-add-expense', ['Split a cost', 'in seconds.'], 'Enter the amount and choose who shares it.', 'Expense form with the amount, category, who paid and who shares it.'],
  ['06-settings', ['Dues, seasons', 'and kit.'], 'Set them up once for each team.', 'Settings with monthly dues, season, kit, currency, theme and data options.'],
  ['07-all-expenses', ['Every entry,', 'newest first.'], 'Filter by player, type or month.', 'History list of costs, charges and payments grouped by month.'],
  ['08-settlements', ['Paid part of it?', 'Enter any amount.'], 'The rest stays open until it is paid.', 'Payment form with an amount and the balance that will be left.']
];

async function main() {
  fs.mkdirSync(output, { recursive: true });
  fs.mkdirSync(path.join(output, 'screenshots'), { recursive: true });
  const foreground = fs.readFileSync(path.join(root, 'app/src/main/res/drawable/ic_app_logo_foreground.xml'), 'utf8');
  // The tally strokes are filled; the slash is a stroke.
  const attribute = (tag, name) => (tag.match(new RegExp(`android:${name}="([^"]+)"`)) || [])[1];
  const paths = [...foreground.matchAll(/<path[^>]*\/>/g)].map(([tag]) => {
    const d = attribute(tag, 'pathData'), stroke = attribute(tag, 'strokeColor');
    return stroke
      ? `<path fill="none" stroke="${stroke}" stroke-width="${attribute(tag, 'strokeWidth')}" stroke-linecap="round" d="${d}"/>`
      : `<path fill="${attribute(tag, 'fillColor')}" d="${d}"/>`;
  }).join('');
  if (!paths) throw Error('Launcher vector paths not found');
  const icon = svg(512, 512, `<rect width="512" height="512" fill="${charcoal}"/><g transform="translate(-26 -26) scale(5.22)">${paths}</g>`);
  fs.writeFileSync(path.join(output, 'icon-source.svg'), icon);
  await sharp(icon).png().toFile(path.join(output, 'play-icon-512.png'));
  const manifest = { generatedFrom: 'Real app Compose screenshots; isolated fictional Northside Cricket records', icon: 'play-icon-512.png', featureGraphic: 'feature-graphic-1024x500.png', screenshots: [] };
  for (const [name, title, caption, alt] of screens) {
    const source = path.join(raw, `${name}.png`);
    if (!fs.existsSync(source)) throw Error(`Missing real app capture: ${source}. Run StoreScreenshotTest first.`);
    const header = svg(1080, 1920, `<rect width="1080" height="1920" fill="${paper}"/><rect x="72" y="66" width="160" height="42" rx="21" fill="${lime}"/>${text(96, 95, 'TEAMFUND', 23, 700)}${text(72, 192, title[0], 64)}${text(72, 267, title[1], 64)}${text(72, 325, caption, 28, 400, '#5D6258')}<rect x="100" y="382" width="880" height="1480" rx="32" fill="#FFFFFF"/>`);
    const image = await sharp(source).flatten({ background: paper }).resize({ width: 872, height: 1472, fit: 'inside' }).png().toBuffer();
    const dimensions = await sharp(image).metadata();
    const target = path.join(output, 'screenshots', `${name}.png`);
    await sharp(header).composite([{ input: image, left: Math.round((1080 - dimensions.width) / 2), top: 386 }])
      .flatten({ background: paper }).removeAlpha().png().toFile(target);
    manifest.screenshots.push({ file: `screenshots/${name}.png`, width: 1080, height: 1920, alt });
  }
  const dashboard = await sharp(path.join(raw, '01-home.png')).flatten({ background: paper })
    .resize({ width: 250, height: 442, fit: 'inside' }).png().toBuffer();
  const feature = svg(1024, 500, `<rect width="1024" height="500" fill="${lime}"/><circle cx="1000" cy="60" r="300" fill="#C5EC7C"/><circle cx="940" cy="460" r="220" fill="none" stroke="#B2D96A" stroke-width="2"/>${text(68, 115, 'TeamFund Manager', 26, 600)}${text(68, 213, 'Who has paid,', 60)}${text(68, 289, 'who still owes.', 60)}${text(70, 358, 'Players, fixtures and shared expenses.', 23, 400)}${text(70, 392, 'Organized on your device.', 23, 400)}`);
  await sharp(feature).composite([{ input: dashboard, left: 704, top: 28 }]).flatten({ background: lime }).removeAlpha().png()
    .toFile(path.join(output, 'feature-graphic-1024x500.png'));
  const thumbs = [];
  for (let i = 0; i < screens.length; i++) {
    thumbs.push({ input: await sharp(path.join(output, 'screenshots', `${screens[i][0]}.png`)).resize(360, 640).toBuffer(), left: (i % 4) * 384 + 24, top: Math.floor(i / 4) * 664 + 24 });
  }
  await sharp({ create: { width: 1560, height: 1352, channels: 3, background: '#E2E6DD' } })
    .composite(thumbs).jpeg({ quality: 90 }).toFile(path.join(output, 'preview.jpg'));
  manifest.featureAlt = 'TeamFund Manager with the team screen and the message Who has paid, who still owes.';
  fs.writeFileSync(path.join(output, 'asset-manifest.json'), JSON.stringify(manifest, null, 2));
  for (const file of ['play-icon-512.png', 'feature-graphic-1024x500.png', ...manifest.screenshots.map(s => s.file)]) {
    const full = path.join(output, file), meta = await sharp(full).metadata();
    if (file.startsWith('screenshots/') && (meta.width !== 1080 || meta.height !== 1920 || meta.hasAlpha)) throw Error(`Invalid screenshot ${file}`);
    if (file.startsWith('feature-') && (meta.width !== 1024 || meta.height !== 500 || meta.hasAlpha)) throw Error('Invalid feature graphic');
    if (file.startsWith('play-icon') && (meta.width !== 512 || meta.height !== 512 || fs.statSync(full).size > 1024 * 1024)) throw Error('Invalid store icon');
    console.log(`${file}: ${meta.width}x${meta.height}, ${meta.channels} channels, ${fs.statSync(full).size} bytes`);
  }
}
main().catch(error => { console.error(error.message); process.exitCode = 1; });
