'use strict';

const { app, BrowserWindow, ipcMain, shell, nativeTheme } = require('electron');
const path = require('node:path');
const fs = require('node:fs');
const os = require('node:os');
const fsp = require('node:fs/promises');
const { spawn, execFile } = require('node:child_process');

const youtube = require('./youtube');
const ia = require('./ia');
const video = require('./video');
const painel = require('./painel');
const imagem = require('./imagem');

const IS_PACKAGED = app.isPackaged;

// ---------------------------------------------------------------- paths ----

/** O .ico so existe fora do pacote; instalado, a janela herda o icone do .exe. */
function iconeDaJanela() {
  const caminho = path.join(__dirname, '..', 'build', 'icon.ico');
  return fs.existsSync(caminho) ? caminho : undefined;
}

/** Onde mora o rea-video: dentro do repo em dev, em resources/ no .exe. */
function reaRoot() {
  return IS_PACKAGED
    ? path.join(process.resourcesPath, 'rea-video')
    : path.join(__dirname, '..', 'vendor', 'rea-video');
}

/** Onde mora o ffmpeg embutido: no repo em dev, em resources/ no .exe. */
function ffmpegRoot() {
  return IS_PACKAGED
    ? path.join(process.resourcesPath, 'ffmpeg')
    : path.join(__dirname, '..', 'vendor', 'ffmpeg');
}

/** Onde mora o HyperFrames embutido (render de video em codigo). */
function hyperRoot() {
  return IS_PACKAGED
    ? path.join(process.resourcesPath, 'hyperframes')
    : path.join(__dirname, '..', 'vendor', 'hyperframes');
}

/**
 * O ffmpeg embutido, se veio junto; senao o que estiver no PATH da maquina.
 * O rea-video chama "ffmpeg" por nome, entao quem resolve de verdade e o PATH
 * que montamos em rodarComLog.
 */
function ffmpegBin(nome = 'ffmpeg') {
  const nosso = path.join(ffmpegRoot(), `${nome}.exe`);
  return fs.existsSync(nosso) ? nosso : nome;
}

const dataDir = () => app.getPath('userData');

// Relatorio e coisa do usuario, nao do app: vai para Documentos, onde ele
// acha sem precisar saber o que e AppData.
const pastaDosRelatorios = () => path.join(app.getPath('documents'), 'ViralLens', 'relatorios');
const venvDir = () => path.join(dataDir(), 'venv');
const venvPython = () => path.join(venvDir(), 'Scripts', 'python.exe');
const analisesDir = () => path.join(dataDir(), 'analises');
const prefsFile = () => path.join(dataDir(), 'prefs.json');
const salvosFile = () => path.join(dataDir(), 'salvos.json');
const cacheFile = () => path.join(dataDir(), 'cache-ia.json');
const cacheYoutubeFile = () => path.join(dataDir(), 'cache-youtube.json');
const feedsFile = () => path.join(dataDir(), 'feeds.json');
const acervoFile = () => path.join(dataDir(), 'acervo-do-dia.json');


// ------------------------------------------------------- hyperframes ----

const projetosDir = () => path.join(dataDir(), 'producoes');
const hyperConfigDir = () => path.join(dataDir(), 'hyperframes');

/** O navegador que o HyperFrames usa para desenhar os quadros. O Edge vem em
 *  todo Windows 10/11, entao ele e o ultimo recurso que sempre existe. */
function navegadorParaRender() {
  const candidatos = [
    process.env.HYPERFRAMES_BROWSER_PATH,
    'C:\\Program Files\\Google\\Chrome\\Application\\chrome.exe',
    'C:\\Program Files (x86)\\Google\\Chrome\\Application\\chrome.exe',
    'C:\\Program Files (x86)\\Microsoft\\Edge\\Application\\msedge.exe',
    'C:\\Program Files\\Microsoft\\Edge\\Application\\msedge.exe',
  ];
  return candidatos.find((c) => c && fs.existsSync(c)) || '';
}

/** O HyperFrames exige Node >= 22.19; quem fornece e o proprio Electron,
 *  rodado como Node puro. Assim nao exigimos Node instalado na maquina. */
function ambienteHyper(extra = {}) {
  const navegador = navegadorParaRender();
  return ambienteBase({
    HYPERFRAMES_CONFIG_DIR: hyperConfigDir(),
    HYPERFRAMES_FFMPEG_PATH: ffmpegBin('ffmpeg'),
    HYPERFRAMES_FFPROBE_PATH: ffmpegBin('ffprobe'),
    HYPERFRAMES_NO_UPDATE_CHECK: '1',
    HYPERFRAMES_NO_TELEMETRY: '1',
    HYPERFRAMES_SKIP_SKILLS: '1',
    ...(navegador ? { HYPERFRAMES_BROWSER_PATH: navegador } : {}),
    ...(fs.existsSync(venvPython()) ? { HYPERFRAMES_PYTHON: venvPython() } : {}),
    ELECTRON_RUN_AS_NODE: '1',
    ...extra,
  });
}

const hyperCli = () => path.join(hyperRoot(), 'bin', 'hyperframes.mjs');

const hyperPronto = () => fs.existsSync(hyperCli()) && Boolean(navegadorParaRender());

/** Roda o HyperFrames com o Node que mora dentro do Electron. */
function rodarHyper(id, args, cwd) {
  return rodarComLog(id, process.execPath, [hyperCli(), ...args], {
    cwd: cwd || projetosDir(),
    env: ambienteHyper(),
  });
}

// ----------------------------------------------------------- cota do dia ---

const cotaFile = () => path.join(dataDir(), 'cota.json');

/**
 * O dia como o YouTube conta: a cota zera a meia-noite no horario do Pacifico,
 * nao no nosso. Sem isso o registro reseta na hora errada e o teto nao vale.
 */
function diaDoPacifico(quando = new Date()) {
  return new Intl.DateTimeFormat('en-CA', {
    timeZone: 'America/Los_Angeles', year: 'numeric', month: '2-digit', day: '2-digit',
  }).format(quando);
}

/**
 * As chaves do YouTube, na ordem em que serao usadas.
 *
 * Cada projeto do Google Cloud tem o seu proprio teto de 10.000 por dia, entao
 * duas chaves de projetos diferentes valem 20.000. O campo antigo, de uma
 * chave so, continua valendo e entra como a primeira da lista.
 */
function chavesDoYoutube(prefs) {
  const p = prefs || lerPrefs();
  const lista = Array.isArray(p.chavesYoutube) ? p.chavesYoutube : [];
  const todas = [...lista, p.youtubeApiKey]
    .map((k) => String(k || '').trim())
    .filter(Boolean);
  return [...new Set(todas)];
}

// A chave inteira ja mora no prefs.json; na contabilidade guardamos so o
// rabicho, que basta para separar uma da outra sem repetir o segredo.
const rabicho = (chave) => String(chave || '').slice(-8);

const TETO_DE_UMA_CHAVE = (prefs) => Number((prefs || lerPrefs()).cotaDiaria) || 10000;

function lerCota() {
  const hoje = diaDoPacifico();
  let d = {};
  try { d = JSON.parse(fs.readFileSync(cotaFile(), 'utf-8')); } catch { d = {}; }
  if (d.dia !== hoje) return { dia: hoje, porChave: {} };

  // arquivo do formato antigo, de uma chave so: vira a conta da primeira
  if (!d.porChave && (d.gasto || d.chamadas)) {
    const primeira = rabicho(chavesDoYoutube()[0] || 'unica');
    return { dia: hoje, porChave: { [primeira]: { gasto: Number(d.gasto) || 0, chamadas: Number(d.chamadas) || 0 } } };
  }
  return { dia: hoje, porChave: d.porChave || {} };
}

function gravarCota(c) {
  try {
    fs.mkdirSync(dataDir(), { recursive: true });
    fs.writeFileSync(cotaFile(), JSON.stringify(c), 'utf-8');
  } catch { /* se nao der para gravar, o teto so vale nesta sessao */ }
  return c;
}

const gastoDe = (c, chave) => Number(c.porChave[rabicho(chave)]?.gasto) || 0;

/** A primeira chave que ainda tem espaco hoje. */
function chaveComEspaco(prefs, { usarReserva = false } = {}) {
  const p = prefs || lerPrefs();
  const c = lerCota();
  const teto = TETO_DE_UMA_CHAVE(p);
  const reserva = usarReserva ? 0 : (Number(p.reservaDeCota) || 0);
  const todas = chavesDoYoutube(p);
  // a reserva vale para o conjunto, nao para cada chave: so pesa na ultima
  return todas.find((k, i) => {
    const folga = teto - gastoDe(c, k) - (i === todas.length - 1 ? reserva : 0);
    return folga > 0;
  }) || todas[0] || '';
}

function gastarCota(unidades, chave) {
  const n = Math.max(0, Math.round(Number(unidades) || 0));
  const alvo = chave || chaveComEspaco(null, { usarReserva: true });
  const c = lerCota();
  const fp = rabicho(alvo);
  const antes = c.porChave[fp] || { gasto: 0, chamadas: 0 };
  c.porChave[fp] = { gasto: antes.gasto + n, chamadas: antes.chamadas + 1 };
  return gravarCota(c);
}

/** Lanca de uma vez o que cada chave gastou numa busca. */
function gastarPorChave(mapa) {
  if (!mapa || !mapa.size) return lerCota();
  const c = lerCota();
  for (const [chave, n] of mapa) {
    const fp = rabicho(chave);
    const antes = c.porChave[fp] || { gasto: 0, chamadas: 0 };
    c.porChave[fp] = { gasto: Math.max(0, antes.gasto + Math.round(n)), chamadas: antes.chamadas + 1 };
  }
  return gravarCota(c);
}

