'use strict';

/**
 * O vídeo que é SEU, antes de subir.
 *
 * O ffprobe mede (duração, tamanho, codec, se tem áudio) e o ffmpeg tira 12
 * quadros reais. Os quadros vão densos no começo — 0,5s, 4s e 10s — porque é
 * nos primeiros quinze segundos que o público decide ficar; o resto se espalha
 * até perto do fim. Quando o codec não deixa ler nenhum quadro, o app diz isso
 * e avalia só o que sobrou, em vez de fingir que olhou.
 */

const path = require('node:path');
const fs = require('node:fs');
const fsp = require('node:fs/promises');
const os = require('node:os');
const { execFile } = require('node:child_process');

const QUADROS = 12;
const LARGURA = 640;

const FORMATOS = new Set([
  'mp4', 'mov', 'm4v', 'mkv', 'webm', 'avi', 'flv', 'wmv', 'ts', 'm2ts',
  '3gp', '3g2', 'ogv', 'mpg', 'mpeg', 'vob', 'asf', 'f4v',
]);

class ErroDeVideo extends Error {
  constructor(mensagem, motivo) {
    super(mensagem);
    this.motivo = motivo || '';
  }
}

function rodar(bin, args, { timeout = 120000 } = {}) {
  return new Promise((resolve) => {
    execFile(bin, args, { timeout, maxBuffer: 1024 * 1024 * 32, windowsHide: true },
      (erro, saida, erroSaida) => resolve({
        ok: !erro,
        saida: String(saida || ''),
        erro: String(erroSaida || (erro && erro.message) || ''),
      }));
  });
}

const dois = (n) => String(n).padStart(2, '0');

function paraMmSs(segundos) {
  const s = Math.max(0, Math.round(Number(segundos) || 0));
  const h = Math.floor(s / 3600);
  return h > 0
    ? `${h}:${dois(Math.floor((s % 3600) / 60))}:${dois(s % 60)}`
    : `${dois(Math.floor(s / 60))}:${dois(s % 60)}`;
}

/**
 * Os instantes de onde tirar cada quadro, em milissegundos. Mesma conta do
 * app Android: gancho denso, corpo espalhado.
 */
function instantes(duracaoMs, quantos = QUADROS) {
  const total = Math.max(1000, Math.round(duracaoMs || 0));

  if (total <= 12000) {
    const passos = Math.min(quantos, Math.max(4, Math.floor(total / 1500)));
    const fora = [];
    for (let i = 0; i < passos; i++) {
      const ms = Math.min(Math.max(0, Math.round((total * i) / passos)), total - 200);
      if (!fora.includes(ms)) fora.push(ms);
    }
    return fora;
  }

  const gancho = [500, 4000, 10000].filter((ms) => ms < total);
  const quantosNoCorpo = Math.max(4, quantos - gancho.length);
  const comeco = Math.min(15000, Math.floor(total / 4));
  const fim = Math.max(total - 1500, comeco + 1000);
  const passo = (fim - comeco) / Math.max(1, quantosNoCorpo - 1);

  const corpo = [];
  for (let i = 0; i < quantosNoCorpo; i++) {
    corpo.push(Math.min(Math.round(comeco + passo * i), total - 200));
  }
  return [...new Set([...gancho, ...corpo])].sort((a, b) => a - b).slice(0, quantos);
}

