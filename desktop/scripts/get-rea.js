'use strict';

/**
 * Traz o rea-video para vendor/rea-video (clone raso, so o pacote Python).
 * Rode depois de clonar o ViralLens numa maquina nova: npm run vendor
 */

const fs = require('node:fs');
const path = require('node:path');
const { execFileSync } = require('node:child_process');

const raiz = path.join(__dirname, '..');
const destino = path.join(raiz, 'vendor', 'rea-video');
const REPO = 'https://github.com/JuneYaooo/rea-video.git';

function git(args, cwd) {
  execFileSync('git', args, { cwd, stdio: 'inherit' });
}

if (fs.existsSync(path.join(destino, '.git'))) {
  console.log('atualizando o rea-video...');
  git(['pull', '--ff-only'], destino);
} else {
  console.log('clonando o rea-video...');
  fs.mkdirSync(path.join(raiz, 'vendor'), { recursive: true });
  // --sparse + --filter: traz so o codigo, sem os gigabytes de exemplos
  git(['clone', '--depth', '1', '--filter=blob:none', '--sparse', REPO, destino]);
  git(['sparse-checkout', 'set', 'rea_video'], destino);
}

console.log('rea-video pronto em vendor/rea-video');