/**
 * A carteira que o motor usa: enquanto uma chave tiver espaco ela e a da vez,
 * e quando o Google disser que acabou a proxima assume sozinha.
 */
function carteiraDoYoutube(prefs, { usarReserva = false } = {}) {
  const p = prefs || lerPrefs();
  const c = lerCota();
  const teto = TETO_DE_UMA_CHAVE(p);
  const reserva = usarReserva ? 0 : (Number(p.reservaDeCota) || 0);
  const todas = chavesDoYoutube(p);
  const vivas = todas.filter((k, i) => teto - gastoDe(c, k) - (i === todas.length - 1 ? reserva : 0) > 0);
  const fila = vivas.length ? vivas : todas.slice(0, 1);

  let i = 0;
  const gasto = new Map();
  return {
    atual: () => fila[i] || '',
    trocar() { i += 1; return i < fila.length; },
    gastou(n) {
      const k = fila[i];
      if (k) gasto.set(k, (gasto.get(k) || 0) + n);
    },
    fechar: () => gasto,
    quantas: fila.length,
    sobrando: () => fila.length - i,
  };
}

/** Quanto ainda da para gastar hoje, somando as chaves e tirando a reserva. */
function sobraDeCota(prefs, { usarReserva = false } = {}) {
  const p = prefs || lerPrefs();
  const teto = TETO_DE_UMA_CHAVE(p);
  const reserva = usarReserva ? 0 : (Number(p.reservaDeCota) || 0);
  const c = lerCota();
  const total = chavesDoYoutube(p).reduce((soma, k) => soma + Math.max(0, teto - gastoDe(c, k)), 0);
  return Math.max(0, total - reserva);
}

/**
 * Trava antes de gastar. `usarReserva` e para o que custa pouco e o usuario
 * precisa sempre poder fazer: analisar um video, ler comentarios.
 */
function podeGastar(custo, prefs, opcoes) {
  const sobra = sobraDeCota(prefs, opcoes);
  if (sobra >= custo) return { ok: true, sobra };
  const e = estadoDaCota(prefs);
  return {
    ok: false,
    sobra,
    mensagem: `Parei para não estourar a cota do YouTube: já foram ${e.gasto.toLocaleString('pt-BR')} de `
      + `${e.teto.toLocaleString('pt-BR')} hoje`
      + (e.chaves > 1 ? ` (somando as suas ${e.chaves} chaves)` : '')
      + (opcoes?.usarReserva ? '' : `, e ${(Number((prefs || lerPrefs()).reservaDeCota) || 0).toLocaleString('pt-BR')} ficam reservados para análise`)
      + '. Ela volta à meia-noite no horário do Pacífico.',
  };
}

/** O resumo que a tela mostra. */
function estadoDaCota(prefs) {
  const p = prefs || lerPrefs();
  const c = lerCota();
  const porChave = TETO_DE_UMA_CHAVE(p);
  const todas = chavesDoYoutube(p);
  const detalhe = todas.map((k, i) => ({
    // so o rabicho sai daqui: a tela nunca precisa da chave inteira
    fim: rabicho(k).slice(-4),
    posicao: i + 1,
    gasto: gastoDe(c, k),
    teto: porChave,
    acabou: gastoDe(c, k) >= porChave,
  }));
  return {
    dia: c.dia,
    gasto: detalhe.reduce((n, x) => n + x.gasto, 0),
    teto: porChave * Math.max(1, todas.length),
    tetoPorChave: porChave,
    chaves: todas.length,
    porChave: detalhe,
    emUso: detalhe.find((x) => !x.acabou)?.posicao || todas.length,
    reserva: Number(p.reservaDeCota) || 0,
    sobra: sobraDeCota(p),
    sobraComReserva: sobraDeCota(p, { usarReserva: true }),
    buscas: detalhe.reduce((n, x) => n + (c.porChave[rabicho(todas[x.posicao - 1])]?.chamadas || 0), 0),
  };
}

// ---------------------------------------------------------------- prefs ----

const PREFS_PADRAO = {
  // chaves
  youtubeApiKey: '',

  // IA: qual provedor usar, e a chave e o modelo de cada um
  provedor: 'gemini',
  chaves: {},
  modelos: {},
  baseCustom: '',

  // filtros que o Explorar lembra
  nicho: 'todos',
  // as palavras-chave de busca, um conjunto por nicho; vazio = o app usa as
  // palavras do proprio nicho
  palavrasPorNicho: {},
  palavras: [],
  pais: 'BR',
  duracao: 'medio',
  canal: 'todos',
  // 1M+ era o padrao e matava os nichos de palavra: medido, 124 videos de
  // Psicologia no acervo do dia, 1 chega a um milhao. O interessante neste app
  // e o multiplicador, nao o numero absoluto.
  views: '100k',
  ordem: 'outlier',
  dias: 90,

  // quanto de cota do YouTube uma busca pode gastar, e quando ela para de cavar
  orcamento: 1500,
  alvo: 400,

  // o teto do dia inteiro, nao so de uma busca. A chave tem 10.000 por dia e
  // zera a meia-noite do Pacifico; a reserva fica guardada para analise de
  // video, que custa pouco mas nao pode ficar sem.
  cotaDiaria: 10000,
  reservaDeCota: 1000,
  canaisPorVez: 60,

  // aut\u00f3psia profunda
  pythonPath: '',
  idiomaRelatorio: 'en',
  usarVlmNoRea: true,
};

function lerPrefs() {
  try {
    return { ...PREFS_PADRAO, ...JSON.parse(fs.readFileSync(prefsFile(), 'utf8')) };
  } catch {
    return { ...PREFS_PADRAO };
  }
}

async function gravarPrefs(novas) {
  const juntas = { ...lerPrefs(), ...novas };
  await fsp.mkdir(dataDir(), { recursive: true });
  await fsp.writeFile(prefsFile(), JSON.stringify(juntas, null, 2), 'utf8');
  return juntas;
}

async function lerJson(arquivo, padrao) {
  try {
    return JSON.parse(await fsp.readFile(arquivo, 'utf8'));
  } catch {
    return padrao;
  }
}

async function gravarJson(arquivo, valor) {
  await fsp.mkdir(path.dirname(arquivo), { recursive: true });
  await fsp.writeFile(arquivo, JSON.stringify(valor, null, 2), 'utf8');
}

// ------------------------------------------------------------ utilitarios --

/**
 * O ambiente que todo processo filho herda. O ffmpeg embutido entra na frente
 * do PATH porque o rea-video o chama por nome, de dentro do Python.
 */
function ambienteBase(extra = {}) {
  const caminhos = [ffmpegRoot(), process.env.PATH || ''].filter(Boolean);
  return {
    ...process.env,
    PATH: caminhos.join(path.delimiter),
    PYTHONIOENCODING: 'utf-8',
    PYTHONUNBUFFERED: '1',
    ...extra,
  };
}

function rodar(cmd, args, opcoes = {}) {
  return new Promise((resolve) => {
    execFile(cmd, args, { windowsHide: true, timeout: 20000, ...opcoes, env: ambienteBase(opcoes.env) }, (erro, stdout, stderr) => {
      resolve({ ok: !erro, stdout: String(stdout || ''), stderr: String(stderr || '') });
    });
  });
}

async function acharPython() {
  const prefs = lerPrefs();
  const candidatos = [];
  if (prefs.pythonPath) candidatos.push(prefs.pythonPath);
  candidatos.push('python', 'python3');

  for (const c of candidatos) {
    const r = await rodar(c, ['-c', 'import sys;print(sys.version_info[0],sys.version_info[1],sys.executable)']);
    if (!r.ok) continue;
    const p = r.stdout.trim().split(/\s+/);
    if (Number(p[0]) === 3 && Number(p[1]) >= 10) return p.slice(2).join(' ') || c;
  }
  for (const v of ['-3.12', '-3.11', '-3.10', '-3']) {
    const r = await rodar('py', [v, '-c', 'import sys;print(sys.version_info[0],sys.version_info[1],sys.executable)']);
    if (!r.ok) continue;
    const p = r.stdout.trim().split(/\s+/);
    if (Number(p[0]) === 3 && Number(p[1]) >= 10) return p.slice(2).join(' ');
  }
  return '';
}

const temFfmpeg = async () => {
  if (fs.existsSync(path.join(ffmpegRoot(), 'ffmpeg.exe'))) return true;
  return (await rodar('ffmpeg', ['-version'])).ok;
};

function ytDlpCmd() {
  const noVenv = path.join(venvDir(), 'Scripts', 'yt-dlp.exe');
  return fs.existsSync(noVenv) ? noVenv : 'yt-dlp';
}

async function temYtDlp() {
  if (fs.existsSync(path.join(venvDir(), 'Scripts', 'yt-dlp.exe'))) return true;
  return (await rodar('yt-dlp', ['--version'])).ok;
}

/**
 * O ambiente so serve se o rea_video estiver mesmo dentro do venv.
 * Olhar o site-packages e mais honesto que confiar num arquivo de marca.
 */
const venvPronto = () =>
  fs.existsSync(venvPython()) &&
  fs.existsSync(path.join(venvDir(), 'Lib', 'site-packages', 'rea_video'));

function slug(texto) {
  return String(texto)
    .normalize('NFD').replace(/[\u0300-\u036f]/g, '')
    .replace(/[^a-zA-Z0-9]+/g, '-').replace(/^-+|-+$/g, '')
    .toLowerCase().slice(0, 50) || 'video';
}

// ------------------------------------------------------- processos longos --

