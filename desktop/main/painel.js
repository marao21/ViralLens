'use strict';

/**
 * O painel do nicho: só o que foi CONTADO.
 *
 * Nada aqui passa por IA e nada aqui faz chamada nova. Tudo sai dos vídeos
 * que o feed já baixou — a mesma resposta da API que o app já pagou e, até
 * hoje, jogava fora. Então o painel custa zero de cota.
 *
 * O que ele diz é sempre no formato "dos N vídeos lidos, X são assim". Nunca
 * "faça assim". A diferença importa: isto descreve quem já ganhou, e quem já
 * ganhou é uma amostra enviesada por definição — ninguém conta os vídeos que
 * ninguém viu. Serve para estreitar escolha, não para prometer resultado.
 */

// ------------------------------------------------------------ utilidades --

const mediana = (nums) => {
  const ok = nums.filter((n) => Number.isFinite(n)).sort((a, b) => a - b);
  if (!ok.length) return 0;
  const meio = Math.floor(ok.length / 2);
  return ok.length % 2 ? ok[meio] : (ok[meio - 1] + ok[meio]) / 2;
};

const pct = (parte, todo) => (todo ? Math.round((parte / todo) * 1000) / 10 : 0);
const arred = (n, casas = 1) => Math.round(n * 10 ** casas) / 10 ** casas;

const semAcento = (t) => String(t || '').normalize('NFD').replace(/[\u0300-\u036f]/g, '');

const VAZIAS = new Set((
  'a o e de da do das dos em no na nos nas um uma uns umas que se por para com sem sobre ' +
  'como qual quais quando onde quem meu minha seu sua nosso nossa este esta esse essa isso ' +
  'ao aos as os pelo pela mais menos muito ja nao sim foi era ser e ou the of and to in for ' +
  'on with you your my is are was it this that how what why best new vs'
).split(' '));

/** Divide o título em palavras limpas, para poder contar. */
function palavrasDe(titulo) {
  return semAcento(titulo).toLowerCase()
    .replace(/[^\w\s]/g, ' ')
    .split(/\s+/)
    .filter((p) => p.length >= 3 && !VAZIAS.has(p) && !/^\d+$/.test(p));
}

function maisFrequentes(listaDeListas, quantos) {
  const conta = new Map();
  for (const lista of listaDeListas) {
    for (const item of new Set(lista)) conta.set(item, (conta.get(item) || 0) + 1);
  }
  return [...conta.entries()]
    .filter(([, n]) => n >= 2)
    .sort((a, b) => b[1] - a[1])
    .slice(0, quantos)
    .map(([termo, n]) => ({ termo, n }));
}

const DIAS = ['domingo', 'segunda', 'terça', 'quarta', 'quinta', 'sexta', 'sábado'];

/** A hora e o dia em Brasília (UTC-3), a partir do ISO que a API devolve. */
function emBrasilia(iso) {
  const t = Date.parse(iso);
  if (!Number.isFinite(t)) return null;
  const d = new Date(t - 3 * 3600 * 1000);
  return { dia: d.getUTCDay(), hora: d.getUTCHours() };
}

const FAIXAS = [
  ['até 1 min', 0, 60],
  ['1 a 3 min', 60, 180],
  ['3 a 5 min', 180, 300],
  ['5 a 8 min', 300, 480],
  ['8 a 12 min', 480, 720],
  ['12 a 20 min', 720, 1200],
  ['20 a 40 min', 1200, 2400],
  ['mais de 40 min', 2400, Infinity],
];

// ------------------------------------------------------------- o painel --

/**
 * @param itens   os vídeos que já estão no feed
 * @param alvo    quantos % do topo contam como "os que estouraram" (padrão 20)
 */
