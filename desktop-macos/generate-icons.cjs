'use strict';
const fs = require('node:fs');
const path = require('node:path');
const sharp = require('sharp');

(async () => {
  const dir = path.join(__dirname, 'assets');
  const svg = path.join(dir, 'icon.svg');
  const png = path.join(dir, 'icon.png');
  const ico = path.join(dir, 'icon.ico');
  await sharp(svg).resize(1024, 1024).png().toFile(png);
  const pngToIco = (await import('png-to-ico')).default;
  const icoBuffer = await pngToIco([png]);
  fs.writeFileSync(ico, icoBuffer);
  console.log('Generated icon.png and icon.ico');
})().catch((error) => {
  console.error(error);
  process.exitCode = 1;
});