const emAndamento = new Map();
const janela = () => BrowserWindow.getAllWindows()[0] || null;

function avisar(canal, carga) {
  const w = janela();
  if (w && !w.isDestroyed()) w.webContents.send(canal, carga);
}

function rodarComLog(id, cmd, args, opcoes = {}) {
  return new Promise((resolve) => {
    const filho = spawn(cmd, args, {
      windowsHide: true,
      ...opcoes,
      env: ambienteBase(opcoes.env),
    });
    emAndamento.set(id, filho);

    let saida = '';
    let resto = '';
    const consumir = (buf, fluxo) => {
      const texto = resto + buf.toString('utf8');
      const linhas = texto.split(/\r?\n/);
      resto = linhas.pop() || '';
      for (const linha of linhas) {
        saida += linha + '\n';
        avisar('log', { id, fluxo, linha });
      }
    };

    filho.stdout.on('data', (b) => consumir(b, 'out'));
    filho.stderr.on('data', (b) => consumir(b, 'err'));
    filho.on('error', (erro) => {
      avisar('log', { id, fluxo: 'err', linha: `falhou ao iniciar: ${erro.message}` });
      emAndamento.delete(id);
      resolve({ code: -1, saida, erro: erro.message });
    });
    filho.on('close', (code) => {
      if (resto) {
        saida += resto + '\n';
        avisar('log', { id, fluxo: 'out', linha: resto });
      }
      emAndamento.delete(id);
      resolve({ code, saida });
    });
  });
}

function matar(id) {
  const filho = emAndamento.get(id);
  if (!filho) return false;
  try {
    spawn('taskkill', ['/pid', String(filho.pid), '/t', '/f'], { windowsHide: true });
  } catch {
    filho.kill('SIGTERM');
  }
  return true;
}

// ------------------------------------------------------------- ambiente ---

ipcMain.handle('ambiente:checar', async () => {
  const prefs = lerPrefs();
  return {
    python: await acharPython(),
    ffmpeg: await temFfmpeg(),
    ffmpegEmbutido: fs.existsSync(path.join(ffmpegRoot(), 'ffmpeg.exe')),
    ytdlp: await temYtDlp(),
    venv: venvPronto(),
    hyperframes: hyperPronto(),
    navegadorRender: path.basename(navegadorParaRender() || '') || null,
    producoesDir: projetosDir(),
    temChaveYoutube: chavesDoYoutube(prefs).length > 0,
    cota: estadoDaCota(prefs),
    temIA: ia.temIA(prefs),
    provedores: ia.PROVEDORES,
    dataDir: dataDir(),
    analisesDir: analisesDir(),
    nichos: youtube.NICHOS,
    paises: youtube.PAISES,
    prefs,
    versao: app.getVersion(),
  };
});

ipcMain.handle('setup:instalar', async () => {
  const id = 'setup';
  const python = await acharPython();
  if (!python) return { ok: false, mensagem: 'Não achei Python 3.10 ou mais novo nesta máquina. Instale em python.org e tente de novo.' };

  await fsp.mkdir(dataDir(), { recursive: true });

  if (!fs.existsSync(venvPython())) {
    avisar('log', { id, fluxo: 'out', linha: '>> criando ambiente Python em ' + venvDir() });
    const r = await rodarComLog(id, python, ['-m', 'venv', venvDir()]);
    if (r.code !== 0) return { ok: false, mensagem: 'Não consegui criar o ambiente Python (venv).' };
  }

  avisar('log', { id, fluxo: 'out', linha: '>> atualizando o pip' });
  await rodarComLog(id, venvPython(), ['-m', 'pip', 'install', '--upgrade', 'pip', 'wheel']);

  // Copia o pacote para dentro do venv (nada de -e): no portátil a pasta de origem
  // é temporária e some quando o app fecha.
  avisar('log', { id, fluxo: 'out', linha: '>> instalando o rea-video (baixa uns 300 MB na primeira vez)' });
  const inst = await rodarComLog(id, venvPython(), ['-m', 'pip', 'install', reaRoot() + '[ocr,asr]']);
  if (inst.code !== 0) {
    avisar('log', { id, fluxo: 'out', linha: '>> tentando sem os extras de OCR e transcrição' });
    const simples = await rodarComLog(id, venvPython(), ['-m', 'pip', 'install', reaRoot()]);
    if (simples.code !== 0) return { ok: false, mensagem: 'A instalação do rea-video falhou. Veja o log.' };
  }

  await rodarComLog(id, venvPython(), ['-m', 'pip', 'install', '--force-reinstall', '--no-deps', reaRoot()]);

  avisar('log', { id, fluxo: 'out', linha: '>> instalando o yt-dlp' });
  await rodarComLog(id, venvPython(), ['-m', 'pip', 'install', '--upgrade', 'yt-dlp']);

  // rapidocr arrasta o opencv com GUI e briga com o headless: desempata aqui.
  await rodarComLog(id, venvPython(), ['-m', 'pip', 'install', '--force-reinstall', '--no-deps', 'opencv-python-headless>=4.8,<5']);

  await fsp.writeFile(path.join(dataDir(), '.instalado'), new Date().toISOString(), 'utf8');
  avisar('log', { id, fluxo: 'out', linha: '>> pronto' });
  return { ok: true };
});

// -------------------------------------------------------------- youtube ---

function semIA() {
  return {
    ok: false,
    motivo: 'semIA',
    mensagem: 'Nenhuma IA configurada. Escolha um provedor em Configurações — tem opção grátis.',
  };
}

function erroAmigavel(erro) {
  return { ok: false, mensagem: erro?.message || String(erro), motivo: erro?.motivo || '' };
}

ipcMain.handle('yt:descobrir', async (_e, filtros) => {
  const prefs = lerPrefs();
  // nicho que saiu da lista (Musica, por exemplo) nao pode travar a busca
  if (filtros?.nicho && !youtube.NICHOS.some((n) => n.id === filtros.nicho)) filtros.nicho = 'todos';
  if (!chavesDoYoutube(prefs).length) {
    return { ok: false, motivo: 'semChave', mensagem: 'Falta a chave da YouTube Data API. Coloque em Configurações.' };
  }
  // o teto do dia manda: o orcamento da busca nunca passa do que sobrou
  const pedido = Number(filtros?.orcamento) || Number(prefs.orcamento) || 1500;
  const sobra = sobraDeCota(prefs);
  if (sobra <= 0) {
    const t = podeGastar(1, prefs);
    return { ok: false, motivo: 'semCota', mensagem: t.mensagem, cota: estadoDaCota(prefs) };
  }
  const orcamento = Math.min(pedido, sobra);

  // A carteira: a chave da vez trabalha ate o Google dizer que acabou, e a
  // proxima assume sem o usuario fazer nada.
  const bolso = carteiraDoYoutube(prefs);

  try {
    const r = await youtube.descobrir({
      ...(filtros || {}),
      orcamento,
      canaisPorVez: Number(filtros?.canaisPorVez) || Number(prefs.canaisPorVez) || 60,
    }, bolso, {
      aoProgresso: (p) => avisar('feed:progresso', p),
      aoLote: (itens) => avisar('feed:lote', itens),
    });
    // cada chave leva o que ela mesma gastou
    gastarPorChave(bolso.fechar());
    // tudo que foi lido entra no acervo do dia, inclusive o que nao passou
    await guardarNoAcervo(r.medidos);
    const { medidos: _lidos, ...semOsMedidos } = r;
    return { ok: true, ...semOsMedidos, orcamentoUsado: orcamento, cota: estadoDaCota(prefs) };
  } catch (erro) {
    // mesmo quebrando no meio, o que ja foi gasto precisa ser contado
    // Chave errada nao chegou a gastar nada; quebrar no meio da varredura sim.
    const semGastar = ['semChave', 'keyInvalid', 'accessNotConfigured'].includes(erro?.motivo);
    const naCarteira = bolso.fechar();
    if (naCarteira.size) gastarPorChave(naCarteira);
    else gastarCota(erro?.quotaGasta ?? (semGastar ? 0 : orcamento));
    return { ...erroAmigavel(erro), cota: estadoDaCota(prefs) };
  }
});

ipcMain.handle('yt:porLink', async (_e, link) => {
  const prefs = lerPrefs();

  // Sem chave, sem cota ou com a chave recusada, ainda da para abrir o video
  // pelo oEmbed publico: vem titulo, canal e capa, e a tela avisa que os
  // numeros nao vieram. Antes disso, link sem chave simplesmente nao abria.
  const porFora = async (motivo, mensagem) => {
    try {
      return { ok: true, video: await youtube.porOembed(link), semMedicao: true, motivo, aviso: mensagem };
    } catch {
      return { ok: false, motivo, mensagem };
    }
  };

  if (!chavesDoYoutube(prefs).length) {
    return porFora('semChave',
      'Sem a chave da YouTube Data API só dá para ver título, canal e capa. Os números ficam de fora.');
  }
  try {
    const t = podeGastar(2, prefs, { usarReserva: true });
    if (!t.ok) return porFora('semCota', t.mensagem + ' Abri só com o que o YouTube dá de graça.');
    const video = await youtube.porLink(link, chaveComEspaco(prefs, { usarReserva: true }));
    gastarCota(2);
    return { ok: true, video };
  } catch (erro) {
    if (['keyInvalid', 'accessNotConfigured', 'badRequest', 'quotaExceeded'].includes(erro?.motivo)) {
      return porFora(erro.motivo, erro.message + ' Abri só com o que o YouTube dá de graça.');
    }
    return erroAmigavel(erro);
  }
});

