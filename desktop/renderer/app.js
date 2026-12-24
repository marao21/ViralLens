'use strict';

// guarda os erros para a checagem automatica conseguir ver
window.__erros = [];
window.addEventListener('error', (e) => window.__erros.push(String(e.message)));
window.addEventListener('unhandledrejection', (e) => window.__erros.push(String(e.reason)));

const $ = (s) => document.querySelector(s);
const $$ = (s) => Array.from(document.querySelectorAll(s));

const estado = {
  ambiente: null,
  prefs: null,
  itens: [],
  salvos: [],
  videoAnalisado: null,
  carregando: false,
};

// ============================================================ formatos ===

const fmt = new Intl.NumberFormat('pt-BR');

function curto(n) {
  n = Number(n) || 0;
  if (n >= 1e9) return (n / 1e9).toFixed(1).replace('.', ',').replace(',0', '') + 'B';
  if (n >= 1e6) return (n / 1e6).toFixed(1).replace('.', ',').replace(',0', '') + 'M';
  if (n >= 1e3) return (n / 1e3).toFixed(1).replace('.', ',').replace(',0', '') + 'K';
  return fmt.format(n);
}

function relogio(segundos) {
  const s = Math.max(0, Math.round(segundos || 0));
  const h = Math.floor(s / 3600);
  const m = Math.floor((s % 3600) / 60);
  const r = s % 60;
  return h ? `${h}:${String(m).padStart(2, '0')}:${String(r).padStart(2, '0')}` : `${m}:${String(r).padStart(2, '0')}`;
}

function quando(horas) {
  if (horas < 1.5) return 'agora há pouco';
  if (horas < 24) return `há ${Math.round(horas)}h`;
  const d = Math.round(horas / 24);
  if (d === 1) return 'ontem';
  if (d < 30) return `há ${d} dias`;
  const m = Math.round(d / 30);
  return m <= 1 ? 'há 1 mês' : `há ${m} meses`;
}

function multiplicador(m) {
  // canal com inscritos escondidos: nao da para dizer quantas vezes passou da base
  if (m == null) return 'base oculta';
  if (m >= 100) return Math.round(m) + 'x base';
  if (m >= 10) return m.toFixed(0) + 'x base';
  return m.toFixed(1).replace('.', ',') + 'x base';
}

function texto(el, valor) {
  el.textContent = valor == null ? '' : String(valor);
  return el;
}

function criar(tag, classe, conteudo) {
  const el = document.createElement(tag);
  if (classe) el.className = classe;
  if (conteudo != null) el.textContent = String(conteudo);
  return el;
}

// =============================================================== abas ====

$$('.aba').forEach((aba) => {
  aba.addEventListener('click', () => {
    $$('.aba').forEach((a) => a.classList.remove('ativa'));
    $$('.painel').forEach((p) => p.classList.remove('ativo'));
    aba.classList.add('ativa');
    $('#painel-' + aba.dataset.aba).classList.add('ativo');
    document.querySelector('main').scrollTop = 0;
    if (aba.dataset.aba !== 'config') esconderChaves();
    if (aba.dataset.aba === 'salvos') carregarSalvos();
    if (aba.dataset.aba === 'config') pintarAmbiente();
    if (aba.dataset.aba === 'explorar') atualizarCota();
    if (aba.dataset.aba === 'produzir') pintarProducao();
  });
});

const irPara = (nome) => $$('.aba').find((a) => a.dataset.aba === nome)?.click();

// ================================================================ log ====

api.aoReceberLog(({ id, fluxo, linha }) => {
  const caixas = { setup: '#log-setup', prod: '#prod-log' };
  const el = $(caixas[id] || '#log');
  if (!el) return;
  if (caixas[id]) el.classList.remove('oculto');
  const span = criar('span', fluxo === 'err' ? 'erro' : linha.startsWith('>>') ? 'marco' : '', linha + '\n');
  el.appendChild(span);
  el.scrollTop = el.scrollHeight;
  while (el.childNodes.length > 500) el.removeChild(el.firstChild);
});

// ============================================================= modal =====

function abrirModal(titulo, construir) {
  $('#modal-titulo').textContent = titulo;
  const corpo = $('#modal-corpo');
  corpo.innerHTML = '';
  construir(corpo);
  $('#modal').classList.remove('oculto');
}

$('#modal-fechar').addEventListener('click', () => $('#modal').classList.add('oculto'));
$('#modal').addEventListener('click', (e) => { if (e.target.id === 'modal') $('#modal').classList.add('oculto'); });
document.addEventListener('keydown', (e) => { if (e.key === 'Escape') $('#modal').classList.add('oculto'); });

// ============================================================ filtros ====

const FILTROS = {
  duracao: [
    ['medio', '3–20 min'], ['qualquer', 'Qualquer'], ['curto', '< 3 min'], ['longo', '> 20 min'],
  ],
  canal: [
    ['todos', 'Todos canais'], ['pequeno', 'Pequenos (<100K)'], ['medio', 'Médios (100K–1M)'], ['grande', 'Grandes (1M+)'],
  ],
  views: [
    ['1m', '1M+ views'], ['100k', '100K+ views'], ['500k', '500K+ views'], ['10m', '10M+ views'], ['qualquer', 'Qualquer'],
  ],
  ordem: [
    ['outlier', 'Outlier (views/insc.)'], ['chance', 'Chance ao recriar'], ['velocidade', 'Velocidade'],
    ['views', 'Mais vistos'], ['engajamento', 'Engajamento'], ['recentes', 'Mais recentes'],
  ],
  // janela de tempo: quanto mais larga, mais vídeo o catálogo devolve
  dias: [
    [90, 'Últimos 3 meses'], [7, 'Última semana'], [30, 'Último mês'], [180, 'Últimos 6 meses'], [365, 'Último ano'],
  ],
};

function montarChips(container, opcoes, chave) {
  container.innerHTML = '';
  for (const [valor, rotulo] of opcoes) {
    const b = criar('button', 'chip' + (estado.prefs[chave] === valor ? ' on' : ''), rotulo);
    b.addEventListener('click', async () => {
      estado.prefs = await api.gravarPrefs({ [chave]: valor });
      montarFiltros();
      buscar();
    });
    container.appendChild(b);
  }
}

function montarFiltros() {
  montarChips($('#f-nicho'), estado.ambiente.nichos.map((n) => [n.id, n.nome]), 'nicho');
  montarChips($('#f-duracao'), FILTROS.duracao, 'duracao');
  montarChips($('#f-canal'), FILTROS.canal, 'canal');
  montarChips($('#f-views'), FILTROS.views, 'views');
  montarChips($('#f-ordem'), FILTROS.ordem, 'ordem');
  montarChips($('#f-dias'), FILTROS.dias, 'dias');
  montarPalavras();

  const p = estado.prefs;
  const nome = (lista, id, campo) => lista.find((x) => x.id === id)?.[campo] || id;
  const rotulo = (grupo, v) => FILTROS[grupo].find(([val]) => val === v)?.[1] || v;

  const palavras = palavrasDeAgora();
  $('#resumo-filtros').textContent = [
    nome(estado.ambiente.nichos, p.nicho, 'nome'),
    palavras.length ? `“${palavras.slice(0, 3).join('”, “')}”${palavras.length > 3 ? ` +${palavras.length - 3}` : ''}` : '',
    nome(estado.ambiente.paises, p.pais, 'nome'),
    rotulo('duracao', p.duracao),
    rotulo('views', p.views),
    `${estado.itens.length} virais`,
  ].filter(Boolean).join(' • ');
}

// ====================================================== palavras-chave ===

/**
 * Cada nicho guarda o SEU conjunto de palavras. Trocar de Historias para
 * Financas troca a lista junto: quem monta uma vez a lista de cada prateleira
 * nao digita de novo nunca mais, e o app lembra depois de fechar.
 */
function palavrasDoNicho(nicho) {
  const guardadas = estado.prefs.palavrasPorNicho;
  const lista = guardadas && guardadas[nicho];
  if (Array.isArray(lista)) return lista.filter(Boolean);
  // versao antiga guardava uma lista so, sem nicho: ela ainda vale
  if (Array.isArray(estado.prefs.palavras) && nicho === estado.prefs.nicho) {
    return estado.prefs.palavras.filter(Boolean);
  }
  return [];
}

/** As palavras que estao valendo agora: as do nicho que esta selecionado. */
function palavrasDeAgora() {
  return palavrasDoNicho(estado.prefs.nicho || 'todos');
}

const semAcentoAqui = (t) => String(t || '').normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase();

/** Guarda a lista limpa: sem repetida, sem termo curto demais para peneirar. */
async function gravarPalavras(lista) {
  const vistas = new Set();
  const limpas = [];
  for (const t of lista) {
    const termo = String(t || '').trim().replace(/\s+/g, ' ');
    if (termo.replace(/\*/g, '').length < 2) continue;
    const chave = semAcentoAqui(termo);
    if (vistas.has(chave)) continue;
    vistas.add(chave);
    limpas.push(termo);
  }
  const nicho = estado.prefs.nicho || 'todos';
  const todas = { ...(estado.prefs.palavrasPorNicho || {}), [nicho]: limpas.slice(0, 40) };
  // a lista antiga, sem nicho, nao pode continuar mandando depois disto
  estado.prefs = await api.gravarPrefs({ palavrasPorNicho: todas, palavras: [] });
  montarFiltros();
}

/** Quantas palavras o motor manda para a busca paga do YouTube. */
const PALAVRAS_NA_BUSCA = 6;

function montarPalavras() {
  const lista = palavrasDeAgora();
  const caixa = $('#palavras-chips');
  caixa.innerHTML = '';
  for (const termo of lista) {
    const chip = criar('span', 'chip-palavra', termo);
    const x = criar('button', '', '×');
    x.title = `tirar "${termo}"`;
    x.onclick = async () => {
      await gravarPalavras(lista.filter((t) => t !== termo));
      buscar();
    };
    chip.appendChild(x);
    caixa.appendChild(chip);
  }

  const nicho = estado.ambiente?.nichos?.find((n) => n.id === estado.prefs.nicho);
  const nome = nicho?.nome || 'Todos';
  const sobra = lista.length - PALAVRAS_NA_BUSCA;
  // quantos outros nichos ja tem lista propria, para o usuario saber que elas
  // ficam guardadas uma por uma
  const outros = Object.entries(estado.prefs.palavrasPorNicho || {})
    .filter(([id, l]) => id !== (estado.prefs.nicho || 'todos') && Array.isArray(l) && l.length).length;

  $('#palavras-estado').textContent = !lista.length
    ? `Sem nenhuma em ${nome}: o app procura pelas palavras do próprio nicho.`
      + (outros ? ` (${outros} ${outros === 1 ? 'outro nicho tem' : 'outros nichos têm'} lista guardada)` : '')
    : `${lista.length} ${lista.length === 1 ? 'palavra guardada' : 'palavras guardadas'} em ${nome}`
      + ' · entra o que a busca por elas trouxer, mais o que tiver elas no título'
      + (sobra > 0
        ? ` · as ${PALAVRAS_NA_BUSCA} primeiras vão para a busca do YouTube, as outras ${sobra} peneiram o que já foi lido hoje`
        : '');
}

/** Pega o que esta digitado no campo e junta na lista. Virgula separa. */
async function adicionarDoCampo() {
  const campo = $('#campo-palavras');
  const novas = campo.value.split(/[,;]/);
  campo.value = '';
  await gravarPalavras([...palavrasDeAgora(), ...novas]);
}

/**
 * "Todos" devolvia uma lista onde o nicho mais barulhento tomava a tela
 * inteira. A ordem dentro de cada nicho continua a mesma; a lista final
 * intercala - um de Histórias, um de Psicologia, um de Finanças - para a
 * primeira tela ter vídeo de cada um, que é o que "Todos" promete.
 */
function espalharPorNicho(itens) {
  const filas = new Map();
  for (const i of itens) {
    const chave = (i.nichos && i.nichos[0]) || 'outros';
    if (!filas.has(chave)) filas.set(chave, []);
    filas.get(chave).push(i);
  }
  if (filas.size < 2) return itens;

  const todas = [...filas.values()];
  const saida = [];
  for (let v = 0; saida.length < itens.length; v += 1) {
    let achou = false;
    for (const fila of todas) {
      if (fila[v]) { saida.push(fila[v]); achou = true; }
    }
    if (!achou) break;
  }
  return saida;
}

function montarPaises() {
  const sel = $('#sel-pais');
  sel.innerHTML = '';
  for (const pais of estado.ambiente.paises) {
    const o = document.createElement('option');
    o.value = pais.id;
    // nada de bandeira aqui: o Windows desenha o emoji como duas letras
    o.textContent = pais.nome;
    if (estado.prefs.pais === pais.id) o.selected = true;
    sel.appendChild(o);
  }
  sel.onchange = async () => {
    estado.prefs = await api.gravarPrefs({ pais: sel.value });
    montarFiltros();
    buscar();
  };
}

// ============================================================= busca =====

function avisar(seletor, mensagem, acao) {
  const el = $(seletor);
  el.innerHTML = '';
  el.appendChild(criar('span', '', mensagem));
  if (acao) {
    const b = criar('button', 'botao-pequeno', acao.rotulo);
    b.onclick = acao.aoClicar;
    el.appendChild(b);
  }
  el.classList.remove('oculto');
}

// --- a tela enche enquanto a varredura roda -------------------------------

const naTela = new Set();   // ids que ja entraram no feed
let notasDoFreio = '';      // o aviso de que a busca parou por nao render
let puloProfundo = 0;       // de onde a proxima busca profunda comeca
let proximoCanal = 0;       // de que canal o acervo continua no "Carregar mais"
let canaisRestantes = 0;    // quantos canais ainda tem acervo por varrer
const PREVIA = 120;         // quantos cartoes aparecem antes da varredura acabar

api.aoProgredirFeed(({ lidos, passaram, feitas, total }) => {
  $('#carregando-texto').textContent =
    `varrendo ${feitas} de ${total} listas · ${lidos} vídeos lidos · ${passaram} passaram nos filtros`;
});

api.aoChegarLote((itens) => {
  const lista = $('#lista-videos');
  for (const v of itens) {
    if (naTela.has(v.id)) continue;
    naTela.add(v.id);
    estado.itens.push(v);
    if (lista.childElementCount < PREVIA) lista.appendChild(cartaoDeVideo(v, { semRank: true }));
  }
  $('#contagem').textContent = `${estado.itens.length} vídeos`;
  $('#rodape-feed').classList.remove('oculto');
});

const ORDENA = {
  outlier: (a, b) => (b.multiplicador ?? -1) - (a.multiplicador ?? -1),
  chance: (a, b) => b.chance - a.chance,
  velocidade: (a, b) => b.velocidade - a.velocidade,
  views: (a, b) => b.views - a.views,
  engajamento: (a, b) => b.engajamento - a.engajamento,
  recentes: (a, b) => a.horas - b.horas,
};

let renderizados = 0;
const LOTE_TELA = 60;

/** Ordena tudo e desenha o feed em pedaços, para não travar com centenas de cartões. */
function ordenarEPintar() {
  estado.itens.sort(ORDENA[estado.prefs.ordem] || ORDENA.outlier);
  // Em "Todos" sem palavra-chave, um de cada nicho na frente. Com palavra, nao:
  // ali o usuario pediu os melhores DAQUELA palavra, nao um de cada prateleira.
  if (estado.prefs.nicho === 'todos' && !palavrasDeAgora().length) {
    estado.itens = espalharPorNicho(estado.itens);
  }
  estado.itens.forEach((v, i) => { v.posicao = i + 1; });
  $('#lista-videos').innerHTML = '';
  renderizados = 0;
  desenharLote();
}

function desenharLote() {
  const lista = $('#lista-videos');
  const fim = Math.min(renderizados + LOTE_TELA, estado.itens.length);
  const pedaco = document.createDocumentFragment();
  for (let i = renderizados; i < fim; i++) pedaco.appendChild(cartaoDeVideo(estado.itens[i]));
  lista.appendChild(pedaco);
  renderizados = fim;
  posicionarSentinela();
}

// rolagem infinita: quando a sentinela aparece, desenha mais um lote
const sentinela = document.createElement('div');
sentinela.style.height = '1px';
const observador = new IntersectionObserver((entradas) => {
  if (entradas.some((e) => e.isIntersecting) && renderizados < estado.itens.length) desenharLote();
}, { rootMargin: '600px' });

function posicionarSentinela() {
  if (renderizados < estado.itens.length) {
    $('#lista-videos').after(sentinela);
    observador.observe(sentinela);
  } else {
    observador.unobserve(sentinela);
    sentinela.remove();
  }
}

/** A combinacao de filtros que identifica um feed guardado. */
function assinaturaDosFiltros() {
  const p = estado.prefs;
  return [p.nicho, p.pais, p.duracao, p.canal, p.views, p.ordem, p.dias,
    palavrasDeAgora().map((t) => t.toLowerCase()).sort().join(',')].join('|');
}

/** "há 2 h", "há 3 dias" - para o rodape dizer a idade do que esta na tela. */
function idade(quando) {
  const min = Math.max(0, Math.round((Date.now() - quando) / 60000));
  if (min < 2) return 'agora mesmo';
  if (min < 60) return `há ${min} min`;
  const h = Math.round(min / 60);
  if (h < 48) return `há ${h} h`;
  return `há ${Math.round(h / 24)} dias`;
}

/**
 * Põe na tela um feed que já estava guardado, sem tocar na cota.
 * Devolve false quando não havia nada guardado para esses filtros.
 */
async function porNaTelaOGuardado() {
  let g = null;
  try { g = await api.feedGuardado(assinaturaDosFiltros()); } catch { g = null; }
  if (!g || !Array.isArray(g.itens) || !g.itens.length) return false;

  estado.itens = [];
  naTela.clear();
  $('#lista-videos').innerHTML = '';
  sentinela.remove();
  for (const v of g.itens) {
    if (!v || !v.id || naTela.has(v.id)) continue;
    naTela.add(v.id);
    estado.itens.push(v);
  }

  proximoCanal = Number(g.proximoCanal) || 0;
  canaisRestantes = Number(g.canaisRestantes) || 0;
  puloProfundo = Number(g.puloProfundo) || 0;

  montarFiltros();
  ordenarEPintar();
  pintarRecriar();

  $('#rodape-feed').classList.remove('oculto');
  $('#contagem').textContent = `${estado.itens.length} vídeos no feed`;
  $('#btn-mais').textContent = canaisRestantes
    ? `Carregar mais (${canaisRestantes} canais por vasculhar)`
    : 'Carregar mais';
  $('#btn-mais').disabled = false;
  $('#nota-quota').textContent =
    `guardado ${idade(g.em)} · nenhuma cota gasta para mostrar isto · `
    + 'Recarregar busca de novo';
  atualizarCota();
  return true;
}

/**
 * Peneira o que ja foi lido hoje, com os filtros de agora. Nao vai a rede e
 * nao gasta um ponto de cota: o app le mais de mil videos por busca e guarda
 * poucos; estes aqui sao os outros, que antes eram baixados de novo a cada
 * troca de nicho.
 */
async function porNaTelaOAcervo({ minimo = 12 } = {}) {
  const p = estado.prefs;
  let r = null;
  try {
    r = await api.peneirarAcervo({
      nicho: p.nicho, pais: p.pais, duracao: p.duracao,
      canal: p.canal, views: p.views, ordem: p.ordem, dias: p.dias,
      palavras: palavrasDeAgora(),
    });
  } catch { r = null; }
  if (!r || !r.ok || !Array.isArray(r.itens) || r.itens.length < minimo) return false;

  estado.itens = [];
  naTela.clear();
  $('#lista-videos').innerHTML = '';
  sentinela.remove();
  for (const v of r.itens.slice(0, 600)) {
    if (!v || !v.id || naTela.has(v.id)) continue;
    naTela.add(v.id);
    estado.itens.push(v);
  }
  proximoCanal = 0;
  canaisRestantes = 0;
  puloProfundo = 0;
  montarFiltros();
  ordenarEPintar();
  pintarRecriar();
  $('#rodape-feed').classList.remove('oculto');
  $('#contagem').textContent = `${estado.itens.length} vídeos no feed`;
  $('#btn-mais').textContent = 'Carregar mais';
  $('#btn-mais').disabled = false;
  explicarOPouco();
  $('#nota-quota').textContent =
    `${fmt.format(r.itens.length)} peneirados dos ${fmt.format(r.lidosHoje)} que já foram lidos hoje`
    + ' · nenhuma cota gasta · Recarregar para cavar mais';
  atualizarCota();
  return true;
}

const ROTULO_DO_FILTRO = {
  palavras: 'as palavras-chave',
  views: 'as views mínimas',
  duracao: 'a duração',
  canal: 'o porte do canal',
  dias: 'o período',
  pais: 'o país',
};

/**
 * Veio pouco vídeo? Em vez de mandar "afrouxe os filtros" no escuro, conta no
 * acervo do dia quanto cada filtro está cortando e diz qual soltar.
 */
async function explicarOPouco() {
  if (estado.itens.length >= 12) return;
  const p = estado.prefs;
  let r = null;
  try {
    r = await api.porqueVeioPouco({
      nicho: p.nicho, pais: p.pais, duracao: p.duracao,
      canal: p.canal, views: p.views, ordem: p.ordem, dias: p.dias,
      palavras: palavrasDeAgora(),
    });
  } catch { r = null; }
  if (!r || !r.ok || r.soNicho <= r.agora) return false;

  const ganhos = Object.entries(r.afrouxando)
    .map(([campo, n]) => ({ campo, ganho: n - r.agora }))
    .filter((x) => x.ganho > 0)
    .sort((x, y) => y.ganho - x.ganho)
    .slice(0, 2);
  if (!ganhos.length) return false;

  // Dizer qual filtro soltar e metade do servico; a outra metade e soltar.
  // O botao faz a troca e peneira o que ja esta no disco: zero cota.
  const melhor = ganhos[0];
  const SOLTA = { views: 'qualquer', duracao: 'qualquer', canal: 'todos', dias: 365, pais: 'todos' };
  const acao = melhor.campo === 'palavras'
    ? { rotulo: 'Buscar sem as palavras', aoClicar: async () => { await gravarPalavras([]); buscar(); } }
    : { rotulo: `Soltar ${ROTULO_DO_FILTRO[melhor.campo]}`, aoClicar: async () => {
      estado.prefs = await api.gravarPrefs({ [melhor.campo]: SOLTA[melhor.campo] });
      montarFiltros();
      buscar();
    } };

  avisar('#aviso-explorar',
    `Do que já foi lido hoje, ${fmt.format(r.soNicho)} vídeos são desse nicho, e os seus filtros deixam `
    + `${fmt.format(r.agora)}. Soltando ${ganhos.map((g) => `${ROTULO_DO_FILTRO[g.campo]} sobem para ${fmt.format(r.agora + g.ganho)}`).join(', e ')}.`,
    acao);
  return true;
}

async function buscar({ mais = false, profundo = false, forcar = false } = {}) {
  if (estado.carregando) return;

  // Abrir o app ou trocar de filtro nao pode custar cota: se ja existe feed
  // guardado para essa combinacao, ele volta para a tela e pronto.
  if (!mais && !profundo && !forcar && await porNaTelaOGuardado()) return;

  // Sem feed guardado para esta combinacao, ainda da para nao gastar nada: o
  // acervo do dia tem o que as outras buscas ja leram. So vai a rede se a
  // peneira vier magra, ou se o usuario pedir Recarregar.
  if (!mais && !profundo && !forcar && await porNaTelaOAcervo()) return;

  estado.carregando = true;
  $('#btn-mais').disabled = true;
  $('#btn-fundo').disabled = true;
  $('#aviso-explorar').classList.add('oculto');
  $('#carregando-texto').textContent = profundo ? 'vasculhando o catálogo...' : 'procurando o que estourou...';
  $('#carregando').classList.remove('oculto');

  if (!mais) {
    estado.itens = [];
    naTela.clear();
    puloProfundo = 0;
    proximoCanal = 0;
    canaisRestantes = 0;
    $('#lista-videos').innerHTML = '';
    $('#cartao-recriar').classList.add('oculto');
    $('#caixa-nicho').classList.add('oculto');
    $('#rodape-feed').classList.add('oculto');
    sentinela.remove();
  }

  const p = estado.prefs;
  const antes = estado.itens.length;

  const r = await api.descobrir({
    nicho: p.nicho, pais: p.pais, duracao: p.duracao,
    canal: p.canal, views: p.views, ordem: p.ordem, dias: p.dias,
    palavras: palavrasDeAgora(),
    orcamento: Number(p.orcamento) || 3000,
    alvo: Number(p.alvo) || 400,
    soCatalogo: profundo,
    pulo: puloProfundo,
    // o acervo dos canais continua de onde parou, em vez de varrer tudo de novo
    canaisPulados: mais && !profundo ? proximoCanal : 0,
    jaVistos: [...naTela],
  });

  if (profundo) puloProfundo += 1;
  if (typeof r.proximoCanal === 'number') proximoCanal = r.proximoCanal;
  canaisRestantes = Number(r.canaisRestantes) || 0;

  estado.carregando = false;
  $('#carregando').classList.add('oculto');
  $('#btn-mais').disabled = false;
  $('#btn-fundo').disabled = false;
  montarFiltros();

  if (!r.ok && !estado.itens.length) {
    // Cota estourada, internet caida, chave recusada: antes de deixar a tela
    // vazia com um aviso vermelho, mostramos o que ja foi lido hoje. Com a
    // cota no teto e exatamente isto que salva o resto do dia.
    const salvou = await porNaTelaOAcervo({ minimo: 1 });
    avisar('#aviso-explorar',
      salvou ? `${r.mensagem} Enquanto isso, peneirei o que já tinha sido lido hoje.` : r.mensagem,
      (r.motivo === 'semChave' || r.motivo === 'semIA')
        ? { rotulo: 'Abrir Configurações', aoClicar: () => irPara('config') }
        : null);
    return;
  }
  if (!r.ok || r.aviso) avisar('#aviso-explorar', r.aviso || r.mensagem);
  // o freio nao e erro: e economia, e vai na linha da cota
  if (r.freio) notasDoFreio = r.freio;

  if (!estado.itens.length) {
    // So culpa os filtros quando nao houve problema nenhum. Chave recusada ou
    // internet caida tambem terminam com zero video, e dizer "afrouxe os
    // filtros" nessa hora manda o usuario para o lado errado.
    // a busca nao achou nada agora, mas o dia inteiro pode ter achado
    if (await porNaTelaOAcervo({ minimo: 1 })) return;
    // Antes de chutar, conta: o acervo do dia sabe exatamente qual filtro
    // esta cortando, e o aviso ja vem com o botao que solta ele.
    if (await explicarOPouco()) return;
    if (!r.aviso) {
      // Com palavra-chave na lista, quase sempre e ela que cortou - e mandar o
      // usuario mexer nas views nessa hora e mandar ele para o lado errado.
      const p2 = palavrasDeAgora();
      avisar('#aviso-explorar', p2.length
        ? `Busquei no YouTube pelas suas palavras e nenhum vídeo passou. `
          + `O corte mais provável é a própria lista: tire as mais específicas, `
          + `ou use palavras soltas (“mistério”, “documentário”) no lugar de frases inteiras.`
        : 'Nenhum vídeo passou por esses filtros. Afrouxe as views mínimas, abra a duração ou escolha Todos os países.',
        p2.length ? { rotulo: 'Buscar sem as palavras', aoClicar: async () => {
          await gravarPalavras([]);
          buscar({ forcar: true });
        } } : null);
    }
    return;
  }

  ordenarEPintar();
  pintarRecriar();
  explicarOPouco();

  const novos = estado.itens.length - antes;
  $('#rodape-feed').classList.remove('oculto');
  $('#contagem').textContent = mais
    ? `${estado.itens.length} vídeos no feed · ${novos} novo${novos === 1 ? '' : 's'} agora`
    : `${estado.itens.length} vídeos no feed`;
  if (mais && novos === 0) {
    $('#contagem').textContent = canaisRestantes
      ? `${estado.itens.length} vídeos · nada novo nessa leva, mas ainda faltam ${canaisRestantes} canais`
      : `${estado.itens.length} vídeos · essa fonte acabou para os filtros de agora`;
  }

  // o botão diz a verdade sobre o que ainda tem para buscar
  $('#btn-mais').textContent = canaisRestantes
    ? `Carregar mais (${canaisRestantes} canais por vasculhar)`
    : 'Carregar mais';
  $('#btn-mais').disabled = !canaisRestantes && mais && novos === 0;

  const notas = [`${r.lidos ?? 0} vídeos lidos nesta varredura`, `custou ${r.quota ?? 0} de cota`];
  // o que veio do guardado: é o que faz a cota durar o dia
  if (r.aproveitado) notas.push(`${fmt.format(r.aproveitado)} de cota economizados pelo que já estava guardado`);
  if (r.cota) {
    notas.push(`hoje já foram ${fmt.format(r.cota.gasto)} de ${fmt.format(r.cota.teto)}`
      + (r.cota.sobra > 0 ? ` · ainda dá para gastar ${fmt.format(r.cota.sobra)}` : ' · o teto do dia acabou'));
  }
  // Palavra que nao coube na busca paga nao some: ela segue peneirando o que ja
  // foi lido hoje, de graca. O usuario precisa saber qual e qual.
  if (Array.isArray(r.palavrasBuscadas) && r.palavrasBuscadas.length) {
    notas.push(`busquei no YouTube por ${r.palavrasBuscadas.map((t) => `“${t}”`).join(', ')}`
      + ((r.palavrasSoNaPeneira || []).length
        ? ` · ${r.palavrasSoNaPeneira.map((t) => `“${t}”`).join(', ')} só peneiraram o que já tinha sido lido, sem gastar cota`
        : ''));
  }
  if (r.anuncios) notas.push(`${r.anuncios} descartados por parecerem anúncio pago (views aos milhões, quase nenhum like)`);
  if (r.bateuOrcamento) notas.push('o orçamento desta busca acabou antes de encher — clique de novo para continuar de onde parou');
  if (r.buscaBloqueada) notas.push('a cota de BUSCAS do dia acabou (ela é separada da geral); o resto das fontes continua valendo');
  if (notasDoFreio) { notas.push(notasDoFreio); notasDoFreio = ''; }
  $('#nota-quota').textContent = notas.join(' · ');
  pintarCota(r.cota);

  // guarda o que foi achado: a proxima abertura nao paga por isso de novo
  try {
    await api.guardarFeed(assinaturaDosFiltros(), {
      itens: estado.itens.slice(0, 600),
      proximoCanal, canaisRestantes, puloProfundo,
    });
  } catch { /* nao poder guardar nao estraga a busca */ }
}

