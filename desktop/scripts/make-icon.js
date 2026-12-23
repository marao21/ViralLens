'use strict';

/**
 * Gera build/icon.ico (varios tamanhos) e build/icon.png a partir de build/icon.svg,
 * e copia o SVG para renderer/logo.svg para a interface usar a mesma marca.
 */

const fs = require('node:fs');
const fsp = require('node:fs/promises');
const path = require('node:path');
const os = require('node:os');

const sharp = require('sharp');
const pngToIco = require('png-to-ico');

const raiz = path.join(__dirname, '..');
const svg = path.join(raiz, 'build', 'icon.svg');
const TAMANHOS = [16, 24, 32, 48, 64, 128, 256];

async function main() {
  if (!fs.existsSync(svg)) {
    console.error('nao achei build/icon.svg');
    process.exit(1);
  }

  const origem = await fsp.readFile(svg);
  const temp = await fsp.mkdtemp(path.join(os.tmpdir(), 'virallens-icone-'));
  const pngs = [];

  for (const t of TAMANHOS) {
    const destino = path.join(temp, `icon-${t}.png`);
    await sharp(origem, { density: 384 })
      .resize(t, t, { fit: 'contain', background: { r: 0, g: 0, b: 0, alpha: 0 } })
      .png({ compressionLevel: 9 })
      .toFile(destino);
    pngs.push(destino);
    console.log('  png', t + 'x' + t);
  }

  const ico = await pngToIco(pngs);
  await fsp.writeFile(path.join(raiz, 'build', 'icon.ico'), ico);
  console.log('  build/icon.ico', (ico.length / 1024).toFixed(1) + ' KB');

  await sharp(origem, { density: 768 })
    .resize(512, 512)
    .png({ compressionLevel: 9 })
    .toFile(path.join(raiz, 'build', 'icon.png'));
  console.log('  build/icon.png 512x512');

  await fsp.copyFile(svg, path.join(raiz, 'renderer', 'logo.svg'));
  console.log('  renderer/logo.svg');

  await fsp.rm(temp, { recursive: true, force: true });
}

main().catch((erro) => {
  console.error(erro);
  process.exit(1);
});