/**
 * O dossie completo de um video: tudo que a tela de Analisar mostra.
 *
 * Junta primeiro o que e MEDIDO (historico do canal, comentarios de verdade, a
 * imagem da thumbnail) e so depois chama a IA, em paralelo, com esses dados na mao.
 * Cada pedaco volta sozinho, entao uma analise que falhe nao derruba as outras.
 */
ipcMain.handle('ia:dossie', async (evento, { video, nicho, refazer } = {}) => {
  const prefs = lerPrefs();
  if (!chavesDoYoutube(prefs).length) {
    return { ok: false, motivo: 'semChave', mensagem: 'Falta a chave da YouTube Data API.' };
  }
  if (!ia.temIA(prefs)) return semIA();

  const avisar = (etapa, estado, extra) => {
    if (!evento.sender.isDestroyed()) evento.sender.send('dossie:passo', { etapa, estado, ...extra });
  };

  // ---- o que da para medir ----
  avisar('dados', 'indo');

  const [contexto, coment, imagem] = await Promise.all([
    youtube.historicoDoCanal(video.canalId, chaveComEspaco(prefs, { usarReserva: true }), { videoId: video.id })
      .catch((e) => ({ erro: e.message })),
    youtube.comentarios(video.id, chaveComEspaco(prefs, { usarReserva: true })).catch((e) => ({ ok: false, mensagem: e.message, itens: [] })),
    youtube.baixarThumb(video.id, video.thumb).catch(() => null),
  ]);

  const ctx = contexto?.erro ? null : contexto;
  avisar('dados', 'pronto', {
    canal: Boolean(ctx),
    comentarios: coment?.itens?.length || 0,
    thumb: Boolean(imagem),
  });

  const falhas = {};
  let autopsia = null;

  avisar('autopsia', 'indo');
  try {
    autopsia = await comCache(
      `autopsia2:${prefs.provedor}:${video.id}:${nicho || ''}`,
      () => ia.autopsiaCompleta(video, prefs, { imagem, nicho, contexto: ctx, comentarios: coment }),
      refazer
    );
    avisar('autopsia', 'pronto');
  } catch (erro) {
    falhas.autopsia = erro.message;
    avisar('autopsia', 'falhou', { mensagem: erro.message });
  }

  return {
    ok: true,
    contexto: ctx,
    comentarios: coment,
    temThumb: Boolean(imagem),
    autopsia,
    falhas,
  };
});

/**
 * A investigacao profunda: o que o app original chama de "Inteligencia Agressiva".
 * Vai atras da concorrencia brasileira de verdade (custa cota de busca) e cruza
 * com o historico do canal e os comentarios ja lidos.
 */
ipcMain.handle('ia:profundaDados', async (evento, { video, autopsia, contexto, comentarios, nicho } = {}) => {
  const prefs = lerPrefs();
  if (!chavesDoYoutube(prefs).length) return { ok: false, motivo: 'semChave', mensagem: 'Falta a chave da YouTube Data API.' };
  if (!ia.temIA(prefs)) return semIA();

  const avisar = (etapa, estado, extra) => {
    if (!evento.sender.isDestroyed()) evento.sender.send('dossie:passo', { etapa, estado, ...extra });
  };

  try {
    avisar('busca', 'indo');
    const busca = await ia.buscaBrasileira(video, prefs, { nicho: autopsia?.detectedNiche || nicho });
    avisar('busca', 'pronto', { mensagem: busca });

    avisar('concorrentes', 'indo');
    let concorrentes = [];
    let avisoDaBusca = '';
    try {
      const t = podeGastar(101, prefs);
      if (!t.ok) throw new Error(t.mensagem);
      const r = await youtube.concorrentesNoBrasil(busca, chaveComEspaco(prefs, { usarReserva: true }));
      gastarCota(r.quota ?? 101);
      concorrentes = r.itens;
      avisar('concorrentes', 'pronto', { mensagem: `${concorrentes.length} no Brasil` });
    } catch (erro) {
      avisoDaBusca = erro.message;
      avisar('concorrentes', 'falhou', { mensagem: erro.message });
    }

    avisar('intel', 'indo');
    const dados = await ia.inteligenciaProfunda(video, prefs, {
      contexto, comentarios, busca, concorrentes,
    });
    avisar('intel', 'pronto');

    return { ok: true, dados, busca, concorrentes, avisoDaBusca };
  } catch (erro) {
    return { ok: false, mensagem: erro.message };
  }
});

ipcMain.handle('ia:planoPorNicho', async (_e, { video, nicho, autopsia, contexto } = {}) => {
  const prefs = lerPrefs();
  if (!ia.temIA(prefs)) return semIA();
  try {
    return { ok: true, dados: await ia.planoBrasilPorNicho(video, prefs, { nicho, autopsia, contexto }) };
  } catch (erro) {
    return { ok: false, mensagem: erro.message };
  }
});

ipcMain.handle('ia:ctr', async (_e, { titulo, referencia, nicho, concorrentes } = {}) => {
  const prefs = lerPrefs();
  if (!ia.temIA(prefs)) return semIA();
  try {
    return { ok: true, dados: await ia.notaDeCtr(titulo, prefs, { video: referencia, nicho, concorrentes }) };
  } catch (erro) {
    return { ok: false, mensagem: erro.message };
  }
});

ipcMain.handle('ia:cortes', async (_e, { video, roteiro = '', quantos = 4, comentarios = null, itens = null } = {}) => {
  const prefs = lerPrefs();
  if (!ia.temIA(prefs)) return semIA();
  if (!video || !video.id) return { ok: false, mensagem: 'Abra um vídeo antes de pedir os cortes.' };

  // O publico marca o melhor minuto no comentario. Isso custa 1 de cota e muda
  // a qualidade do corte — mas so vamos buscar se a tela ainda nao tiver.
  let lista = Array.isArray(comentarios) ? comentarios : [];
  if (!lista.length && chavesDoYoutube(prefs).length && podeGastar(1, prefs, { usarReserva: true }).ok) {
    const r = await youtube.comentarios(video.id, chaveComEspaco(prefs, { usarReserva: true }), { quantos: 35 });
    gastarCota(r.quota ?? 1);
    if (r.ok) lista = r.itens;
  }

  // A hora de postar sai contada do feed quando ele tiver videos suficientes.
  // Sem isso o card so sabia chutar "pico padrao do publico brasileiro".
  let medidos = null;
  try {
    const p = painel.painelDoNicho(itens || [], {});
    if (p.ok) medidos = painel.janelasDePostagem(p.horarios);
  } catch { medidos = null; }

  try {
    return { ok: true, dados: await ia.cortesParaShorts(video, prefs, { comentarios: lista, roteiro, quantos, medidos }) };
  } catch (erro) {
    return { ok: false, mensagem: erro.message };
  }
});

ipcMain.handle('painel:contar', (_e, { itens, nome } = {}) => {
  // Conta o que ja esta no feed. Nenhuma chamada, nenhuma cota, nenhuma IA.
  try {
    return { ok: true, dados: painel.painelDoNicho(itens || [], { nome: nome || '' }) };
  } catch (erro) {
    return { ok: false, mensagem: erro.message };
  }
});

ipcMain.handle('ia:prePublicacao', async (_e, { video, autopsia, intel, plano } = {}) => {
  const prefs = lerPrefs();
  if (!ia.temIA(prefs)) return semIA();
  try {
    return { ok: true, dados: await ia.auditarAntesDePublicar(video, autopsia || {}, prefs, { ...(plano || {}), intel }) };
  } catch (erro) {
    return { ok: false, mensagem: erro.message };
  }
});

ipcMain.handle('video:medir', async (_e, caminho) => {
  try {
    return { ok: true, medida: await video.medirVideo(caminho, ffmpegBin('ffprobe')) };
  } catch (erro) {
    return { ok: false, motivo: erro.motivo, mensagem: erro.message };
  }
});

ipcMain.handle('video:auditar', async (e, { caminho, titulo = '', nicho = '', roteiro = '', canais = '', referencia = null } = {}) => {
  const prefs = lerPrefs();
  if (!ia.temIA(prefs)) return semIA();
  const contar = (linha) => e.sender.send('video:andando', linha);

  let medida;
  try {
    contar('lendo o arquivo...');
    medida = await video.medirVideo(caminho, ffmpegBin('ffprobe'));
  } catch (erro) {
    return { ok: false, motivo: erro.motivo, mensagem: erro.message };
  }

  contar('tirando os 12 quadros...');
  let quadros = [];
  try {
    quadros = await video.tirarQuadros(medida, ffmpegBin('ffmpeg'));
  } catch { quadros = []; }

  contar(quadros.length ? `${quadros.length} quadros prontos, mandando para a IA...` : 'nenhum quadro saiu; vou avaliar só o que foi medido...');
  try {
    const dados = await ia.auditarMeuVideo(medida, quadros, prefs, { titulo, nicho, roteiro, canais, referencia });
    return { ok: true, dados };
  } catch (erro) {
    return { ok: false, mensagem: erro.message, medida };
  }
});

ipcMain.handle('video:converter', async (e, caminho) => {
  try {
    const destino = await video.converterParaMp4(caminho, ffmpegBin('ffmpeg'), (l) => e.sender.send('video:andando', l));
    return { ok: true, caminho: destino };
  } catch (erro) {
    return { ok: false, mensagem: erro.message };
  }
});