$('#btn-mais').addEventListener('click', () => buscar({ mais: true }));
$('#btn-fundo').addEventListener('click', () => buscar({ mais: true, profundo: true }));

// ======================================================== cartao video ===

const NOMES_PAIS = {
  BR: 'Brasil', US: 'EUA', IN: 'Índia', MX: 'México', GB: 'Reino Unido', JP: 'Japão',
  KR: 'Coreia', ID: 'Indonésia', PH: 'Filipinas', ES: 'Espanha', PT: 'Portugal', NG: 'Nigéria',
};

function nomeDoNicho(categoriaId) {
  return estado.ambiente?.nichos.find((n) => n.categoria === String(categoriaId))?.nome || '';
}

function cartaoDeVideo(v, { semRank = false } = {}) {
  const card = criar('article', 'video');

  // --- topo com a thumb ---
  const topo = criar('div', 'video-topo');
  const img = document.createElement('img');
  img.className = 'video-thumb';
  img.src = v.thumb || '';
  img.alt = '';
  img.loading = 'lazy';
  topo.appendChild(img);

  const faixa = criar('div', 'video-faixa');
  if (!semRank && v.posicao) faixa.appendChild(criar('span', 'tag rank', '#' + v.posicao));
  const local = [NOMES_PAIS[v.pais] || v.pais, nomeDoNicho(v.categoria)].filter(Boolean).join(' · ');
  if (local) faixa.appendChild(criar('span', 'tag local', local));
  // em "Todos", o cartao diz de que nicho ele e - senao a lista vira sopa
  const tema = (v.nichos || []).map((id) => estado.ambiente?.nichos?.find((n) => n.id === id)?.nome)
    .filter(Boolean)[0];
  if (tema) faixa.appendChild(criar('span', 'tag tema', tema));
  faixa.appendChild(criar('span', 'tag mult', '⚡ ' + multiplicador(v.multiplicador)));
  topo.appendChild(faixa);

  topo.appendChild(criar('span', 'video-chance', `Chance recriar: ${v.chance}%`));
  topo.appendChild(criar('span', 'video-duracao', relogio(v.segundos)));
  card.appendChild(topo);

  // --- corpo ---
  const corpo = criar('div', 'video-corpo');
  corpo.appendChild(criar('h3', 'video-titulo', v.titulo));
  corpo.appendChild(criar('p', 'video-canal', `${v.canal} • ${quando(v.horas)}`));

  const selos = criar('div', 'video-selos');
  const rotuloTamanho = { pequeno: 'Pequeno', medio: 'Médio', grande: 'Grande' }[v.tamanhoCanal];
  selos.appendChild(criar('span', 'selo ' + v.tamanhoCanal, `${rotuloTamanho} · ${curto(v.inscritos)} insc.`));
  if (v.foraDaBolha) selos.appendChild(criar('span', 'selo bolha', 'Explosão fora da bolha'));
  selos.appendChild(criar('span', 'selo engaj', (v.engajamento * 100).toFixed(1).replace('.', ',') + '% engaj.'));
  corpo.appendChild(selos);

  const numeros = criar('div', 'video-numeros');
  numeros.appendChild(criar('span', '', '👁 ' + curto(v.views)));
  numeros.appendChild(criar('span', '', '👍 ' + curto(v.likes)));
  numeros.appendChild(criar('span', '', '⏱ ' + curto(v.velocidade) + '/h'));
  corpo.appendChild(numeros);

  // --- acoes ---
  const acoes = criar('div', 'video-acoes');

  const assistir = criar('button', 'botao-pequeno', '▶ Assistir');
  assistir.onclick = () => api.abrirLink(v.url);

  const porque = criar('button', 'botao-pequeno porque', 'Por que viralizou?');
  porque.onclick = () => analisarVideo(v);

  const salvo = estado.salvos.some((s) => s.id === v.id);
  const salvar = criar('button', 'botao-pequeno salvar' + (salvo ? ' on' : ''), salvo ? '★' : '☆');
  salvar.title = salvo ? 'Tirar dos salvos' : 'Salvar';
  salvar.onclick = async () => {
    const r = await api.alternarSalvo(v);
    estado.salvos = r.salvos;
    salvar.textContent = r.salvo ? '★' : '☆';
    salvar.classList.toggle('on', r.salvo);
  };

  acoes.append(assistir, porque, salvar);
  corpo.appendChild(acoes);
  card.appendChild(corpo);
  return card;
}

// ========================================================== recriar ======

function pintarRecriar() {
  const melhor = [...estado.itens].sort((a, b) => b.chance - a.chance)[0];
  if (!melhor) return;

  const previa = $('#recriar-previa');
  previa.innerHTML = '';
  const img = document.createElement('img');
  img.src = melhor.thumb;
  img.alt = '';
  const box = criar('div');
  box.appendChild(criar('span', 'pre-rank', `Pré-ranking: ${melhor.chance}% chance`));
  box.appendChild(criar('div', 'pre-titulo', melhor.titulo));
  previa.append(img, box);

  $('#recriar-saida').classList.add('oculto');
  $('#cartao-recriar').classList.remove('oculto');
}

$('#btn-angulo').addEventListener('click', async () => {
  const botao = $('#btn-angulo');
  botao.disabled = true;
  botao.textContent = 'Pensando...';

  const r = await api.anguloVencedor(estado.itens);
  botao.disabled = false;
  botao.textContent = 'Descobrir #1 e ângulo vencedor';

  const saida = $('#recriar-saida');
  saida.innerHTML = '';
  saida.classList.remove('oculto');

  if (!r.ok) {
    saida.appendChild(criar('p', 'ajuda', r.mensagem));
    if ((r.motivo === 'semChave' || r.motivo === 'semIA')) {
      const b = criar('button', 'botao-pequeno', 'Abrir Configurações');
      b.onclick = () => irPara('config');
      saida.appendChild(b);
    }
    return;
  }

  const d = r.dados;
  const escolhido = estado.itens.find((v) => v.id === d.escolhidoId) || estado.itens[0];

  if (escolhido) {
    saida.appendChild(bloco('O escolhido', criar('p', 'veredito-caixa', escolhido.titulo)));
  }
  saida.appendChild(bloco('Por que esse', criar('p', 'ajuda', d.porque)));
  saida.appendChild(bloco('Ângulo vencedor', criar('p', 'veredito-caixa', d.angulo)));
  if (d.titulos?.length) saida.appendChild(bloco('Títulos prontos', titulosProntos(d.titulos)));
  if (d.thumb) saida.appendChild(bloco('A thumb', criar('p', 'ajuda', d.thumb)));
  if (d.primeiroPasso) saida.appendChild(bloco('Primeiro passo', criar('p', 'ajuda', d.primeiroPasso)));

  if (escolhido) {
    const b = criar('button', 'botao-pequeno porque', 'Abrir a autópsia desse vídeo');
    b.onclick = () => analisarVideo(escolhido);
    saida.appendChild(b);
  }
});

function bloco(titulo, ...filhos) {
  const d = criar('div', 'bloco');
  d.appendChild(criar('p', 'bloco-titulo', titulo));
  for (const f of filhos) d.appendChild(f);
  return d;
}

function titulosProntos(titulos) {
  const caixa = criar('div', 'titulos-prontos');
  for (const t of titulos) {
    const linha = criar('div', 'titulo-pronto');
    linha.appendChild(criar('span', '', t));
    const copiar = criar('button', 'botao-pequeno', 'Copiar');
    copiar.onclick = async () => {
      await navigator.clipboard.writeText(t);
      copiar.textContent = 'Copiado';
      setTimeout(() => { copiar.textContent = 'Copiar'; }, 1400);
    };
    linha.appendChild(copiar);
    caixa.appendChild(linha);
  }
  return caixa;
}

function pontos(lista) {
  const ul = criar('ul', 'lista-pontos');
  for (const p of lista || []) ul.appendChild(criar('li', '', p));
  return ul;
}

// =========================================================== nicho =======

$('#card-nicho').addEventListener('click', async () => {
  const caixa = $('#caixa-nicho');
  caixa.innerHTML = '';
  caixa.classList.remove('oculto');

  if (!estado.itens.length) {
    caixa.appendChild(criar('p', 'ajuda', 'Carregue o feed primeiro: o diagnóstico sai dos vídeos que estão na tela.'));
    return;
  }

  caixa.appendChild(criar('p', 'ajuda', 'Lendo as fórmulas que se repetem...'));
  const nicho = estado.ambiente.nichos.find((n) => n.id === estado.prefs.nicho)?.nome || 'geral';
  const r = await api.diagnosticoDeNicho(nicho, estado.itens);

  caixa.innerHTML = '';
  caixa.appendChild(criar('h3', '', `O que está viralizando em ${nicho}`));

  if (!r.ok) {
    caixa.appendChild(criar('p', 'ajuda', r.mensagem));
    if ((r.motivo === 'semChave' || r.motivo === 'semIA')) {
      const b = criar('button', 'botao-pequeno', 'Abrir Configurações');
      b.onclick = () => irPara('config');
      caixa.appendChild(b);
    }
    return;
  }

  const d = r.dados;
  caixa.appendChild(criar('p', 'veredito-caixa', d.resumo));

  if (d.formulas?.length) {
    const lista = criar('div');
    for (const f of d.formulas) {
      const g = criar('div', 'gatilho');
      g.appendChild(criar('span', 'gatilho-forca', '●'.repeat(Math.max(1, Math.min(5, f.forca || 3)))));
      const corpo = criar('div');
      corpo.appendChild(criar('strong', '', f.nome));
      corpo.appendChild(criar('em', '', f.comoFunciona));
      g.appendChild(corpo);
      lista.appendChild(g);
    }
    caixa.appendChild(bloco('Fórmulas que se repetem', lista));
  }

  const grade = criar('div', 'grade-2');
  if (d.padroesDeTitulo?.length) grade.appendChild(bloco('Padrões de título', pontos(d.padroesDeTitulo)));
  if (d.brechas?.length) grade.appendChild(bloco('Onde ainda tem espaço', pontos(d.brechas)));
  if (d.oQueJaSaturou?.length) grade.appendChild(bloco('Já saturou', pontos(d.oQueJaSaturou)));
  if (d.duracaoQueFunciona) grade.appendChild(bloco('Duração que funciona', criar('p', 'ajuda', d.duracaoQueFunciona)));
  caixa.appendChild(grade);
});

// ========================================================== analisar =====

$('#btn-hero-link').addEventListener('click', () => {
  irPara('analisar');
  $('#campo-link').focus();
});

$('#btn-analisar').addEventListener('click', () => analisarLink($('#campo-link').value.trim()));
$('#campo-link').addEventListener('keydown', (e) => { if (e.key === 'Enter') $('#btn-analisar').click(); });

async function analisarLink(link) {
  if (!link) return;
  $('#aviso-analisar').classList.add('oculto');
  $('#ficha').classList.add('oculto');
  $('#dossie').classList.add('oculto');
  $('#dossie').innerHTML = '';
  $('#cartao-cortes').classList.add('oculto');
  $('#cartao-profunda').classList.add('oculto');

  const r = await api.porLink(link);
  atualizarCota();
  if (!r.ok) {
    avisar('#aviso-analisar', r.mensagem, (r.motivo === 'semChave' || r.motivo === 'semIA')
      ? { rotulo: 'Abrir Configurações', aoClicar: () => irPara('config') }
      : null);
    return;
  }
  // O oEmbed abre o video sem chave, mas sem numero nenhum: a tela diz isso
  // em vez de mostrar zero de views como se fosse medicao.
  if (r.semMedicao) {
    avisar('#aviso-analisar', r.aviso || 'Abri este vídeo sem a API: só título, canal e capa.',
      { rotulo: 'Abrir Configurações', aoClicar: () => irPara('config') });
  }
  mostrarVideo(r.video);
}

function analisarVideo(v) {
  irPara('analisar');
  $('#campo-link').value = v.url;
  mostrarVideo(v);
}

function mostrarVideo(v) {
  estado.videoAnalisado = v;

  // --- ficha ---
  const ficha = $('#ficha');
  ficha.className = 'cartao';
  ficha.innerHTML = '';

  const linha = criar('div', 'ficha');
  const img = document.createElement('img');
  img.src = v.thumb;
  img.alt = '';
  linha.appendChild(img);

  const corpo = criar('div', 'ficha-corpo');
  corpo.appendChild(criar('h3', '', v.titulo));
  corpo.appendChild(criar('p', 'sub', v.semMedicao
    ? `${v.canal} • sem os números: a API não foi consultada`
    : `${v.canal} • ${curto(v.inscritos)} inscritos • ${quando(v.horas)} • ${relogio(v.segundos)}`));

  const numeros = criar('div', 'numeros');
  const metrica = (classe, valor, rotulo) => {
    const d = criar('div', classe);
    d.appendChild(criar('span', '', valor));
    d.appendChild(criar('em', '', rotulo));
    return d;
  };
  numeros.appendChild(metrica('', curto(v.views), 'views'));
  numeros.appendChild(metrica('destaque', multiplicador(v.multiplicador), 'sobre a base'));
  numeros.appendChild(metrica('', curto(v.velocidade) + '/h', 'velocidade'));
  numeros.appendChild(metrica('', (v.engajamento * 100).toFixed(1).replace('.', ',') + '%', 'engajamento'));
  numeros.appendChild(metrica('chance', v.chance + '%', 'chance ao recriar'));
  corpo.appendChild(numeros);

  const acoes = criar('div', 'acoes');
  acoes.style.marginTop = '18px';
  acoes.style.marginBottom = '0';
  const assistir = criar('button', 'botao-pequeno', '▶ Abrir no YouTube');
  assistir.onclick = () => api.abrirLink(v.url);
  const refazer = criar('button', 'botao-pequeno', 'Refazer a autópsia');
  refazer.onclick = () => montarAnalise(v, { refazer: true });
  acoes.append(assistir, refazer);
  corpo.appendChild(acoes);

  linha.appendChild(corpo);
  ficha.appendChild(linha);
  ficha.classList.remove('oculto');

  $('#cartao-cortes').classList.remove('oculto');
  limparCortes();
  $('#cartao-profunda').classList.remove('oculto');
  $('#profunda-progresso').classList.add('oculto');
  $('#profunda-saida').classList.add('oculto');

  montarAnalise(v);
}

/**
 * Primeiro o que e medido (o canal, o titulo), depois o que e lido pela IA.
 * A IA recebe o historico do canal, entao ela so entra depois dele.
 */
function pintarCurva(caixa, c, v) {
  const vezes = c.vezesAMediana;

  // o veredito em uma frase, feito de número e não de opinião
  let frase;
  if (vezes == null) {
    frase = `Não achei este vídeo entre os ${c.analisados} últimos do canal — ele é mais antigo que isso.`;
  } else if (vezes >= 10) {
    frase = `Fez ${vezes.toFixed(1)}x a mediana do canal. Isso não é um bom vídeo, é um acidente de percurso — o formato puxou sozinho.`;
  } else if (vezes >= 3) {
    frase = `Fez ${vezes.toFixed(1)}x a mediana do canal. Saiu claramente da curva da casa.`;
  } else if (vezes >= 1.3) {
    frase = `Fez ${vezes.toFixed(1)}x a mediana do canal. Acima do normal da casa, mas dentro do esperado para ela.`;
  } else {
    frase = `Fez ${vezes.toFixed(1)}x a mediana do canal. Esse vídeo é o patamar normal dessa casa, não uma explosão — as views vieram do tamanho do canal.`;
  }
  caixa.appendChild(criar('p', 'veredito-caixa', frase));

  // ---- as barras: cada vídeo recente, o analisado em vermelho ----
  const maior = Math.max(...c.lista.map((x) => x.views), 1);
  const grafico = criar('div', 'curva');
  for (const x of [...c.lista].reverse()) {
    const b = criar('div', 'barra-video' + (x.esteAqui ? ' este' : ''));
    b.style.height = Math.max(2, (x.views / maior) * 100) + '%';
    b.title = `${x.titulo}\n${curto(x.views)} views · ${quando(x.horas)}`;
    grafico.appendChild(b);
  }
  caixa.appendChild(grafico);

  const legenda = criar('div', 'curva-legenda');
  legenda.appendChild(criar('span', '', `os ${c.analisados} últimos vídeos, do mais antigo ao mais novo`));
  legenda.appendChild(criar('span', '', `o mais visto fez ${curto(maior)}`));
  caixa.appendChild(legenda);

  // ---- os números do canal ----
  const numeros = criar('div', 'numeros');
  numeros.style.marginTop = '18px';
  const metrica = (classe, valor, rotulo) => {
    const d = criar('div', classe);
    d.appendChild(criar('span', '', valor));
    d.appendChild(criar('em', '', rotulo));
    return d;
  };

  if (vezes != null) numeros.appendChild(metrica('destaque', vezes.toFixed(1) + 'x', 'a mediana do canal'));
  if (c.posicao) numeros.appendChild(metrica('', '#' + c.posicao, `entre os ${c.analisados} últimos`));
  numeros.appendChild(metrica('', curto(c.medianaViews), 'views medianas da casa'));
  numeros.appendChild(metrica('', relogio(Math.round(c.medianaSegundos)), 'duração mediana'));
  if (c.cadenciaDias) {
    numeros.appendChild(metrica('', c.cadenciaDias < 1
      ? Math.round(c.cadenciaDias * 24) + 'h'
      : c.cadenciaDias.toFixed(1) + ' dias', 'entre um vídeo e outro'));
  }
  caixa.appendChild(numeros);

  // ---- o maior do canal, para saber qual é o teto dele ----
  if (c.melhorDoCanal && !c.melhorDoCanal.esteAqui) {
    const m = c.melhorDoCanal;
    const p = criar('p', 'ajuda');
    p.textContent = `O maior dessa casa é "${m.titulo}", com ${curto(m.views)} views`;
    if (v.views > 0) {
      p.textContent += m.views > v.views
        ? ` — ou seja, ${(m.views / v.views).toFixed(1)}x este aqui.`
        : ' — este aqui já passou dele.';
    }
    caixa.appendChild(p);
  }

  if (c.canal?.inscritosOcultos) {
    caixa.appendChild(criar('p', 'ajuda', 'Esse canal esconde o número de inscritos, então o multiplicador sobre a base não existe. A comparação com a mediana acima vale mais mesmo.'));
  }
}

// ================================================ o título por dentro ===

const EMOJI = /\p{Extended_Pictographic}/u;

