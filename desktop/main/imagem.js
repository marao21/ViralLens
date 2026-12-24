'use strict';

/**
 * A capa, medida — não lida.
 *
 * O ffmpeg tem um filtro chamado signalstats que devolve número puro sobre a
 * imagem: o quanto ela é clara, o quanto separa claro de escuro e o quanto a
 * cor é viva. Com isso, "sua capa tem pouco contraste" deixa de ser opinião da
 * IA e vira "a sua tem 28; as que estouraram no seu nicho têm 61".
 *
 * Nada aqui passa pela API do YouTube, então não custa cota. A thumbnail dos
 * concorrentes vem de i.ytimg.com, que é aberto.
 */

const path = require('node:path');
const fs = require('node:fs');
const fsp = require('node:fs/promises');
const os = require('node:os');
const { execFile } = require('node:child_process');

function rodar(bin, args, cwd) {
  return new Promise((resolve) => {
    execFile(bin, args, { cwd, timeout: 30000, windowsHide: true },
      (erro) => resolve(!erro));
  });
}

// O vídeo digital guarda o preto em 16 e o branco em 235: a faixa útil é 219.
const FAIXA = 219;
const PRETO = 16;
const SAT_CHEIA = 119;

const entre0e100 = (n) => Math.max(0, Math.min(100, Math.round(n)));

/**
 * Mede um arquivo de imagem. Devolve null quando o ffmpeg não consegue abrir,
 * porque chutar número aqui seria pior do que não ter número.
 */
async function medirImagem(arquivo, ffmpeg) {
  if (!fs.existsSync(arquivo)) return null;

  // O filtro do ffmpeg usa ':' para separar opção, então caminho com "C:" nao
  // entra. Rodamos dentro da pasta e usamos so o nome do arquivo.
  const pasta = path.dirname(arquivo);
  const nome = path.basename(arquivo);
  const saida = `stats-${process.pid}-${Date.now()}.txt`;
  const caminhoDaSaida = path.join(pasta, saida);

  const ok = await rodar(ffmpeg, [
    '-v', 'error', '-y', '-i', nome,
    '-vf', `signalstats,metadata=print:file=${saida}`,
    '-f', 'null', '-',
  ], pasta);

  if (!ok || !fs.existsSync(caminhoDaSaida)) return null;

  let texto = '';
  try { texto = await fsp.readFile(caminhoDaSaida, 'utf8'); } catch { return null; }
  fsp.rm(caminhoDaSaida, { force: true }).catch(() => {});

  const campos = {};
  for (const linha of texto.split('\n')) {
    const m = linha.match(/lavfi\.signalstats\.([A-Z]+)=([\d.-]+)/);
    if (m) campos[m[1]] = Number(m[2]);
  }
  if (campos.YAVG == null) return null;

  return {
    brilho: entre0e100(((campos.YAVG - PRETO) / FAIXA) * 100),
    contraste: entre0e100((((campos.YHIGH ?? campos.YMAX) - (campos.YLOW ?? campos.YMIN)) / FAIXA) * 100),
    saturacao: entre0e100((campos.SATAVG / SAT_CHEIA) * 100),
  };
}

/** Mede uma imagem que veio em base64 (a capa que o usuário subiu). */
async function medirBase64(base64, mime, ffmpeg) {
  const ext = /png/i.test(mime) ? 'png' : /webp/i.test(mime) ? 'webp' : 'jpg';
  const pasta = await fsp.mkdtemp(path.join(os.tmpdir(), 'virallens-capa-'));
  const arquivo = path.join(pasta, 'capa.' + ext);
  try {
    await fsp.writeFile(arquivo, Buffer.from(base64, 'base64'));
    return await medirImagem(arquivo, ffmpeg);
  } catch {
    return null;
  } finally {
    fsp.rm(pasta, { recursive: true, force: true }).catch(() => {});
  }
}

/**
 * Mede a capa de vários vídeos do YouTube de uma vez, para ter com o que
 * comparar. Baixa de i.ytimg.com, fora da API: não gasta cota.
 */
async function medirCapasDoYouTube(ids, ffmpeg, { quantos = 12 } = {}) {
  const escolhidos = ids.filter(Boolean).slice(0, quantos);
  if (!escolhidos.length) return null;

  const pasta = await fsp.mkdtemp(path.join(os.tmpdir(), 'virallens-capas-'));
  const medidas = [];
  try {
    for (const id of escolhidos) {
      let buf = null;
      for (const url of [
        `https://i.ytimg.com/vi/${id}/maxresdefault.jpg`,
        `https://i.ytimg.com/vi/${id}/hqdefault.jpg`,
      ]) {
        try {
          const r = await fetch(url);
          if (!r.ok) continue;
          const b = Buffer.from(await r.arrayBuffer());
          if (b.length > 2000) { buf = b; break; }
        } catch { /* tenta a proxima */ }
      }
      if (!buf) continue;
      const arquivo = path.join(pasta, `${id}.jpg`);
      await fsp.writeFile(arquivo, buf);
      const m = await medirImagem(arquivo, ffmpeg);
      if (m) medidas.push(m);
    }
  } finally {
    fsp.rm(pasta, { recursive: true, force: true }).catch(() => {});
  }

  if (medidas.length < 3) return null;

  const mediana = (nums) => {
    const ok = nums.slice().sort((a, b) => a - b);
    const meio = Math.floor(ok.length / 2);
    return ok.length % 2 ? ok[meio] : Math.round((ok[meio - 1] + ok[meio]) / 2);
  };

  return {
    amostra: medidas.length,
    brilho: mediana(medidas.map((m) => m.brilho)),
    contraste: mediana(medidas.map((m) => m.contraste)),
    saturacao: mediana(medidas.map((m) => m.saturacao)),
  };
}

module.exports = { medirImagem, medirBase64, medirCapasDoYouTube };