ipcMain.handle('ia:estudioCapa', async (_e, { video, autopsia, titulo = '', personagem = '', angulo = '', foto = null, gerar = true } = {}) => {
  const prefs = lerPrefs();
  if (!video?.id) return { ok: false, mensagem: 'Abra um vídeo antes de desenhar a capa.' };

  // A thumb da referencia vem do YouTube direto, fora da API: nao custa cota.
  const referencia = await youtube.baixarThumb(video.id, video.thumb).catch(() => null);

  const pedido = ia.pedidoDeCapa(video, autopsia || {}, {
    titulo, personagem, angulo,
    temReferencia: Boolean(referencia),
    temFoto: Boolean(foto?.base64),
    identidade: ia.resumoDaIdentidade(prefs),
  });

  if (!gerar) return { ok: true, pedido, imagem: null };

  const fotos = [referencia, foto].filter((x) => x?.base64).map((x) => ({ mime: x.mime, base64: x.base64 }));
  const r = await ia.gerarCapaNoGemini(pedido, prefs, fotos);
  if (!r.ok) return { ok: true, pedido, imagem: null, recusa: r.mensagem };

  // A capa gerada fica em Documentos, junto dos relatorios, para o usuario achar.
  let caminho = '';
  try {
    const dir = pastaDosRelatorios();
    await fsp.mkdir(dir, { recursive: true });
    const d = new Date();
    const dois = (n) => String(n).padStart(2, '0');
    caminho = path.join(dir, `CAPA_${video.id}_${d.getFullYear()}-${dois(d.getMonth() + 1)}-${dois(d.getDate())}_${dois(d.getHours())}${dois(d.getMinutes())}.png`);
    await fsp.writeFile(caminho, Buffer.from(r.base64, 'base64'));
  } catch { caminho = ''; }

  return { ok: true, pedido, imagem: `data:${r.mime};base64,${r.base64}`, caminho, modelo: r.modelo, pasta: pastaDosRelatorios() };
});

ipcMain.handle('ia:capa', async (_e, { imagem: capa, titulo = '', nicho = '', referencia = null, arquivo = {}, itens = null } = {}) => {
  const prefs = lerPrefs();
  if (!ia.temIA(prefs)) return semIA();
  if (!capa?.base64) return { ok: false, mensagem: 'Escolha a imagem da capa primeiro.' };

  // Antes de a IA opinar, o ffmpeg mede. Brilho, contraste e saturacao sao
  // pixel contado, e a thumb dos concorrentes vem de i.ytimg.com, fora da
  // API: nada disso gasta cota.
  const ff = ffmpegBin('ffmpeg');
  const medida = await imagem.medirBase64(capa.base64, capa.mime, ff).catch(() => null);

  let padrao = null;
  if (Array.isArray(itens) && itens.length >= 6) {
    const topo = itens
      .filter((v) => v && v.id)
      .sort((a, b) => (b.multiplicador ?? 0) - (a.multiplicador ?? 0))
      .slice(0, 12)
      .map((v) => v.id);
    padrao = await imagem.medirCapasDoYouTube(topo, ff).catch(() => null);
  }

  try {
    return { ok: true, dados: await ia.auditoriaDeCapa(capa, prefs, { titulo, nicho, referencia, arquivo, medida, padrao }) };
  } catch (erro) {
    return { ok: false, mensagem: erro.message };
  }
});

ipcMain.handle('ia:capasAB', async (_e, { a, b, tituloA = '', tituloB = '', nicho = '' } = {}) => {
  const prefs = lerPrefs();
  if (!ia.temIA(prefs)) return semIA();
  if (!a?.base64 || !b?.base64) return { ok: false, mensagem: 'Escolha as duas capas para comparar.' };
  try {
    return { ok: true, dados: await ia.testeDeCapas(a, b, prefs, { tituloA, tituloB, nicho }) };
  } catch (erro) {
    return { ok: false, mensagem: erro.message };
  }
});

ipcMain.handle('ia:studio', async (_e, { imagens, contexto = '' } = {}) => {
  const prefs = lerPrefs();
  if (!ia.temIA(prefs)) return semIA();
  const fotos = (Array.isArray(imagens) ? imagens : []).filter((x) => x?.base64).slice(0, 3);
  if (!fotos.length) return { ok: false, mensagem: 'Escolha pelo menos um print do Studio.' };
  try {
    return { ok: true, dados: await ia.lerPrintsDoStudio(fotos, prefs, { contexto }) };
  } catch (erro) {
    return { ok: false, mensagem: erro.message };
  }
});

ipcMain.handle('ia:meuCanal', async (_e, { entrada } = {}) => {
  const prefs = lerPrefs();
  if (!chavesDoYoutube(prefs).length) {
    return { ok: false, motivo: 'semChave', mensagem: 'Falta a chave da YouTube Data API.' };
  }
  if (!ia.temIA(prefs)) return semIA();
  const t = podeGastar(4, prefs, { usarReserva: true });
  if (!t.ok) return { ok: false, motivo: 'semCota', mensagem: t.mensagem };

  let retrato;
  try {
    retrato = await youtube.retratoDoCanal(entrada, chaveComEspaco(prefs, { usarReserva: true }), { quantos: 12 });
    gastarCota(retrato.quota ?? 3);
  } catch (erro) {
    gastarCota(erro?.quotaGasta ?? 0);
    return { ok: false, motivo: erro?.motivo, mensagem: erro.message };
  }

  try {
    return { ok: true, dados: await ia.perfilDoMeuCanal(retrato, prefs) };
  } catch (erro) {
    return { ok: false, mensagem: erro.message };
  }
});

ipcMain.handle('ia:canal', async (_e, { entrada } = {}) => {
  const prefs = lerPrefs();
  if (!chavesDoYoutube(prefs).length) {
    return { ok: false, motivo: 'semChave', mensagem: 'Falta a chave da YouTube Data API.' };
  }
  if (!ia.temIA(prefs)) return semIA();

  // canal + lista de uploads + os videos: 3 de cota, 4 se vier link de video.
  const t = podeGastar(4, prefs, { usarReserva: true });
  if (!t.ok) return { ok: false, motivo: 'semCota', mensagem: t.mensagem };

  let retrato;
  try {
    retrato = await youtube.retratoDoCanal(entrada, chaveComEspaco(prefs, { usarReserva: true }), { quantos: 25 });
    gastarCota(retrato.quota ?? 3);
  } catch (erro) {
    gastarCota(erro?.quotaGasta ?? 0);
    return { ok: false, motivo: erro?.motivo, mensagem: erro.message };
  }

  try {
    return { ok: true, dados: await ia.diagnosticoDoCanal(retrato, prefs), retrato };
  } catch (erro) {
    return { ok: false, mensagem: erro.message, retrato };
  }
});

ipcMain.handle('ia:kit', async (_e, { video, autopsia, canais = '', titulo = '', duracao = '', nicho = '' } = {}) => {
  const prefs = lerPrefs();
  if (!ia.temIA(prefs)) return semIA();
  if (!video || !video.id) return { ok: false, mensagem: 'Abra um vídeo antes de montar o kit.' };
  try {
    return { ok: true, dados: await ia.kitDePublicacao(video, prefs, { autopsia, canais, titulo, duracao, nicho }) };
  } catch (erro) {
    return { ok: false, mensagem: erro.message };
  }
});

ipcMain.handle('ia:manualDeAngulo', async (_e, { video, angulo, contexto, autopsia, nicho } = {}) => {
  const prefs = lerPrefs();
  if (!ia.temIA(prefs)) return semIA();
  try {
    return { ok: true, dados: await ia.manualDeAngulo(video, prefs, { angulo, contexto, autopsia, nicho }) };
  } catch (erro) {
    return { ok: false, mensagem: erro.message };
  }
});

ipcMain.handle('ia:estrategista', async (_e, { pergunta, video, contexto, comentarios, autopsia, historico } = {}) => {
  const prefs = lerPrefs();
  if (!ia.temIA(prefs)) return semIA();
  try {
    return { ok: true, dados: await ia.estrategista(pergunta, prefs, { video, contexto, comentarios, autopsia, historico }) };
  } catch (erro) {
    return { ok: false, mensagem: erro.message };
  }
});

ipcMain.handle('yt:comentarios', async (_e, videoId) => {
  const prefs = lerPrefs();
  if (!chavesDoYoutube(prefs).length) return { ok: false, mensagem: 'Falta a chave da YouTube Data API.' };
  const t = podeGastar(1, prefs, { usarReserva: true });
  if (!t.ok) return { ok: false, motivo: 'semCota', mensagem: t.mensagem, itens: [] };
  const r = await youtube.comentarios(videoId, chaveComEspaco(prefs, { usarReserva: true }));
  gastarCota(r.quota ?? 1);
  return r;
});

ipcMain.handle('yt:canal', async (_e, canalId, videoId) => {
  const prefs = lerPrefs();
  if (!chavesDoYoutube(prefs).length) {
    return { ok: false, motivo: 'semChave', mensagem: 'Falta a chave da YouTube Data API.' };
  }
  try {
    const t = podeGastar(3, prefs, { usarReserva: true });
    if (!t.ok) return { ok: false, motivo: 'semCota', mensagem: t.mensagem };
    const dados = await youtube.historicoDoCanal(canalId, chaveComEspaco(prefs, { usarReserva: true }), { videoId });
    gastarCota(3);
    return { ok: true, dados };
  } catch (erro) {
    return erroAmigavel(erro);
  }
});

ipcMain.handle('yt:parecidos', async (_e, video) => {
  const prefs = lerPrefs();
  if (!chavesDoYoutube(prefs).length) {
    return { ok: false, motivo: 'semChave', mensagem: 'Falta a chave da YouTube Data API.' };
  }
  try {
    // busca custa 100: essa nao entra na reserva
    const t = podeGastar(101, prefs);
    if (!t.ok) return { ok: false, motivo: 'semCota', mensagem: t.mensagem };
    const r = await youtube.parecidos(video, chaveComEspaco(prefs, { usarReserva: true }));
    gastarCota(r.quota ?? 101);
    return { ok: true, ...r };
  } catch (erro) {
    return erroAmigavel(erro);
  }
});