/** O que dá para medir num título sem opinar: tamanho, caixa alta, número, emoji. */
function dissecarTitulo(titulo) {
  const t = String(titulo || '');
  const palavras = t.split(/\s+/).filter(Boolean);
  const gritadas = palavras.filter((p) => p.length >= 3 && p === p.toUpperCase() && /\p{L}/u.test(p));
  return {
    caracteres: t.length,
    palavras: palavras.length,
    gritadas: gritadas.length,
    caixaAlta: palavras.length ? gritadas.length / palavras.length : 0,
    temNumero: /\d/.test(t),
    temEmoji: EMOJI.test(t),
    temPergunta: t.includes('?'),
    temParenteses: /[([]/.test(t),
    temHashtag: t.includes('#'),
    cortaNoFeed: t.length > 60,
  };
}

function pintarTituloEm(caixa, v, ctx) {
  caixa.className = 'cartao';
  caixa.innerHTML = '';
  caixa.classList.remove('oculto');

  const d = dissecarTitulo(v.titulo);
  caixa.appendChild(criar('h3', '', 'O título, medido'));

  // comparação com os outros títulos do mesmo canal
  if (ctx?.lista?.length > 3) {
    const outros = ctx.lista.filter((x) => !x.esteAqui).map((x) => x.titulo.length).sort((a, b) => a - b);
    const mediana = outros[Math.floor(outros.length / 2)] || 0;
    if (mediana) {
      const dif = Math.round(((d.caracteres - mediana) / mediana) * 100);
      caixa.appendChild(criar('p', 'veredito-caixa',
        Math.abs(dif) < 12
          ? `${d.caracteres} caracteres — o tamanho de sempre desse canal (${mediana}).`
          : `${d.caracteres} caracteres, ${Math.abs(dif)}% ${dif > 0 ? 'mais longo' : 'mais curto'} que o normal do canal (${mediana}).`));
    }
  } else {
    caixa.appendChild(criar('p', 'veredito-caixa', `${d.caracteres} caracteres em ${d.palavras} palavras.`));
  }

  const selos = criar('div', 'selos-titulo');
  const selo = (ligado, texto) => selos.appendChild(criar('span', 'selo-t ' + (ligado ? 'sim' : 'nao'), texto));
  selo(d.temNumero, d.temNumero ? 'tem número' : 'sem número');
  selo(d.temEmoji, d.temEmoji ? 'tem emoji' : 'sem emoji');
  selo(d.temPergunta, d.temPergunta ? 'é pergunta' : 'não é pergunta');
  selo(d.temParenteses, d.temParenteses ? 'tem parêntese' : 'sem parêntese');
  selo(d.gritadas > 0, d.gritadas > 0 ? `${d.gritadas} palavra${d.gritadas > 1 ? 's' : ''} em CAIXA ALTA` : 'sem caixa alta');
  selo(d.temHashtag, d.temHashtag ? 'tem hashtag' : 'sem hashtag');
  caixa.appendChild(selos);

  if (d.cortaNoFeed) {
    caixa.appendChild(criar('p', 'ajuda',
      `Passa de 60 caracteres, então o YouTube corta o fim dele no feed. O que importa tem que estar nos primeiros 60: "${v.titulo.slice(0, 60)}..."`));
  }

  if (v.tags?.length) {
    caixa.appendChild(bloco(`As ${v.tags.length} tags do vídeo`, (() => {
      const c = criar('div', 'selos-titulo');
      for (const t of v.tags.slice(0, 30)) c.appendChild(criar('span', 'selo-t', t));
      return c;
    })()));
  }
}

// ================================================= vídeos parecidos =====

function prepararParecidosEm(caixa, v) {
  caixa.className = 'cartao';
  caixa.innerHTML = '';
  caixa.classList.remove('oculto');

  const cabeca = criar('div', 'cartao-cabeca');
  const esq = criar('div');
  esq.appendChild(criar('h3', '', 'Essa fórmula funcionou para outros?'));
  esq.appendChild(criar('p', 'ajuda', 'Procura no catálogo os vídeos mais vistos com as mesmas palavras do título. Serve para saber se o formato se repete ou se foi sorte de uma vez só. Custa 102 de cota.'));
  cabeca.appendChild(esq);

  const b = criar('button', 'botao-agua', 'Procurar');
  cabeca.appendChild(b);
  caixa.appendChild(cabeca);

  const saida = criar('div');
  caixa.appendChild(saida);

  b.onclick = async () => {
    b.disabled = true;
    saida.innerHTML = '';
    saida.appendChild(criar('p', 'ajuda', 'Procurando...'));

    const r = await api.parecidos(v);
    atualizarCota();
    b.disabled = false;
    saida.innerHTML = '';

    if (!r.ok) {
      saida.appendChild(criar('p', 'ajuda', r.mensagem));
      return;
    }
    if (!r.itens.length) {
      saida.appendChild(criar('p', 'ajuda', `Procurei por "${r.termo}" e não achei mais nada parecido que tenha estourado. Pode ser formato de uma vez só.`));
      return;
    }

    saida.appendChild(criar('p', 'ajuda', `Procurei por "${r.termo}". ${r.itens.length} vídeos, do que mais fugiu da base do canal para o que menos fugiu:`));
    const grade = criar('div', 'grade');
    for (const x of r.itens) grade.appendChild(cartaoDeVideo(x, { semRank: true }));
    saida.appendChild(grade);
  };
}




// =================================================== autopsia profunda ===

$('#btn-profunda').addEventListener('click', async () => {
  const v = estado.videoAnalisado;
  if (!v) return;

  $('#btn-profunda').disabled = true;
  $('#log').textContent = '';
  $('#profunda-progresso').classList.remove('oculto');
  $('#profunda-saida').classList.add('oculto');

  const r = await api.autopsiaProfunda(v);

  $('#btn-profunda').disabled = false;
  $('#profunda-progresso').classList.add('oculto');

  const saida = $('#profunda-saida');
  saida.innerHTML = '';
  saida.classList.remove('oculto');

  if (!r.ok) {
    saida.appendChild(criar('p', 'ajuda', r.mensagem));
    if (r.motivo === 'semAmbiente') {
      const b = criar('button', 'botao-pequeno', 'Abrir Configurações');
      b.onclick = () => irPara('config');
      saida.appendChild(b);
    }
    return;
  }

  pintarProfunda(saida, r);
  carregarQuebras();
});

function pintarProfunda(saida, r) {
  const s = r.resumo || {};
  saida.appendChild(bloco('Como foi feito', criar('p', 'veredito-caixa', s.verdict || 'sem veredito')));

  const numeros = criar('div', 'numeros');
  const metrica = (valor, rotulo) => {
    const d = criar('div');
    d.appendChild(criar('span', '', valor));
    d.appendChild(criar('em', '', rotulo));
    return d;
  };
  numeros.appendChild(metrica(s.shots ?? '—', 'cenas'));
  numeros.appendChild(metrica(s.confidence != null ? Math.round(s.confidence * 100) + '%' : '—', 'confiança'));
  numeros.appendChild(metrica(s.vlm ? 'sim' : 'não', 'IA olhou as cenas'));
  saida.appendChild(numeros);

  const l = r.leitura;
  if (l) {
    if (l.comoFoiFeito) saida.appendChild(bloco('Resumo da produção', criar('p', 'ajuda', l.comoFoiFeito)));
    if (l.ritmo) saida.appendChild(bloco('O ritmo', criar('p', 'ajuda', l.ritmo)));
    const g = criar('div', 'grade-2');
    if (l.obrigatorio?.length) g.appendChild(bloco('Obrigatório copiar', pontos(l.obrigatorio)));
    if (l.enfeite?.length) g.appendChild(bloco('Dá para cortar', pontos(l.enfeite)));
    if (l.ferramentas?.length) g.appendChild(bloco('Ferramentas', pontos(l.ferramentas)));
    if (l.comoRefazerBarato) g.appendChild(bloco(`Custo de refazer: ${l.custoDeRefazer || '—'}`, criar('p', 'ajuda', l.comoRefazerBarato)));
    saida.appendChild(g);
  }

  const acoes = criar('div', 'acoes');
  const rel = criar('button', 'botao-pequeno', 'Abrir relatório completo');
  rel.onclick = () => api.abrirRelatorio(r.relatorio);
  const md = criar('button', 'botao-pequeno', 'Ver VIDEO.md');
  md.onclick = async () => {
    const t = await api.lerArquivo(r.videomd);
    abrirModal('VIDEO.md', (corpo) => {
      const pre = criar('pre', 'log', t || 'Essa análise não gerou VIDEO.md.');
      pre.style.maxHeight = 'none';
      corpo.appendChild(pre);
    });
  };
  const pasta = criar('button', 'botao-pequeno', 'Abrir pasta');
  pasta.onclick = () => api.abrirPasta(r.pasta);
  acoes.append(rel, md, pasta);
  saida.appendChild(acoes);
}

$('#btn-cancelar-profunda').addEventListener('click', () => api.cancelar('profunda'));

// ============================================================ salvos =====

async function carregarSalvos() {
  estado.salvos = await api.listarSalvos();
  const lista = $('#lista-salvos');
  lista.innerHTML = '';
  $('#salvos-vazio').classList.toggle('oculto', estado.salvos.length > 0);
  $('#resumo-salvos').textContent = estado.salvos.length
    ? `${estado.salvos.length} vídeo${estado.salvos.length > 1 ? 's' : ''} guardado${estado.salvos.length > 1 ? 's' : ''}`
    : '';
  for (const v of estado.salvos) lista.appendChild(cartaoDeVideo(v, { semRank: true }));
  carregarQuebras();
}

async function carregarQuebras() {
  const quebras = await api.listarQuebras();
  const lista = $('#lista-quebras');
  lista.innerHTML = '';
  $('#quebras-vazio').classList.toggle('oculto', quebras.length > 0);

  for (const q of quebras) {
    const item = criar('div', 'item');
    const corpo = criar('div', 'item-corpo');
    corpo.appendChild(criar('p', 'item-nome', q.titulo || q.videoId));
    corpo.appendChild(criar('p', 'item-info', [
      q.canal,
      q.resumo?.shots != null ? q.resumo.shots + ' cenas' : '',
      q.criadoEm ? new Date(q.criadoEm).toLocaleString('pt-BR') : '',
    ].filter(Boolean).join('  ·  ')));

    const acoes = criar('div', 'item-acoes');
    if (q.temRelatorio) {
      const b = criar('button', 'botao-pequeno', 'Relatório');
      b.onclick = () => api.abrirRelatorio(q.relatorio);
      acoes.appendChild(b);
    }
    const bprod = criar('button', 'botao-pequeno', 'Produzir');
    bprod.title = 'abre um projeto de vídeo já com o ritmo medido deste vídeo dentro';
    bprod.onclick = async () => {
      bprod.disabled = true; bprod.textContent = 'abrindo...';
      const r = await api.prodDoRitmo(q.pasta, q.titulo || q.videoId);
      bprod.disabled = false; bprod.textContent = 'Produzir';
      if (!r.ok) { alert(r.mensagem || 'Não deu para abrir o projeto.'); return; }
      irPara('produzir');
      pintarProducao();
      avisarNaTela(r.jaExistia
        ? `Esse projeto já existia: ${r.pasta}`
        : `Projeto criado com ${r.cortes} cortes medidos · média ${r.ritmo?.mediaPorCorte}s por corte`);
    };
    acoes.appendChild(bprod);

    const bp = criar('button', 'botao-pequeno', 'Pasta');
    bp.onclick = () => api.abrirPasta(q.pasta);
    const ba = criar('button', 'botao-pequeno perigo', 'Apagar');
    ba.onclick = async () => {
      if (!confirm('Apagar essa autópsia de vez?\n\n' + (q.titulo || q.videoId))) return;
      await api.apagarQuebra(q.pasta);
      carregarQuebras();
    };
    acoes.append(bp, ba);

    item.append(corpo, acoes);
    lista.appendChild(item);
  }
}

// ============================================================= config ====

function pintarAmbiente() {
  const a = estado.ambiente;
  if (!a) return;

  const itens = [
    ['Python 3.10+', Boolean(a.python), a.python || 'não encontrado'],
    ['Motor de quebra (rea-video)', a.venv, a.venv ? 'instalado' : 'falta preparar'],
    ['ffmpeg', a.ffmpeg, a.ffmpeg ? 'no PATH' : 'não encontrado'],
    ['yt-dlp', a.ytdlp, a.ytdlp ? 'disponível' : 'vem com a preparação'],
    ['IA para as autópsias', a.temIA, a.temIA ? (provedorAtual()?.nome || 'configurada') : 'escolha um provedor acima'],
  ];

  const ul = $('#ambiente');
  ul.innerHTML = '';
  for (const [nome, ok, detalhe] of itens) {
    const li = document.createElement('li');
    li.appendChild(criar('span', ok ? 'ok' : 'nao', ok ? '✔' : '✖'));
    li.appendChild(criar('span', '', nome));
    li.appendChild(criar('span', 'detalhe', detalhe));
    ul.appendChild(li);
  }

  $('#btn-preparar').textContent = a.venv ? 'Reinstalar motor' : 'Preparar ambiente';
  $('#btn-preparar').disabled = !a.python;
  $('#caminho-prefs').textContent = a.dataDir;
  $('#sobre-versao').textContent = 'v' + a.versao;

  const faltando = [];
  if (!a.temChaveYoutube) faltando.push('chave do YouTube');
  if (!a.temIA) faltando.push('uma IA');
  $('#rail-estado').textContent = faltando.length
    ? 'Falta: ' + faltando.join(' e ') + '.'
    : a.venv ? 'Tudo pronto.' : 'Chaves ok. Autópsia profunda ainda não preparada.';
}

$('#btn-preparar').addEventListener('click', async () => {
  const b = $('#btn-preparar');
  b.disabled = true;
  b.textContent = 'Preparando...';
  $('#log-setup').textContent = '';
  $('#log-setup').classList.remove('oculto');

  const r = await api.instalar();
  if (!r.ok) {
    const span = criar('span', 'erro', (r.mensagem || 'falhou') + '\n');
    $('#log-setup').appendChild(span);
  }
  await carregarAmbiente();
  b.disabled = false;
});

$('#btn-dados').addEventListener('click', () => api.abrirPasta(estado.ambiente.dataDir));
$('#btn-recarregar').addEventListener('click', () => buscar({ forcar: true }));

$('#btn-palavras').addEventListener('click', async () => {
  await adicionarDoCampo();
  buscar();
});

$('#campo-palavras').addEventListener('keydown', async (e) => {
  if (e.key !== 'Enter') return;
  await adicionarDoCampo();
  buscar();
});

const LINKS = {
  '#link-yt-console': 'https://console.cloud.google.com/apis/library/youtube.googleapis.com',
  '#link-rea': 'https://github.com/JuneYaooo/rea-video',
  '#link-rea-2': 'https://github.com/JuneYaooo/rea-video',
};

for (const [sel, url] of Object.entries(LINKS)) {
  const el = $(sel);
  if (el) el.addEventListener('click', (e) => { e.preventDefault(); api.abrirLink(url); });
}

// --- campos de preferencia ---

// --- provedores de IA ----------------------------------------------------

function provedorAtual() {
  const id = estado.prefs?.provedor || 'gemini';
  return (estado.ambiente?.provedores || []).find((p) => p.id === id) || null;
}

function pintarProvedores() {
  const caixa = $('#provedores');
  if (!caixa || !estado.ambiente?.provedores) return;
  caixa.innerHTML = '';

  for (const p of estado.ambiente.provedores) {
    const b = criar('button', 'provedor' + (estado.prefs.provedor === p.id ? ' on' : ''));
    const temChave = Boolean(estado.prefs.chaves?.[p.id]) || p.semChave;

    const topo = criar('strong', '', p.nome);
    if (temChave) {
      const marca = criar('span', 'tem-chave', '●');
      marca.title = p.semChave ? 'não precisa de chave' : 'chave guardada';
      topo.appendChild(marca);
    }
    b.appendChild(topo);

    const classe = p.preco === 'grátis' ? 'gratis' : /grátis/.test(p.preco || '') ? 'misto' : '';
    b.appendChild(criar('span', 'preco ' + classe, p.preco || ''));
    if (p.nota) b.title = p.nota;

    b.onclick = async () => {
      estado.prefs = await api.gravarPrefs({ provedor: p.id });
      pintarProvedores();
      pintarCamposDaIA();
      await carregarAmbiente();
    };
    caixa.appendChild(b);
  }
}

function pintarCamposDaIA() {
  const p = provedorAtual();
  if (!p) return;

  $('#nome-provedor').textContent = p.nome;
  $('#campo-base').classList.toggle('oculto', p.id !== 'custom');
  $('#campo-chave').classList.toggle('oculto', Boolean(p.semChave));
  $('#cfg-base').value = estado.prefs.baseCustom || '';
  $('#cfg-chave').value = estado.prefs.chaves?.[p.id] || '';
  $('#cfg-modelo').value = estado.prefs.modelos?.[p.id] || p.padrao || '';
  $('#cfg-modelo').placeholder = p.padrao || 'clique em Ver modelos';

  const link = $('#link-chave');
  link.classList.toggle('oculto', !p.chaveEm);
  link.onclick = (e) => { e.preventDefault(); api.abrirLink(p.chaveEm); };

  $('#estado-ia').textContent = p.nota || '';
  $('#estado-ia').className = 'estado';
  $('#lista-modelos').innerHTML = '';
  $('#modelos-sugeridos').innerHTML = '';
}

async function gravarDaIA(campo, valor) {
  const p = provedorAtual();
  if (!p) return;
  const prefs = { ...estado.prefs };
  if (campo === 'chave') prefs.chaves = { ...(prefs.chaves || {}), [p.id]: valor };
  if (campo === 'modelo') prefs.modelos = { ...(prefs.modelos || {}), [p.id]: valor };
  if (campo === 'base') prefs.baseCustom = valor;
  estado.prefs = prefs;

  clearTimeout(timer);
  timer = setTimeout(async () => {
    estado.prefs = await api.gravarPrefs(estado.prefs);
    await carregarAmbiente();
    pintarProvedores();
  }, 450);
}

$('#cfg-chave').addEventListener('input', (e) => gravarDaIA('chave', e.target.value.trim()));
$('#cfg-modelo').addEventListener('input', (e) => gravarDaIA('modelo', e.target.value.trim()));
$('#cfg-base').addEventListener('input', (e) => gravarDaIA('base', e.target.value.trim()));

$('#btn-modelos').addEventListener('click', async () => {
  const b = $('#btn-modelos');
  const e = $('#estado-ia');
  b.disabled = true;
  e.className = 'estado';
  e.textContent = 'perguntando ao provedor...';

  const r = await api.listarModelosIA();
  b.disabled = false;

  if (!r.ok) {
    e.className = 'estado ruim';
    e.textContent = r.mensagem;
    return;
  }

  const lista = $('#lista-modelos');
  lista.innerHTML = '';
  for (const m of r.modelos) {
    const o = document.createElement('option');
    o.value = m;
    lista.appendChild(o);
  }

  // Se o campo está vazio, ou guarda um modelo que esse provedor não serve mais,
  // já deixamos o melhor da casa escolhido: ninguém tem de adivinhar nome de modelo.
  const campo = $('#cfg-modelo');
  const atual = campo.value.trim();
  const serveAinda = atual && r.modelos.includes(atual);
  if (!serveAinda && r.recomendado) {
    campo.value = r.recomendado;
    gravarDaIA('modelo', r.recomendado);
  }

  e.className = 'estado ok';
  e.textContent = (!serveAinda && r.recomendado)
    ? (atual
        ? `"${atual}" não existe mais aqui. Troquei para ${r.recomendado}, o melhor dos ${r.modelos.length} disponíveis.`
        : `${r.modelos.length} modelos. Escolhi ${r.recomendado}, o mais forte da casa.`)
    : `${r.modelos.length} modelos disponíveis` + (r.gratis?.length ? ` · ${r.gratis.length} grátis` : '');

  // atalho para os melhores, e para os grátis quando houver
  const sugeridos = (r.gratis?.length ? r.gratis : r.modelos).slice(0, 10);
  const caixa = $('#modelos-sugeridos');
  caixa.innerHTML = '';
  for (const m of sugeridos) {
    const c = criar('button', 'chip', m);
    c.onclick = () => {
      $('#cfg-modelo').value = m;
      gravarDaIA('modelo', m);
      $$('#modelos-sugeridos .chip').forEach((x) => x.classList.remove('on'));
      c.classList.add('on');
    };
    caixa.appendChild(c);
  }
});

$('#btn-testar-ia').addEventListener('click', async () => {
  const b = $('#btn-testar-ia');
  const e = $('#estado-ia');
  b.disabled = true;
  e.className = 'estado';
  e.textContent = 'testando...';
  const r = await api.testarIA();
  b.disabled = false;
  e.className = 'estado ' + (r.ok ? 'ok' : 'ruim');

  // o provedor aposentou o modelo e o teste achou um que serve: guarda o novo
  if (r.ok && r.modeloTrocado) {
    $('#cfg-modelo').value = r.modeloTrocado;
    gravarDaIA('modelo', r.modeloTrocado);
    e.textContent = `"${r.modeloAntigo}" não existe mais. Troquei para ${r.modeloTrocado} e funcionou.`;
    return;
  }
  e.textContent = r.ok ? 'funcionando' : r.mensagem;
});

const CAMPOS = {
  '#cfg-orcamento': 'orcamento',
  '#cfg-alvo': 'alvo',
  '#cfg-python': 'pythonPath',
};

const CAIXAS = { '#cfg-vlm-rea': 'usarVlmNoRea' };

function aplicarPrefs() {
  const p = estado.prefs || {};
  for (const [sel, chave] of Object.entries(CAMPOS)) {
    const el = $(sel);
    if (el) el.value = p[chave] ?? '';
  }
  for (const [sel, chave] of Object.entries(CAIXAS)) {
    const el = $(sel);
    if (el) el.checked = Boolean(p[chave]);
  }
}

let timer = null;
function gravar(chave, valor) {
  estado.prefs = { ...estado.prefs, [chave]: valor };
  clearTimeout(timer);
  timer = setTimeout(async () => {
    estado.prefs = await api.gravarPrefs(estado.prefs);
    estado.ambiente.temChaveYoutube = Boolean(estado.prefs.youtubeApiKey);
    pintarAmbiente();
  }, 400);
}

for (const [sel, chave] of Object.entries(CAMPOS)) {
  const el = $(sel);
  if (el) el.addEventListener('input', () => gravar(chave, el.value.trim()));
}
for (const [sel, chave] of Object.entries(CAIXAS)) {
  const el = $(sel);
  if (el) el.addEventListener('change', () => gravar(chave, el.checked));
}

$('#btn-testar-yt').addEventListener('click', async () => {
  const b = $('#btn-testar-yt');
  const e = $('#estado-yt');
  b.disabled = true;
  e.className = 'estado';
  e.textContent = 'testando...';
  const lista = chavesNaTela();
  if (!lista.length) {
    b.disabled = false;
    e.className = 'estado ruim';
    e.textContent = 'cole ao menos uma chave';
    return;
  }
  const fora = [];
  for (let i = 0; i < lista.length; i += 1) {
    const r = await api.testarChaveYoutube(lista[i]);
    if (!r.ok) fora.push(`a ${i + 1}ª: ${r.mensagem}`);
  }
  b.disabled = false;
  e.className = 'estado ' + (fora.length ? 'ruim' : 'ok');
  e.textContent = fora.length
    ? fora.join(' · ')
    : (lista.length > 1 ? `as ${lista.length} chaves funcionam · teto somado de ${fmt.format(lista.length * 10000)} por dia` : 'funcionando');
});

// ============================================================== inicio ===

async function carregarAmbiente() {
  estado.ambiente = await api.checarAmbiente();
  estado.prefs = estado.ambiente.prefs;
  aplicarPrefs();
  montarChaves(estado.prefs.chavesYoutube?.length ? estado.prefs.chavesYoutube : [estado.prefs.youtubeApiKey || '']);
  aplicarIdentidade();
  pintarProvedores();
  pintarCamposDaIA();
  pintarAmbiente();
  pintarCota(estado.ambiente.cota);
}

async function iniciar() {
  await carregarAmbiente();
  estado.salvos = await api.listarSalvos();
  montarPaises();
  montarFiltros();

  if (estado.ambiente.temChaveYoutube) {
    buscar();
  } else {
    avisar('#aviso-explorar',
      'Para ver o que está estourando, o app precisa de uma chave da YouTube Data API v3.',
      { rotulo: 'Abrir Configurações', aoClicar: () => irPara('config') });
  }

  // montar os filtros e o aviso mexe no scroll; volta pro topo
  document.querySelector('main').scrollTop = 0;
}

iniciar();

// ========================================================== o dossiê ===
//
// A tela de Analisar inteira. A ordem é a do app: primeiro o veredito, depois a
// prova, depois o plano de execução. O que é MEDIDO leva selo de medido; o que é
// leitura da IA é apresentado como leitura, nunca como dado da plataforma.

const dossie = {
  video: null, contexto: null, comentarios: null, autopsia: null,
  nicho: '', intel: null, concorrentes: [], conversa: [],
};

/** Um cartão com cabeçalho de ícone. */
function cartao(glifo, cor, titulo, subtitulo) {
  const c = criar('div', 'cartao cartao-dossie');
  const cab = criar('div', 'cab-icone');
  cab.appendChild(criar('span', 'icone-bolha ' + (cor || ''), glifo));
  const t = criar('div');
  t.appendChild(criar('h3', '', titulo));
  if (subtitulo) t.appendChild(criar('p', 'ajuda', subtitulo));
  cab.appendChild(t);
  c.appendChild(cab);
  return c;
}

function barraNota(rotulo, valor, cor) {
  const n = Math.max(0, Math.min(100, Number(valor) || 0));
  const l = criar('div', 'nota-linha');
  const topo = criar('div', 'nota-topo');
  topo.appendChild(criar('span', '', rotulo));
  topo.appendChild(criar('strong', 'nota-valor', String(Math.round(n))));
  l.appendChild(topo);
  const trilho = criar('div', 'nota-trilho');
  const barra = criar('div', 'nota-barra');
  barra.style.width = Math.max(2, n) + '%';
  if (cor) barra.style.background = cor;
  trilho.appendChild(barra);
  l.appendChild(trilho);
  return l;
}

const corDaNota = (n) => (n >= 85 ? 'var(--vermelho)' : n >= 65 ? 'var(--ouro)' : 'var(--agua)');

function medidor(score) {
  const raio = 54;
  const volta = 2 * Math.PI * raio;
  const arco = volta * 0.75;
  const cheio = (Math.max(0, Math.min(100, score)) / 100) * arco;
  const caixa = criar('div', 'medidor');
  caixa.innerHTML = `
    <svg viewBox="0 0 140 140" aria-hidden="true">
      <defs><linearGradient id="g-medidor" x1="0" y1="1" x2="1" y2="0">
        <stop offset="0%" stop-color="#f93b3b"/><stop offset="60%" stop-color="#ff7a3c"/><stop offset="100%" stop-color="#d8b43a"/>
      </linearGradient></defs>
      <circle cx="70" cy="70" r="${raio}" fill="none" stroke="rgba(255,255,255,0.08)" stroke-width="11"
              stroke-linecap="round" stroke-dasharray="${arco} ${volta}" transform="rotate(135 70 70)"/>
      <circle cx="70" cy="70" r="${raio}" fill="none" stroke="url(#g-medidor)" stroke-width="11"
              stroke-linecap="round" stroke-dasharray="${cheio} ${volta}" transform="rotate(135 70 70)"/>
    </svg>
    <div class="medidor-centro"><strong>${Math.round(score)}</strong><em>SCORE</em></div>`;
  return caixa;
}

const PILARES = [
  ['hookScore', 'Gancho'], ['thumbnailScore', 'Thumb'], ['titleScore', 'Título'],
  ['emotionScore', 'Emoção'], ['retentionScore', 'Retenção'], ['shareabilityScore', 'Viral/Share'],
];

function radarDosPilares(valores) {
  const cx = 110, cy = 104, r = 84;
  const ponto = (i, v) => {
    const a = ((-90 + i * 60) * Math.PI) / 180;
    const d = (Math.max(6, Math.min(100, v)) / 100) * r;
    return [cx + Math.cos(a) * d, cy + Math.sin(a) * d];
  };
  const pts = (vals) => vals.map((v, i) => ponto(i, v).map((n) => n.toFixed(1)).join(',')).join(' ');
  const teias = [100, 66, 33]
    .map((p) => `<polygon points="${pts(valores.map(() => p))}" fill="none" stroke="rgba(255,255,255,0.07)"/>`)
    .join('');
  const bolas = valores.map((v, i) => {
    const [x, y] = ponto(i, v);
    return `<circle cx="${x.toFixed(1)}" cy="${y.toFixed(1)}" r="4" fill="#d8b43a"/>`;
  }).join('');

  const caixa = criar('div', 'radar');
  caixa.innerHTML = `<svg viewBox="0 0 220 208" aria-hidden="true">${teias}
    <polygon points="${pts(valores)}" fill="rgba(249,59,59,0.22)" stroke="#f93b3b" stroke-width="2"/>
    ${bolas}</svg>`;
  return caixa;
}

/** Um parágrafo com rótulo em cima, que é como o app apresenta cada leitura. */
function trecho(pai, rotulo, texto, cor) {
  if (!texto) return;
  pai.appendChild(criar('p', 'rotulo-pequeno ' + (cor || ''), rotulo));
  pai.appendChild(criar('p', 'texto-corrido', texto));
}

// ------------------------------------------------------- montagem -----

async function montarAnalise(v, { refazer = false } = {}) {
  const alvo = $('#dossie');
  alvo.innerHTML = '';
  alvo.classList.remove('oculto');

  dossie.video = v;
  dossie.autopsia = null;
  dossie.intel = null;
  dossie.conversa = [];

  const linhas = {};
  const andamento = criar('div', 'cartao andamento');
  andamento.appendChild(criar('h3', '', 'Dissecando o vídeo'));
  const passos = criar('div', 'passos');
  andamento.appendChild(passos);
  alvo.appendChild(andamento);

  for (const [id, texto] of [
    ['dados', 'lendo o canal, os comentários e a thumbnail'],
    ['autopsia', 'autópsia viral completa'],
  ]) {
    const l = criar('div', 'passo');
    l.appendChild(criar('span', 'passo-marca', '○'));
    l.appendChild(criar('span', 'passo-texto', texto));
    passos.appendChild(l);
    linhas[id] = l;
  }

  const parar = api.aoAndarDossie(({ etapa, estado: st, mensagem, canal, comentarios, thumb }) => {
    const l = linhas[etapa];
    if (!l) return;
    const marca = l.querySelector('.passo-marca');
    const txt = l.querySelector('.passo-texto');
    if (st === 'indo') { l.className = 'passo indo'; marca.textContent = '◐'; }
    if (st === 'pronto') {
      l.className = 'passo pronto';
      marca.textContent = '✓';
      if (etapa === 'dados') {
        txt.textContent = [
          canal ? 'histórico do canal lido' : 'canal não pôde ser lido',
          comentarios ? `${comentarios} comentários reais` : 'sem comentários',
          thumb ? 'thumbnail baixada' : 'thumbnail indisponível',
        ].join(' · ');
      }
    }
    if (st === 'falhou') {
      l.className = 'passo falhou';
      marca.textContent = '✕';
      txt.textContent += ' — ' + String(mensagem || '').slice(0, 90);
    }
  });

  const r = await api.dossie(v, dossie.nicho, refazer);
  atualizarCota();
  parar();
  if (estado.videoAnalisado?.id !== v.id) return;

  alvo.innerHTML = '';

  if (!r.ok) {
    const c = criar('div', 'cartao');
    c.appendChild(criar('p', 'ajuda', r.mensagem));
    if (r.motivo === 'semIA' || r.motivo === 'semChave') {
      const b = criar('button', 'botao-pequeno', 'Abrir Configurações');
      b.onclick = () => irPara('config');
      c.appendChild(b);
    }
    alvo.appendChild(c);
    return;
  }

  dossie.contexto = r.contexto;
  dossie.comentarios = r.comentarios;
  dossie.autopsia = r.autopsia;
  estado.contextoDoCanal = r.contexto;

  if (!r.autopsia) {
    const c = criar('div', 'cartao');
    c.appendChild(criar('p', 'ajuda', 'A autópsia não voltou: ' + (r.falhas?.autopsia || 'motivo desconhecido')));
    const b = criar('button', 'botao-pequeno', 'Tentar de novo');
    b.onclick = () => montarAnalise(v, { refazer: true });
    c.appendChild(b);
    alvo.appendChild(c);
  }

  const a = r.autopsia || {};
  secQuemRespondeu(alvo, a.__ia);
  secIndice(alvo, a, v);
  secPilares(alvo, a);
  secResumo(alvo, a);
  secEfeitoCanal(alvo, a, r.contexto, v);
  secInvestigar(alvo, v);
  secClique(alvo, a, v, r.temThumb);
  secGatilhos(alvo, a);
  secLeituras(alvo, a);
  secComentarios(alvo, r.comentarios);
  secPlaybook(alvo, a);
  secPlano(alvo, a, v);
  secSaturacao(alvo, a);
  secAngulo(alvo, v);
  secSimulador(alvo, a, v);
  secEstudioDeCapa(alvo, a, v);
  secKit(alvo, a, v);
  secAntesDePublicar(alvo, a, v);
  secEstrategista(alvo, v);
  secTitulo(alvo, v, r.contexto);
}

// ---------------------------------------------------------- seções ----

/**
 * Quando a IA escolhida está sem cota, outra entra no lugar. O usuário precisa
 * saber disso: a análise não é pior, mas foi outra cabeça que a escreveu.
 */
function secQuemRespondeu(alvo, info) {
  if (!info) return;

  if (!info.trocou) {
    const p = criar('p', 'assinatura-ia', `análise escrita por ${info.provedor} · ${info.modelo}`);
    alvo.appendChild(p);
    return;
  }

  const c = criar('div', 'cartao aviso-troca');
  c.appendChild(criar('strong', '', `Quem respondeu foi o ${info.provedor}`));
  const quem = info.tropecos.map((t) => t.provedor).join(', ');
  c.appendChild(criar('p', '', `${quem} não pôde atender agora, então o revezamento passou para ${info.provedor} (${info.modelo}).`));
  for (const t of info.tropecos) {
    c.appendChild(criar('p', 'ajuda', `${t.provedor}: ${t.motivo}`));
  }
  alvo.appendChild(c);
}

function secIndice(alvo, a, v) {
  if (a.overallViralScore == null) return;
  const c = criar('div', 'cartao cartao-indice');

  const topo = criar('div', 'indice-topo');
  topo.appendChild(medidor(a.overallViralScore));
  const lado = criar('div');
  lado.appendChild(criar('p', 'rotulo-pequeno', 'ÍNDICE VIRAL'));
  lado.appendChild(criar('h2', 'indice-rotulo', a.classification || ''));
  if (a.detectedNiche) lado.appendChild(criar('p', 'ajuda', a.detectedNiche));
  if (a.originCountry) lado.appendChild(criar('p', 'ajuda', '🌎 ' + a.originCountry));
  topo.appendChild(lado);
  c.appendChild(topo);

  const acoes = criar('div', 'acoes');
  const re = criar('button', 'botao-secundario', '⟳ Reanalisar');
  re.onclick = () => montarAnalise(v, { refazer: true });
  const ang = criar('button', 'botao-agua', '⇄ Novo ângulo');
  ang.onclick = () => $('#secao-angulo')?.scrollIntoView({ behavior: 'smooth', block: 'start' });
  acoes.append(re, ang);
  c.appendChild(acoes);

  if (a.keyTakeawayQuote) c.appendChild(criar('blockquote', 'citacao', a.keyTakeawayQuote));
  alvo.appendChild(c);
}

function secPilares(alvo, a) {
  const p = a.scores;
  if (!p) return;
  const c = cartao('◆', 'vermelha', 'Radiografia dos 6 pilares',
    'leitura da IA — o YouTube não publica retenção nem CTR de canal alheio, então esses dois são estimativa, não medição');
  c.appendChild(radarDosPilares(PILARES.map(([k]) => Number(p[k]) || 0)));
  const grade = criar('div', 'grade-2');
  for (const [k, rot] of PILARES) grade.appendChild(barraNota(rot, p[k], corDaNota(Number(p[k]) || 0)));
  c.appendChild(grade);
  alvo.appendChild(c);
}

function secResumo(alvo, a) {
  if (!a.executiveSummary) return;
  const c = cartao('✦', 'ouro', 'Resumo executivo');
  c.appendChild(criar('p', 'texto-corrido', a.executiveSummary));
  alvo.appendChild(c);
}

function secEfeitoCanal(alvo, a, ctx, v) {
  if (!a.subscriberFactorAnalysis && !ctx) return;
  const c = cartao('⚡', 'agua', 'Efeito tamanho do canal');

  const chips = criar('div', 'chips-fato');
  const porte = { pequeno: 'Canal Pequeno', medio: 'Canal Médio', grande: 'Canal Grande' }[v.porte] || 'Canal';
  chips.appendChild(criar('span', 'chip-fato verde', `${porte} • ${curto(v.inscritos)} insc.`));
  if (v.multiplicador != null) chips.appendChild(criar('span', 'chip-fato vermelho', multiplicador(v.multiplicador)));
  if (ctx?.vezesAMediana != null) chips.appendChild(criar('span', 'chip-fato ouro', `${ctx.vezesAMediana.toFixed(1)}x a mediana da casa`));
  if (v.sinalViral) chips.appendChild(criar('span', 'chip-fato', v.sinalViral));
  c.appendChild(chips);

  if (a.subscriberFactorAnalysis) c.appendChild(criar('p', 'texto-corrido', a.subscriberFactorAnalysis));

  if (ctx?.lista?.length) {
    const medido = criar('div', 'medido');
    medido.appendChild(criar('p', 'rotulo-pequeno agua', '◉ MEDIDO · OS ÚLTIMOS VÍDEOS DESSA CASA'));
    pintarCurva(medido, ctx, v);
    if (ctx.recentesVirais != null) {
      medido.appendChild(criar('p', 'ajuda',
        ctx.recentesVirais >= 2
          ? `${ctx.recentesVirais} dos ${ctx.analisados} últimos bateram 2x a mediana ou mais: essa casa acerta por método, não por sorte.`
          : `Só ${ctx.recentesVirais} dos ${ctx.analisados} últimos bateram 2x a mediana: esse estouro foi solto, não um padrão do canal.`));
    }
    c.appendChild(medido);
  }
  alvo.appendChild(c);
}

function secInvestigar(alvo, v) {
  const c = cartao('◎', 'verde', 'Inteligência agressiva · dados reais',
    'outlier contra a mediana, mineração dos comentários, oceano azul no Brasil e espião do canal');
  c.classList.add('cartao-verde');

  const b = criar('button', 'botao-verde', '🔍 Investigar canal, comentários e Brasil');
  c.appendChild(b);
  c.appendChild(criar('p', 'ajuda', 'A busca pela concorrência brasileira custa 101 de cota do YouTube.'));

  const saida = criar('div');
  c.appendChild(saida);

  b.onclick = async () => {
    b.disabled = true;
    saida.innerHTML = '';
    const andar = criar('p', 'ajuda', 'procurando a concorrência brasileira...');
    saida.appendChild(andar);

    const parar = api.aoAndarDossie(({ etapa, estado: st, mensagem }) => {
      if (st !== 'pronto') return;
      if (etapa === 'busca') andar.textContent = `buscando no Brasil por "${mensagem}"...`;
      if (etapa === 'concorrentes') andar.textContent = `${mensagem} · cruzando com canal e comentários...`;
    });

    const r = await api.investigar(v, dossie.autopsia, dossie.contexto, dossie.comentarios, dossie.nicho);
    atualizarCota();
    parar();
    b.disabled = false;
    saida.innerHTML = '';

    if (!r.ok) { saida.appendChild(criar('p', 'ajuda', r.mensagem)); return; }

    dossie.intel = r.dados;
    dossie.concorrentes = r.concorrentes || [];
    const d = r.dados;

    // --- oceano azul ---
    const oceano = criar('div', 'bloco-intel');
    oceano.appendChild(criar('p', 'rotulo-pequeno verde', 'OCEANO AZUL NO BRASIL'));
    const chips = criar('div', 'chips-fato');
    chips.appendChild(criar('span', 'chip-fato verde', d.saturationVerdict || ''));
    chips.appendChild(criar('span', 'chip-fato', `busca: "${r.busca}"`));
    chips.appendChild(criar('span', 'chip-fato ouro', `${(r.concorrentes || []).length} concorrentes achados`));
    oceano.appendChild(chips);
    oceano.appendChild(barraNota('Índice de oceano azul', d.blueOceanScore || 0, corDaNota(d.blueOceanScore || 0)));
    if (d.saturationAdvice) oceano.appendChild(criar('p', 'texto-corrido', d.saturationAdvice));
    if (r.avisoDaBusca) oceano.appendChild(criar('p', 'aviso-linha', 'A busca no Brasil não rodou: ' + r.avisoDaBusca));
    saida.appendChild(oceano);

    if (r.concorrentes?.length) {
      const lista = criar('div', 'lista-concorrentes');
      for (const x of r.concorrentes.slice(0, 5)) {
        const l = criar('div', 'concorrente');
        l.appendChild(criar('strong', '', x.titulo));
        l.appendChild(criar('span', 'ajuda', `${x.canal} · ${curto(x.views)} views`));
        l.onclick = () => api.abrirLink(x.url);
        lista.appendChild(l);
      }
      saida.appendChild(lista);
    }

    // --- o que os comentarios revelaram ---
    const mina = criar('div', 'bloco-intel');
    mina.appendChild(criar('p', 'rotulo-pequeno agua', `MINERAÇÃO DOS COMENTÁRIOS (${dossie.comentarios?.itens?.length || 0} reais)`));
    if (d.commentSentimentSummary) mina.appendChild(criar('p', 'texto-corrido', d.commentSentimentSummary));
    const g = criar('div', 'grade-2');
    if (d.whatAudienceLoved?.length) g.appendChild(bloco('O que o público amou', pontos(d.whatAudienceLoved)));
    if (d.unansweredGaps?.length) g.appendChild(bloco('As lacunas — é aqui que se supera o original', pontos(d.unansweredGaps)));
    mina.appendChild(g);
    if (d.recurringPhrases?.length) {
      mina.appendChild(criar('p', 'rotulo-pequeno', 'EXPRESSÕES QUE SE REPETEM, PARA USAR EM TÍTULO'));
      const ch = criar('div', 'selos-titulo');
      for (const f of d.recurringPhrases) ch.appendChild(criar('span', 'selo-t', f));
      mina.appendChild(ch);
    }
    saida.appendChild(mina);

    // --- espiao do canal ---
    const espiao = criar('div', 'bloco-intel');
    espiao.appendChild(criar('p', 'rotulo-pequeno ouro', 'ESPIÃO DO CANAL'));
    if (dossie.contexto?.recentesVirais != null) {
      espiao.appendChild(criar('span', 'chip-fato ' + (dossie.contexto.recentesVirais >= 2 ? 'verde' : 'vermelho'),
        dossie.contexto.recentesVirais >= 2 ? 'Acerta por método' : 'Viral isolado'));
    }
    trecho(espiao, 'O PADRÃO', d.channelPatternSummary);
    trecho(espiao, 'A FÓRMULA QUE SE REPETE', d.repeatableFormat);
    trecho(espiao, 'A DURAÇÃO QUE FUNCIONA NESSA CASA', d.bestDurationSweetSpot);
    saida.appendChild(espiao);
  };

  alvo.appendChild(c);
}

function secClique(alvo, a, v, temThumb) {
  if (!a.thumbnailVisualAnalysis && !a.titlePsychology) return;
  const c = cartao('☟', 'agua', 'Engenharia do clique');

  const dupla = criar('div', 'dupla-clique');
  const img = document.createElement('img');
  img.src = v.thumb;
  img.alt = '';
  img.className = 'thumb-grande';
  dupla.appendChild(img);
  const lado = criar('div');
  lado.appendChild(criar('p', 'rotulo-pequeno', 'O TÍTULO QUE ACOMPANHA'));
  lado.appendChild(criar('p', 'texto-corrido', v.titulo));
  dupla.appendChild(lado);
  c.appendChild(dupla);

  if (!temThumb) {
    c.appendChild(criar('p', 'aviso-linha', 'A thumbnail não pôde ser baixada, então a leitura visual saiu só do título.'));
  }

  trecho(c, 'ANÁLISE VISUAL DA THUMBNAIL', a.thumbnailVisualAnalysis, 'agua');
  trecho(c, 'PSICOLOGIA DO TÍTULO', a.titlePsychology, 'ouro');
  trecho(c, 'SINERGIA TÍTULO × THUMBNAIL', a.clickSynergy, 'vermelho');
  alvo.appendChild(c);
}

function secGatilhos(alvo, a) {
  if (!a.emotionalTriggers?.length) return;
  const c = cartao('◉', 'vermelha', 'Gatilhos psicológicos ativados');
  for (const g of a.emotionalTriggers) {
    const n = Number(g.intensity) || 0;
    c.appendChild(barraNota(g.name || '', n, corDaNota(n)));
    if (g.explanation) c.appendChild(criar('p', 'ajuda', g.explanation));
  }
  alvo.appendChild(c);
}

function secLeituras(alvo, a) {
  for (const [glifo, cor, titulo, texto] of [
    ['⚡', 'ouro', 'Gancho dos primeiros 30 segundos', a.hookFirst30Seconds],
    ['◪', 'agua', 'Estrutura de retenção e ritmo', a.retentionStructure],
    ['↗', 'verde', 'Por que o algoritmo impulsionou', a.algorithmSignals],
    ['❝', 'ouro', 'Motor de comentários e compartilhamento', a.commentAndShareDrivers],
  ]) {
    if (!texto) continue;
    const c = cartao(glifo, cor, titulo);
    c.appendChild(criar('p', 'texto-corrido', texto));
    alvo.appendChild(c);
  }
}

function secComentarios(alvo, co) {
  if (!co) return;
  const c = cartao('❝', 'agua', 'O que o público escreveu',
    'os mais curtidos, direto do vídeo — isso é dado, não leitura');
  if (!co.itens?.length) {
    c.appendChild(criar('p', 'ajuda', co.mensagem || 'Esse vídeo não tem comentários visíveis.'));
    alvo.appendChild(c);
    return;
  }
  for (const x of co.itens.slice(0, 8)) {
    const l = criar('div', 'comentario');
    const cab = criar('div', 'comentario-cab');
    cab.appendChild(criar('strong', '', x.autor));
    cab.appendChild(criar('span', 'ajuda', `${curto(x.likes)} likes${x.respostas ? ` · ${x.respostas} respostas` : ''}`));
    l.appendChild(cab);
    l.appendChild(criar('p', '', x.texto));
    c.appendChild(l);
  }
  c.appendChild(criar('p', 'ajuda', `${curto(co.total)} comentários no total.`));
  alvo.appendChild(c);
}

function secPlaybook(alvo, a) {
  if (!a.replicablePlaybook?.length) return;
  const c = cartao('▲', 'vermelha', 'Playbook replicável');
  a.replicablePlaybook.forEach((x, i) => {
    const l = criar('div', 'passo-numerado');
    l.appendChild(criar('span', 'numero', String(x.stepNumber || i + 1).padStart(2, '0')));
    const corpo = criar('div');
    corpo.appendChild(criar('strong', '', x.title || ''));
    corpo.appendChild(criar('p', 'ajuda', x.action || ''));
    l.appendChild(corpo);
    c.appendChild(l);
  });
  alvo.appendChild(c);
}

function secPlano(alvo, a, v) {
  const p = a.brazilBlueprint;
  if (!p) return;

  const c = cartao('🌎', 'ouro', 'Plano Brasil · canal 0 inscritos',
    `como adaptar${a.originCountry ? ` de ${a.originCountry}` : ''} e superar o original do zero`);
  c.classList.add('cartao-ouro');
  c.id = 'secao-plano';

  const caixa = criar('div', 'caixa-nicho');
  caixa.appendChild(criar('p', 'rotulo-pequeno ouro', 'NICHOS QUE COMBINAM COM ESTE VIRAL'));
  const chips = criar('div', 'selos-titulo');
  for (const n of p.adaptableNiches || []) {
    const chip = criar('button', 'chip', n);
    chip.onclick = () => { campo.value = n; };
    chips.appendChild(chip);
  }
  caixa.appendChild(chips);

  const linha = criar('div', 'campo-linha');
  const campo = document.createElement('input');
  campo.type = 'text';
  campo.placeholder = 'Digite o seu nicho (ex.: finanças, fitness, culinária…)';
  campo.value = dossie.nicho || '';
  const btn = criar('button', 'botao-ouro', '✦ Refazer o plano para esse nicho');
  linha.append(campo, btn);
  caixa.appendChild(linha);
  c.appendChild(caixa);

  const corpo = criar('div');
  c.appendChild(corpo);
  pintarPlanoCorpo(corpo, p);

  btn.onclick = async () => {
    dossie.nicho = campo.value.trim();
    btn.disabled = true;
    corpo.innerHTML = '';
    corpo.appendChild(criar('p', 'ajuda', 'Reescrevendo o plano para esse nicho...'));
    const r = await api.planoPorNicho(v, dossie.nicho, dossie.autopsia, dossie.contexto);
    btn.disabled = false;
    corpo.innerHTML = '';
    if (!r.ok) { corpo.appendChild(criar('p', 'ajuda', r.mensagem)); return; }
    pintarPlanoCorpo(corpo, r.dados);
  };

  alvo.appendChild(c);
}

function pintarPlanoCorpo(corpo, p) {
  trecho(corpo, 'ADAPTAÇÃO CULTURAL', p.culturalBridge, 'ouro');

  if (p.howToMakeItBetter?.length) {
    corpo.appendChild(criar('p', 'rotulo-pequeno verde', 'COMO FAZER MELHOR QUE O ORIGINAL'));
    corpo.appendChild(pontos(p.howToMakeItBetter));
  }
  if (p.zeroSubTitleSuggestions?.length) {
    corpo.appendChild(criar('p', 'rotulo-pequeno agua', '3 TÍTULOS PRONTOS EM PT-BR, PARA 0 INSCRITOS'));
    corpo.appendChild(titulosProntos(p.zeroSubTitleSuggestions));
  }
  trecho(corpo, 'THUMBNAIL IDEAL, SEM ROSTO FAMOSO', p.zeroSubThumbnailConcept, 'agua');

  if (p.zeroSubFirst15Seconds) {
    corpo.appendChild(criar('p', 'rotulo-pequeno vermelho', 'ROTEIRO PRONTO: PRIMEIROS 15 SEGUNDOS'));
    corpo.appendChild(criar('blockquote', 'citacao roteiro', p.zeroSubFirst15Seconds));
  }
  trecho(corpo, 'ESTRATÉGIA DE LANÇAMENTO', p.zeroSubLaunchStrategy, 'verde');

  if (p.biggestMistakeToAvoid) {
    const al = criar('div', 'alerta');
    al.appendChild(criar('strong', '', '⚠ Erro nº 1 a evitar'));
    al.appendChild(criar('p', '', p.biggestMistakeToAvoid));
    corpo.appendChild(al);
  }
}

function secSaturacao(alvo, a) {
  if (!a.saturationAndAdaptation && !a.customNicheTip) return;
  const c = cartao('◈', 'verde', 'Adaptação e alerta de saturação');
  if (a.saturationAndAdaptation) c.appendChild(criar('p', 'texto-corrido', a.saturationAndAdaptation));
  if (a.customNicheTip) {
    const cx = criar('div', 'caixa-verde');
    cx.appendChild(criar('strong', '', 'Adaptação estratégica'));
    cx.appendChild(criar('p', '', a.customNicheTip));
    c.appendChild(cx);
  }
  alvo.appendChild(c);
}

const ANGULOS = [
  'Inversão (fazer o oposto)', 'Para iniciantes do zero', 'Versão barata',
  'O lado que ninguém mostra', 'Testando na prática', 'Em 60 segundos',
];

function secAngulo(alvo, v) {
  const c = cartao('⇄', 'agua', 'Mudar o ângulo · guia completo',
    'o passo a passo inteiro para recriar este viral por outro caminho');
  c.id = 'secao-angulo';

  const chips = criar('div', 'selos-titulo');
  for (const a of ANGULOS) {
    const chip = criar('button', 'chip', a);
    chip.onclick = () => {
      campo.value = a;
      $$('#secao-angulo .chip').forEach((x) => x.classList.remove('on'));
      chip.classList.add('on');
    };
    chips.appendChild(chip);
  }
  c.appendChild(chips);

  const linha = criar('div', 'campo-linha');
  const campo = document.createElement('input');
  campo.type = 'text';
  campo.placeholder = 'Ou escreva o seu: mostrar o lado oposto, foco em quem tem pouco dinheiro…';
  const btn = criar('button', 'botao-agua', '✦ Gerar o manual completo');
  linha.append(campo, btn);
  c.appendChild(linha);

  const saida = criar('div');
  c.appendChild(saida);

  btn.onclick = async () => {
    btn.disabled = true;
    saida.innerHTML = '';
    saida.appendChild(criar('p', 'ajuda', 'Escrevendo o manual inteiro... isso leva um tempo.'));
    const r = await api.manualDeAngulo(v, campo.value.trim(), dossie.contexto, dossie.autopsia, dossie.nicho);
    btn.disabled = false;
    saida.innerHTML = '';
    if (!r.ok) { saida.appendChild(criar('p', 'ajuda', r.mensagem)); return; }
    pintarManual(saida, r.dados);
  };

  alvo.appendChild(c);
}

function pintarManual(saida, d) {
  if (d.newAngleName) saida.appendChild(criar('h3', 'titulo-angulo', d.newAngleName));
  trecho(saida, 'O ÂNGULO DO ORIGINAL', d.originalAngle);
  if (d.whyNewAngleWins) saida.appendChild(criar('blockquote', 'citacao', d.whyNewAngleWins));

  const g = criar('div', 'grade-2');
  if (d.whatToKeep?.length) g.appendChild(bloco('O que MANTER', pontos(d.whatToKeep)));
  if (d.whatToChange?.length) g.appendChild(bloco('O que MUDAR', pontos(d.whatToChange)));
  saida.appendChild(g);

  if (d.titleOptions?.length) {
    saida.appendChild(criar('p', 'rotulo-pequeno agua', 'TÍTULOS PRONTOS, COM A LÓGICA DE CADA UM'));
    for (const t of d.titleOptions) {
      const l = criar('div', 'titulo-pronto');
      l.appendChild(criar('strong', '', t.title || ''));
      if (t.clickLogic) l.appendChild(criar('p', 'ajuda', t.clickLogic));
      const copiar = criar('button', 'botao-pequeno', 'Copiar');
      copiar.onclick = () => {
        navigator.clipboard.writeText(t.title || '');
        copiar.textContent = 'Copiado';
        setTimeout(() => { copiar.textContent = 'Copiar'; }, 1400);
      };
      l.appendChild(copiar);
      saida.appendChild(l);
    }
  }

  trecho(saida, 'A THUMBNAIL, DIRIGIDA', d.thumbnailMasterplan, 'agua');

  if (d.scriptBlocks?.length) {
    saida.appendChild(criar('p', 'rotulo-pequeno vermelho', 'O ROTEIRO, BLOCO A BLOCO'));
    for (const b of d.scriptBlocks) {
      const l = criar('div', 'bloco-roteiro');
      l.appendChild(criar('strong', '', b.phaseLabel || ''));
      if (b.goal) l.appendChild(criar('p', 'ajuda', 'Objetivo: ' + b.goal));
      if (b.scriptAndDirection) l.appendChild(criar('p', '', b.scriptAndDirection));
      if (b.retentionTrick) l.appendChild(criar('p', 'truque', '↳ ' + b.retentionTrick));
      saida.appendChild(l);
    }
  }

  trecho(saida, 'EDIÇÃO E RITMO', d.editingAndPacing);
  trecho(saida, 'A PROVOCAÇÃO PARA FALAR NO VÍDEO', d.commentPromptInVideo, 'ouro');
  if (d.pinnedCommentTemplate) {
    saida.appendChild(criar('p', 'rotulo-pequeno ouro', 'COMENTÁRIO PARA FIXAR, PRONTO'));
    saida.appendChild(criar('blockquote', 'citacao roteiro', d.pinnedCommentTemplate));
  }
  trecho(saida, 'PLANO DE PUBLICAÇÃO', d.publishingPlan, 'verde');

  const g2 = criar('div', 'grade-2');
  if (d.executionChecklist?.length) g2.appendChild(bloco('Antes de apertar Publicar', pontos(d.executionChecklist)));
  if (d.commonTraps?.length) g2.appendChild(bloco('As 3 armadilhas fatais', pontos(d.commonTraps)));
  saida.appendChild(g2);

  trecho(saida, 'O QUE OLHAR NO YOUTUBE STUDIO', d.metricsToWatch, 'vermelho');
}

function secSimulador(alvo, a, v) {
  const c = cartao('◧', 'vermelha', 'Simulador de feed e nota de clique',
    'teste seu título brigando com o viral real, antes de gravar');

  const campo = document.createElement('input');
  campo.type = 'text';
  campo.placeholder = 'Escreva o título que você pensou...';
  campo.value = a.brazilBlueprint?.zeroSubTitleSuggestions?.[0] || '';
  c.appendChild(campo);

  const previa = criar('div', 'previa-feed');
  previa.appendChild(criar('p', 'rotulo-pequeno', 'PRÉVIA NO FEED DO YOUTUBE'));

  const item = (marca, classe, titulo, sub) => {
    const l = criar('div', 'feed-item');
    const capa = criar('div', 'feed-capa');
    const img = document.createElement('img');
    img.src = v.thumb;
    img.alt = '';
    capa.append(img, criar('span', 'feed-marca ' + classe, marca));
    const txt = criar('div');
    const t = criar('strong', '', titulo);
    txt.append(t, criar('p', 'ajuda', sub));
    l.append(capa, txt);
    return { l, t };
  };

  const seu = item('VOCÊ', 'voce', campo.value || 'seu título aparece aqui', 'SEU CANAL • 0 inscritos');
  const ref = item('REF', 'ref', v.titulo, `${v.canal} • ${curto(v.views)} views`);
  previa.append(seu.l, ref.l);
  c.appendChild(previa);

  campo.addEventListener('input', () => {
    seu.t.textContent = campo.value || 'seu título aparece aqui';
  });

  const btn = criar('button', 'botao-vermelho', '◎ Avaliar meu título');
  c.appendChild(btn);
  const saida = criar('div');
  c.appendChild(saida);

  btn.onclick = async () => {
    const titulo = campo.value.trim();
    if (!titulo) return;
    btn.disabled = true;
    saida.innerHTML = '';
    saida.appendChild(criar('p', 'ajuda', 'Avaliando...'));

    const concorrentes = (dossie.concorrentes || []).map((x) => x.titulo);
    const r = await api.notaDeCtr(titulo, v, dossie.nicho || a.detectedNiche, concorrentes);
    btn.disabled = false;
    saida.innerHTML = '';
    if (!r.ok) { saida.appendChild(criar('p', 'ajuda', r.mensagem)); return; }
    const d = r.dados;

    const cab = criar('p', 'nota-grande', `${d.ctrScore}/100 • ${d.verdict || ''}`);
    cab.style.color = corDaNota(d.ctrScore);
    saida.appendChild(cab);
    saida.appendChild(barraNota('Curiosidade', d.curiosityScore, corDaNota(d.curiosityScore)));
    saida.appendChild(barraNota('Clareza em 1 segundo', d.clarityScore, corDaNota(d.clarityScore)));
    saida.appendChild(barraNota('Impacto emocional', d.emotionScore, corDaNota(d.emotionScore)));
    if (d.diagnosis) saida.appendChild(criar('p', 'texto-corrido', d.diagnosis));
    if (d.upgradedTitles?.length) {
      saida.appendChild(criar('p', 'rotulo-pequeno agua', '3 VERSÕES MAIS AGRESSIVAS'));
      saida.appendChild(titulosProntos(d.upgradedTitles));
    }
    if (!concorrentes.length) {
      saida.appendChild(criar('p', 'ajuda', 'Rode a investigação acima antes para a nota comparar com a concorrência brasileira de verdade.'));
    }
    saida.appendChild(criar('p', 'ajuda', 'A nota é leitura do modelo sobre o texto. O YouTube não publica CTR de canal alheio, então não existe número oficial para comparar.'));
  };

  alvo.appendChild(c);
}

const PERGUNTAS = [
  'Me dê mais 3 variações de ângulo para viralizar',
  'Como adapto isso para Shorts?',
  'Qual a melhor hora para publicar?',
  'Que erro eu cometeria tentando copiar?',
];

function secEstrategista(alvo, v) {
  const c = cartao('✦', 'agua', 'Pergunte ao estrategista',
    'ele já tem os números deste vídeo, o histórico do canal e os comentários na mão');

  const chips = criar('div', 'selos-titulo');
  for (const p of PERGUNTAS) {
    const chip = criar('button', 'chip', p);
    chip.onclick = () => { campo.value = p; };
    chips.appendChild(chip);
  }
  c.appendChild(chips);

  const linha = criar('div', 'campo-linha');
  const campo = document.createElement('input');
  campo.type = 'text';
  campo.placeholder = 'Ex.: crie 3 títulos nessa fórmula para o meu nicho...';
  const btn = criar('button', 'botao-agua', '➤');
  linha.append(campo, btn);
  c.appendChild(linha);

  const saida = criar('div');
  c.appendChild(saida);

  const perguntar = async () => {
    const q = campo.value.trim();
    if (!q) return;
    campo.value = '';
    btn.disabled = true;

    const bolha = criar('div', 'resposta');
    bolha.appendChild(criar('strong', '', q));
    bolha.appendChild(criar('p', 'ajuda', 'pensando...'));
    saida.prepend(bolha);

    const r = await api.estrategista(q, v, dossie.contexto, dossie.comentarios, dossie.autopsia, dossie.conversa);
    btn.disabled = false;
    bolha.innerHTML = '';
    bolha.appendChild(criar('strong', '', q));

    if (!r.ok) { bolha.appendChild(criar('p', 'ajuda', r.mensagem)); return; }
    const d = r.dados;
    if (d.resposta) bolha.appendChild(criar('p', 'texto-corrido', d.resposta));
    if (d.pontos?.length) bolha.appendChild(pontos(d.pontos));
    if (d.proximoPasso) bolha.appendChild(criar('p', 'rotulo-pequeno agua', 'PRÓXIMO PASSO: ' + d.proximoPasso));

    dossie.conversa.push({ deQuem: 'usuario', texto: q }, { deQuem: 'ia', texto: d.resposta || '' });
  };

  btn.onclick = perguntar;
  campo.addEventListener('keydown', (e) => { if (e.key === 'Enter') perguntar(); });
  alvo.appendChild(c);
}

function secTitulo(alvo, v, ctx) {
  const caixa = criar('div');
  alvo.appendChild(caixa);
  pintarTituloEm(caixa, v, ctx);
  const p = criar('div');
  alvo.appendChild(p);
  prepararParecidosEm(p, v);
}

// ============================================================ produzir ===
// Vídeo feito em código, na CPU: HyperFrames desenha os quadros num navegador
// e o ffmpeg fecha o arquivo. Nenhuma chamada paga, nenhuma GPU.

let prodProjetos = [];

function linhaDeEstado(ok, titulo, detalhe) {
  const l = criar('div', 'medido');
  l.appendChild(criar('span', ok ? 'rotulo-pequeno verde' : 'rotulo-pequeno vermelho', ok ? 'PRONTO' : 'FALTA'));
  l.appendChild(criar('strong', '', titulo));
  if (detalhe) l.appendChild(criar('span', 'ajuda', detalhe));
  return l;
}

async function pintarProducao() {
  const caixa = $('#prod-estado');
  const lista = $('#prod-lista');
  if (!caixa || !lista) return;

  caixa.innerHTML = '';
  caixa.appendChild(criar('p', 'ajuda', 'conferindo o que está disponível...'));

  const e = await api.prodEstado();
  caixa.innerHTML = '';
  caixa.appendChild(linhaDeEstado(e.cli, 'Motor de render (HyperFrames)', e.cli ? 'embutido no app' : 'não veio no pacote'));
  caixa.appendChild(linhaDeEstado(
    Boolean(e.navegador), 'Navegador para desenhar os quadros',
    e.navegador ? e.navegador.split('\\').pop() : 'instale o Chrome, ou use o Edge do Windows',
  ));
  caixa.appendChild(linhaDeEstado(Boolean(e.ffmpeg), 'ffmpeg', e.ffmpeg && e.ffmpeg !== 'ffmpeg' ? 'embutido no app' : 'do PATH da máquina'));

  if (!e.ok) {
    caixa.appendChild(criar('p', 'alerta', 'Falta alguma peça: dá para criar projeto, mas o render não vai rodar.'));
  }

  prodProjetos = e.projetos || [];
  lista.innerHTML = '';
  $('#prod-vazio').classList.toggle('oculto', prodProjetos.length > 0);
  $('#prod-resumo').textContent = prodProjetos.length
    ? `${prodProjetos.length} ${prodProjetos.length === 1 ? 'projeto' : 'projetos'} em ${e.pasta}`
    : '';

  for (const nome of prodProjetos) {
    const l = criar('div', 'medido');
    l.appendChild(criar('strong', '', nome));

    const conferir = criar('button', 'botao-agua', 'Conferir');
    const render = criar('button', 'botao-ouro', 'Renderizar');
    const abrir = criar('button', 'botao-verde', 'Abrir pasta');
    const pasta = `${e.pasta}\\${nome}`;

    conferir.onclick = async () => {
      conferir.disabled = true; conferir.textContent = 'conferindo...';
      const r = await api.prodConferir(pasta);
      conferir.disabled = false; conferir.textContent = 'Conferir';
      avisarNaTela(r.ok ? 'A composição passou na conferência.' : 'A conferência achou problemas. Veja o log.');
    };

    render.onclick = async () => {
      render.disabled = true; render.textContent = 'renderizando...';
      $('#prod-log').textContent = '';
      const r = await api.prodRender(pasta, {});
      render.disabled = false; render.textContent = 'Renderizar';
      avisarNaTela(r.ok
        ? `Pronto: ${(r.arquivos || []).join(', ') || 'saiu na pasta renders'}`
        : (r.mensagem || 'O render falhou.'));
      if (r.ok) api.prodAbrir(r.dirSaida);
    };

    abrir.onclick = () => api.prodAbrir(pasta);

    l.append(conferir, render, abrir);
    lista.appendChild(l);
  }
}

function avisarNaTela(texto) {
  const el = $('#prod-log');
  if (!el) return;
  el.classList.remove('oculto');
  el.appendChild(criar('span', 'marco', '>> ' + texto + '\n'));
  el.scrollTop = el.scrollHeight;
}

$('#prod-criar')?.addEventListener('click', async () => {
  const nome = prompt('Nome do projeto:');
  if (!nome) return;
  const vertical = confirm('Vertical (9:16, para Shorts)?\n\nOK = vertical · Cancelar = horizontal 16:9');
  $('#prod-log').textContent = '';
  const r = await api.prodNovo(nome, vertical ? 'vertical' : 'horizontal');
  avisarNaTela(r.ok ? `Projeto criado em ${r.pasta}` : (r.mensagem || 'Não deu para criar.'));
  if (r.ok) pintarProducao();
});

$('#prod-pasta')?.addEventListener('click', async () => {
  const e = await api.prodEstado();
  api.prodAbrir(e.pasta);
});

// ======================================================== cota do dia ====
// A chave do YouTube tem um teto por dia e zera à meia-noite do Pacífico.
// Mostrar o gasto evita a surpresa de a busca parar no meio.

function pintarCota(c) {
  const caixa = $('#cota-medidor');
  if (!caixa) return;
  if (!c || !c.teto) { caixa.classList.add('oculto'); return; }

  const usado = Math.min(1, (Number(c.gasto) || 0) / c.teto);
  const barra = $('#cota-barra');
  barra.style.width = (usado * 100).toFixed(1) + '%';
  barra.className = 'cota-barra' + (usado >= 0.85 ? ' alta' : usado >= 0.6 ? ' media' : '');

  const varias = (c.chaves || 1) > 1;
  $('#cota-texto').textContent = c.sobra > 0
    ? `cota hoje: ${fmt.format(c.gasto)} / ${fmt.format(c.teto)}`
      + (varias ? ` · chave ${c.emUso} de ${c.chaves}` : '')
    : 'cota do dia esgotada';
  caixa.title = c.sobra > 0
    ? `Ainda dá para gastar ${fmt.format(c.sobra)} hoje. ${fmt.format(c.reserva)} ficam reservados para análise de vídeo. `
      + (varias
        ? `São ${c.chaves} chaves de ${fmt.format(c.tetoPorChave)} cada: ${(c.porChave || []).map((x) => `…${x.fim}: ${fmt.format(x.gasto)}`).join(' · ')}. `
        : '')
      + 'Zera à meia-noite do Pacífico.'
    : 'O teto do dia acabou em todas as suas chaves. Ele volta à meia-noite no horário do Pacífico.';
  caixa.classList.remove('oculto');
  if ($('#chaves-youtube')) pintarOrdemDasChaves(c);
}

async function atualizarCota() {
  try { pintarCota(await api.cotaDoDia()); } catch { /* sem chave ainda */ }
}

/**
 * O kit de publicação: tudo que vai colado no Studio na hora de subir.
 * As tags trazem o contador porque o YouTube corta em 500 caracteres sem
 * avisar, e cada gancho traz o relógio porque 15 segundos é o que o público dá.
 */
function secKit(alvo, a, v) {
  const c = cartao('⬒', 'agua', 'Kit de publicação',
    'descrição, capítulos, tags, comentário fixado, ganchos e as legendas de partida');

  const linha = criar('div', 'campo-linha');
  const campo = document.createElement('input');
  campo.type = 'text';
  campo.placeholder = 'Canais usados ou mencionados: @canal1, @canal2 (opcional)';
  linha.appendChild(campo);
  const sugerir = criar('button', 'botao-pequeno', '+ Mencionar o canal da referência');
  sugerir.onclick = () => {
    const limpo = String(v.canal || '').normalize('NFD').replace(/[\u0300-\u036f]/g, '').replace(/[^A-Za-z0-9_.-]/g, '');
    if (!limpo) return;
    const atual = campo.value.trim();
    campo.value = atual ? `${atual}, @${limpo}` : `@${limpo}`;
  };
  linha.appendChild(sugerir);
  c.appendChild(linha);

  const btn = criar('button', 'botao-agua', 'Montar o kit');
  c.appendChild(btn);
  const saida = criar('div');
  c.appendChild(saida);

  btn.onclick = async () => {
    btn.disabled = true;
    btn.textContent = 'Montando...';
    saida.innerHTML = '';
    const r = await api.kitDePublicacao(v, {
      autopsia: a,
      canais: campo.value || '',
      titulo: a.brazilBlueprint?.zeroSubTitleSuggestions?.[0] || '',
      nicho: a.detectedNiche || dossie.nicho || '',
    });
    btn.disabled = false;
    btn.textContent = 'Montar o kit';
    if (!r.ok) { saida.appendChild(criar('p', 'ajuda', r.mensagem)); return; }
    pintarKit(saida, r.dados, v);
  };

  alvo.appendChild(c);
}

function caixaCopiavel(titulo, texto, { linhas = 6 } = {}) {
  const d = criar('div', 'bloco');
  const cab = criar('div', 'bloco-cabeca');
  cab.appendChild(criar('p', 'bloco-titulo', titulo));
  const copiar = criar('button', 'botao-pequeno', 'Copiar');
  copiar.onclick = async () => {
    await navigator.clipboard.writeText(texto);
    copiar.textContent = 'Copiado';
    setTimeout(() => { copiar.textContent = 'Copiar'; }, 1400);
  };
  cab.appendChild(copiar);
  d.appendChild(cab);
  const ta = document.createElement('textarea');
  ta.className = 'caixa-pronta';
  ta.rows = linhas;
  ta.readOnly = true;
  ta.value = texto;
  d.appendChild(ta);
  return d;
}

function kitEmTexto(k) {
  const l = [];
  l.push(`# KIT DE PUBLICAÇÃO — ${k.titulo}`, '');
  l.push('## Descrição pronta para o YouTube Studio', '', k.descricao, '');
  l.push('## Tags (campo Tags do Studio)', '', k.tagsLinha, '', `*${k.tagsCaracteres}/500 caracteres · ${k.tags.length} tags*`, '');
  if (k.capitulos.length) {
    l.push('## Capítulos', '');
    for (const c of k.capitulos) l.push(`- \`${c.tempo}\` ${c.titulo}`);
    l.push('');
  }
  if (k.comentarioFixado) l.push('## Comentário fixado', '', k.comentarioFixado, '');
  if (k.ganchos.length) {
    l.push('## 3 aberturas de 0 a 15 segundos', '');
    for (const g of k.ganchos) {
      l.push(`### ${g.estilo || 'Abertura'} — ${g.medida.palavras} palavras, ~${g.medida.segundos}s`);
      l.push(g.fala, `*${g.medida.recado}*`, '');
    }
  }
  if (k.loops.length) {
    l.push('## Tensões abertas ao longo do vídeo', '');
    for (const o of k.loops) l.push(`- \`${o.tempo}\` **${o.pergunta}** — resolve em: ${o.resolucao}`);
    l.push('');
  }
  if (k.ganchoDeTelaFinal) l.push('## Tela final', '', k.ganchoDeTelaFinal, '');
  if (k.proximoEpisodio) l.push('## Próximo episódio', '', k.proximoEpisodio, '');
  return l.join('\n');
}

function pintarKit(saida, k, v) {
  saida.innerHTML = '';

  saida.appendChild(caixaCopiavel('Descrição pronta para o Studio', k.descricao, { linhas: 9 }));
  if (k.mencoes.length) {
    saida.appendChild(criar('p', 'ajuda tenue',
      `Créditos montados com: ${k.mencoes.join(' ')} — nenhum @ foi inventado.`));
  }

  const tags = caixaCopiavel('Tags separadas por vírgula', k.tagsLinha, { linhas: 3 });
  const conta = criar('p', 'ajuda ' + (k.tagsCaracteres > 480 ? 'tenue' : 'tenue'),
    `${k.tagsCaracteres}/500 caracteres · ${k.tags.length} tags${k.tagsCortadas ? ` · ${k.tagsCortadas} ficaram de fora para caber` : ''}`);
  tags.appendChild(conta);
  saida.appendChild(tags);

  if (k.capitulos.length) {
    const cap = criar('div', 'bloco');
    cap.appendChild(criar('p', 'bloco-titulo', 'Capítulos'));
    const ul = criar('ul', 'lista-pontos');
    for (const c of k.capitulos) ul.appendChild(criar('li', '', `${c.tempo}  ${c.titulo}`));
    cap.appendChild(ul);
    saida.appendChild(cap);
  }

  if (k.comentarioFixado) saida.appendChild(caixaCopiavel('Comentário fixado', k.comentarioFixado, { linhas: 3 }));

  if (k.ganchos.length) {
    const g = criar('div', 'bloco');
    g.appendChild(criar('p', 'bloco-titulo', 'Três aberturas de 0 a 15 segundos'));
    for (const h of k.ganchos) {
      const cx = criar('div', 'gancho');
      const cab = criar('div', 'gancho-cabeca');
      cab.appendChild(criar('span', 'gancho-estilo', h.estilo || 'Abertura'));
      cab.appendChild(criar('span', 'gancho-relogio ' + (h.medida.cabe && !h.medida.comecoFraco ? 'certo' : 'torto'),
        `${h.medida.palavras} palavras · ~${String(h.medida.segundos).replace('.', ',')}s`));
      cx.appendChild(cab);
      cx.appendChild(criar('p', '', h.fala));
      cx.appendChild(criar('p', 'ajuda tenue', h.medida.recado));
      const copiar = criar('button', 'botao-pequeno', 'Copiar');
      copiar.onclick = async () => {
        await navigator.clipboard.writeText(h.fala);
        copiar.textContent = 'Copiado';
        setTimeout(() => { copiar.textContent = 'Copiar'; }, 1400);
      };
      cx.appendChild(copiar);
      g.appendChild(cx);
    }
    saida.appendChild(g);
  }

  if (k.loops.length) {
    const o = criar('div', 'bloco');
    o.appendChild(criar('p', 'bloco-titulo', 'Tensões abertas, para ninguém fechar o vídeo'));
    for (const l of k.loops) {
      const li = criar('div', 'loop');
      li.appendChild(criar('span', 'loop-tempo', l.tempo || '—'));
      const t = criar('div');
      t.appendChild(criar('p', '', l.pergunta));
      if (l.resolucao) t.appendChild(criar('p', 'ajuda tenue', 'resolve em: ' + l.resolucao));
      li.appendChild(t);
      o.appendChild(li);
    }
    saida.appendChild(o);
  }

  const g2 = criar('div', 'grade-2');
  if (k.ganchoDeTelaFinal) g2.appendChild(bloco('Tela final', criar('p', 'ajuda', k.ganchoDeTelaFinal)));
  if (k.proximoEpisodio) g2.appendChild(bloco('Próximo episódio', criar('p', 'ajuda', k.proximoEpisodio)));
  if (g2.children.length) saida.appendChild(g2);

  const acoes = criar('div', 'acoes');
  const md = criar('button', 'botao-pequeno', 'Exportar kit .md');
  md.onclick = async () => {
    const r = await api.exportarMd(`KIT_PUBLICACAO_${k.titulo}`, kitEmTexto(k));
    md.textContent = r.ok ? 'Salvo em Documentos' : 'Não deu para salvar';
    if (r.ok) md.onclick = () => api.abrirPasta(r.pasta);
  };
  const srt = criar('button', 'botao-pequeno', 'Baixar legendas .srt');
  srt.onclick = async () => {
    const r = await api.exportarMd(`LEGENDAS_${k.titulo}`, k.srt, 'srt');
    srt.textContent = r.ok ? 'Salvo em Documentos' : 'Não deu para salvar';
    if (r.ok) srt.onclick = () => api.abrirPasta(r.pasta);
  };
  acoes.append(md, srt);
  if (k.__ia?.provedor) acoes.appendChild(criar('span', 'ajuda tenue', `leitura de ${k.__ia.provedor}`));
  saida.appendChild(acoes);
}

/**
 * O estúdio de capas: monta o pedido em inglês a partir da autópsia e tenta
 * gerar a imagem no Gemini. Se o Gemini recusar — e ele recusa em conta sem
 * plano de imagem — o pedido continua ali para copiar e usar onde quiser.
 */
function secEstudioDeCapa(alvo, a, v) {
  const c = cartao('▣', 'ouro', 'Estúdio de capas',
    'a capa nova, desenhada para ganhar da capa do viral no feed');

  const linha1 = criar('div', 'campo-linha');
  const texto = document.createElement('input');
  texto.type = 'text';
  texto.placeholder = 'Texto da capa, até 4 palavras (deixe vazio para capa sem texto)';
  texto.value = a.brazilBlueprint?.zeroSubThumbnailConcept ? '' : '';
  linha1.appendChild(texto);
  c.appendChild(linha1);

  const linha2 = criar('div', 'campo-linha');
  const quem = document.createElement('input');
  quem.type = 'text';
  quem.placeholder = 'Personagem fixo do canal (opcional)';
  quem.value = estado.prefs?.identidade?.personagens || '';
  linha2.appendChild(quem);
  c.appendChild(linha2);

  const escolha = criar('label', 'solta-imagem');
  const arq = document.createElement('input');
  arq.type = 'file';
  arq.accept = 'image/*';
  arq.hidden = true;
  const previa = document.createElement('img');
  previa.className = 'oculto';
  const rotulo = criar('span', '', 'Foto do personagem, para manter o mesmo rosto (opcional)');
  escolha.append(arq, previa, rotulo);
  c.appendChild(escolha);

  let foto = null;
  arq.addEventListener('change', async () => {
    const f = arq.files?.[0];
    if (!f) return;
    const lido = await lerImagem(f);
    foto = lido.imagem;
    previa.src = lido.url;
    previa.classList.remove('oculto');
    rotulo.textContent = lido.arquivo.nome;
  });

  const acoes = criar('div', 'acoes');
  const gerarBtn = criar('button', 'botao-vermelho', '▣ Desenhar a capa');
  const soPedido = criar('button', 'botao-secundario', 'Só montar o pedido');
  acoes.append(gerarBtn, soPedido);
  c.appendChild(acoes);

  const saida = criar('div');
  c.appendChild(saida);

  const rodar = async (gerar) => {
    gerarBtn.disabled = true; soPedido.disabled = true;
    const antes = gerarBtn.textContent;
    if (gerar) gerarBtn.textContent = 'Desenhando...';
    saida.innerHTML = '';

    const r = await api.estudioDeCapa({
      video: v,
      autopsia: a,
      titulo: texto.value.trim(),
      personagem: quem.value.trim(),
      angulo: a.newAngleName || '',
      foto,
      gerar,
    });

    gerarBtn.disabled = false; soPedido.disabled = false;
    gerarBtn.textContent = antes;

    if (!r.ok) { saida.appendChild(criar('p', 'ajuda', r.mensagem)); return; }

    if (r.imagem) {
      const img = document.createElement('img');
      img.className = 'capa-gerada';
      img.src = r.imagem;
      saida.appendChild(img);
      const pe = criar('div', 'acoes');
      if (r.caminho) {
        const abrir = criar('button', 'botao-pequeno', 'Abrir a pasta');
        abrir.onclick = () => api.abrirPasta(r.pasta);
        pe.appendChild(abrir);
        pe.appendChild(criar('span', 'ajuda tenue', `salva em ${r.caminho.split(/[\\/]/).pop()}`));
      }
      if (r.modelo) pe.appendChild(criar('span', 'ajuda tenue', r.modelo));
      saida.appendChild(pe);
    } else if (r.recusa) {
      saida.appendChild(criar('p', 'ajuda', r.recusa));
    }

    saida.appendChild(caixaCopiavel('O pedido, em inglês, pronto para colar', r.pedido, { linhas: 8 }));
  };

  gerarBtn.onclick = () => rodar(true);
  soPedido.onclick = () => rodar(false);

  alvo.appendChild(c);
}

/**
 * A última conferência antes de gravar: o plano do seu vídeo medido contra o
 * viral aberto. Campo em branco derruba a nota de propósito — sem título, sem
 * gancho ou sem ângulo próprio, o vídeo nasce perdendo mesmo.
 */
function secAntesDePublicar(alvo, a, v) {
  const c = cartao('✓', 'verde', 'Antes de publicar',
    'a nota do SEU vídeo, não a do viral que você estudou');

  const campos = {};
  const porCampo = (id, rotulo, dica, valor = '') => {
    const l = criar('label', 'campo');
    l.appendChild(criar('span', '', rotulo));
    const el = document.createElement('input');
    el.type = 'text';
    el.placeholder = dica;
    el.value = valor;
    l.appendChild(el);
    campos[id] = el;
    return l;
  };

  const g = criar('div', 'grade-2');
  g.appendChild(porCampo('titulo', 'Meu título', 'o título que vai no vídeo',
    a.brazilBlueprint?.zeroSubTitleSuggestions?.[0] || ''));
  g.appendChild(porCampo('duracao', 'Duração planejada', 'ex.: 8 min'));
  c.appendChild(g);
  c.appendChild(porCampo('mudei', 'O que eu mudei', 'o ângulo que é seu, e não do original',
    a.newAngleName || ''));
  c.appendChild(porCampo('gancho', 'Meu gancho dos 15 primeiros segundos', 'a primeira frase, como vai ser falada'));
  c.appendChild(porCampo('capa', 'Minha capa', 'o que aparece nela, em uma linha'));

  const btn = criar('button', 'botao-vermelho', '✓ Conferir antes de gravar');
  c.appendChild(btn);
  const saida = criar('div');
  c.appendChild(saida);

  btn.onclick = async () => {
    btn.disabled = true;
    btn.textContent = 'Conferindo...';
    saida.innerHTML = '';
    const r = await api.auditarAntesDePublicar(v, a, dossie.intel, {
      titulo: campos.titulo.value.trim(),
      mudei: campos.mudei.value.trim(),
      gancho: campos.gancho.value.trim(),
      capa: campos.capa.value.trim(),
      duracao: campos.duracao.value.trim(),
    });
    btn.disabled = false;
    btn.textContent = '✓ Conferir antes de gravar';
    if (!r.ok) { saida.appendChild(criar('p', 'ajuda', r.mensagem)); return; }
    pintarAntesDePublicar(saida, r.dados);
  };

  alvo.appendChild(c);
}

function prePublicacaoEmTexto(d) {
  const l = [];
  l.push('# AUDITORIA ANTES DE PUBLICAR', '');
  l.push(`**${d.semaforo.rotulo}** — chance estimada ${d.chance}% (${d.veredito})`, '', d.semaforo.recado, '');
  if (d.resumo) l.push(d.resumo, '');
  l.push('## As quatro notas', '');
  l.push(`- Diferenciação em relação ao original: ${d.diferenciacao}/100`);
  l.push(`- Força de clique (título + capa): ${d.clique}/100`);
  l.push(`- Gancho dos 15 primeiros segundos: ${d.retencao}/100`);
  l.push(`- Momento de mercado: ${d.mercado}/100`, '');
  if (d.acertos.length) { l.push('## O que já está resolvido', ''); for (const x of d.acertos) l.push(`- ${x}`); l.push(''); }
  if (d.correcoes.length) {
    l.push('## O que corrigir antes de gravar', '');
    for (const c of d.correcoes) {
      l.push(`### ${c.gravidade} · ${c.area}`);
      if (c.problema) l.push(`- **Problema:** ${c.problema}`);
      if (c.comoArrumar) l.push(`- **Como resolver:** ${c.comoArrumar}`);
      if (c.ganho) l.push(`- **Ganho estimado:** ${c.ganho}`);
      l.push('');
    }
  }
  if (d.tituloMelhor) l.push('## Título mais forte', '', d.tituloMelhor, '');
  if (d.ganchoMelhor) l.push('## Abertura pronta', '', d.ganchoMelhor, '',
    `*${d.medidaDoGancho.palavras} palavras, cerca de ${String(d.medidaDoGancho.segundos).replace('.', ',')}s — ${d.medidaDoGancho.recado}*`, '');
  if (d.checklist.length) { l.push('## Antes de publicar', ''); for (const x of d.checklist) l.push(`- [ ] ${x}`); }
  return l.join('\n');
}

function pintarAntesDePublicar(saida, d) {
  saida.innerHTML = '';

  const sem = criar('div', 'semaforo ' + d.semaforo.cor);
  sem.appendChild(criar('strong', '', d.semaforo.rotulo));
  sem.appendChild(criar('span', '', d.semaforo.recado));
  saida.appendChild(sem);

  const topo = criar('div', 'indice-topo');
  topo.appendChild(medidor(d.chance));
  const lado = criar('div');
  lado.appendChild(criar('p', 'rotulo-pequeno', 'CHANCE DO SEU VÍDEO'));
  lado.appendChild(criar('h2', 'indice-rotulo', d.veredito));
  topo.appendChild(lado);
  saida.appendChild(topo);

  if (d.resumo) saida.appendChild(criar('p', 'veredito-caixa', d.resumo));

  const notas = criar('div', 'bloco');
  notas.appendChild(criar('p', 'bloco-titulo', 'As quatro notas'));
  notas.appendChild(barrinha('Diferenciação em relação ao original', d.diferenciacao));
  notas.appendChild(barrinha('Força de clique: título e capa', d.clique));
  notas.appendChild(barrinha('Gancho dos 15 primeiros segundos', d.retencao));
  notas.appendChild(barrinha('Momento de mercado', d.mercado));
  saida.appendChild(notas);

  if (d.acertos.length) saida.appendChild(bloco('O que já está resolvido', pontos(d.acertos)));

  if (d.correcoes.length) {
    const cx = criar('div', 'bloco');
    cx.appendChild(criar('p', 'bloco-titulo', 'O que corrigir antes de gravar'));
    for (const c of d.correcoes) {
      const li = criar('div', 'erro-canal');
      const cab = criar('div', 'gancho-cabeca');
      cab.appendChild(criar('span', 'gancho-estilo', c.area));
      cab.appendChild(criar('span', 'grave ' + (CORES_DE_GRAVIDADE[c.gravidade] || 'media'), c.gravidade));
      li.appendChild(cab);
      if (c.problema) li.appendChild(criar('p', '', c.problema));
      if (c.comoArrumar) li.appendChild(criar('p', 'ajuda', '→ ' + c.comoArrumar));
      if (c.ganho) li.appendChild(criar('p', 'ajuda tenue', c.ganho));
      cx.appendChild(li);
    }
    saida.appendChild(cx);
  }

  if (d.tituloMelhor) saida.appendChild(caixaCopiavel('Título mais forte', d.tituloMelhor, { linhas: 2 }));
  if (d.ganchoMelhor) {
    const g = caixaCopiavel('Abertura pronta', d.ganchoMelhor, { linhas: 4 });
    g.appendChild(criar('p', 'ajuda tenue',
      `${d.medidaDoGancho.palavras} palavras · cerca de ${String(d.medidaDoGancho.segundos).replace('.', ',')}s · ${d.medidaDoGancho.recado}`));
    saida.appendChild(g);
  }
  if (d.checklist.length) saida.appendChild(bloco('Antes de publicar', pontos(d.checklist)));

  const acoes = criar('div', 'acoes');
  const md = criar('button', 'botao-pequeno', 'Exportar .md');
  md.onclick = async () => {
    const r = await api.exportarMd('AUDITORIA_ANTES_DE_PUBLICAR', prePublicacaoEmTexto(d));
    md.textContent = r.ok ? 'Salvo em Documentos' : 'Não deu para salvar';
    if (r.ok) md.onclick = () => api.abrirPasta(r.pasta);
  };
  acoes.appendChild(md);
  if (d.__ia?.provedor) acoes.appendChild(criar('span', 'ajuda tenue', `leitura de ${d.__ia.provedor}`));
  saida.appendChild(acoes);
}

// ============================ painel do nicho, só o que foi contado =====
// Tudo aqui é contagem sobre os vídeos que já estão no feed. Zero cota, zero
// IA. Cada linha diz quantos vídeos sustentam ela, porque "72%" de 4 vídeos
// não é 72% de nada.

const HORA = (h) => String(h).padStart(2, '0') + 'h';

/** "0,8 dias" nao e frase. Abaixo de um dia, a conta vai em horas. */
function deQuantoEmQuanto(dias) {
  const d = Number(dias);
  if (!Number.isFinite(d)) return '—';
  if (d >= 1) return `${String(Math.round(d * 10) / 10).replace('.', ',')} dias`;
  const horas = Math.round(d * 24);
  if (horas >= 1) return `${horas} h`;
  return 'várias por dia';
}

function linhaContada(rotulo, valor, apoio) {
  const l = criar('div', 'contado');
  l.appendChild(criar('span', 'contado-rotulo', rotulo));
  const d = criar('span', '');
  d.appendChild(criar('strong', 'contado-valor', valor));
  if (apoio) d.appendChild(criar('span', 'contado-apoio', apoio));
  l.appendChild(d);
  return l;
}

function painelEmTexto(p) {
  const l = [];
  l.push(`# PAINEL DO NICHO — só o que foi contado`, '');
  l.push(`Base: ${p.lidos} vídeos de ${p.canais} canais. "Os que estouraram" são os ${p.noTopo} melhores (${p.alvo}% do topo).`, '');
  l.push('> Isto descreve quem já ganhou. É amostra enviesada: ninguém conta os vídeos que ninguém viu. Serve para estreitar escolha, não para prometer resultado.', '');

  l.push('## Estouro', '');
  l.push(`- ${p.estouro.foraDaBolhaPct}% dos vídeos passaram de 10x os inscritos do próprio canal`);
  if (p.estouro.comBaseDeCanal >= 5) {
    l.push(`- ${p.estouro.bateramOCanalPct}% bateram 3x a mediana do próprio canal (${p.estouro.comBaseDeCanal} vídeos tinham base para comparar)`);
  }
  l.push(`- Multiplicador mediano: ${p.estouro.multiplicadorDoTopo}x no topo, ${p.estouro.multiplicadorGeral}x no geral`, '');

  if (p.duracoes.length) {
    l.push('## A duração que paga', '');
    l.push('| faixa | vídeos | no topo | concentração | multiplicador mediano |');
    l.push('|---|---|---|---|---|');
    for (const d of p.duracoes) {
      l.push(`| ${d.rotulo} | ${d.n} | ${d.noTopo} | ${d.concentracao}% | ${d.multiplicador != null ? d.multiplicador + 'x' : '—'} |`);
    }
    l.push('');
    l.push('*Concentração = de cada 100 vídeos dessa duração, quantos estão entre os que estouraram.*');
    l.push('');
  }

  if (p.horarios.base >= 5) {
    l.push('## Quando os que estouraram foram publicados (Brasília)', '');
    l.push(`- Dias: ${p.horarios.dias.map((d) => `${d.dia} (${d.n})`).join(', ')}`);
    l.push(`- Horas: ${p.horarios.horas.map((h) => `${HORA(h.hora)} (${h.n})`).join(', ')}`);
    l.push(`- Base: ${p.horarios.base} vídeos com data`, '');
  }

  if (p.titulos.topo) {
    const t = p.titulos.topo; const r = p.titulos.resto;
    l.push('## A forma do título, contada', '');
    l.push('| | os que estouraram | o resto |');
    l.push('|---|---|---|');
    l.push(`| caracteres (mediana) | ${t.caracteres} | ${r ? r.caracteres : '—'} |`);
    l.push(`| palavras (mediana) | ${t.palavras} | ${r ? r.palavras : '—'} |`);
    l.push(`| começa com número | ${t.comecaComNumero}% | ${r ? r.comecaComNumero + '%' : '—'} |`);
    l.push(`| tem pergunta | ${t.pergunta}% | ${r ? r.pergunta + '%' : '—'} |`);
    l.push(`| tem palavra em CAIXA ALTA | ${t.caixaAlta}% | ${r ? r.caixaAlta + '%' : '—'} |`);
    l.push(`| tem dois-pontos ou travessão | ${t.doisPontos}% | ${r ? r.doisPontos + '%' : '—'} |`, '');
  }

  if (p.palavras.length) l.push('## Palavras que mais se repetem no topo', '', p.palavras.map((x) => `${x.termo} (${x.n})`).join(' · '), '');
  if (p.duplas.length) l.push('## Duplas de palavras', '', p.duplas.map((x) => `${x.termo} (${x.n})`).join(' · '), '');

  if (p.tags && p.tags.lista.length) {
    l.push('## Tags', '');
    l.push(`${p.tags.comTagPct}% dos vídeos têm alguma tag.`, '');
    l.push('| tag | nos que estouraram | no resto | diferença |');
    l.push('|---|---|---|---|');
    for (const t of p.tags.lista) l.push(`| ${t.termo} | ${t.noTopo}% | ${t.noResto}% | ${t.diferenca > 0 ? '+' : ''}${t.diferenca} |`);
    l.push('');
  }

  if (p.legenda || p.descricao) {
    l.push('## Legenda e descrição', '');
    if (p.legenda) l.push(`- Legenda ligada: ${p.legenda.topo}% no topo, ${p.legenda.resto}% no resto`);
    if (p.descricao) {
      l.push(`- Descrição com capítulos: ${p.descricao.comCapitulos}% no topo, ${p.descricao.comCapitulosResto}% no resto`);
      l.push(`- Tamanho mediano da descrição no topo: ${p.descricao.caracteres} caracteres`);
      l.push(`- Descrição vazia ou quase (menos de 40 caracteres) no topo: ${p.descricao.vazias}%`);
    }
    l.push('');
  }

  if (p.canal && (p.canal.videosPorMes != null || p.canal.idadeEmMeses != null || p.canal.diasEntrePosts != null)) {
    l.push('## Os canais que estouraram', '');
    if (p.canal.diasEntrePosts != null) {
      l.push(`- Postam a cada ${deQuantoEmQuanto(p.canal.diasEntrePosts)} (medido nos uploads de ${p.canal.canaisComRitmo} canais)`);
    }
    if (p.canal.videosPorMes != null) l.push(`- Publicam ${p.canal.videosPorMes} vídeos por mês, em média de vida inteira`);
    if (p.canal.idadeEmMeses != null) l.push(`- Têm ${p.canal.idadeEmMeses} meses de canal (mediana de ${p.canal.amostra} canais)`);
    l.push('');
  }

  l.push('## Engajamento', '');
  l.push(`- Mediana do nicho: ${String(p.engajamento.nicho).replace('.', ',')}%`);
  l.push(`- Mediana dos que estouraram: ${String(p.engajamento.topo).replace('.', ',')}%`);
  return l.join('\n');
}

function pintarPainel(caixa, p) {
  caixa.innerHTML = '';
  caixa.classList.remove('oculto');

  caixa.appendChild(criar('h3', '', 'Painel do nicho'));
  caixa.appendChild(criar('p', 'ajuda',
    `Contado sobre ${p.lidos} vídeos de ${p.canais} canais que já estão no seu feed. `
    + `"Os que estouraram" são os ${p.noTopo} melhores. Nada aqui passou por IA e nada custou cota.`));

  // --- estouro ---
  const e = criar('div', 'bloco');
  e.appendChild(criar('p', 'bloco-titulo', 'Quanto é preciso estourar aqui'));
  e.appendChild(linhaContada('Passaram de 10x os próprios inscritos',
    p.estouro.foraDaBolhaPct + '%', `${p.estouro.foraDaBolha} de ${p.lidos}`));
  if (p.estouro.comBaseDeCanal >= 5) {
    e.appendChild(linhaContada('Bateram 3x a mediana do próprio canal',
      p.estouro.bateramOCanalPct + '%',
      p.estouro.comAcervo
        ? `${p.estouro.bateramOCanal} de ${p.estouro.comBaseDeCanal} · ${p.estouro.comAcervo} com os 50 últimos uploads do canal lidos`
        : `${p.estouro.bateramOCanal} de ${p.estouro.comBaseDeCanal} com base`));
  }
  e.appendChild(linhaContada('Multiplicador mediano do topo',
    p.estouro.multiplicadorDoTopo + 'x', `geral: ${p.estouro.multiplicadorGeral}x`));
  caixa.appendChild(e);

  // --- duracao ---
  if (p.duracoes.length) {
    const d = criar('div', 'bloco');
    d.appendChild(criar('p', 'bloco-titulo', 'A duração que paga'));
    const tab = criar('table', 'tabela');
    const cab = criar('tr', '');
    for (const t of ['faixa', 'vídeos', 'no topo', 'concentração', 'multiplicador']) cab.appendChild(criar('th', '', t));
    tab.appendChild(cab);
    for (const f of p.duracoes) {
      const tr = criar('tr', f === p.duracoes[0] ? 'melhor' : '');
      tr.appendChild(criar('td', '', f.rotulo));
      tr.appendChild(criar('td', '', String(f.n)));
      tr.appendChild(criar('td', '', String(f.noTopo)));
      tr.appendChild(criar('td', '', f.concentracao + '%'));
      tr.appendChild(criar('td', '', f.multiplicador != null ? f.multiplicador + 'x' : '—'));
      tab.appendChild(tr);
    }
    d.appendChild(tab);
    d.appendChild(criar('p', 'ajuda tenue',
      'Concentração = de cada 100 vídeos dessa duração, quantos estão entre os que estouraram. '
      + 'Faixa com menos de 3 vídeos não entra: não dá para contar nada com isso.'));
    caixa.appendChild(d);
  }

  // --- horario medido ---
  if (p.horarios.base >= 5) {
    const h = criar('div', 'bloco');
    h.appendChild(criar('p', 'bloco-titulo', 'Quando os que estouraram subiram (Brasília)'));
    const chips = criar('div', 'cortes-base');
    for (const d of p.horarios.dias) chips.appendChild(criar('span', 'selo engaj', `${d.dia} · ${d.n}`));
    for (const x of p.horarios.horas) chips.appendChild(criar('span', 'selo fraco', `${HORA(x.hora)} · ${x.n}`));
    h.appendChild(chips);
    h.appendChild(criar('p', 'ajuda tenue',
      `${p.horarios.base} vídeos com data. Isso é quando quem ganhou publicou — não é prova de que a hora fez ganhar.`));
    caixa.appendChild(h);
  }

  // --- titulo ---
  if (p.titulos.topo) {
    const t = p.titulos.topo; const r = p.titulos.resto;
    const b = criar('div', 'bloco');
    b.appendChild(criar('p', 'bloco-titulo', 'A forma do título, contada'));
    const tab = criar('table', 'tabela');
    const cab = criar('tr', '');
    for (const x of ['', 'quem estourou', 'o resto']) cab.appendChild(criar('th', '', x));
    tab.appendChild(cab);
    const linha = (rot, a, c) => {
      const tr = criar('tr', '');
      tr.appendChild(criar('td', '', rot));
      tr.appendChild(criar('td', '', a));
      tr.appendChild(criar('td', '', c));
      tab.appendChild(tr);
    };
    linha('caracteres', String(t.caracteres), r ? String(r.caracteres) : '—');
    linha('palavras', String(t.palavras), r ? String(r.palavras) : '—');
    linha('começa com número', t.comecaComNumero + '%', r ? r.comecaComNumero + '%' : '—');
    linha('tem pergunta', t.pergunta + '%', r ? r.pergunta + '%' : '—');
    linha('CAIXA ALTA', t.caixaAlta + '%', r ? r.caixaAlta + '%' : '—');
    linha('dois-pontos ou travessão', t.doisPontos + '%', r ? r.doisPontos + '%' : '—');
    b.appendChild(tab);
    caixa.appendChild(b);
  }

  if (p.palavras.length) {
    const b = criar('div', 'bloco');
    b.appendChild(criar('p', 'bloco-titulo', 'As palavras que se repetem no topo'));
    const chips = criar('div', 'cortes-base');
    for (const x of p.palavras) chips.appendChild(criar('span', 'selo fraco', `${x.termo} · ${x.n}`));
    b.appendChild(chips);
    if (p.duplas.length) {
      b.appendChild(criar('p', 'rotulo-pequeno', 'DUPLAS'));
      const d2 = criar('div', 'cortes-base');
      for (const x of p.duplas) d2.appendChild(criar('span', 'selo engaj', `${x.termo} · ${x.n}`));
      b.appendChild(d2);
    }
    caixa.appendChild(b);
  }

  if (p.tags && p.tags.lista.length) {
    const b = criar('div', 'bloco');
    b.appendChild(criar('p', 'bloco-titulo', 'Tags que aparecem mais em quem estourou'));
    const tab = criar('table', 'tabela');
    const cab = criar('tr', '');
    for (const x of ['tag', 'no topo', 'no resto', 'diferença']) cab.appendChild(criar('th', '', x));
    tab.appendChild(cab);
    for (const t of p.tags.lista) {
      const tr = criar('tr', t.diferenca >= 15 ? 'melhor' : '');
      tr.appendChild(criar('td', '', t.termo));
      tr.appendChild(criar('td', '', t.noTopo + '%'));
      tr.appendChild(criar('td', '', t.noResto + '%'));
      tr.appendChild(criar('td', '', (t.diferenca > 0 ? '+' : '') + t.diferenca));
      tab.appendChild(tr);
    }
    b.appendChild(tab);
    b.appendChild(criar('p', 'ajuda tenue', `${p.tags.comTagPct}% dos vídeos do feed têm alguma tag.`));
    caixa.appendChild(b);
  }

  const g = criar('div', 'bloco');
  g.appendChild(criar('p', 'bloco-titulo', 'Legenda, descrição e canal'));
  if (p.legenda) {
    g.appendChild(linhaContada('Legenda ligada', p.legenda.topo + '%', `no resto: ${p.legenda.resto}%`));
  }
  if (p.descricao) {
    g.appendChild(linhaContada('Descrição com capítulos', p.descricao.comCapitulos + '%', `no resto: ${p.descricao.comCapitulosResto}%`));
    g.appendChild(linhaContada('Tamanho da descrição', p.descricao.caracteres + ' caracteres', 'mediana no topo'));
    g.appendChild(linhaContada('Descrição vazia no topo', p.descricao.vazias + '%', 'menos de 40 caracteres'));
  }
  if (p.canal?.diasEntrePosts != null) {
    g.appendChild(linhaContada('Postam a cada',
      deQuantoEmQuanto(p.canal.diasEntrePosts),
      `medido nos uploads de ${p.canal.canaisComRitmo} canais do topo`));
  }
  if (p.canal?.videosPorMes != null) {
    g.appendChild(linhaContada('Ritmo dos canais do topo', p.canal.videosPorMes + ' vídeos/mês', 'média de vida inteira'));
  }
  if (p.canal?.idadeEmMeses != null) {
    g.appendChild(linhaContada('Idade dos canais do topo', p.canal.idadeEmMeses + ' meses', `${p.canal.amostra} canais`));
  }
  g.appendChild(linhaContada('Engajamento mediano', String(p.engajamento.topo).replace('.', ',') + '%',
    `nicho inteiro: ${String(p.engajamento.nicho).replace('.', ',')}%`));
  caixa.appendChild(g);

  const faltando = Object.entries(p.temCampo || {}).filter(([, tem]) => !tem).map(([k]) => k);
  if (faltando.length) {
    caixa.appendChild(criar('p', 'aviso',
      `Este feed foi guardado antes de o app passar a contar ${faltando.join(', ')}. `
      + 'Clique em Recarregar no feed para a próxima busca já trazer isso — não custa cota a mais.'));
  }

  caixa.appendChild(criar('p', 'ajuda tenue',
    'Tudo acima descreve quem já ganhou, e por isso é amostra enviesada: os vídeos que ninguém viu não entram em lista nenhuma. '
    + 'Serve para estreitar escolha, não para prometer resultado.'));

  const acoes = criar('div', 'acoes');
  const md = criar('button', 'botao-pequeno', 'Exportar .md');
  md.onclick = async () => {
    const r = await api.exportarMd(`PAINEL_NICHO_${p.nome || 'feed'}`, painelEmTexto(p));
    md.textContent = r.ok ? 'Salvo em Documentos' : 'Não deu para salvar';
    if (r.ok) md.onclick = () => api.abrirPasta(r.pasta);
  };
  acoes.appendChild(md);
  caixa.appendChild(acoes);
}

$('#card-painel').addEventListener('click', async () => {
  const caixa = $('#caixa-painel');
  caixa.innerHTML = '';
  caixa.classList.remove('oculto');

  if (!estado.itens.length) {
    caixa.appendChild(criar('p', 'ajuda', 'Carregue o feed primeiro: o painel conta o que já está na tela.'));
    return;
  }
  caixa.appendChild(criar('p', 'ajuda', 'contando...'));

  const doNicho = (estado.ambiente?.nichos || []).find((x) => x.id === estado.prefs?.nicho)?.nome || '';
  const r = await api.painelDoNicho(estado.itens, doNicho);
  if (!r.ok) { caixa.innerHTML = ''; caixa.appendChild(criar('p', 'ajuda', r.mensagem)); return; }
  if (!r.dados.ok) { caixa.innerHTML = ''; caixa.appendChild(criar('p', 'ajuda', r.dados.mensagem)); return; }

  estado.painel = r.dados;
  pintarPainel(caixa, r.dados);
});

// ====================================== auditor do meu próprio vídeo ====
// O semáforo manda: verde é para postar, âmbar é ajuste no editor, vermelho é
// o único caso em que vale falar de regravar. Tudo o que está em "medido" veio
// do ffprobe; o resto é leitura da IA sobre os 12 quadros.

let videoEscolhido = null;

function fichaDoVideo(m) {
  const d = criar('div', 'cortes-base');
  d.appendChild(criar('span', 'selo fraco', m.duracao));
  d.appendChild(criar('span', 'selo fraco', `${m.largura}x${m.altura}`));
  d.appendChild(criar('span', 'selo ' + (m.formato.startsWith('16:9') ? 'engaj' : 'fraco'), m.formato));
  d.appendChild(criar('span', 'selo fraco', m.codec + (m.fps ? ` · ${String(m.fps).replace('.', ',')} fps` : '')));
  d.appendChild(criar('span', 'selo fraco', `${Math.round(m.bytes / 1048576)} MB`));
  d.appendChild(criar('span', 'selo ' + (m.temAudio ? 'engaj' : 'bolha'), m.temAudio ? 'com áudio' : 'SEM áudio'));
  return d;
}

function videoEmTexto(d) {
  const m = d.medida;
  const l = [];
  l.push(`# CORREÇÃO DO VÍDEO — ${m.nome}`, '');
  l.push(`**${d.semaforo.rotulo}** — chance estimada ${d.chance}% (${d.veredito})`, '', d.semaforo.recado, '');
  if (d.resumo) l.push(d.resumo, '');
  l.push('## O que o ffprobe mediu', '');
  l.push(`- Duração: ${m.duracao}`);
  l.push(`- Resolução: ${m.largura}x${m.altura} — ${m.formato}`);
  l.push(`- Codec: ${m.codec}${m.fps ? ` · ${m.fps} fps` : ''}`);
  l.push(`- Áudio: ${m.temAudio ? m.codecDoAudio : 'não tem'}`);
  l.push(`- Tamanho: ${Math.round(m.bytes / 1048576)} MB`);
  l.push(`- Quadros lidos: ${d.quadros}${d.tempos.length ? ` (${d.tempos.join(', ')})` : ''}`, '');
  l.push('## As quatro notas', '');
  l.push(`- Gancho 0–15s: ${d.gancho}/100`);
  l.push(`- Ritmo: ${d.ritmo}/100`);
  l.push(`- Imagem e som: ${d.imagemESom}/100${d.semQuadros ? ' (neutra: não deu para ler os quadros)' : ''}`);
  l.push(`- Promessa cumprida: ${d.promessa}/100`, '');
  if (d.osPrimeiros15) l.push('## Os primeiros 15 segundos', '', d.osPrimeiros15, '');
  if (d.acertos.length) { l.push('## O que já está bom', ''); for (const a of d.acertos) l.push(`- ${a}`); l.push(''); }
  if (d.correcoes.length) {
    l.push('## Correções, por tempo', '');
    for (const c of d.correcoes) {
      l.push(`### ${c.tempo || '—'} · ${c.gravidade} · ${c.area}`);
      if (c.problema) l.push(`- **Problema:** ${c.problema}`);
      if (c.comoArrumar) l.push(`- **No editor:** ${c.comoArrumar}`);
      if (c.ganho) l.push(`- **Ganho estimado:** ${c.ganho}`);
      l.push('');
    }
  }
  if (d.tituloMelhor) l.push('## Título mais forte', '', d.tituloMelhor, '');
  if (d.ganchoMelhor) l.push('## Abertura pronta', '', d.ganchoMelhor, '',
    `*${d.medidaDoGancho.palavras} palavras, cerca de ${String(d.medidaDoGancho.segundos).replace('.', ',')}s — ${d.medidaDoGancho.recado}*`, '');
  if (d.descricao) l.push('## Descrição pronta para o Studio', '', d.descricao, '');
  if (d.tagsLinha) l.push('## Tags', '', d.tagsLinha, '', `*${d.tagsCaracteres}/500 caracteres*`, '');
  if (d.checklist.length) { l.push('## Antes de publicar', ''); for (const c of d.checklist) l.push(`- [ ] ${c}`); }
  return l.join('\n');
}

function pintarMeuVideo(saida, d) {
  saida.innerHTML = '';
  saida.classList.remove('oculto');
  if (d.aviso) saida.appendChild(criar('p', 'ajuda tenue', d.aviso));

  const sem = criar('div', 'semaforo ' + d.semaforo.cor);
  sem.appendChild(criar('strong', '', d.semaforo.rotulo));
  sem.appendChild(criar('span', '', d.semaforo.recado));
  saida.appendChild(sem);

  const topo = criar('div', 'indice-topo');
  topo.appendChild(medidor(d.chance));
  const lado = criar('div');
  lado.appendChild(criar('p', 'rotulo-pequeno', 'CHANCE NUM CANAL PEQUENO'));
  lado.appendChild(criar('h2', 'indice-rotulo', d.veredito));
  lado.appendChild(criar('p', 'ajuda', d.quadros
    ? `${d.quadros} quadros lidos do seu arquivo`
    : 'o codec não deixou ler nenhum quadro: a nota de imagem ficou neutra'));
  topo.appendChild(lado);
  saida.appendChild(topo);

  if (d.resumo) saida.appendChild(criar('p', 'veredito-caixa', d.resumo));
  saida.appendChild(fichaDoVideo(d.medida));

  const notas = criar('div', 'bloco');
  notas.appendChild(criar('p', 'bloco-titulo', 'As quatro notas'));
  notas.appendChild(barrinha('Gancho dos 15 primeiros segundos', d.gancho));
  notas.appendChild(barrinha('Ritmo', d.ritmo));
  notas.appendChild(barrinha('Imagem e som', d.imagemESom));
  notas.appendChild(barrinha('Promessa cumprida', d.promessa));
  saida.appendChild(notas);

  if (d.oQueE) saida.appendChild(bloco('O que este vídeo é', criar('p', 'ajuda', d.oQueE)));
  if (d.osPrimeiros15) saida.appendChild(bloco('Os primeiros 15 segundos', criar('p', 'ajuda', d.osPrimeiros15)));
  if (d.acertos.length) saida.appendChild(bloco('O que já está bom', pontos(d.acertos)));

  if (d.correcoes.length) {
    const cx = criar('div', 'bloco');
    cx.appendChild(criar('p', 'bloco-titulo', d.semaforo.cor === 'verde' ? 'Polimento opcional' : 'O que corrigir, por tempo'));
    for (const c of d.correcoes) {
      const li = criar('div', 'erro-canal');
      const cab = criar('div', 'gancho-cabeca');
      const esq = criar('div', 'corte-faixa');
      if (c.tempo) esq.appendChild(criar('span', 'loop-tempo', c.tempo));
      esq.appendChild(criar('span', 'gancho-estilo', c.area));
      cab.appendChild(esq);
      cab.appendChild(criar('span', 'grave ' + (CORES_DE_GRAVIDADE[c.gravidade] || 'media'), c.gravidade));
      li.appendChild(cab);
      if (c.problema) li.appendChild(criar('p', '', c.problema));
      if (c.comoArrumar) li.appendChild(criar('p', 'ajuda', '→ ' + c.comoArrumar));
      if (c.ganho) li.appendChild(criar('p', 'ajuda tenue', c.ganho));
      cx.appendChild(li);
    }
    saida.appendChild(cx);
  }

  if (d.tituloMelhor) saida.appendChild(caixaCopiavel('Título mais forte', d.tituloMelhor, { linhas: 2 }));
  if (d.ganchoMelhor) {
    const g = caixaCopiavel('Abertura pronta dos 15 primeiros segundos', d.ganchoMelhor, { linhas: 4 });
    g.appendChild(criar('p', 'ajuda tenue',
      `${d.medidaDoGancho.palavras} palavras · cerca de ${String(d.medidaDoGancho.segundos).replace('.', ',')}s · ${d.medidaDoGancho.recado}`));
    saida.appendChild(g);
  }
  if (d.descricao) saida.appendChild(caixaCopiavel('Descrição pronta para o Studio', d.descricao, { linhas: 8 }));
  if (d.tagsLinha) {
    const t = caixaCopiavel('Tags separadas por vírgula', d.tagsLinha, { linhas: 3 });
    t.appendChild(criar('p', 'ajuda tenue', `${d.tagsCaracteres}/500 caracteres · ${d.tags.length} tags`));
    saida.appendChild(t);
  }
  if (d.checklist.length) saida.appendChild(bloco('Antes de publicar', pontos(d.checklist)));

  const acoes = criar('div', 'acoes');
  const md = criar('button', 'botao-pequeno', 'Exportar .md');
  md.onclick = async () => {
    const r = await api.exportarMd(`CORRECAO_VIDEO_${d.medida.nome}`, videoEmTexto(d));
    md.textContent = r.ok ? 'Salvo em Documentos' : 'Não deu para salvar';
    if (r.ok) md.onclick = () => api.abrirPasta(r.pasta);
  };
  acoes.appendChild(md);
  if (d.__ia?.provedor) acoes.appendChild(criar('span', 'ajuda tenue', `leitura de ${d.__ia.provedor}`));
  saida.appendChild(acoes);
}

$('#arq-video').addEventListener('change', async () => {
  const arquivo = $('#arq-video').files?.[0];
  if (!arquivo) return;
  const caminho = api.caminhoDoArquivo(arquivo);
  $('#texto-video').textContent = arquivo.name;
  const ficha = $('#ficha-video');
  ficha.innerHTML = '';
  ficha.classList.remove('oculto');
  ficha.appendChild(criar('p', 'ajuda', 'medindo o arquivo...'));

  const r = await api.medirVideo(caminho);
  ficha.innerHTML = '';
  if (!r.ok) {
    ficha.appendChild(criar('p', 'ajuda', r.mensagem));
    videoEscolhido = null;
    $('#btn-meu-video').disabled = true;
    return;
  }
  videoEscolhido = { caminho, medida: r.medida };
  ficha.appendChild(fichaDoVideo(r.medida));
  if (!/^(mp4|mov|m4v)$/.test(r.medida.extensao) || r.medida.codec !== 'h264') {
    const linha = criar('div', 'acoes');
    linha.appendChild(criar('span', 'ajuda tenue', 'Formato que nem todo editor abre.'));
    const conv = criar('button', 'botao-pequeno', 'Converter para MP4 (H.264)');
    conv.onclick = async () => {
      conv.disabled = true;
      conv.textContent = 'Convertendo, isso demora...';
      const c = await api.converterParaMp4(caminho);
      conv.disabled = false;
      conv.textContent = c.ok ? 'Convertido' : 'Não deu: ' + c.mensagem;
      if (c.ok) {
        videoEscolhido = { caminho: c.caminho, medida: (await api.medirVideo(c.caminho)).medida || r.medida };
        $('#texto-video').textContent = c.caminho.split(/[\\/]/).pop();
      }
    };
    linha.appendChild(conv);
    ficha.appendChild(linha);
  }
  $('#btn-meu-video').disabled = false;
});

api.aoAndarVideo((linha) => {
  const p = $('#video-andando');
  p.textContent = linha;
  p.classList.remove('oculto');
});

$('#btn-meu-video').addEventListener('click', async () => {
  if (!videoEscolhido) { $('#arq-video').click(); return; }
  const b = $('#btn-meu-video');
  b.disabled = true;
  b.textContent = 'Olhando o vídeo...';
  $('#video-saida').classList.add('oculto');

  const r = await api.auditarMeuVideo({
    caminho: videoEscolhido.caminho,
    titulo: $('#campo-video-titulo').value.trim(),
    canais: $('#campo-video-canais').value.trim(),
    roteiro: $('#roteiro-video').value || '',
    nicho: (estado.prefs?.identidade?.nicho) || dossie.nicho || '',
    referencia: estado.videoAnalisado ? { titulo: estado.videoAnalisado.titulo } : null,
  });

  b.disabled = false;
  b.textContent = 'Auditar o vídeo';
  $('#video-andando').classList.add('oculto');

  const saida = $('#video-saida');
  if (!r.ok) {
    saida.innerHTML = '';
    saida.classList.remove('oculto');
    saida.appendChild(criar('p', 'ajuda', r.mensagem));
    return;
  }
  pintarMeuVideo(saida, r.dados);
});

// ============================ capas, teste A/B e prints do Studio =======
// A imagem nunca sai da máquina a não ser dentro do pedido à IA escolhida.
// Nenhum destes três gasta cota do YouTube: aqui quem trabalha é só a IA.

/** Lê o arquivo escolhido e devolve o que a IA precisa, mais o que medir. */
function lerImagem(arquivo) {
  return new Promise((resolve, reject) => {
    const leitor = new FileReader();
    leitor.onerror = () => reject(new Error('Não consegui ler esse arquivo.'));
    leitor.onload = () => {
      const url = String(leitor.result || '');
      const virgula = url.indexOf(',');
      const base64 = virgula >= 0 ? url.slice(virgula + 1) : '';
      const img = new Image();
      img.onload = () => resolve({
        url,
        imagem: { mime: arquivo.type || 'image/png', base64 },
        arquivo: {
          nome: arquivo.name || 'imagem',
          bytes: arquivo.size || 0,
          largura: img.naturalWidth,
          altura: img.naturalHeight,
        },
      });
      img.onerror = () => resolve({
        url,
        imagem: { mime: arquivo.type || 'image/png', base64 },
        arquivo: { nome: arquivo.name || 'imagem', bytes: arquivo.size || 0, largura: 0, altura: 0 },
      });
      img.src = url;
    };
    leitor.readAsDataURL(arquivo);
  });
}

const escolhidas = { capa: null, a: null, b: null, studio: [] };

function ligarEscolha(idInput, idPrevia, idTexto, onde, aoTer) {
  const input = $(idInput);
  if (!input) return;
  input.addEventListener('change', async () => {
    const arquivo = input.files?.[0];
    if (!arquivo) return;
    const lido = await lerImagem(arquivo);
    escolhidas[onde] = lido;
    const previa = $(idPrevia);
    if (previa) { previa.src = lido.url; previa.classList.remove('oculto'); }
    const texto = $(idTexto);
    if (texto) {
      texto.textContent = `${lido.arquivo.nome} · ${lido.arquivo.largura}x${lido.arquivo.altura} · ${Math.round(lido.arquivo.bytes / 1024)} KB`;
      if (lido.arquivo.bytes > 2 * 1024 * 1024) texto.textContent += ' · acima dos 2 MB do YouTube';
    }
    aoTer();
  });
}

function barrinha(rotulo, valor) {
  return barraNota(rotulo, valor, corDaNota(valor));
}

// ------------------------------------------------------- auditor de capa --

function capaEmTexto(d) {
  const l = [];
  l.push(`# CORREÇÃO DA CAPA — ${d.arquivo?.nome || 'capa'}`, '');
  l.push(`**Força de clique:** ${d.nota}/100 — ${d.veredito}`, '');
  if (d.resumo) l.push(d.resumo, '');
  l.push('## O que a IA vê na capa', '', d.oQueEuVejo || '—', '');
  if (d.textoNaCapa) l.push(`**Texto escrito na capa:** ${d.textoNaCapa}`, '');
  if (d.medida) {
    l.push('## Medido no pixel pelo ffmpeg', '');
    l.push(`- Contraste: ${d.medida.contraste}${d.padrao ? ` (quem estourou: ${d.padrao.contraste})` : ''}`);
    l.push(`- Brilho: ${d.medida.brilho}${d.padrao ? ` (quem estourou: ${d.padrao.brilho})` : ''}`);
    l.push(`- Saturação: ${d.medida.saturacao}${d.padrao ? ` (quem estourou: ${d.padrao.saturacao})` : ''}`);
    if (d.padrao) l.push(`- Comparado com ${d.padrao.amostra} capas dos vídeos que mais estouraram no feed`);
    l.push('');
  }

  l.push('## Notas lidas pela IA', '');
  l.push(`- Contraste: ${d.contraste}/100`);
  l.push(`- Legibilidade no celular: ${d.legibilidade}/100`);
  l.push(`- Curiosidade: ${d.curiosidade}/100`);
  l.push(`- Composição e foco: ${d.composicao}/100`, '');
  if (d.acertos.length) { l.push('## O que já está bom', ''); for (const a of d.acertos) l.push(`- ${a}`); l.push(''); }
  if (d.correcoes.length) {
    l.push('## O que corrigir', '');
    for (const c of d.correcoes) {
      l.push(`### ${c.gravidade} · ${c.area}`);
      if (c.problema) l.push(`- **Problema:** ${c.problema}`);
      if (c.comoArrumar) l.push(`- **Como arrumar:** ${c.comoArrumar}`);
      if (c.ganho) l.push(`- **Ganho estimado:** ${c.ganho}`);
      l.push('');
    }
  }
  if (d.textoSugerido) l.push(`## Texto sugerido para a capa`, '', d.textoSugerido, '');
  if (d.promptEmIngles) l.push('## Prompt para gerar uma capa melhor', '', '```', d.promptEmIngles, '```', '');
  if (d.checklist.length) { l.push('## Antes de publicar', ''); for (const c of d.checklist) l.push(`- [ ] ${c}`); }
  return l.join('\n');
}

function pintarCapa(saida, d) {
  saida.innerHTML = '';
  saida.classList.remove('oculto');
  if (d.aviso) saida.appendChild(criar('p', 'ajuda tenue', d.aviso));
  if (d.acimaDoLimite) saida.appendChild(criar('p', 'aviso', 'Esse arquivo passa dos 2 MB: o YouTube recusa no upload.'));

  const topo = criar('div', 'indice-topo');
  topo.appendChild(medidor(d.nota));
  const lado = criar('div');
  lado.appendChild(criar('p', 'rotulo-pequeno', 'FORÇA DE CLIQUE'));
  lado.appendChild(criar('h2', 'indice-rotulo', d.veredito));
  topo.appendChild(lado);
  saida.appendChild(topo);

  if (d.resumo) saida.appendChild(criar('p', 'veredito-caixa', d.resumo));

  if (d.medida) {
    const med = criar('div', 'bloco');
    med.appendChild(criar('p', 'bloco-titulo', d.padrao
      ? `Medido no pixel — a sua capa contra as ${d.padrao.amostra} que mais estouraram no seu feed`
      : 'Medido no pixel pelo ffmpeg, sem opinião nenhuma'));
    const par = (rotulo, meu, dele) => {
      const l = criar('div', 'contado');
      l.appendChild(criar('span', 'contado-rotulo', rotulo));
      const lado = criar('span', '');
      const forte = dele != null && meu >= dele;
      lado.appendChild(criar('strong', 'contado-valor ' + (dele == null ? '' : forte ? 'acima' : 'abaixo'), String(meu)));
      if (dele != null) lado.appendChild(criar('span', 'contado-apoio', `quem estourou: ${dele}`));
      l.appendChild(lado);
      return l;
    };
    med.appendChild(par('Contraste', d.medida.contraste, d.padrao?.contraste ?? null));
    med.appendChild(par('Brilho', d.medida.brilho, d.padrao?.brilho ?? null));
    med.appendChild(par('Saturação', d.medida.saturacao, d.padrao?.saturacao ?? null));
    med.appendChild(criar('p', 'ajuda tenue', d.padrao
      ? 'Contado pelo ffmpeg nas duas pontas, do mesmo jeito. Não gastou cota: a capa dos outros vem direto do YouTube, fora da API.'
      : 'Carregue o feed para o app medir também as capas de quem estourou e ter com o que comparar.'));
    saida.appendChild(med);
  }

  const notas = criar('div', 'bloco');
  notas.appendChild(criar('p', 'bloco-titulo', 'As quatro notas, lidas pela IA'));
  notas.appendChild(barrinha('Contraste no feed', d.contraste));
  notas.appendChild(barrinha('Legibilidade no celular', d.legibilidade));
  notas.appendChild(barrinha('Curiosidade', d.curiosidade));
  notas.appendChild(barrinha('Composição e foco', d.composicao));
  saida.appendChild(notas);

  if (d.oQueEuVejo) saida.appendChild(bloco('O que a IA vê na capa', criar('p', 'ajuda', d.oQueEuVejo)));
  if (d.textoNaCapa) saida.appendChild(bloco('Texto escrito na capa', criar('p', 'ajuda', d.textoNaCapa)));
  if (d.acertos.length) saida.appendChild(bloco('O que já está bom', pontos(d.acertos)));

  if (d.correcoes.length) {
    const cx = criar('div', 'bloco');
    cx.appendChild(criar('p', 'bloco-titulo', 'O que corrigir'));
    for (const c of d.correcoes) {
      const li = criar('div', 'erro-canal');
      const cab = criar('div', 'gancho-cabeca');
      cab.appendChild(criar('span', 'gancho-estilo', c.area));
      cab.appendChild(criar('span', 'grave ' + (CORES_DE_GRAVIDADE[c.gravidade] || 'media'), c.gravidade));
      li.appendChild(cab);
      if (c.problema) li.appendChild(criar('p', '', c.problema));
      if (c.comoArrumar) li.appendChild(criar('p', 'ajuda', '→ ' + c.comoArrumar));
      if (c.ganho) li.appendChild(criar('p', 'ajuda tenue', c.ganho));
      cx.appendChild(li);
    }
    saida.appendChild(cx);
  }

  if (d.textoSugerido) saida.appendChild(caixaCopiavel('Texto sugerido para a capa', d.textoSugerido, { linhas: 2 }));
  if (d.promptEmIngles) saida.appendChild(caixaCopiavel('Prompt para gerar uma capa melhor', d.promptEmIngles, { linhas: 5 }));
  if (d.checklist.length) saida.appendChild(bloco('Antes de publicar', pontos(d.checklist)));

  const acoes = criar('div', 'acoes');
  const md = criar('button', 'botao-pequeno', 'Exportar .md');
  md.onclick = async () => {
    const r = await api.exportarMd(`CORRECAO_CAPA_${d.arquivo?.nome || 'capa'}`, capaEmTexto(d));
    md.textContent = r.ok ? 'Salvo em Documentos' : 'Não deu para salvar';
    if (r.ok) md.onclick = () => api.abrirPasta(r.pasta);
  };
  acoes.appendChild(md);
  if (d.__ia?.provedor) acoes.appendChild(criar('span', 'ajuda tenue', `leitura de ${d.__ia.provedor}`));
  saida.appendChild(acoes);
}

ligarEscolha('#arq-capa', '#previa-capa', '#texto-capa', 'capa', () => { $('#btn-capa').disabled = false; });

$('#btn-capa').addEventListener('click', async () => {
  const esc = escolhidas.capa;
  // Botao desligado parece ligado nesta tela: fica verde, so mais apagado.
  // Entao ele nunca fica desligado — sem arquivo, ele abre o seletor.
  if (!esc) { $('#arq-capa').click(); return; }
  const b = $('#btn-capa');
  b.disabled = true; b.textContent = 'Olhando a capa...';
  const r = await api.auditoriaDeCapa(esc.imagem, {
    titulo: $('#campo-capa-titulo').value.trim(),
    nicho: (estado.prefs?.identidade?.nicho) || dossie.nicho || '',
    referencia: estado.videoAnalisado ? { titulo: estado.videoAnalisado.titulo } : null,
    arquivo: esc.arquivo,
    itens: estado.itens,   // as capas de quem estourou, para comparar medindo
  });
  b.disabled = false; b.textContent = 'Auditar a capa';
  const saida = $('#capa-saida');
  if (!r.ok) {
    saida.innerHTML = ''; saida.classList.remove('oculto');
    saida.appendChild(criar('p', 'ajuda', r.mensagem));
    return;
  }
  pintarCapa(saida, r.dados);
});

// ----------------------------------------------------------- teste A/B --

function pintarAb(saida, d) {
  saida.innerHTML = '';
  saida.classList.remove('oculto');
  if (d.aviso) saida.appendChild(criar('p', 'ajuda tenue', d.aviso));

  const placar = criar('div', 'placar');
  const lado = (nome, nota, venceu) => {
    const x = criar('div', 'placar-lado' + (venceu ? ' venceu' : ''));
    x.appendChild(criar('span', 'placar-nome', nome));
    x.appendChild(criar('span', 'placar-nota', String(nota)));
    return x;
  };
  placar.append(
    lado('Opção A', d.notaA, d.vencedora === 'A'),
    criar('span', 'placar-x', '×'),
    lado('Opção B', d.notaB, d.vencedora === 'B'),
  );
  saida.appendChild(placar);
  saida.appendChild(criar('h3', 'indice-rotulo', d.rotulo));
  if (d.vantagem) saida.appendChild(criar('p', 'ajuda', d.vantagem));
  if (d.resumo) saida.appendChild(criar('p', 'veredito-caixa', d.resumo));

  const g = criar('div', 'grade-2');
  if (d.porqueVence.length) g.appendChild(bloco('Por que a vencedora ganha', pontos(d.porqueVence)));
  if (d.errosDaPerdedora.length) g.appendChild(bloco('O que custou clique na outra', pontos(d.errosDaPerdedora)));
  if (g.children.length) saida.appendChild(g);
  if (d.ajustesNaVencedora.length) saida.appendChild(bloco('Dois ajustes na vencedora', pontos(d.ajustesNaVencedora)));
  if (d.__ia?.provedor) saida.appendChild(criar('p', 'ajuda tenue', `leitura de ${d.__ia.provedor}`));
}

const prontoParaAb = () => { $('#btn-ab').disabled = !(escolhidas.a && escolhidas.b); };
ligarEscolha('#arq-a', '#previa-a', '#texto-a', 'a', prontoParaAb);
ligarEscolha('#arq-b', '#previa-b', '#texto-b', 'b', prontoParaAb);

$('#btn-ab').addEventListener('click', async () => {
  if (!escolhidas.a) { $('#arq-a').click(); return; }
  if (!escolhidas.b) { $('#arq-b').click(); return; }
  const b = $('#btn-ab');
  b.disabled = true; b.textContent = 'Comparando...';
  const r = await api.testeDeCapas(escolhidas.a.imagem, escolhidas.b.imagem, {
    tituloA: $('#campo-titulo-a').value.trim(),
    tituloB: $('#campo-titulo-b').value.trim(),
    nicho: (estado.prefs?.identidade?.nicho) || dossie.nicho || '',
  });
  b.disabled = false; b.textContent = 'Comparar';
  const saida = $('#ab-saida');
  if (!r.ok) {
    saida.innerHTML = ''; saida.classList.remove('oculto');
    saida.appendChild(criar('p', 'ajuda', r.mensagem));
    return;
  }
  pintarAb(saida, r.dados);
});

// ------------------------------------------------- prints do Studio ----

function studioEmTexto(d) {
  const l = [];
  l.push('# PLANO DO PRÓXIMO VÍDEO — a partir dos prints do Studio', '');
  l.push(`**Saúde:** ${d.nota}/100 — ${d.veredito}`);
  l.push(`**Gargalo:** ${d.gargalo}`);
  if (d.ondeCai) l.push(`**Maior queda:** ${d.ondeCai}`);
  l.push('');
  if (d.diagnostico) l.push(d.diagnostico, '');
  l.push('## Números que aparecem nos prints', '', d.numerosQueAparecem || '—', '');
  if (d.acoes.length) {
    l.push('## O que mudar', '');
    for (const a of d.acoes) {
      l.push(`### ${a.gravidade} · ${a.area}`);
      if (a.achado) l.push(`- **O que os números mostram:** ${a.achado}`);
      if (a.oQueMudar) l.push(`- **No próximo vídeo:** ${a.oQueMudar}`);
      if (a.ganho) l.push(`- **Ganho estimado:** ${a.ganho}`);
      l.push('');
    }
  }
  if (d.novoTitulo) l.push('## Título para testar', '', d.novoTitulo, '');
  if (d.novaCapa) l.push('## Ajuste de capa para testar', '', d.novaCapa, '');
  return l.join('\n');
}

function pintarStudio(saida, d) {
  saida.innerHTML = '';
  saida.classList.remove('oculto');
  if (d.aviso) saida.appendChild(criar('p', 'ajuda tenue', d.aviso));

  const topo = criar('div', 'indice-topo');
  topo.appendChild(medidor(d.nota));
  const lado = criar('div');
  lado.appendChild(criar('p', 'rotulo-pequeno', 'SAÚDE DESTE VÍDEO'));
  lado.appendChild(criar('h2', 'indice-rotulo', d.veredito));
  if (d.gargalo) lado.appendChild(criar('p', 'ajuda', 'Gargalo: ' + d.gargalo));
  if (d.ondeCai) lado.appendChild(criar('p', 'ajuda', 'Maior queda: ' + d.ondeCai));
  topo.appendChild(lado);
  saida.appendChild(topo);

  if (d.diagnostico) saida.appendChild(criar('p', 'veredito-caixa', d.diagnostico));
  if (d.numerosQueAparecem) saida.appendChild(bloco('O que está escrito nos prints', criar('p', 'ajuda', d.numerosQueAparecem)));

  if (d.acoes.length) {
    const cx = criar('div', 'bloco');
    cx.appendChild(criar('p', 'bloco-titulo', 'O que mudar'));
    for (const a of d.acoes) {
      const li = criar('div', 'erro-canal');
      const cab = criar('div', 'gancho-cabeca');
      cab.appendChild(criar('span', 'gancho-estilo', a.area));
      cab.appendChild(criar('span', 'grave ' + (CORES_DE_GRAVIDADE[a.gravidade] || 'media'), a.gravidade));
      li.appendChild(cab);
      if (a.achado) li.appendChild(criar('p', '', a.achado));
      if (a.oQueMudar) li.appendChild(criar('p', 'ajuda', '→ ' + a.oQueMudar));
      if (a.ganho) li.appendChild(criar('p', 'ajuda tenue', a.ganho));
      cx.appendChild(li);
    }
    saida.appendChild(cx);
  }

  const g = criar('div', 'grade-2');
  if (d.novoTitulo) g.appendChild(bloco('Título para testar', criar('p', 'ajuda', d.novoTitulo)));
  if (d.novaCapa) g.appendChild(bloco('Capa para testar', criar('p', 'ajuda', d.novaCapa)));
  if (g.children.length) saida.appendChild(g);

  const acoes = criar('div', 'acoes');
  const md = criar('button', 'botao-pequeno', 'Exportar .md');
  md.onclick = async () => {
    const r = await api.exportarMd('PLANO_PROXIMO_VIDEO', studioEmTexto(d));
    md.textContent = r.ok ? 'Salvo em Documentos' : 'Não deu para salvar';
    if (r.ok) md.onclick = () => api.abrirPasta(r.pasta);
  };
  acoes.appendChild(md);
  if (d.__ia?.provedor) acoes.appendChild(criar('span', 'ajuda tenue', `leitura de ${d.__ia.provedor}`));
  saida.appendChild(acoes);
}

$('#arq-studio').addEventListener('change', async () => {
  const arquivos = Array.from($('#arq-studio').files || []).slice(0, 3);
  escolhidas.studio = [];
  const tira = $('#previa-studio');
  tira.innerHTML = '';
  for (const a of arquivos) {
    const lido = await lerImagem(a);
    escolhidas.studio.push(lido);
    const img = document.createElement('img');
    img.src = lido.url;
    img.alt = '';
    tira.appendChild(img);
  }
  $('#texto-studio').textContent = escolhidas.studio.length
    ? `${escolhidas.studio.length} print${escolhidas.studio.length > 1 ? 's' : ''} escolhido${escolhidas.studio.length > 1 ? 's' : ''}`
    : 'Clique para escolher até 3 prints';
  $('#btn-studio').disabled = !escolhidas.studio.length;
});

$('#btn-studio').addEventListener('click', async () => {
  if (!escolhidas.studio.length) { $('#arq-studio').click(); return; }
  const b = $('#btn-studio');
  b.disabled = true; b.textContent = 'Lendo os prints...';
  const r = await api.lerPrintsDoStudio(
    escolhidas.studio.map((x) => x.imagem),
    $('#campo-studio-contexto').value.trim(),
  );
  b.disabled = false; b.textContent = 'Ler os prints';
  const saida = $('#studio-saida');
  if (!r.ok) {
    saida.innerHTML = ''; saida.classList.remove('oculto');
    saida.appendChild(criar('p', 'ajuda', r.mensagem));
    return;
  }
  pintarStudio(saida, r.dados);
});

// ================================== virais para o meu canal + identidade ==
// Em vez de o usuário adivinhar qual prateleira é a dele, o app lê o canal de
// verdade e muda os filtros sozinho. O feed recarrega do guardado quando já
// existe um para esses filtros, então achar o nicho não dispara busca nova.

const CAMPOS_DA_IDENTIDADE = {
  '#cfg-id-canal': 'canal',
  '#cfg-id-nicho': 'nicho',
  '#cfg-id-estilo': 'estilo',
  '#cfg-id-paleta': 'paleta',
  '#cfg-id-tom': 'tom',
  '#cfg-id-personagens': 'personagens',
  '#cfg-id-telafinal': 'telaFinal',
};

function aplicarIdentidade() {
  const i = (estado.prefs || {}).identidade || {};
  for (const [sel, chave] of Object.entries(CAMPOS_DA_IDENTIDADE)) {
    const el = $(sel);
    if (el) el.value = i[chave] ?? '';
  }
}

for (const [sel, chave] of Object.entries(CAMPOS_DA_IDENTIDADE)) {
  const el = $(sel);
  if (!el) continue;
  el.addEventListener('input', () => {
    const atual = { ...((estado.prefs || {}).identidade || {}) };
    atual[chave] = el.value.trim();
    gravar('identidade', atual);
  });
}

function pintarMeuCanal(saida, p) {
  saida.innerHTML = '';
  saida.classList.remove('oculto');

  const topo = criar('div', 'meu-canal-topo');
  if (p.thumb) {
    const img = document.createElement('img');
    img.src = p.thumb;
    img.alt = '';
    topo.appendChild(img);
  }
  const txt = criar('div');
  txt.appendChild(criar('strong', '', p.canal));
  txt.appendChild(criar('p', 'ajuda', `${p.nicho || 'nicho não identificado'}${p.inscritos ? ` · ${curto(p.inscritos)} inscritos` : ''}`));
  topo.appendChild(txt);
  saida.appendChild(topo);

  const g = criar('div', 'grade-2');
  if (p.tom) g.appendChild(bloco('A voz do canal', criar('p', 'ajuda', p.tom)));
  if (p.publico) g.appendChild(bloco('Quem assiste', criar('p', 'ajuda', p.publico)));
  if (g.children.length) saida.appendChild(g);

  if (p.palavrasChave.length) {
    const t = criar('div', 'cortes-base');
    for (const k of p.palavrasChave) t.appendChild(criar('span', 'selo fraco', k));
    saida.appendChild(t);
  }
  if (p.porque) saida.appendChild(criar('p', 'ajuda tenue', p.porque));

  const acoes = criar('div', 'acoes');
  const aplicar = criar('button', 'botao-agua', `Filtrar o feed por ${p.prateleiraNome}`);
  aplicar.onclick = async () => {
    estado.prefs = await api.gravarPrefs({
      ...estado.prefs,
      nicho: p.prateleira,
      duracao: p.duracao,
      canalDoUsuario: { id: p.canalId, nome: p.canal, nicho: p.nicho, prateleira: p.prateleira },
    });
    montarFiltros();
    irPara('explorar');
    buscar();
  };
  acoes.appendChild(aplicar);
  if (p.__ia?.provedor) acoes.appendChild(criar('span', 'ajuda tenue', `leitura de ${p.__ia.provedor}`));
  saida.appendChild(acoes);
}

async function acharMeuNicho() {
  const entrada = $('#campo-meu-canal').value.trim();
  const saida = $('#meu-canal-saida');
  if (!entrada) { $('#campo-meu-canal').focus(); return; }

  const botao = $('#btn-meu-canal');
  botao.disabled = true;
  botao.textContent = 'Lendo o seu canal...';
  saida.innerHTML = '';
  saida.classList.remove('oculto');
  saida.appendChild(criar('p', 'ajuda', 'Lendo os seus últimos vídeos...'));

  const r = await api.perfilDoMeuCanal(entrada);
  atualizarCota();
  botao.disabled = false;
  botao.textContent = 'Achar o meu nicho';

  if (!r.ok) {
    saida.innerHTML = '';
    saida.appendChild(criar('p', 'ajuda', r.mensagem));
    if (r.motivo === 'semChave' || r.motivo === 'semIA') {
      const b = criar('button', 'botao-pequeno', 'Abrir Configurações');
      b.onclick = () => irPara('config');
      saida.appendChild(b);
    }
    return;
  }
  pintarMeuCanal(saida, r.dados);
}

$('#btn-meu-canal').addEventListener('click', acharMeuNicho);
$('#campo-meu-canal').addEventListener('keydown', (e) => { if (e.key === 'Enter') acharMeuNicho(); });

// ===================================================== chaves do YouTube ===
// Cada projeto do Google Cloud tem o seu teto de 10.000 por dia. Quem cria
// dois projetos tem duas chaves e 20.000: o app usa a primeira ate o Google
// dizer que acabou e passa para a seguinte sozinho, sem o usuario perceber.

function chavesNaTela() {
  return $$('#chaves-youtube input').map((i) => i.value.trim()).filter(Boolean);
}

function gravarChaves() {
  const lista = [...new Set(chavesNaTela())];
  gravar('chavesYoutube', lista);
  // a primeira continua no campo antigo, para versao velha do app nao quebrar
  gravar('youtubeApiKey', lista[0] || '');
}

function linhaDeChave(valor = '') {
  const linha = criar('div', 'campo-linha');

  const campo = document.createElement('input');
  campo.type = 'password';
  campo.placeholder = 'AIza...';
  campo.value = valor;
  campo.addEventListener('input', gravarChaves);
  linha.appendChild(campo);

  const tirar = criar('button', 'botao-pequeno perigo', '×');
  tirar.type = 'button';
  tirar.title = 'tirar esta chave';
  tirar.onclick = () => {
    linha.remove();
    gravarChaves();
    if (!$('#chaves-youtube').children.length) linhaDeChave('');
    pintarOrdemDasChaves();
  };
  linha.appendChild(tirar);

  $('#chaves-youtube').appendChild(linha);
  porOlho(campo);          // o olho vale em cada linha, nao só na primeira
  pintarOrdemDasChaves();
  return campo;
}

/** Diz, em cada linha, a ordem de uso e quanto aquela chave já gastou hoje. */
function pintarOrdemDasChaves(cota) {
  const linhas = Array.from($('#chaves-youtube').children);
  linhas.forEach((linha, i) => {
    let etiqueta = linha.querySelector('.ordem-da-chave');
    if (!etiqueta) {
      etiqueta = criar('span', 'ordem-da-chave');
      linha.insertBefore(etiqueta, linha.firstChild);
    }
    const dela = (cota?.porChave || [])[i];
    etiqueta.textContent = String(i + 1) + (linhas.length > 1 ? '' : '');
    etiqueta.title = dela
      ? `chave …${dela.fim} · ${fmt.format(dela.gasto)} de ${fmt.format(dela.teto)} gastos hoje`
      : (i === 0 ? 'a primeira a ser usada' : 'entra quando a anterior acabar');
    etiqueta.className = 'ordem-da-chave' + (dela?.acabou ? ' acabou' : '');
  });
}

function montarChaves(lista) {
  $('#chaves-youtube').innerHTML = '';
  const todas = (Array.isArray(lista) && lista.length) ? lista : [''];
  for (const k of todas) linhaDeChave(k);
}

$('#btn-mais-chave').addEventListener('click', (e) => {
  e.preventDefault();
  linhaDeChave('').focus();
});

// ===================================== diagnóstico do canal inteiro ======
// A nota e o veredito vêm da conta, não do humor do modelo. O que está em
// "medido pela API" foi contado; o resto é leitura, e a tela separa os dois.

const CORES_DE_GRAVIDADE = { ALTA: 'alta', 'MÉDIA': 'media', MEDIA: 'media', BAIXA: 'baixa' };

function diagnosticoEmTexto(d) {
  const m = d.medido;
  const l = [];
  l.push(`# DIAGNÓSTICO DO CANAL — ${d.titulo}`, '');
  l.push(`**Nota de saúde:** ${d.nota}/100 — ${d.veredito}`, '');
  if (d.resumo) l.push(d.resumo, '');
  l.push('## O que a API mediu', '');
  l.push(`- Inscritos: ${m.inscritosOcultos ? 'ocultos pelo dono' : m.inscritos}`);
  l.push(`- Views somadas: ${m.viewsTotais}`);
  l.push(`- Vídeos públicos: ${m.videosTotais} (amostra lida: ${m.amostra})`);
  l.push(`- Shorts: ${m.curtos}, média de ${m.mediaCurtos} views`);
  l.push(`- Longos: ${m.longos}, média de ${m.mediaLongos} views`);
  l.push(`- Engajamento médio: ${String(m.engajamento).replace('.', ',')}%`);
  l.push(`- Vídeos com descrição curta ou vazia: ${m.semDescricao}`);
  l.push(`- Vídeos sem tags: ${m.semTags}`);
  l.push(`- Descrição do canal: ${m.descricaoTamanho} caracteres`, '');
  if (d.estrategia) {
    l.push('## Caminho recomendado', '', `**${d.estrategia}**`, '');
    if (d.porqueEstrategia) l.push(d.porqueEstrategia, '');
  }
  if (d.acertos.length) {
    l.push('## O que já está funcionando', '');
    for (const a of d.acertos) l.push(`- ${a}`);
    l.push('');
  }
  if (d.erros.length) {
    l.push('## O que está errado', '');
    for (const e of d.erros) {
      l.push(`### ${e.gravidade} · ${e.area}`);
      if (e.problema) l.push(`- **Problema:** ${e.problema}`);
      if (e.correcao) l.push(`- **Correção:** ${e.correcao}`);
      l.push('');
    }
  }
  if (d.plano7dias.length) {
    l.push('## Os próximos 7 dias', '');
    d.plano7dias.forEach((p, i) => l.push(`${i + 1}. ${p}`));
    l.push('');
  }
  if (d.descricaoDoCanal) l.push('## Descrição sugerida para a aba Sobre', '', d.descricaoDoCanal, '');
  if (d.palavrasChaveLinha) {
    l.push('## Palavras-chave do canal', '', d.palavrasChaveLinha, '',
      `*${d.palavrasChaveCaracteres}/500 caracteres*`, '');
  }
  l.push('> CTR e retenção não aparecem aqui porque a API pública não entrega: use o card de prints do Studio.');
  return l.join('\n');
}

function pintarDiagnosticoDoCanal(saida, d) {
  saida.innerHTML = '';
  saida.classList.remove('oculto');
  const m = d.medido;

  const topo = criar('div', 'indice-topo');
  topo.appendChild(medidor(d.nota));
  const lado = criar('div');
  lado.appendChild(criar('p', 'rotulo-pequeno', 'SAÚDE DO CANAL'));
  lado.appendChild(criar('h2', 'indice-rotulo', d.veredito));
  lado.appendChild(criar('p', 'ajuda', `${d.titulo}${d.arroba && d.arroba !== '@' ? ' · ' + d.arroba : ''}`));
  topo.appendChild(lado);
  saida.appendChild(topo);

  if (d.resumo) saida.appendChild(criar('p', 'veredito-caixa', d.resumo));

  const numeros = criar('div', 'numeros');
  const n = (valor, rotulo) => {
    const x = criar('div');
    x.appendChild(criar('span', '', valor));
    x.appendChild(criar('em', '', rotulo));
    return x;
  };
  numeros.append(
    n(m.inscritosOcultos ? '—' : curto(m.inscritos), 'inscritos'),
    n(curto(m.viewsTotais), 'views somadas'),
    n(String(m.videosTotais), 'vídeos'),
    n(String(m.engajamento).replace('.', ',') + '%', 'engajamento'),
  );
  saida.appendChild(numeros);

  const comp = criar('div', 'grade-2');
  comp.appendChild(bloco(`Shorts — ${m.curtos} na amostra`,
    criar('p', 'ajuda', m.curtos ? `média de ${curto(m.mediaCurtos)} views por Short` : 'o canal ainda não postou Shorts')));
  comp.appendChild(bloco(`Longos — ${m.longos} na amostra`,
    criar('p', 'ajuda', m.longos ? `média de ${curto(m.mediaLongos)} views por vídeo longo` : 'o canal ainda não postou vídeos longos')));
  saida.appendChild(comp);

  const falhas = criar('div', 'cortes-base');
  falhas.appendChild(criar('span', 'selo fraco', `${m.amostra} vídeos lidos`));
  if (m.semDescricao) falhas.appendChild(criar('span', 'selo bolha', `${m.semDescricao} sem descrição`));
  if (m.semTags) falhas.appendChild(criar('span', 'selo bolha', `${m.semTags} sem tags`));
  if (!m.descricaoTamanho) falhas.appendChild(criar('span', 'selo bolha', 'canal sem descrição'));
  saida.appendChild(falhas);

  if (d.estrategia) {
    const e = criar('div', 'cartao-interno');
    e.appendChild(criar('h4', '', 'Caminho recomendado'));
    e.appendChild(criar('p', 'corte-titulo', d.estrategia));
    if (d.porqueEstrategia) e.appendChild(criar('p', 'ajuda', d.porqueEstrategia));
    saida.appendChild(e);
  }

  if (d.acertos.length) saida.appendChild(bloco('O que já está funcionando', pontos(d.acertos)));

  if (d.erros.length) {
    const cx = criar('div', 'bloco');
    cx.appendChild(criar('p', 'bloco-titulo', 'O que está errado'));
    for (const e of d.erros) {
      const li = criar('div', 'erro-canal');
      const cab = criar('div', 'gancho-cabeca');
      cab.appendChild(criar('span', 'gancho-estilo', e.area));
      cab.appendChild(criar('span', 'grave ' + (CORES_DE_GRAVIDADE[e.gravidade] || 'media'), e.gravidade));
      li.appendChild(cab);
      if (e.problema) li.appendChild(criar('p', '', e.problema));
      if (e.correcao) li.appendChild(criar('p', 'ajuda', '→ ' + e.correcao));
      cx.appendChild(li);
    }
    saida.appendChild(cx);
  }

  if (d.plano7dias.length) {
    const p = criar('div', 'bloco');
    p.appendChild(criar('p', 'bloco-titulo', 'Os próximos 7 dias'));
    const ol = criar('ol', 'lista-pontos');
    for (const passo of d.plano7dias) ol.appendChild(criar('li', '', passo));
    p.appendChild(ol);
    saida.appendChild(p);
  }

  if (d.descricaoDoCanal) saida.appendChild(caixaCopiavel('Descrição para a aba Sobre', d.descricaoDoCanal, { linhas: 5 }));
  if (d.palavrasChaveLinha) {
    const k = caixaCopiavel('Palavras-chave do canal', d.palavrasChaveLinha, { linhas: 2 });
    k.appendChild(criar('p', 'ajuda tenue', `${d.palavrasChaveCaracteres}/500 caracteres`));
    saida.appendChild(k);
  }

  saida.appendChild(criar('p', 'ajuda tenue',
    'CTR e retenção não entram nesta conta: a API pública não entrega. Para esses dois, use o card de prints do Studio.'));

  const acoes = criar('div', 'acoes');
  const md = criar('button', 'botao-pequeno', 'Exportar .md');
  md.onclick = async () => {
    const r = await api.exportarMd(`DIAGNOSTICO_CANAL_${d.titulo}`, diagnosticoEmTexto(d));
    md.textContent = r.ok ? 'Salvo em Documentos' : 'Não deu para salvar';
    if (r.ok) md.onclick = () => api.abrirPasta(r.pasta);
  };
  acoes.appendChild(md);
  if (d.__ia?.provedor) acoes.appendChild(criar('span', 'ajuda tenue', `leitura de ${d.__ia.provedor}`));
  saida.appendChild(acoes);
}

async function rodarDiagnosticoDoCanal() {
  const entrada = $('#campo-canal').value.trim();
  const saida = $('#canal-saida');
  if (!entrada) { $('#campo-canal').focus(); return; }

  const botao = $('#btn-canal');
  botao.disabled = true;
  botao.textContent = 'Lendo o canal...';
  saida.innerHTML = '';
  saida.classList.remove('oculto');
  saida.appendChild(criar('p', 'ajuda', 'Lendo os últimos 25 vídeos e comparando Shorts com longos...'));

  const r = await api.diagnosticoDoCanal(entrada);
  atualizarCota();
  botao.disabled = false;
  botao.textContent = 'Diagnosticar';

  if (!r.ok) {
    saida.innerHTML = '';
    saida.appendChild(criar('p', 'ajuda', r.mensagem));
    if (r.motivo === 'semChave' || r.motivo === 'semIA') {
      const b = criar('button', 'botao-pequeno', 'Abrir Configurações');
      b.onclick = () => irPara('config');
      saida.appendChild(b);
    }
    return;
  }
  pintarDiagnosticoDoCanal(saida, r.dados);
}

$('#btn-canal').addEventListener('click', rodarDiagnosticoDoCanal);
$('#campo-canal').addEventListener('keydown', (e) => { if (e.key === 'Enter') rodarDiagnosticoDoCanal(); });

// ======================================= cortes ideais para Shorts =======
// O card so aparece com um video aberto. Ele nao inventa o que a API nao da:
// o rodape diz de onde veio cada corte — capitulo, comentario, roteiro colado
// ou leitura da estrutura — para ninguem tratar palpite como medicao.

function limparCortes() {
  $('#cortes-saida').classList.add('oculto');
  $('#cortes-saida').innerHTML = '';
  $('#roteiro-cortes').value = '';
  $('#btn-cortes').disabled = false;
  $('#btn-cortes').textContent = 'Achar os cortes';
}

function corDaChance(n) {
  if (n >= 70) return 'alta';
  if (n >= 45) return 'media';
  return 'baixa';
}

function cortesEmTexto(d) {
  const linhas = [];
  linhas.push(`# CORTES PARA SHORTS — ${d.titulo}`, '');
  linhas.push('## 1. De onde saiu esta leitura', '');
  linhas.push(`- **Vídeo:** ${d.titulo}`);
  linhas.push(`- **Duração total:** ${d.duracao}`);
  linhas.push(`- **Views / curtidas / comentários (medidos pela API):** ${d.views} / ${d.curtidas} / ${d.comentarios}`);
  linhas.push(`- **Evidência usada:** ${d.base}`);
  if (d.capitulosAchados) linhas.push(`- **Capítulos achados na descrição:** ${d.capitulosAchados}`);
  if (d.temposAchados) linhas.push(`- **Tempos citados nos comentários:** ${d.temposAchados}`);
  linhas.push(`- **O que a API não entrega:** ${d.notaDeHonestidade}`, '');

  linhas.push(`## 2. ${d.cortes.length} cortes sugeridos`, '');
  for (const c of d.cortes) {
    linhas.push(`### Corte ${c.posicao}: \`${c.inicio}\` → \`${c.fim}\` (${c.segundos}s) — **${c.chance}% de chance**`);
    linhas.push(`- **Título do Short:** ${c.titulo}`);
    if (c.gancho) linhas.push(`- **Gancho (0–3s):** ${c.gancho}`);
    if (c.porque) linhas.push(`- **Por que este trecho funciona:** ${c.porque}`);
    if (c.edicao) linhas.push(`- **Edição (CapCut/VN):** ${c.edicao}`);
    if (c.hashtags?.length) linhas.push(`- **Hashtags:** ${c.hashtags.join(' ')}`);
    linhas.push('');
  }

  linhas.push('## 3. Melhores horários para postar (Brasília)', '');
  linhas.push(`- **Vídeo longo:** ${d.horarios.videoLongo}`);
  linhas.push(`- **Shorts:** ${d.horarios.shorts.join(' | ')}`);
  linhas.push(`- **Espaçamento entre os cortes:** ${d.horarios.espacamento}`);
  linhas.push(`- *Nota:* ${d.horarios.nota}`, '');
  linhas.push('> No Studio, ligue cada Short ao vídeo completo pelo campo **Vídeo relacionado**.');
  return linhas.join('\n');
}

function cortePuro(c) {
  return [
    `Corte ${c.posicao} — ${c.inicio} → ${c.fim} (${c.segundos}s) | chance estimada: ${c.chance}%`,
    `Título do Short: ${c.titulo}`,
    c.gancho ? `Gancho (0–3s): ${c.gancho}` : '',
    c.porque ? `Por que funciona: ${c.porque}` : '',
    c.edicao ? `Edição (CapCut/VN): ${c.edicao}` : '',
    c.hashtags?.length ? `Hashtags: ${c.hashtags.join(' ')}` : '',
  ].filter(Boolean).join('\n');
}

function pintarCortes(d) {
  const saida = $('#cortes-saida');
  saida.innerHTML = '';
  saida.classList.remove('oculto');

  const topo = criar('div', 'cortes-base');
  topo.appendChild(criar('span', 'selo', d.base));
  if (d.capitulosAchados) topo.appendChild(criar('span', 'selo fraco', `${d.capitulosAchados} capítulos na descrição`));
  if (d.temposAchados) topo.appendChild(criar('span', 'selo fraco', `${d.temposAchados} tempos citados nos comentários`));
  saida.appendChild(topo);
  saida.appendChild(criar('p', 'ajuda', d.notaDeHonestidade));

  for (const c of d.cortes) {
    const cx = criar('div', 'corte');

    const cab = criar('div', 'corte-cabeca');
    const faixa = criar('div', 'corte-faixa');
    faixa.appendChild(criar('span', 'corte-tempo', `${c.inicio} → ${c.fim}`));
    faixa.appendChild(criar('span', 'ajuda', `${c.segundos}s`));
    cab.appendChild(faixa);
    cab.appendChild(criar('span', 'corte-chance ' + corDaChance(c.chance), `${c.chance}%`));
    cx.appendChild(cab);

    cx.appendChild(criar('p', 'corte-titulo', c.titulo));
    if (c.gancho) cx.appendChild(bloco('Gancho dos primeiros 3 segundos', criar('p', 'ajuda', c.gancho)));
    if (c.porque) cx.appendChild(bloco('Por que este trecho segura', criar('p', 'ajuda', c.porque)));
    if (c.edicao) cx.appendChild(bloco('Na edição', criar('p', 'ajuda', c.edicao)));

    const pe = criar('div', 'corte-pe');
    if (c.hashtags?.length) pe.appendChild(criar('span', 'corte-tags', c.hashtags.join(' ')));
    const copiar = criar('button', 'botao-pequeno', 'Copiar corte');
    copiar.onclick = async () => {
      await navigator.clipboard.writeText(cortePuro(c));
      copiar.textContent = 'Copiado';
      setTimeout(() => { copiar.textContent = 'Copiar corte'; }, 1400);
    };
    pe.appendChild(copiar);
    cx.appendChild(pe);

    saida.appendChild(cx);
  }

  const h = criar('div', 'cartao-interno' + (d.horarios.medido ? '' : ' suposto'));
  h.appendChild(criar('h4', '', d.horarios.medido
    ? `Horários medidos em ${d.horarios.base} vídeos que estouraram (Brasília)`
    : 'Horários supostos pela IA — não medidos'));
  h.appendChild(bloco('Vídeo longo', criar('p', 'ajuda', d.horarios.videoLongo)));
  h.appendChild(bloco('Shorts', pontos(d.horarios.shorts)));
  h.appendChild(bloco('Espaçamento', criar('p', 'ajuda', d.horarios.espacamento)));
  h.appendChild(criar('p', 'ajuda tenue', d.horarios.nota));
  saida.appendChild(h);

  const acoes = criar('div', 'acoes');
  const md = criar('button', 'botao-pequeno', 'Exportar .md');
  md.onclick = async () => {
    const r = await api.exportarMd(`CORTES_SHORTS_${d.titulo}`, cortesEmTexto(d));
    md.textContent = r.ok ? 'Salvo em Documentos' : 'Não deu para salvar';
    if (r.ok) md.onclick = () => api.abrirPasta(r.pasta);
  };
  const tudo = criar('button', 'botao-pequeno', 'Copiar tudo');
  tudo.onclick = async () => {
    await navigator.clipboard.writeText(cortesEmTexto(d));
    tudo.textContent = 'Copiado';
    setTimeout(() => { tudo.textContent = 'Copiar tudo'; }, 1400);
  };
  acoes.append(md, tudo);
  if (d.__ia?.provedor) acoes.appendChild(criar('span', 'ajuda tenue', `leitura de ${d.__ia.provedor}`));
  saida.appendChild(acoes);
}

$('#btn-cortes').addEventListener('click', async () => {
  const v = estado.videoAnalisado;
  if (!v) return;
  const botao = $('#btn-cortes');
  botao.disabled = true;
  botao.textContent = 'Procurando...';
  $('#cortes-saida').classList.add('oculto');

  const r = await api.cortesParaShorts(
    v,
    $('#roteiro-cortes').value || '',
    Number($('#qtd-cortes').value) || 4,
    null,
    estado.itens,   // o feed, para a hora de postar sair medida e nao chutada
  );
  atualizarCota();
  botao.disabled = false;
  botao.textContent = 'Achar os cortes';

  if (!r.ok) {
    const saida = $('#cortes-saida');
    saida.innerHTML = '';
    saida.classList.remove('oculto');
    saida.appendChild(criar('p', 'aviso', r.mensagem));
    return;
  }
  pintarCortes(r.dados);
});

// =========================================================== olho nas chaves ====
// Chave colada é chave que ninguém confere. O olho deixa ler o que foi digitado
// antes de salvar — mas fecha sozinho ao sair das Configurações, para a chave
// não ficar exposta na tela nem aparecer num print.

const OLHO_ABERTO = '<svg viewBox="0 0 24 24" width="17" height="17" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M1.6 12S5.3 5 12 5s10.4 7 10.4 7-3.7 7-10.4 7S1.6 12 1.6 12z"/><circle cx="12" cy="12" r="3"/></svg>';
const OLHO_FECHADO = '<svg viewBox="0 0 24 24" width="17" height="17" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M9.9 5.2A9.6 9.6 0 0 1 12 5c6.7 0 10.4 7 10.4 7a18 18 0 0 1-2.7 3.6M6.3 6.8A18 18 0 0 0 1.6 12s3.7 7 10.4 7a9.4 9.4 0 0 0 4.2-1M10 10a2.8 2.8 0 0 0 4 4"/><line x1="3" y1="3" x2="21" y2="21"/></svg>';

function porOlho(campo) {
  if (campo.parentElement?.classList.contains('com-olho')) return;

  const caixa = criar('div', 'com-olho');
  campo.parentNode.insertBefore(caixa, campo);
  caixa.appendChild(campo);

  const botao = criar('button', 'botao-olho');
  botao.type = 'button';
  caixa.appendChild(botao);

  const pintar = () => {
    const vendo = campo.type === 'text';
    botao.innerHTML = vendo ? OLHO_FECHADO : OLHO_ABERTO;
    botao.title = vendo ? 'esconder a chave' : 'mostrar a chave';
    botao.setAttribute('aria-label', botao.title);
    botao.classList.toggle('ligado', vendo);
  };

  botao.addEventListener('click', () => {
    campo.type = campo.type === 'password' ? 'text' : 'password';
    pintar();
  });
  pintar();
}

function esconderChaves() {
  // o proprio botao ja volta o campo para password e redesenha o icone
  $$('.com-olho input[type="text"]').forEach((campo) => {
    campo.parentElement.querySelector('.botao-olho')?.click();
  });
}

$$('input[type="password"]').forEach(porOlho);