function painelDoNicho(itens, { nome = '', alvo = 20 } = {}) {
  const todos = (itens || []).filter((v) => v && v.id);
  if (todos.length < 12) {
    return { ok: false, lidos: todos.length, mensagem: 'Preciso de pelo menos 12 vídeos no feed para contar alguma coisa.' };
  }

  // Feed guardado antes destes campos existirem nao tem tag, legenda nem
  // forma de descricao. Dizer "0% tem tag" nesse caso seria mentira: o certo
  // e dizer que nao foi medido e pedir para recarregar a busca.
  const temCampo = {
    tags: todos.some((v) => Array.isArray(v.tags)),
    legenda: todos.some((v) => typeof v.legenda === 'boolean'),
    descricao: todos.some((v) => typeof v.descricaoTamanho === 'number'),
    canal: todos.some((v) => v.canalCriadoEm),
  };

  // --- 1. quem passou do tamanho do proprio canal ------------------------
  // Duas contas diferentes, e a tela diz qual e qual:
  //  a) views ÷ inscritos: vale para todo video cujo canal nao esconde a base
  //  b) views ÷ mediana do MESMO canal dentro desta amostra: so para canais
  //     com 5 ou mais videos aqui, senao a mediana nao significa nada
  const porCanal = new Map();
  for (const v of todos) {
    if (!v.canalId) continue;
    if (!porCanal.has(v.canalId)) porCanal.set(v.canalId, []);
    porCanal.get(v.canalId).push(v);
  }
  // A mediana BOA e a que veio da varredura do acervo: ela olhou os 50
  // ultimos uploads do canal. A do feed e remendo, porque quase todo canal
  // aparece aqui uma vez so. Usamos a boa quando existe.
  const medianaDoCanal = new Map();
  for (const [id, lista] of porCanal) {
    if (lista.length >= 5) medianaDoCanal.set(id, mediana(lista.map((v) => v.views)));
  }
  let comAcervo = 0;
  for (const v of todos) {
    if (v.vsCanal != null) { v.__vsCanal = v.vsCanal; comAcervo += 1; continue; }
    const base = medianaDoCanal.get(v.canalId);
    v.__vsCanal = base > 0 ? v.views / base : null;
  }

  // o ranking usa o multiplicador quando existe; senao, a velocidade
  const comNota = todos
    .map((v) => ({ v, nota: v.multiplicador != null ? v.multiplicador : (v.velocidade || 0) / 1000 }))
    .sort((a, b) => b.nota - a.nota);
  const quantosNoTopo = Math.max(5, Math.round(todos.length * (alvo / 100)));
  const topo = comNota.slice(0, quantosNoTopo).map((x) => x.v);
  const resto = comNota.slice(quantosNoTopo).map((x) => x.v);

  const foraDaBolha = todos.filter((v) => v.foraDaBolha).length;
  const bateramOCanal = todos.filter((v) => v.__vsCanal != null && v.__vsCanal >= 3).length;
  const comBaseDeCanal = todos.filter((v) => v.__vsCanal != null).length;

  // --- 2. a duracao que paga --------------------------------------------
  const duracoes = [];
  for (const [rotulo, de, ate] of FAIXAS) {
    const dentro = todos.filter((v) => v.segundos >= de && v.segundos < ate);
    if (dentro.length < 3) continue;
    const mult = dentro.map((v) => v.multiplicador).filter((n) => n != null);
    duracoes.push({
      rotulo,
      n: dentro.length,
      multiplicador: mult.length >= 3 ? arred(mediana(mult), 2) : null,
      views: Math.round(mediana(dentro.map((v) => v.views))),
      noTopo: topo.filter((v) => v.segundos >= de && v.segundos < ate).length,
    });
  }
  // A concentracao diz quantos, de cada 100 videos da faixa, estao no topo.
  // Ela aguenta melhor que a mediana quando a faixa esta cheia de video
  // mediano: a mediana afunda, a concentracao continua mostrando a faixa.
  for (const d of duracoes) d.concentracao = pct(d.noTopo, d.n);
  duracoes.sort((a, b) =>
    (b.multiplicador ?? -1) - (a.multiplicador ?? -1) || b.concentracao - a.concentracao);

  // --- 3. dia e hora de quem estourou -----------------------------------
  const horas = new Array(24).fill(0);
  const dias = new Array(7).fill(0);
  let comData = 0;
  for (const v of topo) {
    const q = emBrasilia(v.publicadoEm);
    if (!q) continue;
    comData += 1;
    horas[q.hora] += 1;
    dias[q.dia] += 1;
  }
  const horasFortes = horas
    .map((n, hora) => ({ hora, n }))
    .filter((x) => x.n > 0)
    .sort((a, b) => b.n - a.n)
    .slice(0, 4);
  const diasFortes = dias
    .map((n, i) => ({ dia: DIAS[i], n }))
    .filter((x) => x.n > 0)
    .sort((a, b) => b.n - a.n)
    .slice(0, 3);

  // --- 4. o formato do titulo, contado ----------------------------------
  const forma = (lista) => {
    if (!lista.length) return null;
    const t = lista.map((v) => String(v.titulo || ''));
    return {
      n: t.length,
      caracteres: Math.round(mediana(t.map((x) => x.length))),
      palavras: Math.round(mediana(t.map((x) => x.trim().split(/\s+/).length))),
      comecaComNumero: pct(t.filter((x) => /^\s*\d/.test(x)).length, t.length),
      pergunta: pct(t.filter((x) => x.includes('?')).length, t.length),
      caixaAlta: pct(t.filter((x) => /(^|\s)[A-ZÀ-Ý]{3,}(\s|$|[!?.,:])/.test(x)).length, t.length),
      doisPontos: pct(t.filter((x) => /[:|–—]/.test(x)).length, t.length),
      aspas: pct(t.filter((x) => /["“”']/.test(x)).length, t.length),
    };
  };

  const palavrasTopo = topo.map((v) => palavrasDe(v.titulo));
  const duplas = topo.map((v) => {
    const p = palavrasDe(v.titulo);
    return p.slice(0, -1).map((x, i) => `${x} ${p[i + 1]}`);
  });

  // --- 5. as tags que se repetem ----------------------------------------
  const tagsTopo = topo.map((v) => (v.tags || []).map((t) => semAcento(t).toLowerCase().trim()).filter(Boolean));
  const tagsResto = resto.map((v) => (v.tags || []).map((t) => semAcento(t).toLowerCase().trim()).filter(Boolean));
  const comTag = todos.filter((v) => (v.tags || []).length).length;

  const frequencia = (listas, termo) => listas.filter((l) => l.includes(termo)).length;
  const tags = maisFrequentes(tagsTopo, 18).map((x) => {
    const noTopo = pct(x.n, topo.length);
    const noResto = pct(frequencia(tagsResto, x.termo), Math.max(1, resto.length));
    return { ...x, noTopo, noResto, diferenca: arred(noTopo - noResto, 1) };
  });

  // --- 6, 7. legenda e descricao ----------------------------------------
  const comLegendaTopo = pct(topo.filter((v) => v.legenda).length, topo.length);
  const comLegendaResto = pct(resto.filter((v) => v.legenda).length, Math.max(1, resto.length));
  const descricao = {
    caracteres: Math.round(mediana(topo.map((v) => v.descricaoTamanho || 0))),
    comCapitulos: pct(topo.filter((v) => v.temCapitulos).length, topo.length),
    comCapitulosResto: pct(resto.filter((v) => v.temCapitulos).length, Math.max(1, resto.length)),
    links: Math.round(mediana(topo.map((v) => v.links || 0))),
    vazias: pct(topo.filter((v) => (v.descricaoTamanho || 0) < 40).length, topo.length),
  };

  // --- 8, 9. ritmo e idade do canal -------------------------------------
  // Quantos videos por mes o canal publicou desde que abriu. E media de vida
  // inteira, nao do mes passado: nao da para saber o ritmo de agora sem
  // varrer o acervo de cada um.
  const porMes = [];
  const idades = [];
  const ritmos = [];
  const vistos = new Set();
  for (const v of topo) {
    if (!v.canalId || vistos.has(v.canalId)) continue;
    vistos.add(v.canalId);
    const abriu = Date.parse(v.canalCriadoEm);
    if (!Number.isFinite(abriu)) continue;
    const meses = (Date.now() - abriu) / (30.44 * 86400000);
    if (meses < 1) continue;
    idades.push(meses);
    if (v.canalVideos > 0) porMes.push(v.canalVideos / meses);
  }
  // O intervalo real entre as postagens, medido nos uploads que a varredura
  // leu. Isto e o ritmo de agora; "videos por mes" e media da vida inteira e
  // faz canal parado parecer ativo.
  const vistosNoRitmo = new Set();
  for (const v of topo) {
    if (!v.canalId || vistosNoRitmo.has(v.canalId) || v.diasEntrePosts == null) continue;
    vistosNoRitmo.add(v.canalId);
    ritmos.push(v.diasEntrePosts);
  }

  // --- 10. o engajamento tipico deste nicho ------------------------------
  const engajamento = {
    nicho: arred(mediana(todos.map((v) => (v.engajamento || 0) * 100)), 2),
    topo: arred(mediana(topo.map((v) => (v.engajamento || 0) * 100)), 2),
  };

  return {
    ok: true,
    nome,
    lidos: todos.length,
    noTopo: topo.length,
    alvo,
    canais: porCanal.size,

    estouro: {
      foraDaBolha,
      foraDaBolhaPct: pct(foraDaBolha, todos.length),
      bateramOCanal,
      comBaseDeCanal,
      bateramOCanalPct: pct(bateramOCanal, Math.max(1, comBaseDeCanal)),
      comAcervo,
      multiplicadorDoTopo: arred(mediana(topo.map((v) => v.multiplicador).filter((n) => n != null)), 1),
      multiplicadorGeral: arred(mediana(todos.map((v) => v.multiplicador).filter((n) => n != null)), 1),
    },

    duracoes,
    horarios: { dias: diasFortes, horas: horasFortes, base: comData },
    titulos: { topo: forma(topo), resto: forma(resto) },
    palavras: maisFrequentes(palavrasTopo, 15),
    duplas: maisFrequentes(duplas, 8),
    temCampo,
    tags: temCampo.tags ? { lista: tags, comTagPct: pct(comTag, todos.length) } : null,
    legenda: temCampo.legenda ? { topo: comLegendaTopo, resto: comLegendaResto } : null,
    descricao: temCampo.descricao ? descricao : null,
    canal: temCampo.canal ? {
      videosPorMes: porMes.length >= 3 ? arred(mediana(porMes), 1) : null,
      idadeEmMeses: idades.length >= 3 ? Math.round(mediana(idades)) : null,
      diasEntrePosts: ritmos.length >= 3 ? arred(mediana(ritmos), 1) : null,
      canaisComRitmo: ritmos.length,
      amostra: idades.length,
    } : null,
    engajamento,
    em: Date.now(),
  };
}

/**
 * Transforma a contagem de dia e hora em janelas de postagem. Isto substitui
 * o palpite que o modelo dava ("pico padrao do publico brasileiro"): aqui a
 * janela sai da hora em que os videos que estouraram foram realmente
 * publicados. Continua sendo correlacao, e a nota diz isso.
 */
function janelasDePostagem(horarios) {
  if (!horarios || horarios.base < 5 || !horarios.horas.length) return null;

  const dois = (n) => String(n).padStart(2, '0');
  const faixa = (h) => `${dois(Math.max(0, h - 1))}h–${dois(Math.min(23, h + 1))}h`;
  const dias = horarios.dias.slice(0, 2).map((d) => d.dia);
  const nomeDosDias = dias.length ? dias.join(' e ') : 'qualquer dia';

  const shorts = horarios.horas.slice(0, 2)
    .map((x) => `${nomeDosDias} · ${faixa(x.hora)} (Brasília) — ${x.n} dos que estouraram subiram nessa hora`);

  const melhor = horarios.horas[0];
  return {
    medido: true,
    base: horarios.base,
    shorts,
    videoLongo: `${nomeDosDias} · ${faixa(melhor.hora)} (Brasília)`,
    nota: `Medido nos ${horarios.base} vídeos que mais estouraram no seu feed, não é pico genérico. `
      + 'É a hora em que quem ganhou publicou — não é prova de que a hora fez ganhar.',
  };
}

module.exports = { painelDoNicho, janelasDePostagem, emBrasilia, DIAS };