ipcMain.handle('yt:testarChave', async (_e, chave) => {
  const r = await youtube.testarChave(chave || lerPrefs().youtubeApiKey);
  gastarCota(1);
  return r;
});
ipcMain.handle('ia:testar', async () => ia.testar(lerPrefs()));
ipcMain.handle('ia:modelos', async () => ia.listarModelos(lerPrefs()));

// ------------------------------------------------------------------ IA ----

/** A analise de IA e cara; guarda por video para nao repetir. */
async function doCache(chave, produzir) {
  const cache = await lerJson(cacheFile(), {});
  if (cache[chave]) return cache[chave];
  const valor = await produzir();
  cache[chave] = valor;
  // nao deixa o cache crescer sem fim
  const chaves = Object.keys(cache);
  if (chaves.length > 300) for (const k of chaves.slice(0, 100)) delete cache[k];
  await gravarJson(cacheFile(), cache);
  return valor;
}

/** Igual ao doCache, mas apaga a entrada antes quando o usuario pediu para refazer. */
async function comCache(chave, produzir, refazer) {
  if (refazer) {
    const cache = await lerJson(cacheFile(), {});
    delete cache[chave];
    await gravarJson(cacheFile(), cache);
  }
  return doCache(chave, produzir);
}

ipcMain.handle('ia:autopsia', async (_e, { video, refazer, contexto } = {}) => {
  const prefs = lerPrefs();
  if (!ia.temIA(prefs)) return semIA();
  try {
    const chave = `autopsia:${prefs.provedor}:${video.id}`;
    if (refazer) {
      const cache = await lerJson(cacheFile(), {});
      delete cache[chave];
      await gravarJson(cacheFile(), cache);
    }
    const dados = await doCache(chave, () => ia.autopsia(video, prefs, contexto));
    return { ok: true, dados };
  } catch (erro) {
    return erroAmigavel(erro);
  }
});

ipcMain.handle('ia:angulo', async (_e, itens) => {
  const prefs = lerPrefs();
  if (!ia.temIA(prefs)) return semIA();
  try {
    return { ok: true, dados: await ia.anguloVencedor(itens || [], prefs) };
  } catch (erro) {
    return erroAmigavel(erro);
  }
});

ipcMain.handle('ia:nicho', async (_e, { nicho, itens } = {}) => {
  const prefs = lerPrefs();
  if (!ia.temIA(prefs)) return semIA();
  try {
    return { ok: true, dados: await ia.diagnosticoDeNicho(nicho || 'geral', itens || [], prefs) };
  } catch (erro) {
    return erroAmigavel(erro);
  }
});

// ----------------------------------------------------------- producao ----

/**
 * Producao de video em codigo. Nada aqui chama modelo de video pago: o
 * HyperFrames desenha os quadros num navegador e o ffmpeg fecha o arquivo,
 * tudo na CPU. E a rota das cenas que o rea-video classifica como
 * code_render e still_motion.
 */

ipcMain.handle('prod:estado', async () => ({
  ok: hyperPronto(),
  cli: fs.existsSync(hyperCli()),
  navegador: navegadorParaRender() || null,
  ffmpeg: ffmpegBin('ffmpeg'),
  pasta: projetosDir(),
  projetos: (await fsp.readdir(projetosDir(), { withFileTypes: true }).catch(() => []))
    .filter((e) => e.isDirectory())
    .map((e) => e.name),
}));

/** Cria um projeto novo de composicao. */
/** Cria um projeto novo de composicao. */
ipcMain.handle('prod:novo', async (_e, nome, formato) => {
  if (!hyperPronto()) {
    return { ok: false, mensagem: 'A produção precisa do HyperFrames e de um navegador (Chrome ou Edge).' };
  }
  const pasta = path.join(projetosDir(), slug(nome || 'producao'));
  if (fs.existsSync(pasta)) return { ok: false, mensagem: 'Já existe um projeto com esse nome.', pasta };
  await fsp.mkdir(projetosDir(), { recursive: true });

  const r = await rodarHyper('prod', [
    'init', path.basename(pasta),
    '--resolution', formato === 'vertical' ? 'portrait' : 'landscape',
    '--non-interactive',
    '--skip-skills',
  ], projetosDir());
  if (r.code !== 0) return { ok: false, mensagem: 'Não consegui criar o projeto. Veja o log.', pasta };
  return { ok: true, pasta };
});

/** Confere a composicao antes de gastar tempo renderizando. */
ipcMain.handle('prod:conferir', async (_e, pasta) => {
  if (!pasta || !fs.existsSync(pasta)) return { ok: false, mensagem: 'Projeto não encontrado.' };
  const r = await rodarHyper('prod', ['check'], pasta);
  return { ok: r.code === 0, saida: r.saida };
});

/**
 * Quantos navegadores abrir ao mesmo tempo. Cada um come ~256 MB, entao numa
 * maquina de 8 GB com 2 nucleos nao da para deixar no "auto".
 */
function trabalhadoresDeRender() {
  const gb = os.totalmem() / 1024 ** 3;
  const nucleos = os.cpus().length || 2;
  return String(Math.max(1, Math.min(nucleos - 1, Math.floor((gb - 4) / 1.5), 4)));
}

/** Renderiza para MP4. Demora: e CPU pura, quadro a quadro. */
ipcMain.handle('prod:render', async (_e, pasta, opcoes) => {
  if (!hyperPronto()) {
    return { ok: false, mensagem: 'A produção precisa do HyperFrames e de um navegador (Chrome ou Edge).' };
  }
  if (!pasta || !fs.existsSync(pasta)) return { ok: false, mensagem: 'Projeto não encontrado.' };

  const args = ['render', '--format', 'mp4', '--workers', trabalhadoresDeRender()];
  if (opcoes?.composicao) args.push('--composition', opcoes.composicao);
  if (opcoes?.saida) args.push('--output', opcoes.saida);
  if (opcoes?.qualidade) args.push('--quality', opcoes.qualidade);
  if (opcoes?.de != null) args.push('--start', String(opcoes.de));
  if (opcoes?.ate != null) args.push('--end', String(opcoes.ate));
  // A placa do PC pode ser antiga demais para o Chrome acelerar; software nao quebra.
  if (opcoes?.semGpu !== false) args.push('--no-browser-gpu');

  const r = await rodarHyper('prod', args, pasta);
  if (r.code !== 0) return { ok: false, mensagem: 'O render falhou. Veja o log.', pasta };

  const dirSaida = path.join(pasta, 'renders');
  const arquivos = (await fsp.readdir(dirSaida).catch(() => []))
    .filter((f) => /\.(mp4|webm|mov|gif)$/i.test(f))
    .sort();
  return { ok: true, pasta, dirSaida, arquivos };
});

/**
 * A ponte: pega o que o rea-video MEDIU de um video que explodiu e abre um
 * projeto de producao ja com esse esqueleto dentro. O conteudo e seu; o que
 * vem do original e so o ritmo, que e o que prende a atencao.
 */
ipcMain.handle('prod:doRitmo', async (_e, pastaDaQuebra, nome) => {
  if (!hyperPronto()) {
    return { ok: false, mensagem: 'A produção precisa do HyperFrames e de um navegador (Chrome ou Edge).' };
  }
  // aceita tanto a pasta da analise quanto a da quebra dentro dela
  const base = String(pastaDaQuebra || '');
  const candidatos = [path.join(base, 'breakdown.json'), path.join(base, 'quebra', 'breakdown.json')];
  const achado = candidatos.find((c) => fs.existsSync(c));
  const quebra = achado ? await lerJson(achado, null) : null;
  if (!quebra) return { ok: false, mensagem: 'Não achei o breakdown.json dessa autópsia.' };
  const raizDaQuebra = achado ? path.dirname(achado) : base;

  const fonte = quebra.source || {};
  const vertical = Number(fonte.height || 0) > Number(fonte.width || 0);

  const criado = await (async () => {
    const pasta = path.join(projetosDir(), slug(nome || fonte.filename || 'producao'));
    if (fs.existsSync(pasta)) return { ok: true, pasta, jaExistia: true };
    await fsp.mkdir(projetosDir(), { recursive: true });
    const r = await rodarHyper('prod', [
      'init', path.basename(pasta),
      '--resolution', vertical ? 'portrait' : 'landscape',
      '--non-interactive', '--skip-skills',
    ], projetosDir());
    return r.code === 0 ? { ok: true, pasta } : { ok: false, pasta };
  })();
  if (!criado.ok) return { ok: false, mensagem: 'Não consegui criar o projeto. Veja o log.' };

  // So o medido entra aqui. Nada de leitura da IA, nada de conteudo do original.
  const cortes = (quebra.shots || []).map((t) => ({
    de: t.start,
    ate: t.end,
    segundos: t.duration,
    entra: t.transition_in || 'cut',
    comoFoiFeito: t.base?.label || null,
    confianca: t.base?.confidence ?? null,
  }));

  const ritmo = {
    deOndeVeio: {
      arquivo: fonte.filename || null,
      segundos: fonte.duration ?? null,
      fps: fonte.fps ?? null,
      formato: fonte.aspect_ratio || null,
    },
    ritmo: {
      cortes: cortes.length,
      mediaPorCorte: quebra.summary?.avg_shot_s ?? null,
      bpm: quebra.audio?.tempo_bpm ?? null,
      cortesNoTempoDaMusica: quebra.audio?.beat_synced_edit ?? null,
      proporcaoNoBeat: quebra.audio?.cuts_on_beat_ratio ?? null,
    },
    legendas: quebra.packaging?.counts?.text || null,
    cortesMedidos: cortes,
    aviso: 'Tudo aqui é medido do vídeo original: tempos, cortes e ritmo. O conteúdo é seu.',
  };
  await fsp.writeFile(path.join(criado.pasta, 'ritmo.json'), JSON.stringify(ritmo, null, 2), 'utf-8');

  // a linha do tempo das legendas ajuda a acertar o tempo da narracao
  const srt = path.join(raizDaQuebra, 'packaging', 'subtitles.srt');
  if (fs.existsSync(srt)) {
    await fsp.copyFile(srt, path.join(criado.pasta, 'legendas-do-original.srt')).catch(() => {});
  }

  return { ok: true, pasta: criado.pasta, jaExistia: Boolean(criado.jaExistia), cortes: cortes.length, ritmo: ritmo.ritmo };
});