/** O que o ffprobe consegue medir do arquivo. */
async function medirVideo(arquivo, ffprobe) {
  if (!fs.existsSync(arquivo)) throw new ErroDeVideo('Não achei esse arquivo.', 'semArquivo');

  const r = await rodar(ffprobe, [
    '-v', 'error', '-print_format', 'json',
    '-show_format', '-show_streams', arquivo,
  ], { timeout: 30000 });

  if (!r.ok) {
    throw new ErroDeVideo('O ffprobe não conseguiu abrir esse arquivo: ' + r.erro.split('\n')[0], 'naoAbriu');
  }

  let d = {};
  try { d = JSON.parse(r.saida); } catch { d = {}; }
  const fluxos = d.streams || [];
  const imagem = fluxos.find((s) => s.codec_type === 'video');
  const som = fluxos.find((s) => s.codec_type === 'audio');
  if (!imagem) throw new ErroDeVideo('Esse arquivo não tem faixa de vídeo.', 'semVideo');

  const segundos = Number(d.format?.duration || imagem.duration || 0);
  const bytes = Number(d.format?.size || 0) || (await fsp.stat(arquivo)).size;
  const largura = Number(imagem.width || 0);
  const altura = Number(imagem.height || 0);
  const proporcao = largura && altura ? largura / altura : 0;

  return {
    arquivo,
    nome: path.basename(arquivo),
    extensao: path.extname(arquivo).replace('.', '').toLowerCase(),
    bytes,
    segundos,
    duracao: paraMmSs(segundos),
    largura,
    altura,
    proporcao: Math.round(proporcao * 100) / 100,
    formato: proporcao >= 1.5 ? '16:9 (horizontal)'
      : proporcao && proporcao <= 0.7 ? '9:16 (vertical, Shorts)'
      : proporcao ? 'quadrado ou fora do padrão' : 'desconhecido',
    codec: imagem.codec_name || '',
    fps: Math.round(eval1(imagem.r_frame_rate) * 100) / 100,
    temAudio: Boolean(som),
    codecDoAudio: som?.codec_name || '',
    conhecido: FORMATOS.has(path.extname(arquivo).replace('.', '').toLowerCase()),
  };
}

/** "30000/1001" vira 29.97. */
function eval1(fracao) {
  const [a, b] = String(fracao || '0/1').split('/').map(Number);
  if (!b) return a || 0;
  return a / b;
}

/** Tira os 12 quadros e devolve cada um em base64, pronto para a IA olhar. */
async function tirarQuadros(medida, ffmpeg, { quantos = QUADROS } = {}) {
  const pasta = await fsp.mkdtemp(path.join(os.tmpdir(), 'virallens-quadros-'));
  const marcas = instantes(medida.segundos * 1000, quantos);
  const quadros = [];

  try {
    for (let i = 0; i < marcas.length; i++) {
      const ms = marcas[i];
      const saida = path.join(pasta, `q${dois(i)}.jpg`);
      const r = await rodar(ffmpeg, [
        '-nostdin', '-y',
        '-ss', (ms / 1000).toFixed(3),
        '-i', medida.arquivo,
        '-frames:v', '1',
        '-vf', `scale=${LARGURA}:-2:flags=bicubic`,
        '-q:v', '5',
        saida,
      ], { timeout: 60000 });

      if (!r.ok || !fs.existsSync(saida)) continue;
      const buf = await fsp.readFile(saida);
      if (buf.length < 800) continue;      // quadro preto ou vazio
      quadros.push({
        ms,
        tempo: paraMmSs(ms / 1000),
        mime: 'image/jpeg',
        base64: buf.toString('base64'),
      });
    }
  } finally {
    fsp.rm(pasta, { recursive: true, force: true }).catch(() => {});
  }

  return quadros;
}

/** Converte para MP4 H.264, para o arquivo que nenhum player da casa abre. */
async function converterParaMp4(arquivo, ffmpeg, aoAndar) {
  const destino = arquivo.replace(/\.[^.]+$/, '') + '-h264.mp4';
  if (aoAndar) aoAndar('convertendo para MP4 (H.264)...');
  const r = await rodar(ffmpeg, [
    '-nostdin', '-y', '-i', arquivo,
    '-c:v', 'libx264', '-preset', 'veryfast', '-crf', '21',
    '-pix_fmt', 'yuv420p', '-c:a', 'aac', '-b:a', '160k',
    '-movflags', '+faststart', destino,
  ], { timeout: 900000 });
  if (!r.ok) throw new ErroDeVideo('A conversão falhou: ' + r.erro.split('\n').slice(-2).join(' '), 'conversao');
  return destino;
}

module.exports = { medirVideo, tirarQuadros, converterParaMp4, instantes, paraMmSs, ErroDeVideo, QUADROS };