ipcMain.handle('prod:abrir', async (_e, pasta) => {
  if (pasta && fs.existsSync(pasta)) await shell.openPath(pasta);
  return { ok: true };
});

// ------------------------------------------------- autopsia cena a cena ---

/**
 * Baixa o video e roda o rea-video nele, depois pede ao Gemini para juntar
 * os numeros com a leitura de producao.
 */
ipcMain.handle('ia:profunda', async (_e, video) => {
  const id = 'profunda';
  const prefs = lerPrefs();

  if (!venvPronto()) {
    return { ok: false, motivo: 'semAmbiente', mensagem: 'A autópsia cena a cena precisa do ambiente de análise. Abra Configurações e rode a preparação.' };
  }
  if (!(await temFfmpeg())) {
    return { ok: false, mensagem: 'O ffmpeg não está no PATH. Sem ele não dá para abrir o vídeo.' };
  }

  const pasta = path.join(analisesDir(), `${slug(video.titulo)}-${video.id}`);
  await fsp.mkdir(pasta, { recursive: true });

  // 1. baixar
  let arquivo = '';
  const jaBaixado = (await fsp.readdir(pasta).catch(() => [])).find((f) => /\.(mp4|mkv|webm)$/i.test(f));
  if (jaBaixado) {
    arquivo = path.join(pasta, jaBaixado);
    avisar('log', { id, fluxo: 'out', linha: '>> o vídeo já estava baixado' });
  } else {
    avisar('log', { id, fluxo: 'out', linha: '>> baixando o vídeo' });
    const d = await rodarComLog(id, ytDlpCmd(), [
      '--no-playlist', '-f', 'bv*[height<=1080]+ba/b[height<=1080]/b',
      '--merge-output-format', 'mp4',
      '--print', 'after_move:ARQUIVO=%(filepath)s',
      '-o', path.join(pasta, 'video.%(ext)s'),
      video.url,
    ]);
    if (d.code !== 0) return { ok: false, mensagem: 'Não consegui baixar esse vídeo. Pode estar restrito.' };
    const m = /ARQUIVO=(.+)/.exec(d.saida);
    arquivo = m ? m[1].trim() : '';
    if (!arquivo || !fs.existsSync(arquivo)) return { ok: false, mensagem: 'Baixou, mas não achei o arquivo final.' };
  }

  // 2. quebrar cena a cena
  const saidaRea = path.join(pasta, 'quebra');
  if (!fs.existsSync(path.join(saidaRea, 'breakdown.json'))) {
    avisar('log', { id, fluxo: 'out', linha: '>> quebrando o vídeo cena a cena' });
    const args = ['-m', 'rea_video', 'decompose', arquivo, '-o', saidaRea, '--lang', prefs.idiomaRelatorio || 'en'];
    // Procura quem enxerga: o modelo da vez, depois qualquer modelo com visao
    // das casas gratuitas, e so entao o que cobra. Antes isto caia direto no
    // Gemini assim que o modelo escolhido fosse cego.
    const olho = await ia.acharOlho(prefs);
    const ambienteVlm = { ...olho.ambiente };
    const trocouDeOlho = olho.trocado;
    const usarVlm = prefs.usarVlmNoRea && Object.keys(ambienteVlm).length > 0;
    args.push(usarVlm ? '--vlm' : '--no-vlm');

    // o usuario precisa saber quem vai olhar as cenas, antes de esperar minutos
    if (olho.aviso) avisar('log', { id, fluxo: olho.ok ? 'out' : 'err', linha: '>> ' + olho.aviso });
    if (!usarVlm && prefs.usarVlmNoRea) {
      avisar('log', { id, fluxo: 'err', linha: '>> rodando SEM leitura de imagem: filmado x IA fica incerto' });
    }

    const r = await rodarComLog(id, venvPython(), args, {
      cwd: pasta,
      env: ambienteVlm,
    });
    if (r.code !== 0) return { ok: false, mensagem: 'A quebra cena a cena falhou. Veja o log.', pasta };
  } else {
    avisar('log', { id, fluxo: 'out', linha: '>> essa quebra já existia, reaproveitando' });
  }

  const quebra = await lerJson(path.join(saidaRea, 'breakdown.json'), null);
  if (!quebra) return { ok: false, mensagem: 'A quebra terminou mas não gerou o breakdown.json.', pasta };

  const resumo = {
    verdict: quebra?.summary?.verdict,
    shots: quebra?.summary?.shots,
    confidence: quebra?.summary?.confidence,
    vlm: quebra?.summary?.vlm,
  };

  // 3. juntar com os numeros
  let leitura = null;
  if (ia.temIA(prefs)) {
    avisar('log', { id, fluxo: 'out', linha: '>> juntando produção e números' });
    try {
      leitura = await ia.autopsiaProfunda(video, { ...resumo, shots: quebra.shots }, prefs);
    } catch (erro) {
      avisar('log', { id, fluxo: 'err', linha: erro.message });
    }
  }

  const meta = {
    videoId: video.id,
    titulo: video.titulo,
    canal: video.canal,
    url: video.url,
    pasta,
    relatorio: path.join(saidaRea, 'report.html'),
    videomd: path.join(saidaRea, 'VIDEO.md'),
    criadoEm: new Date().toISOString(),
    resumo,
    leitura,
  };
  await gravarJson(path.join(pasta, 'virallens.json'), meta);

  avisar('log', { id, fluxo: 'out', linha: '>> pronto' });
  return { ok: true, ...meta };
});

ipcMain.handle('tarefa:cancelar', (_e, id) => matar(id || 'profunda'));

// --------------------------------------------------------------- salvos ---

// ------------------------------------------------------- feed guardado ----
//
// O resultado da busca fica em disco, por combinacao de filtros. Abrir o app,
// trocar de nicho e voltar nao custa nada: so "Recarregar" vai a rede. Sem
// prazo de validade - quem decide quando o feed esta velho e o usuario, que
// ve a idade dele escrita no rodape.

const FEEDS_GUARDADOS = 8;

// ------------------------------------------------- o acervo do dia -------
//
// Todo video que a busca LEU hoje fica aqui, aprovado ou nao. O feed le mais
// de mil e mostra algumas dezenas; o resto ia para o lixo e era baixado de
// novo no nicho seguinte. Agora o nicho seguinte peneira isto aqui de graca.
//
// Esvazia junto com a cota, no mesmo fuso que o YouTube usa para zerar o teto:
// o acervo vale exatamente enquanto a cota que o pagou.

const ACERVO_MAXIMO = 6000;

function lerAcervo() {
  const hoje = diaDoPacifico();
  let d = {};
  try { d = JSON.parse(fs.readFileSync(acervoFile(), 'utf-8')); } catch { d = {}; }
  if (d.dia !== hoje || !Array.isArray(d.itens)) return { dia: hoje, itens: [], em: 0 };
  return { dia: hoje, itens: d.itens, em: Number(d.em) || 0 };
}

async function guardarNoAcervo(medidos) {
  if (!Array.isArray(medidos) || !medidos.length) return;
  const a = lerAcervo();
  const porId = new Map(a.itens.map((i) => [i.id, i]));
  for (const i of medidos) if (i && i.id) porId.set(i.id, i);

  // os mais recentes ficam; o arquivo nao pode crescer sem fim
  const itens = [...porId.values()].slice(-ACERVO_MAXIMO);
  try {
    await fsp.mkdir(dataDir(), { recursive: true });
    await gravarJson(acervoFile(), { dia: a.dia, em: Date.now(), itens });
  } catch { /* nao poder guardar nao estraga a busca */ }
}

/** Peneira o acervo do dia com os filtros da tela. Nao toca na rede. */
ipcMain.handle('acervo:peneirar', (_e, filtros) => {
  const a = lerAcervo();
  if (!a.itens.length) return { ok: false, vazio: true, lidosHoje: 0 };
  const itens = youtube.peneirar(a.itens, filtros || {});
  return { ok: true, itens, lidosHoje: a.itens.length, em: a.em };
});

/**
 * Por que veio tao pouco? Peneira o acervo do dia afrouxando um filtro de
 * cada vez e diz qual deles esta cortando. Nao gasta nada: e contagem.
 */
ipcMain.handle('acervo:porque', (_e, filtros) => {
  const a = lerAcervo();
  if (a.itens.length < 20) return { ok: false, lidosHoje: a.itens.length };

  const f = filtros || {};
  const quantos = (mudanca) => youtube.peneirar(a.itens, { ...f, ...mudanca }).length;

  const agora = quantos({});
  const soNicho = quantos({ pais: 'todos', duracao: 'qualquer', canal: 'todos', views: 'qualquer', dias: 3650 });
  const afrouxando = {
    // a palavra-chave tambem corta, e as vezes e ela a culpada do feed magro
    ...((f.palavras || []).length ? { palavras: quantos({ palavras: [] }) } : {}),
    views: quantos({ views: 'qualquer' }),
    duracao: quantos({ duracao: 'qualquer' }),
    canal: quantos({ canal: 'todos' }),
    dias: quantos({ dias: 3650 }),
    pais: quantos({ pais: 'todos' }),
  };
  return { ok: true, lidosHoje: a.itens.length, agora, soNicho, afrouxando };
});

ipcMain.handle('acervo:estado', () => {
  const a = lerAcervo();
  return { lidosHoje: a.itens.length, em: a.em };
});

ipcMain.handle('acervo:esquecer', async () => {
  try { await fsp.rm(acervoFile(), { force: true }); } catch { /* ja nao existe */ }
  return { ok: true };
});

ipcMain.handle('feed:ler', async (_e, assinatura) => {
  if (!assinatura) return null;
  const todos = await lerJson(feedsFile(), {});
  return todos[assinatura] || null;
});

ipcMain.handle('feed:gravar', async (_e, assinatura, feed) => {
  if (!assinatura || !feed) return { ok: false };
  const todos = await lerJson(feedsFile(), {});
  todos[assinatura] = { em: Date.now(), ...feed };

  // fica com os mais recentes; o arquivo nao pode crescer para sempre
  const chaves = Object.keys(todos).sort((a, b) => (todos[b].em || 0) - (todos[a].em || 0));
  for (const k of chaves.slice(FEEDS_GUARDADOS)) delete todos[k];

  await gravarJson(feedsFile(), todos);
  return { ok: true };
});

ipcMain.handle('feed:esquecer', async () => {
  await gravarJson(feedsFile(), {});
  return { ok: true };
});

ipcMain.handle('cota:estado', () => estadoDaCota(lerPrefs()));

ipcMain.handle('salvos:listar', () => lerJson(salvosFile(), []));

ipcMain.handle('salvos:alternar', async (_e, video) => {
  const salvos = await lerJson(salvosFile(), []);
  const n = salvos.findIndex((s) => s.id === video.id);
  if (n >= 0) {
    salvos.splice(n, 1);
  } else {
    salvos.unshift({ ...video, salvoEm: new Date().toISOString() });
  }
  await gravarJson(salvosFile(), salvos);
  return { salvos, salvo: n < 0 };
});

// ---------------------------------------------------------- quebras feitas -

ipcMain.handle('quebras:listar', async () => {
  try {
    const pastas = await fsp.readdir(analisesDir(), { withFileTypes: true });
    const itens = [];
    for (const p of pastas) {
      if (!p.isDirectory()) continue;
      const pasta = path.join(analisesDir(), p.name);
      const meta = await lerJson(path.join(pasta, 'virallens.json'), null);
      if (!meta) continue;
      meta.pasta = pasta;
      meta.temRelatorio = fs.existsSync(meta.relatorio || '');
      itens.push(meta);
    }
    itens.sort((a, b) => String(b.criadoEm).localeCompare(String(a.criadoEm)));
    return itens;
  } catch {
    return [];
  }
});

ipcMain.handle('quebras:apagar', async (_e, pasta) => {
  if (!path.resolve(pasta).startsWith(path.resolve(analisesDir()))) return false;
  await fsp.rm(pasta, { recursive: true, force: true });
  return true;
});

// -------------------------------------------------------------- atalhos ---

ipcMain.handle('arquivo:ler', async (_e, caminho) => {
  try {
    return await fsp.readFile(caminho, 'utf8');
  } catch {
    return '';
  }
});

/**
 * Grava um relatorio em .md em Documentos\\ViralLens\\relatorios e devolve o
 * caminho. Todo card que exporta passa por aqui, para o usuario ter um lugar
 * so onde procurar.
 */
ipcMain.handle('exportar:md', async (_e, { nome, texto, ext = 'md' } = {}) => {
  try {
    const dir = pastaDosRelatorios();
    await fsp.mkdir(dir, { recursive: true });
    const limpo = String(nome || 'RELATORIO').normalize('NFD').replace(/[\u0300-\u036f]/g, '')
      .replace(/[^\w.-]+/g, '_').replace(/^_+|_+$/g, '').slice(0, 70) || 'RELATORIO';
    const d = new Date();
    const dois = (n) => String(n).padStart(2, '0');
    const carimbo = `${d.getFullYear()}-${dois(d.getMonth() + 1)}-${dois(d.getDate())}_${dois(d.getHours())}${dois(d.getMinutes())}`;
    const tipo = String(ext || 'md').replace(/[^a-z0-9]/gi, '').slice(0, 5) || 'md';
    const caminho = path.join(dir, `${limpo}_${carimbo}.${tipo}`);
    await fsp.writeFile(caminho, String(texto || ''), 'utf-8');
    return { ok: true, caminho, pasta: dir };
  } catch (erro) {
    return { ok: false, mensagem: erro.message };
  }
});

ipcMain.handle('abrir:pasta', (_e, alvo) => shell.openPath(alvo));

ipcMain.handle('abrir:link', (_e, url) => {
  if (/^https?:\/\//i.test(String(url || ''))) shell.openExternal(url);
});

ipcMain.handle('abrir:relatorio', (_e, caminho) => {
  if (!fs.existsSync(caminho)) return false;
  const w = new BrowserWindow({
    width: 1280, height: 900,
    title: 'Relatório - ViralLens',
    backgroundColor: '#07070b',
    icon: iconeDaJanela(),
    webPreferences: { contextIsolation: true, nodeIntegration: false },
  });
  w.setMenuBarVisibility(false);
  w.loadFile(caminho);
  return true;
});

ipcMain.handle('prefs:ler', () => lerPrefs());
ipcMain.handle('prefs:gravar', (_e, novas) => gravarPrefs(novas || {}));

// ----------------------------------------------------------------- janela --

function criarJanela() {
  const win = new BrowserWindow({
    width: 1240, height: 880,
    minWidth: 980, minHeight: 680,
    backgroundColor: '#07070b',
    title: 'ViralLens',
    icon: iconeDaJanela(),
    autoHideMenuBar: true,
    webPreferences: {
      preload: path.join(__dirname, 'preload.js'),
      contextIsolation: true,
      nodeIntegration: false,
      sandbox: false,
    },
  });

  win.setMenuBarVisibility(false);
  win.loadFile(path.join(__dirname, '..', 'renderer', 'index.html'));

  win.webContents.setWindowOpenHandler(({ url }) => {
    if (/^https?:\/\//i.test(url)) shell.openExternal(url);
    return { action: 'deny' };
  });

  // Ajuda de desenvolvimento: VIRALLENS_SHOT=caminho.png abre, fotografa e sai.
  if (!IS_PACKAGED && process.env.VIRALLENS_SHOT) {
    win.webContents.once('did-finish-load', () => {
      setTimeout(async () => {
        if (process.env.VIRALLENS_SHOT_ABA) {
          await win.webContents.executeJavaScript(
            `document.querySelector('.aba[data-aba="${process.env.VIRALLENS_SHOT_ABA}"]').click()`
          ).catch(() => {});
          await new Promise((r) => setTimeout(r, 700));
        }
        if (process.env.VIRALLENS_SHOT_LINK) {
          await win.webContents.executeJavaScript(`
            document.querySelector('#campo-link').value = ${JSON.stringify(process.env.VIRALLENS_SHOT_LINK)};
            document.querySelector('#btn-analisar').click();
          `).catch(() => {});
          await new Promise((r) => setTimeout(r, Number(process.env.VIRALLENS_SHOT_ESPERA || 30000)));
        }
        if (process.env.VIRALLENS_SHOT_EVAL) {
          const r = await win.webContents
            .executeJavaScript(process.env.VIRALLENS_SHOT_EVAL)
            .catch((e) => 'ERRO: ' + e.message);
          console.log('EVAL=' + JSON.stringify(r));
        }
        if (process.env.VIRALLENS_SHOT_ROLAR) {
          await win.webContents.executeJavaScript(
            `document.querySelector('main').scrollTop = ${Number(process.env.VIRALLENS_SHOT_ROLAR)}`
          ).catch(() => {});
          await new Promise((r) => setTimeout(r, 800));
        }
        const img = await win.webContents.capturePage();
        await fsp.writeFile(process.env.VIRALLENS_SHOT, img.toPNG());
        const erros = await win.webContents.executeJavaScript('window.__erros || []').catch(() => []);
        console.log('ERROS_DO_RENDERER=' + JSON.stringify(erros));
        app.quit();
      }, Number(process.env.VIRALLENS_SHOT_DELAY || 2500));
    });
  }

  return win;
}

if (!app.requestSingleInstanceLock()) {
  app.quit();
} else {
  app.on('second-instance', () => {
    const w = janela();
    if (w) {
      if (w.isMinimized()) w.restore();
      w.focus();
    }
  });

  app.whenReady().then(async () => {
    nativeTheme.themeSource = 'dark';
    await fsp.mkdir(analisesDir(), { recursive: true });

    // Respostas do YouTube ficam guardadas em disco com prazo por rota. Pagar
    // duas vezes pela mesma lista de "em alta" era o que fazia a cota acabar em
    // duas pesquisas; agora a repetida sai de graca.
    youtube.usarCache(cacheYoutubeFile());
    criarJanela();
    app.on('activate', () => {
      if (BrowserWindow.getAllWindows().length === 0) criarJanela();
    });
  });

  app.on('window-all-closed', () => {
    for (const id of emAndamento.keys()) matar(id);
    app.quit();
  });
}
