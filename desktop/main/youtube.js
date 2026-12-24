'use strict';

/**
 * Cliente da YouTube Data API v3 e o calculo das metricas do ViralLens.
 *
 * Custo de quota por chamada: search.list = 100, videos.list = 1, channels.list = 1.
 * A cota padrao de uma chave e 10.000/dia, entao cada busca de nicho custa ~102.
 */

const fs = require('node:fs');
const path = require('node:path');

const BASE = 'https://www.googleapis.com/youtube/v3';

// ------------------------------------------------------------- catalogo ---

const CUSTO_BUSCA = 100;   // search.list: o que mais pesa na cota

/** Tabela de preco da API. Tudo que nao esta aqui custa 1. */
const precoDe = (caminho) => (caminho === '/search' ? CUSTO_BUSCA : 1);

// ------------------------------------------------------------ o guardado ---
//
// A lista de "em alta" nao muda de minuto em minuto, e o acervo de um canal
// muda menos ainda. Pagar de novo pela mesma resposta era o que fazia duas
// pesquisas comerem o dia inteiro. Guardamos a resposta em disco com prazo de
// validade por rota, e so a chamada que realmente sai para a rede custa cota.

let caminhoDoCache = '';
let memoria = null;
let relogioDeGravar = null;

/** main.js diz onde guardar; sem isso o cache simplesmente nao existe. */
function usarCache(caminho) {
  caminhoDoCache = caminho || '';
  memoria = null;
}

function cacheNaMao() {
  if (memoria) return memoria;
  memoria = {};
  if (caminhoDoCache) {
    try { memoria = JSON.parse(fs.readFileSync(caminhoDoCache, 'utf8')) || {}; } catch { memoria = {}; }
  }
  return memoria;
}

function agendarGravacao() {
  if (!caminhoDoCache || relogioDeGravar) return;
  relogioDeGravar = setTimeout(() => {
    relogioDeGravar = null;
    try {
      const m = cacheNaMao();
      const chaves = Object.keys(m);
      // teto para o arquivo nao virar um monstro: fora os mais velhos
      if (chaves.length > 1200) {
        chaves.sort((a, b) => (m[a].em || 0) - (m[b].em || 0));
        for (const k of chaves.slice(0, chaves.length - 900)) delete m[k];
      }
      fs.mkdirSync(path.dirname(caminhoDoCache), { recursive: true });
      fs.writeFileSync(caminhoDoCache, JSON.stringify(m));
    } catch { /* cache e conforto, nao obrigacao */ }
  }, 1500);
  if (relogioDeGravar.unref) relogioDeGravar.unref();
}

/** A chave ignora a chave da API: o guardado vale para qualquer uma. */
function assinatura(caminho, parametros) {
  const partes = Object.entries(parametros)
    .filter(([, v]) => v !== undefined && v !== null && v !== '')
    .map(([k, v]) => k + '=' + v)
    .sort();
  return caminho + '?' + partes.join('&');
}

/** Quanto tempo cada resposta continua valendo. */
const VALIDADE = {
  alta: 3 * 3600,        // em alta: o YouTube mesmo demora para mexer
  acervo: 6 * 3600,      // uploads de um canal
  canais: 12 * 3600,     // inscritos e total de views
  busca: 12 * 3600,      // a mais cara de todas: vale guardar o dia quase todo
};

const NICHOS = [
  { id: 'todos', nome: 'Todos', categoria: null },
  { id: '24', nome: 'Entretenimento', categoria: '24' },
  { id: '20', nome: 'Games', categoria: '20' },
  { id: '23', nome: 'Comédia', categoria: '23' },
  { id: '22', nome: 'Pessoas e vlogs', categoria: '22' },
  { id: '27', nome: 'Educação', categoria: '27' },
  { id: '28', nome: 'Tecnologia', categoria: '28' },
  { id: '26', nome: 'Como fazer', categoria: '26' },
  { id: '17', nome: 'Esportes', categoria: '17' },
  { id: '1', nome: 'Filmes e animação', categoria: '1' },
  { id: '25', nome: 'Notícias', categoria: '25' },

  // A API do YouTube so tem categoria larga: nao existe "categoria mistério".
  // Entao estes cinco filtram por PALAVRA, no titulo e nas tags, e usam a
  // categoria so para escolher de onde puxar. Sem isso virariam rotulo bonito
  // em cima de "Entretenimento".
  // FORTE: expressao que so existe no tema. Sozinha ja vale.
  // FRACO: palavra que o tema usa mas o resto do YouTube tambem. Precisa de
  // DUAS para valer — "RESOLVENDO MISTERIOS" tem so uma e cai fora; "O
  // MISTERIO DA MORTE" tem duas e fica.
  // Cada nicho tem o que DIGITAR na busca do YouTube, por idioma, e o que
  // precisa aparecer no TITULO para o video entrar. Sao coisas diferentes:
  // "mystery documentary full" e uma boa busca e um pessimo filtro de titulo.
  //
  // FORTE basta uma. FRACA precisa de duas. Raiz termina em *.
  { id: 'historias', nome: 'Histórias & Mistérios', categoria: '24',
    buscas: {
      pt: ['mistérios não resolvidos documentário', 'casos reais inexplicáveis', 'história real',
        'civilizações perdidas documentário', 'desaparecimentos sem explicação',
        'cidades abandonadas história', 'arquivos secretos da história', 'como aconteceu'],
      es: ['misterios sin resolver documental', 'casos reales inexplicables', 'historia real',
        'civilizaciones perdidas documental', 'desapariciones sin explicación'],
      en: ['mystery documentary full', 'true unexplained mysteries', 'ancient history mysteries',
        'unsolved disappearances documentary', 'deep sea unexplained mysteries',
        'lost civilizations documentary', 'dark historical events', 'declassified historical mysteries'],
    },
    // pt / es / en lado a lado: o feed puxa do mundo todo, e ate agora so o
    // portugues estava bem servido. "Misterios Inexplicables Reales" tinha uma
    // palavra na lista e caía; "The Alien Mysteries" tinha zero, porque
    // 'mystery' nao casa com 'mysteries' - plural ingles de y vira ies, e por
    // isso toda palavra inglesa aqui virou raiz.
    fortes: ['caso real', 'crime real', 'historia real', 'caso arquivado', 'caso nao resolvido',
      'nunca foi encontrad*', 'desaparecimento de', 'serial killer',
      'caso que chocou', 'civilizac* perdid*', 'civilizac* desaparecid*', 'cidade* abandonad*',
      'vilarejo* abandonad*', 'sem tripulacao', 'navio fantasma', 'arquivo* secreto*',
      'documento* secreto*', 'experimento* historico*', 'fotografia* misterios*',
      'personagen* esquecid*', 'manuscrito* proibid*', 'arqueologia inexplicavel',
      'segredo* da* piramide*', 'ilha* proibida*', 'lugar proibido',
      'caso* real*', 'sin resolver', 'sin explicacion', 'desaparici* de',
      'civilizacion* perdid*', 'ciudad* abandonad*', 'archivo* secreto*',
      'true story', 'untold story', 'myster* explained', 'myster* solved',
      'unsolv*', 'unexplain*', 'true crime', 'lost civilization*', 'declassified',
      'ancient myster*', 'myster* documentary', 'disappearance*', 'abandoned cit*',
      'ghost ship', 'cold case*', 'dark history', 'forbidden island'],
    fracos: ['misterio*', 'assassinato', 'morte', 'policia', 'crime', 'corpo', 'desaparecid*',
      'desapareceu', 'sumiu', 'enigma*', 'assombrad*', 'sobrenatural', 'inexplicav*',
      'suspeito', 'investigacao', 'testemunha', 'arquivo', 'caso', 'antiguidade',
      'ruina', 'tumba', 'farao', 'oculto', 'proibid*', 'sombri*', 'esquecid*',
      'segredo*', 'documentario', 'historia', 'abandonad*', 'curiosidade', 'piramide',
      'manuscrito', 'arqueologia', 'experimento', 'civilizacao', 'navio', 'ilha',
      'lenda*', 'conspiracao', 'teoria da conspiracao', 'o que aconteceu com',
      'inexplicabl*', 'desapareci*', 'desaparici*', 'embrujad*', 'leyenda*',
      'secreto*', 'antigua*', 'ocurrio', 'sucedio', 'arqueolog*',
      'myster*', 'secret*', 'ancient', 'missing', 'vanish*', 'haunt*', 'documentar*',
      'forgotten', 'ruin*', 'tomb*', 'pharaoh*', 'buried', 'untold', 'disappear*',
      'conspirac*', 'cover-up', 'coverup', 'legend*', 'creep*', 'chilling', 'eerie',
      'paranormal', 'what happened to', 'archaeolog*', 'excavat*', 'uncovered',
      'caught on camera', 'real footage'],
    fora: ['mansao misterio', 'liga misterio', 'desenho', 'infantil', 'brincadeira',
      'resolvendo misterios', 'caca palavras', 'atividades', 'escape room',
      'minecraft', 'roblox', 'gta', 'among us', 'free fire'] },

  { id: 'psicologia', nome: 'Psicologia', categoria: '27',
    buscas: {
      pt: ['psicologia do comportamento', 'comportamento humano', 'linguagem corporal',
        'sinais psicológicos', 'manipulação emocional', 'mente humana'],
      es: ['psicología del comportamiento', 'comportamiento humano', 'lenguaje corporal',
        'manipulación emocional', 'mente humana'],
      en: ['dark psychology', 'human behavior', 'body language', 'why people', 'psychology explained'],
    },
    fortes: ['inteligencia emocional', 'relacionamento abusiv*', 'saude mental',
      'comportamento humano', 'mente humana', 'linguagem corporal', 'sinais psicologic*',
      'manipulacao emocional', 'transtorno de', 'psicologia do', 'psicologia da', 'gaslighting',
      'dark psychology', 'human behavior', 'body language', 'why people', 'psychology of'],
    fracos: ['psicologia', 'ansiedade', 'narcisista', 'autoestima', 'terapia', 'trauma',
      'mente', 'emocional', 'depressao', 'burnout', 'cerebro', 'comportamento', 'sentimento',
      'manipulacao', 'empatia', 'inconsciente', 'psychology', 'behavior', 'mind', 'anxiety'],
    fora: ['horoscopo', 'signo', 'mapa astral'] },

  { id: 'habitos', nome: 'Hábitos & Foco', categoria: '27',
    buscas: {
      pt: ['hábitos e produtividade', 'rotina matinal', 'como ter disciplina',
        'detox de dopamina', 'parar de procrastinar', 'foco e concentração'],
      es: ['hábitos y productividad', 'rutina matutina', 'cómo tener disciplina',
        'detox de dopamina', 'dejar de procrastinar'],
      en: ['dopamine detox', 'morning routine', 'habits that changed my life',
        'productivity system', 'how to be disciplined'],
    },
    fortes: ['forca de vontade', 'acordar cedo', 'deep work', 'rotina matinal',
      'gestao do tempo', 'habitos atomicos', 'como criar um habito', 'parar de procrastinar',
      'detox de dopamina', 'dopamine detox', 'morning routine', 'habits that',
      'productivity system', 'how to be disciplined', 'atomic habits'],
    fracos: ['habito*', 'foco', 'produtividade', 'disciplina', 'rotina', 'procrastinacao',
      'autocontrole', 'concentracao', 'distracao', 'organizacao', 'meta', 'dopamina',
      'habit', 'focus', 'productivity', 'discipline', 'routine', 'dopamine'],
    fora: ['rotina de skincare', 'rotina de treino', 'foco no jogo', 'rotina de maquiagem'] },

  { id: 'financas', nome: 'Finanças', categoria: '27',
    buscas: {
      pt: ['finanças pessoais', 'erros financeiros', 'educação financeira',
        'como economizar dinheiro', 'juros do cartão de crédito', 'renda extra'],
      es: ['finanzas personales', 'errores de dinero', 'educación financiera',
        'cómo ahorrar dinero', 'libertad financiera'],
      en: ['personal finance', 'money mistakes', 'saving money', 'financial freedom', 'credit card debt'],
    },
    fortes: ['financas pessoais', 'erro* financeiro*', 'educacao financeira', 'renda extra',
      'juros compostos', 'liberdade financeira', 'sair das dividas', 'reserva de emergencia',
      'como investir', 'ficar rico', 'cartao de credito', 'como economizar',
      'personal finance', 'money mistakes', 'saving money', 'financial freedom',
      'credit card debt', 'how to invest'],
    fracos: ['financas', 'dinheiro', 'investir', 'investimento', 'divida', 'juros',
      'aposentadoria', 'economizar', 'salario', 'rico', 'poupanca', 'renda', 'banco',
      'cartao', 'gastar', 'orcamento', 'money', 'finance', 'invest*', 'debt', 'savings'],
    fora: ['pegadinha', 'prank', 'achei dinheiro', 'dinheiro falso', 'dinheiro no jogo'] },

  { id: 'tech', nome: 'Tech & IA', categoria: '28',
    buscas: {
      pt: ['ferramentas de inteligência artificial', 'inteligência artificial explicada',
        'automação com ia', 'produtividade com ia', 'chatgpt na prática'],
      es: ['herramientas de inteligencia artificial', 'inteligencia artificial explicada',
        'automatización con ia', 'chatgpt en la práctica'],
      en: ['ai tools', 'artificial intelligence explained', 'tech explained',
        'productivity apps', 'ai automation'],
    },
    fortes: ['inteligencia artificial', 'ia generativa', 'aprendizado de maquina', 'chatgpt',
      'computacao quantica', 'visao computacional', 'modelo de linguagem', 'ferramenta* de ia',
      'ferramenta* ia', 'automacao com ia', 'produtividade com ia',
      'artificial intelligence', 'ai tools', 'tech explained', 'machine learning',
      'ai automation', 'productivity apps', 'large language model'],
    fracos: ['tecnologia', 'programacao', 'gadget', 'robo', 'automacao', 'notebook',
      'celular', 'software', 'algoritmo', 'processador', 'placa de video', 'linux',
      'aplicativo', 'ferramenta', 'tech', 'app', 'software', 'automation'],
    fora: ['unboxing de brinquedo', 'robo de brinquedo', 'robo aspirador barato'] },
];

const semAcento = (t) => String(t || '').normalize('NFD').replace(/[\u0300-\u036f]/g, '').toLowerCase();

/**
 * ============================ as peneiras de titulo =======================
 *
 * Nicho e palavra-chave olham SO O TITULO. Testei com tag junto e o feed de
 * "Histórias & Mistérios" veio com trailer de Zelda e short de comedia: quatro
 * dos sete piores entraram por tag, nenhum deles tinha a palavra no titulo.
 * Tag quem escreve e o dono do video, e todo mundo enche de palavra que da
 * audiencia. Titulo e o que o video diz que e.
 *
 * Termo de uma palavra casa com a palavra inteira, senao "foco" acharia
 * "fofoca" e "enigma" acharia "enigmatico".
 */
// o que o usuario digita pode ter parentese, mais, interrogacao: sem escapar,
// uma palavra-chave dessas quebra a expressao regular e derruba a peneira
const escaparRegex = (s) => String(s).replace(/[.+?^${}()|[\]\\]/g, '\\$&');

/**
 * Monta o testador de termo contra UM titulo. Tres jeitos de casar, e o
 * proprio termo diz qual:
 *   "caso real"   expressao: tem que aparecer inteira
 *   "assombrad*"  raiz: pega assombrado, assombrada, assombrados
 *   "piramide"    palavra: pega piramide e piramides, mas nao piramidal
 * Sem o terceiro, "piramide" nao achava "piramides" e metade da lista ficava
 * morta sem ninguem perceber.
 *
 * Usado pelo nicho e pela palavra-chave que o usuario digita: as duas peneiras
 * casam igual, senao o mesmo termo valeria num lugar e nao no outro.
 */
function ondeBate(titulo) {
  const alvo = semAcento(titulo || '');
  // raiz vira curinga; o resto do termo e literal
  const comRaiz = (t) => t.split('*').map(escaparRegex).join('[a-z0-9]*');
  const limpo = (m) => String(m || '').replace(/^[^a-z0-9]+|[^a-z0-9]+$/g, '');
  return (t) => {
    const termo = semAcento(t).trim();
    if (termo.replace(/\*/g, '').length < 2) return '';
    if (termo.includes(' ')) {
      // expressao sem raiz: basta aparecer inteira
      if (!termo.includes('*')) return alvo.includes(termo) ? termo : '';
      // com raiz no meio: "civilizac* perdid*" pega civilizacoes perdidas
      return limpo(alvo.match(new RegExp(comRaiz(termo)))?.[0]);
    }
    if (termo.endsWith('*')) {
      return limpo(alvo.match(new RegExp(`(^|[^a-z0-9])${comRaiz(termo.slice(0, -1))}[a-z0-9]*`))?.[0]);
    }
    return limpo(alvo.match(new RegExp(`(^|[^a-z0-9])${escaparRegex(termo)}(s|es)?([^a-z0-9]|$)`))?.[0]);
  };
}

/** O mesmo teste, so dizendo sim ou nao. */
function baterContra(titulo) {
  const onde = ondeBate(titulo);
  return (t) => Boolean(onde(t));
}

/**
 * Limpa a lista de palavras-chave da tela: aceita texto com virgula ou um
 * array, tira repetida, tira o que e curto demais para peneirar (uma letra
 * sozinha casa com meio YouTube).
 */
function limparPalavras(palavras) {
  const bruto = Array.isArray(palavras) ? palavras : String(palavras || '').split(/[,;\n]/);
  const vistas = new Set();
  const limpas = [];
  for (const t of bruto) {
    const termo = String(t || '').trim().replace(/\s+/g, ' ');
    if (termo.replace(/\*/g, '').length < 2) continue;
    const chave = semAcento(termo);
    if (vistas.has(chave)) continue;
    vistas.add(chave);
    limpas.push(termo);
  }
  return limpas;
}

// palavrinha que nao diz nada sozinha, e que nao pode contar como acerto
const PARADAS = new Set([
  'de', 'da', 'do', 'das', 'dos', 'e', 'o', 'a', 'os', 'as', 'em', 'no', 'na',
  'um', 'uma', 'que', 'com', 'para', 'por', 'ao', 'the', 'of', 'and', 'or',
  'in', 'on', 'to', 'for', 'is', 'it', 'an', 'el', 'la', 'los', 'las', 'y',
]);

/**
 * Frase que o USUARIO digitou nao exige casamento exato.
 *
 * Este foi o bug que matou a primeira versao: o usuario colou os termos de
 * busca do nicho ("mystery documentary full", "lost civilizations
 * documentary") e o feed voltou vazio, porque so passaria um titulo que fosse
 * literalmente aquela frase. Termo de busca e uma coisa; titulo e outra.
 *
 * Agora conta quantas palavras da frase aparecem no titulo, em qualquer
 * ordem, e cobra METADE delas, nunca menos que duas:
 *
 *   "buraco negro"                 as duas       -> Buracos negros explicados
 *   "mystery documentary full"     duas de tres  -> ... | Full Documentary
 *   "deep sea unexplained mysteries" duas de quatro
 *
 * Frase com asterisco continua exata: ali o usuario escreveu um desenho e e
 * esse desenho que ele quer. A lista do nicho tambem continua exata - ela foi
 * escrita para filtrar titulo, e afrouxar ela traria o lixo de volta.
 */
function casaComFrase(bate, frase) {
  const partes = semAcento(frase).split(/[^a-z0-9*]+/).filter((p) => p && !PARADAS.has(p));
  if (partes.length < 2) return bate(frase);
  const acertos = partes.filter((p) => bate(p)).length;
  return acertos >= Math.min(partes.length, Math.max(2, Math.ceil(partes.length / 2)));
}

/**
 * O titulo tem alguma das palavras que o usuario pediu? Basta UMA.
 *
 * Antes do titulo, porem, vale a busca: video que o YouTube devolveu QUANDO
 * procuramos por aquela palavra ja e resposta dela. Era o segundo lado do
 * mesmo bug - a gente pagava 100 de cota para perguntar e depois jogava a
 * resposta fora porque o titulo nao repetia a pergunta.
 *
 * A lista do nicho nao entra aqui: a palavra digitada e mais especifica que o
 * nicho, e exigir as duas nao sobra nada.
 *
 * O lixo universal continua fora - clipe, trailer, gameplay. Testei com
 * "universo" e sem isto o feed veio com "Mestres Do Universo | Trailer
 * Dublado" e um short de Minecraft no topo. Mas se a palavra que o usuario
 * digitou FOR uma dessas, ela manda: quem pede "minecraft" quer minecraft.
 */
function casaComPalavras(item, palavras) {
  if (!palavras || !palavras.length) return true;
  const bate = baterContra(item.titulo || '');

  const veioDaBusca = (item.achadoPor || []).map(semAcento);
  const respondeu = (t) => {
    const termo = semAcento(t);
    if (veioDaBusca.includes(termo)) return true;
    // o asterisco nao vai para a busca do YouTube: compara sem ele
    const semEstrela = termo.replace(/\*/g, ' ').replace(/\s+/g, ' ').trim();
    return semEstrela ? veioDaBusca.includes(semEstrela) : false;
  };

  if (!palavras.some((t) => respondeu(t) || (t.includes(' ') && !t.includes('*') ? casaComFrase(bate, t) : bate(t)))) return false;

  // Pediu alguma palavra desse mundo? Entao e nele que ele quer cavar, e o
  // corte inteiro sai do caminho - cortar "clipe oficial" de quem pediu
  // "musica" seria o app discutindo com o usuario.
  const pedidas = palavras.map(semAcento).filter((p) => p.length >= 4);
  const pediuLixo = pedidas.some((p) => FORA_DE_TODOS.some((t) => {
    const lixo = semAcento(t);
    return lixo.includes(p) || p.includes(lixo);
  }));
  if (pediuLixo) return true;

  return !FORA_DE_TODOS.some(bate);
}

/** Em quais dos nichos de palavra este video cai. Para o feed de "Todos". */
function nichosDoItem(item) {
  const achados = [];
  for (const n of NICHOS) {
    if (!n.fortes && !n.fracos) continue;
    if (casaComNicho(item, n)) achados.push(n.id);
  }
  return achados;
}

function casaComNicho(item, nicho, foraExtra = []) {
  const bate = baterContra(item.titulo || '');

  const fora = [...FORA_DE_TODOS, ...(nicho.fora || []), ...foraExtra];
  if (fora.some(bate)) return false;

  // Uma expressao forte ja basta: "caso real" nao é outra coisa.
  if ((nicho.fortes || []).some(bate)) return true;

  // Palavra fraca sozinha nao vale. "RESOLVENDO MISTERIOS" tem so uma e e
  // vlog infantil; "O MISTERIO DA MORTE" tem duas e e o que o usuario quer.
  //
  // Conta palavra do TITULO, nao entrada da lista: 'secret*' e 'secreto*'
  // pegam a mesma palavra de "amigo secreto", e contando entradas isso virava
  // duas fracas e um amigo secreto entrava em Historias & Misterios.
  const onde = ondeBate(item.titulo || '');
  const distintas = new Set((nicho.fracos || []).map(onde).filter(Boolean));
  return distintas.size >= 2;
}

// o que nunca e nenhum destes cinco nichos, por mais que a palavra apareca
// Filme inteiro de outra pessoa nao e formato que se refaz: entrou pela busca
// ("A Piano Tune Exposed A Cold Blooded Killer | Cuttputlli", "Antakshari |
// Full Movie") num teste de Historias & Misterios e nao serve para nada aqui.
const FORA_DE_TODOS = ['musica', 'clipe oficial', 'trailer', 'gameplay', 'minecraft',
  'roblox', 'free fire', 'lyric', 'full movie', 'filme completo', 'pelicula completa',
  'full episode', 'episodio completo', 'full length movie'];

const PAISES = [
  { id: 'todos', nome: 'Todos os países', bandeira: '🌎' },
  { id: 'BR', nome: 'Brasil', bandeira: '🇧🇷' },
  { id: 'US', nome: 'Estados Unidos', bandeira: '🇺🇸' },
  { id: 'IN', nome: 'Índia', bandeira: '🇮🇳' },
  { id: 'MX', nome: 'México', bandeira: '🇲🇽' },
  { id: 'ES', nome: 'Espanha', bandeira: '🇪🇸' },
  { id: 'PT', nome: 'Portugal', bandeira: '🇵🇹' },
  { id: 'GB', nome: 'Reino Unido', bandeira: '🇬🇧' },
  { id: 'ID', nome: 'Indonésia', bandeira: '🇮🇩' },
  { id: 'PH', nome: 'Filipinas', bandeira: '🇵🇭' },
  { id: 'JP', nome: 'Japão', bandeira: '🇯🇵' },
  { id: 'KR', nome: 'Coreia do Sul', bandeira: '🇰🇷' },
  { id: 'NG', nome: 'Nigéria', bandeira: '🇳🇬' },
];

// Faixas de duracao, em segundos.
const DURACOES = {
  qualquer: [0, Infinity],
  curto: [0, 180],
  medio: [180, 1200],
  longo: [1200, Infinity],
};

// Faixas de inscritos do canal.
const CANAIS = {
  todos: [0, Infinity],
  pequeno: [0, 100000],
  medio: [100000, 1000000],
  grande: [1000000, Infinity],
};

const VIEWS = {
  qualquer: 0,
  '100k': 100000,
  '500k': 500000,
  '1m': 1000000,
  '10m': 10000000,
};

// ------------------------------------------------------------- chamadas ---

class ErroYouTube extends Error {
  constructor(mensagem, codigo, motivo) {
    super(mensagem);
    this.codigo = codigo;
    this.motivo = motivo;
  }
}

/**
 * Uma chave solta tambem serve: vira carteira de uma chave so. Assim nenhuma
 * das dezenas de chamadas deste arquivo precisou mudar.
 */
function carteiraDe(chave) {
  if (chave && typeof chave === 'object' && typeof chave.atual === 'function') return chave;
  return { atual: () => String(chave || ''), trocar: () => false, gastou: () => {}, quantas: chave ? 1 : 0 };
}

async function chamar(caminho, parametros, chave, opcoes = {}) {
  const bolso = carteiraDe(chave);
  const aChave = bolso.atual();
  if (!aChave) throw new ErroYouTube('Falta a chave da YouTube Data API.', 0, 'semChave');

  // Resposta ainda no prazo: devolve sem pagar nada. 'cobrar' so e chamado
  // quando a requisicao de fato sai, entao a cota conta o que foi gasto.
  const validade = Number(opcoes.cache) || 0;
  const k = validade && caminhoDoCache ? assinatura(caminho, parametros) : '';
  if (k) {
    const g = cacheNaMao()[k];
    if (g && Date.now() - g.em < validade * 1000) {
      if (opcoes.aoAproveitar) opcoes.aoAproveitar(precoDe(caminho));
      return g.corpo;
    }
  }

  // Cobra ANTES de sair: varias frentes correm juntas e, se o custo so
  // entrasse depois, todas passariam na conferencia do teto ao mesmo tempo.
  const preco = precoDe(caminho);
  if (opcoes.cobrar) opcoes.cobrar(preco);
  bolso.gastou(preco);
  // chamada que o Google recusa na porta nao consome cota: o que foi cobrado volta
  const devolver = () => { if (opcoes.cobrar) opcoes.cobrar(-preco); bolso.gastou(-preco); };

  const url = new URL(BASE + caminho);
  for (const [k, v] of Object.entries(parametros)) {
    if (v !== undefined && v !== null && v !== '') url.searchParams.set(k, String(v));
  }
  url.searchParams.set('key', aChave);

  let resposta;
  try {
    resposta = await fetch(url, { headers: { Accept: 'application/json' } });
  } catch (erro) {
    // nem chegou ao Google: internet caida, DNS, proxy
    devolver();
    throw new ErroYouTube('Não deu para falar com o YouTube: ' + erro.message, 0, 'semRede');
  }
  const corpo = await resposta.json().catch(() => ({}));

  if (!resposta.ok) {
    const erro = corpo?.error?.errors?.[0] || {};
    const motivo = erro.reason || '';
    let mensagem = corpo?.error?.message || `A API do YouTube respondeu ${resposta.status}.`;
    if (motivo === 'quotaExceeded') mensagem = 'A cota diária da sua chave do YouTube acabou. Ela volta à meia-noite no horário do Pacífico.';
    if (motivo === 'keyInvalid' || motivo === 'badRequest') mensagem = 'A chave da YouTube Data API não foi aceita. Confira se ela está certa e se a API v3 está ativada no projeto.';
    if (motivo === 'accessNotConfigured') mensagem = 'A YouTube Data API v3 não está ativada no projeto dessa chave.';

    // Recusa de porta (chave errada, API desligada, pedido malformado) nao
    // desconta da cota do dia. Cota estourada, sim: essa fica cobrada.
    if (motivo !== 'quotaExceeded' && motivo !== 'rateLimitExceeded') devolver();

    // Chave no teto e ainda ha outra na carteira: passa a bola e refaz a
    // mesma chamada. O usuario nao precisa saber que a chave virou.
    if (motivo === 'quotaExceeded' && bolso.trocar()) {
      return chamar(caminho, parametros, bolso, opcoes);
    }

    throw new ErroYouTube(mensagem, resposta.status, motivo);
  }

  if (k) {
    cacheNaMao()[k] = { em: Date.now(), corpo };
    agendarGravacao();
  }
  return corpo;
}

/** videos.list aceita no maximo 50 ids por chamada. */
function emBlocos(lista, tamanho) {
  const blocos = [];
  for (let i = 0; i < lista.length; i += tamanho) blocos.push(lista.slice(i, i + tamanho));
  return blocos;
}

// ------------------------------------------------------------- metricas ---

/** PT8M31S -> 511 */
function duracaoEmSegundos(iso) {
  const m = /^P(?:(\d+)D)?T?(?:(\d+)H)?(?:(\d+)M)?(?:(\d+)S)?$/.exec(iso || '');
  if (!m) return 0;
  return Number(m[1] || 0) * 86400 + Number(m[2] || 0) * 3600 + Number(m[3] || 0) * 60 + Number(m[4] || 0);
}

function horasDesde(iso) {
  const t = Date.parse(iso);
  if (!Number.isFinite(t)) return 1;
  return Math.max(1, (Date.now() - t) / 3600000);
}

/**
 * As metricas que o app mostra. A "chance ao recriar" e uma heuristica nossa,
 * nao um numero do YouTube: ela mistura o quanto o video estourou acima do
 * tamanho do canal, a velocidade, o engajamento e o quanto o formato e refazivel.
 */
function medir(video, canal) {
  const views = Number(video.statistics?.viewCount || 0);
  const likes = Number(video.statistics?.likeCount || 0);
  const comentarios = Number(video.statistics?.commentCount || 0);
  const segundos = duracaoEmSegundos(video.contentDetails?.duration);
  const horas = horasDesde(video.snippet?.publishedAt);

  // Canal escondido, ou que nao conseguimos ler: sem base nao da para dizer que
  // o video estourou. Melhor admitir que nao sabemos do que inventar um 20.000x.
  const ocultos = Boolean(canal?.statistics?.hiddenSubscriberCount);
  const brutos = Number(canal?.statistics?.subscriberCount || 0);
  const baseConhecida = Boolean(canal) && !ocultos && brutos > 0;
  const inscritos = baseConhecida ? brutos : 0;

  // quantas vezes o video passou do tamanho do canal
  const multiplicador = baseConhecida ? views / Math.max(inscritos, 1000) : null;

  // views por hora desde que subiu
  const velocidade = views / horas;

  // engajamento visivel
  const engajamento = views > 0 ? (likes + comentarios) / views : 0;

  // Anuncio pago comprado em massa: milhoes de views com quase nenhum like.
  // Medimos 44 milhoes de views com 4 likes; video organico fica entre 0,3% e 1,4%.
  // Isso nao e viral e nao da para refazer, entao sai do feed.
  const provavelAnuncio = views >= 200000 && engajamento < 0.0005;

  // estourou muito alem da propria base de inscritos
  const foraDaBolha = inscritos > 0 && views >= inscritos * 10;

  // ---- chance ao recriar (0 a 100) ----
  // Estourar num canal pequeno diz que o formato puxou, nao o nome.
  // sem base conhecida nao da para premiar nem punir: fica no meio
  const pesoOutlier = baseConhecida
    ? Math.min(1, Math.log10(Math.max(multiplicador, 0.1) + 1) / Math.log10(51))
    : 0.5;
  const pesoCanalPequeno = inscritos > 0 ? Math.min(1, Math.max(0, 1 - Math.log10(Math.max(inscritos, 1000)) / 7)) : 0.5;
  const pesoVelocidade = Math.min(1, Math.log10(Math.max(velocidade, 1)) / 5);
  const pesoEngajamento = Math.min(1, engajamento / 0.08);
  // formatos curtos e medios sao mais faceis de refazer
  const pesoFormato = segundos === 0 ? 0.5 : segundos <= 180 ? 1 : segundos <= 1200 ? 0.8 : 0.45;
  // video muito velho ja passou da janela de oportunidade
  const pesoFrescor = Math.min(1, Math.max(0.2, 1 - horas / (24 * 30)));

  const chance = Math.round(100 * (
    0.34 * pesoOutlier +
    0.22 * pesoCanalPequeno +
    0.16 * pesoVelocidade +
    0.12 * pesoEngajamento +
    0.10 * pesoFormato +
    0.06 * pesoFrescor
  ));

  // O que conta como outlier muda com o tamanho do canal: um canal de 2 milhoes
  // fazer 0,8x a base ja e feito; um de 5 mil fazer 0,8x e um dia normal.
  const porte = !baseConhecida ? 'desconhecido'
    : inscritos < 100000 ? 'pequeno'
    : inscritos < 1000000 ? 'medio' : 'grande';

  const outlierForte = baseConhecida && (
    porte === 'pequeno' ? multiplicador >= 2
      : porte === 'medio' ? multiplicador >= 1.5
      : multiplicador >= 0.8
  );

  // o motivo em uma linha, para o selo do card
  const sinalViral =
    porte === 'pequeno' && multiplicador >= 5 ? 'Explosão fora da bolha'
      : porte === 'pequeno' && multiplicador >= 2 ? 'Outlier de canal pequeno'
      : porte === 'medio' && multiplicador >= 2.5 ? 'Acima da base média'
      : engajamento >= 0.06 ? 'Engajamento extraordinário'
      : porte === 'grande' && multiplicador >= 1 ? 'Superou toda a base'
      : porte === 'grande' && views >= 500000 ? 'Impulso de base grande'
      : velocidade >= 50000 ? 'Velocidade de pico'
      : 'Alta tração orgânica';

  return {
    views,
    likes,
    comentarios,
    inscritos,
    baseConhecida,
    porte,
    outlierForte,
    sinalViral,
    ehShort: segundos >= 1 && segundos <= 62,
    segundos,
    horas,
    multiplicador,
    velocidade,
    engajamento,
    foraDaBolha,
    provavelAnuncio,
    chance: Math.max(1, Math.min(99, chance)),
  };
}

function tamanhoDoCanal(inscritos) {
  if (inscritos < 100000) return 'pequeno';
  if (inscritos < 1000000) return 'medio';
  return 'grande';
}

// --------------------------------------------------------------- buscas ---

/** Roda as tarefas com um teto de chamadas ao mesmo tempo. */
async function emParalelo(tarefas, limite) {
  const fila = [...tarefas];
  const trabalhadores = Array.from({ length: Math.min(limite, fila.length) }, async () => {
    while (fila.length) await fila.shift()(fila);
  });
  await Promise.all(trabalhadores);
}

/** As categorias varridas quando o nicho e "todos". */
// Musica saiu dos nichos a pedido: tambem nao entra na varredura ampla.
const CATEGORIAS_AMPLAS = [null, '24', '20', '23', '22', '17', '27', '1', '26', '28', '25'];

/**
 * O que se fala em cada pais. Quando o usuario escolhe um pais, um video com
 * idioma declarado que nao bate e descartado - senao "Brasil" vem cheio de
 * tailandes e espanhol, que e o que a lista de "em alta" do YouTube devolve.
 */
const IDIOMAS_DO_PAIS = {
  BR: ['pt'], PT: ['pt'],
  US: ['en'], GB: ['en'], NG: ['en'],
  ES: ['es'], MX: ['es'],
  IN: ['hi', 'en', 'ta', 'te', 'bn', 'mr', 'kn', 'ml', 'pa', 'gu'],
  ID: ['id'], PH: ['en', 'tl', 'fil'], JP: ['ja'], KR: ['ko'],
};

/** Os paises varridos quando o filtro e "todos os paises". */
const REGIOES_AMPLAS = PAISES.filter((p) => p.id !== 'todos').map((p) => p.id);

const ORDENADORES = {
  outlier: (a, b) => (b.multiplicador ?? -1) - (a.multiplicador ?? -1),
  chance: (a, b) => b.chance - a.chance,
  velocidade: (a, b) => b.velocidade - a.velocidade,
  views: (a, b) => b.views - a.views,
  engajamento: (a, b) => b.engajamento - a.engajamento,
  recentes: (a, b) => a.horas - b.horas,
};

const ordenar = (itens, ordem) => [...itens].sort(ORDENADORES[ordem] || ORDENADORES.outlier);

/**
 * Procura videos que estouraram.
 *
 * Duas fontes, nessa ordem:
 *
 *  1. "Em alta" (videos.list chart=mostPopular). Custa 1 de quota por pagina de 50,
 *     mas e raso: cada pais tem umas 200 no total, e por categoria tem bem menos.
 *     Por isso varremos a lista GERAL de cada pais e peneiramos o nicho aqui dentro.
 *
 *  2. Catalogo (search.list order=viewCount). Essa e funda de verdade - centenas por
 *     pais e nicho - mas custa 100 de quota por pagina. Ela roda ate juntar `alvo`
 *     videos aprovados ou gastar `orcamento`, o que vier primeiro.
 *
 * A chave tem 10.000 de quota por dia. Com o orcamento padrao de 3.000, dah umas
 * tres buscas fundas por dia, fora as de "em alta", que sao quase de graca.
 */
/**
 * Um video passa se declara um idioma do pais, ou se nao declara idioma nenhum
 * (nesse caso o beneficio da duvida fica com o canal, que ja veio da regiao).
 */
function falaOIdioma(item, idiomas) {
  if (!idiomas) return true;
  const declarado = item.idioma;
  if (!declarado) return true;
  const raiz = String(declarado).toLowerCase().split('-')[0];
  return idiomas.includes(raiz);
}

/**
 * As regras que um video precisa cumprir, tiradas dos filtros da tela.
 *
 * Fica fora da busca de proposito: a peneira do acervo do dia usa ESTA MESMA
 * conta. Se cada uma tivesse a sua, a tela mostraria um numero ao trocar de
 * nicho e outro ao recarregar, e ninguem ia entender por que.
 */
/**
 * O que vai no campo de busca do YouTube, no idioma que faz sentido para o
 * pais escolhido. Pais que fala portugues recebe os termos em portugues; o
 * resto recebe os em ingles, que e onde esta o acervo grande de documentario.
 * Pais "todos" recebe os dois, intercalados.
 */
function termosDeBusca(nicho, idiomasAlvo) {
  if (!nicho) return [undefined];
  const b = nicho.buscas;
  if (!b) return (nicho.fortes || []).slice(0, 4);
  if (Array.isArray(b)) return b.slice(0, 4);

  const pt = (b.pt || []).slice(0, 4);
  const es = (b.es || []).slice(0, 4);
  const en = (b.en || []).slice(0, 4);

  if (!idiomasAlvo) {
    // sem pais escolhido: intercala portugues e ingles, que e onde esta o
    // grosso do que da para refazer aqui
    const juntos = [];
    for (let i = 0; i < Math.max(pt.length, en.length) && juntos.length < 4; i += 1) {
      if (pt[i]) juntos.push(pt[i]);
      if (en[i] && juntos.length < 4) juntos.push(en[i]);
    }
    return juntos.length ? juntos : [undefined];
  }

  // Ingles e o padrao de quem nao fala portugues nem espanhol: Japao, Coreia,
  // India, Indonesia. E onde ha mais documentario do tema, e o titulo em
  // ingles ainda passa pelo filtro, porque as palavras inglesas estao na lista.
  const escolhidos = idiomasAlvo.includes('pt') ? pt
    : idiomasAlvo.includes('es') ? es
    : en;
  return escolhidos.length ? escolhidos : (en.length ? en : [undefined]);
}

function regrasDoFiltro({ nicho = 'todos', pais = 'todos', duracao = 'qualquer', canal = 'todos', views = 'qualquer', dias = 90, palavras = [] } = {}) {
  const escolhido = nicho === 'todos' ? null : NICHOS.find((n) => n.id === nicho);
  const [durMin, durMax] = DURACOES[duracao] || DURACOES.qualquer;
  const [subMin, subMax] = CANAIS[canal] || CANAIS.todos;
  return {
    palavrasAlvo: limparPalavras(palavras),
    catAlvo: escolhido?.categoria || null,
    nichoDePalavra: (escolhido?.fortes || escolhido?.fracos) ? escolhido : null,
    durMin, durMax, subMin, subMax,
    viewsMin: VIEWS[views] ?? 0,
    idiomasAlvo: pais === 'todos' ? null : (IDIOMAS_DO_PAIS[pais] || null),
    desdeQuando: dias ? Date.now() - dias * 86400000 : 0,
  };
}

/**
 * Com palavra-chave digitada, quem manda e ela: e mais especifica que o nicho.
 * Pedir "buraco negro" DENTRO de Tech & IA e esperar que o titulo tambem tenha
 * duas palavras da lista do nicho nao sobra nada - e o usuario ja disse o que
 * queria. O nicho entao vale so para dizer de onde puxar (a categoria) e o que
 * digitar na busca quando nao ha palavra nenhuma.
 */
function passaNoFiltro(i, r) {
  const palavras = r.palavrasAlvo || [];
  return !i.provavelAnuncio
    && (palavras.length
      ? casaComPalavras(i, palavras)
      : (r.nichoDePalavra
        ? casaComNicho(i, r.nichoDePalavra)
        : (!r.catAlvo || String(i.categoria) === r.catAlvo)))
    && falaOIdioma(i, r.idiomasAlvo)
    && i.segundos >= r.durMin && i.segundos < r.durMax
    && i.inscritos >= r.subMin && i.inscritos < r.subMax
    && i.views >= r.viewsMin
    && (!r.desdeQuando || !i.publicadoEm || Date.parse(i.publicadoEm) >= r.desdeQuando);
}

/**
 * Peneira o que ja foi lido hoje, sem tocar na rede e sem gastar um ponto de
 * cota. E o que faz trocar de nicho ser de graca: os videos ja estao aqui.
 */
function peneirar(itens, opcoes = {}) {
  const r = regrasDoFiltro(opcoes);
  const passaram = (itens || []).filter((i) => i && i.id && passaNoFiltro(i, r));
  return arrumarPara(ordenar(passaram, opcoes.ordem || 'outlier'), opcoes);
}

/** Em que nichos de palavra este video cai. Vazio quando nao cai em nenhum. */
function marcarNichos(itens) {
  for (const i of itens) if (!i.nichos) i.nichos = nichosDoItem(i);
  return itens;
}

/**
 * O acabamento da lista: em "Todos", cada video sai dizendo em que nicho ele
 * cai. E o que permite a tela mostrar video de CADA nicho, em vez de uma lista
 * onde o nicho mais barulhento toma tudo. Intercalar quem intercala e a tela,
 * porque e ela quem reordena por ultimo.
 */
function arrumarPara(itens, opcoes = {}) {
  if ((opcoes.nicho || 'todos') === 'todos') marcarNichos(itens);
  return itens;
}

async function descobrir(opcoes, chave, { aoProgresso, aoLote } = {}) {
  const {
    nicho = 'todos',
    pais = 'todos',
    duracao = 'qualquer',
    canal = 'todos',
    views = 'qualquer',
    ordem = 'outlier',
    dias = 90,
    termo = '',
    palavras = [],
    paginas = 4,
    limite = 1500,
    jaVistos = [],
    orcamento = 3000,
    alvo = 400,
    soCatalogo = false,
    pulo = 0,
    canaisPulados = 0,
    canaisPorVez = 150,
  } = opcoes || {};

  // quantos canais ainda tem acervo por varrer, para a tela saber se vale insistir
  let canaisRestantes = 0;

  const regioes = pais === 'todos' ? REGIOES_AMPLAS : [pais];
  // Nicho por palavra nao exige a categoria: caso real tanto aparece em
  // Entretenimento quanto em Noticias. A categoria so guia de onde puxar.
  const regras = regrasDoFiltro(opcoes);
  const { catAlvo, nichoDePalavra, idiomasAlvo, palavrasAlvo } = regras;

  // Quantas palavras-chave viram busca paga no YouTube. Peneirar o que ja foi
  // lido hoje aceita quantas o usuario quiser e nao custa nada; cada frente de
  // busca nova, porem, custa 100 por pagina. Seis e o maximo que cabe no teto
  // de busca de uma pesquisa - as outras continuam valendo na peneira.
  const MAX_FRENTES = 6;
  const palavrasBuscadas = palavrasAlvo.slice(0, MAX_FRENTES);
  const palavrasSoNaPeneira = palavrasAlvo.slice(MAX_FRENTES);
  const categorias = nicho === 'todos' ? CATEGORIAS_AMPLAS : [null, catAlvo];

  const vistos = new Set(jaVistos);

  // O acervo do dia: todo video que passou pela regua, aprovado ou nao.
  const medidosDoDia = new Map();
  const aprovados = [];
  const canaisConhecidos = new Map();

  // A tela promete "últimos N dias": isso só valia na busca, e a lista de em
  // alta entrava inteira. Agora vale em toda fonte.
  const desdeQuando = dias ? Date.now() - dias * 86400000 : 0;

  // Canal que já estourou uma vez costuma ter mais: guardamos o melhor
  // múltiplo de cada um para varrer o acervo dos mais promissores primeiro.
  const promessaDoCanal = new Map();

  let quota = 0;
  let aproveitado = 0;            // o que o guardado poupou, so para mostrar
  let lidos = 0;

  const cobrar = (n) => { quota += n; };
  const comCota = (validade) => ({
    cobrar, cache: validade, aoAproveitar: (n) => { aproveitado += n; },
  });
  let anuncios = 0;
  const problemas = [];
  let feitas = 0;
  let total = 0;
  let parou = '';
  // A falha de UMA lista e normal (pais sem aquela categoria). Falhar em TODAS
  // nao e: e chave recusada, API desligada ou internet caida. Guardamos o
  // ultimo erro para nao terminar dizendo "nenhum video passou nos filtros",
  // que manda o usuario mexer nos filtros quando o problema e outro.
  let ultimoErro = '';
  let fase = '';

  // O YouTube tem DOIS tetos: o diario geral e um so para buscas, que estoura
  // muito antes. Confundir os dois matava as fontes que nem usam busca.
  const soDasBuscas = (msg) => /Search Queries/i.test(String(msg || ''));
  let buscaBloqueada = '';

  const contar = () => {
    if (aoProgresso) aoProgresso({ fase, lidos, passaram: aprovados.length, feitas, total, quota });
  };

  /** Mede um punhado de videos, buscando os canais que ainda nao conhecemos. */
  async function processar(videos, regiao, achadoPor = '') {
    const novos = videos.filter((v) => v.id && !vistos.has(v.id));
    for (const v of novos) vistos.add(v.id);
    if (!novos.length) return [];

    const faltam = [...new Set(
      novos.map((v) => v.snippet?.channelId).filter((id) => id && !canaisConhecidos.has(id))
    )];
    for (const bloco of emBlocos(faltam, 50)) {
      try {
        const d = await chamar('/channels', { part: 'snippet,statistics', id: bloco.join(',') },
          chave, comCota(VALIDADE.canais));
        for (const c of d.items || []) canaisConhecidos.set(c.id, c);
      } catch (erro) {
        if (erro.motivo === 'quotaExceeded') parou = erro.message;
        break;
      }
    }

    const medidos = novos.map((v) => {
      const c = canaisConhecidos.get(v.snippet?.channelId);
      const m = medir(v, c);
      const descricao = v.snippet?.description || '';
      return {
        id: v.id,
        titulo: v.snippet?.title || '',
        canal: v.snippet?.channelTitle || '',
        canalId: v.snippet?.channelId || '',
        publicadoEm: v.snippet?.publishedAt || '',
        thumb: v.snippet?.thumbnails?.medium?.url || v.snippet?.thumbnails?.default?.url || '',
        categoria: v.snippet?.categoryId || '',
        idioma: v.snippet?.defaultAudioLanguage || v.snippet?.defaultLanguage || '',
        pais: c?.snippet?.country || regiao || '',
        url: 'https://www.youtube.com/watch?v=' + v.id,
        // qual palavra digitada trouxe este video. Quem veio da busca por uma
        // palavra ja e resposta dela: nao precisa provar de novo no titulo.
        achadoPor: achadoPor ? [achadoPor] : [],
        tamanhoCanal: tamanhoDoCanal(m.inscritos),

        // Isto tudo ja vinha na mesma resposta e era jogado fora. Guardar nao
        // custa chamada nenhuma, e e com isto que o painel do nicho conta.
        // A descricao inteira nao fica: so o que da para contar nela.
        tags: (v.snippet?.tags || []).slice(0, 30),
        legenda: v.contentDetails?.caption === 'true',
        descricaoTamanho: descricao.trim().length,
        temCapitulos: /(^|\n)\s*0?0:00(\s|$|[-–—|])/.test(descricao) && (descricao.match(/\b\d{1,2}:\d{2}\b/g) || []).length >= 3,
        links: (descricao.match(/https?:\/\//g) || []).length,
        canalCriadoEm: c?.snippet?.publishedAt || '',
        canalVideos: Number(c?.statistics?.videoCount || 0),
        ...m,
      };
    });

    anuncios += medidos.filter((i) => i.provavelAnuncio).length;

    // Tudo que foi MEDIDO fica, nao so o que passou nos filtros de agora.
    // Sao os mesmos videos que o proximo nicho ia mandar baixar de novo: o
    // feed le 1.187 e guarda 16, e os outros 1.171 voltavam para o lixo.
    for (const i of medidos) {
      const antes = medidosDoDia.get(i.id);
      if (!antes) { medidosDoDia.set(i.id, i); continue; }
      // o mesmo video achado por duas palavras responde pelas duas
      if (i.achadoPor?.length) {
        antes.achadoPor = [...new Set([...(antes.achadoPor || []), ...i.achadoPor])];
      }
    }

    const passaram = medidos.filter((i) => passaNoFiltro(i, regras));

    for (const i of medidos) {
      if (!i.canalId || i.multiplicador == null) continue;
      const antes = promessaDoCanal.get(i.canalId) || 0;
      if (i.multiplicador > antes) promessaDoCanal.set(i.canalId, i.multiplicador);
    }

    if (passaram.length) {
      aprovados.push(...passaram);
      if (aoLote) aoLote(arrumarPara(ordenar(passaram, ordem), opcoes));
    }
    return passaram;
  }

  // ===================================================== fase 1: em alta ===

  // Nicho por palavra tambem passa pelo "em alta": a lista custa 1 por pagina
  // e o filtro de palavra peneira ela de graca. So busca de texto livre pula.
  if (!soCatalogo && !termo) {
    fase = 'alta';
    const varreduras = [];
    for (const regiao of regioes) for (const categoria of categorias) varreduras.push({ regiao, categoria });
    total = varreduras.length;
    contar();

    await emParalelo(varreduras.map(({ regiao, categoria }) => async (fila) => {
      if (parou) { fila.length = 0; return; }

      let token = '';
      for (let p = 0; p < paginas; p++) {
        let d;
        try {
          d = await chamar('/videos', {
            part: 'snippet,statistics,contentDetails',
            chart: 'mostPopular',
            regionCode: regiao,
            videoCategoryId: categoria || undefined,
            maxResults: 50,
            pageToken: token || undefined,
          }, chave, comCota(VALIDADE.alta));
        } catch (erro) {
          // combinacao de pais e categoria que o YouTube nao atende: segue a vida
          ultimoErro = erro.message;
          if (erro.motivo === 'quotaExceeded') { parou = erro.message; fila.length = 0; }
          break;
        }

        const itens = d.items || [];
        lidos += itens.length;
        await processar(itens, regiao);

        token = d.nextPageToken || '';
        if (!token) break;
      }

      feitas += 1;
      contar();
    }), 8);
  }

  // =============== fase 2: o acervo dos canais que ja apareceram ===========
  //
  // Aqui esta a economia toda. Os precos da API nao sao parecidos:
  //
  //   buscar no catalogo  -> 100 (search) + 1 (videos) = 101 por 50 videos
  //   acervo de um canal  ->   1 (playlist) + 1 (videos) =   2 por 50 videos
  //
  // Cinquenta vezes mais barato, e chega igualmente fundo: quem estourou uma
  // vez quase sempre tem mais de onde veio. Por isso esta fase vem ANTES da
  // busca. Antes era o contrario, e a fase cara gastava o orcamento primeiro.

  const jaVarridos = new Set();

  // ----------------------------------- a reserva da busca dirigida ------
  //
  // No maximo 6 paginas de busca por pesquisa, venha o orcamento que vier.
  // Seis paginas sao 300 videos de um lugar onde as fontes baratas nao chegam;
  // passar disso e pagar caro pelo que o acervo traz por 2.
  const tetoDeBusca = Math.min(6 * CUSTO_BUSCA, Math.max(CUSTO_BUSCA, Math.round(orcamento * 0.4)));

  // E essa fatia fica GUARDADA. As duas primeiras fases sao genericas: elas
  // leem o que esta em alta no mundo, e num nicho estreito quase nada disso
  // serve. Elas comiam o orcamento inteiro e a busca dirigida - a unica que
  // alcanca video do nicho - comecava sem dinheiro. Medido em "Histórias &
  // Mistérios": 9.544 videos lidos, 1 aprovado, e das 48 frentes de busca so
  // 1 chegou a rodar.
  const vaiBuscarDirigido = Boolean(termo || palavrasAlvo.length || nichoDePalavra || catAlvo);
  const tetoDoBarato = vaiBuscarDirigido ? Math.max(0, orcamento - tetoDeBusca) : orcamento;

  // ------------------------------------------- freio de retorno fraco ----
  //
  // Nicho estreito nunca enche o alvo, e sem freio a busca cava ate o
  // orcamento acabar. Medido: trocar para "Histórias & Mistérios" torrava
  // 3.000 de cota para trazer 45 videos, enquanto "Todos" gastava 130 porque
  // enchia o alvo na primeira lista. O freio confere, a cada pedaco de cota,
  // se cavar ainda esta pagando.
  const PEDACO = 500;
  const MINIMO = 20;
  let marcoQuota = 0;
  let marcoAprovados = 0;
  let freio = '';

  /**
   * O freio e POR FASE. Ele existe para o nicho estreito nao torrar a cota nas
   * fases genericas - mas era justamente quando elas secavam que ele impedia a
   * busca dirigida de comecar, que e a fase que ia resolver. Cada fase ganha o
   * seu pedaco para provar que paga.
   */
  function recomecarOFreio() {
    marcoQuota = quota;
    marcoAprovados = aprovados.length;
    freio = '';
  }

  function cavarAindaPaga() {
    if (freio) return false;
    if (quota - marcoQuota < PEDACO) return true;
    const rendeu = aprovados.length - marcoAprovados;
    marcoQuota = quota;
    marcoAprovados = aprovados.length;
    if (rendeu >= MINIMO) return true;
    freio = `Parei de cavar: as últimas ${PEDACO} de cota trouxeram ${rendeu === 0 ? 'nenhum vídeo novo' : `só ${rendeu} vídeo${rendeu === 1 ? '' : 's'}`}. `
      + 'Esse nicho tem pouco vídeo mesmo, e o resto da sua cota fica para outra busca.';
    return false;
  }

  // O que a varredura do acervo descobriu sobre cada canal: quantas views ele
  // costuma fazer e de quantos em quantos dias posta. Sai de graca da mesma
  // resposta que ja era baixada, e so era jogada fora.
  const acervoDoCanal = new Map();

  async function varrerAcervo(quantos, pulo) {
    if (parou || aprovados.length >= alvo || quota >= tetoDoBarato || !cavarAindaPaga()) return;
    fase = 'acervo';
    feitas = 0;

    const todosOsCanais = [...promessaDoCanal.entries()]
      .sort((a, b) => b[1] - a[1])
      .map(([id]) => id)
      .filter((id) => id.startsWith('UC') && !jaVarridos.has(id));

    const canais = todosOsCanais.slice(pulo, pulo + quantos);
    for (const id of canais) jaVarridos.add(id);
    canaisRestantes = Math.max(0, todosOsCanais.length - (pulo + canais.length));
    if (!canais.length) return;

    total = canais.length;
    contar();

    await emParalelo(canais.map((canalId) => async (fila) => {
      if (parou || aprovados.length >= alvo || quota >= tetoDoBarato || !cavarAindaPaga()) { fila.length = 0; return; }

      let ids = [];
      try {
        const d = await chamar('/playlistItems', {
          part: 'contentDetails',
          playlistId: 'UU' + canalId.slice(2),
          maxResults: 50,
        }, chave, comCota(VALIDADE.acervo));

        // A data de cada upload ja vinha nesta mesma resposta e era ignorada.
        // Com ela sai o intervalo real entre as postagens do canal, de graca.
        const datas = (d.items || [])
          .map((i) => Date.parse(i.contentDetails?.videoPublishedAt))
          .filter((t) => Number.isFinite(t))
          .sort((a, b) => b - a);
        if (datas.length >= 4) {
          const vaos = [];
          for (let k = 0; k < datas.length - 1; k += 1) vaos.push((datas[k] - datas[k + 1]) / 86400000);
          vaos.sort((a, b) => a - b);
          const meio = Math.floor(vaos.length / 2);
          const dias = vaos.length % 2 ? vaos[meio] : (vaos[meio - 1] + vaos[meio]) / 2;
          const antes = acervoDoCanal.get(canalId) || {};
          acervoDoCanal.set(canalId, { ...antes, diasEntrePosts: Math.round(dias * 10) / 10, uploadsLidos: datas.length });
        }

        ids = (d.items || [])
          .map((i) => i.contentDetails?.videoId)
          .filter((id) => id && !vistos.has(id));
      } catch (erro) {
        // canal sem uploads publicos, ou playlist escondida: segue a vida
        if (erro.motivo === 'quotaExceeded') { parou = erro.message; fila.length = 0; }
        feitas += 1;
        return;
      }

      for (const bloco of emBlocos(ids, 50)) {
        try {
          const d = await chamar('/videos', {
            part: 'snippet,statistics,contentDetails',
            id: bloco.join(','),
          }, chave, { cobrar });
          const itens = d.items || [];
          lidos += itens.length;

          // Quantas views o canal costuma fazer. E a base honesta para dizer
          // que UM video dele estourou: 300 mil num canal de 30 mil e feito,
          // 300 mil num canal de 280 mil e terca-feira.
          const views = itens
            .map((x) => Number(x.statistics?.viewCount || 0))
            .filter((n) => n > 0)
            .sort((a, b) => a - b);
          if (views.length >= 5) {
            const meio = Math.floor(views.length / 2);
            const base = views.length % 2 ? views[meio] : (views[meio - 1] + views[meio]) / 2;
            const antes = acervoDoCanal.get(canalId) || {};
            if (!antes.baseDoCanal || views.length > (antes.videosNaBase || 0)) {
              acervoDoCanal.set(canalId, { ...antes, baseDoCanal: Math.round(base), videosNaBase: views.length });
            }
          }

          await processar(itens, pais === 'todos' ? '' : pais);
        } catch (erro) {
          if (erro.motivo === 'quotaExceeded') { parou = erro.message; fila.length = 0; }
          break;
        }
      }

      feitas += 1;
      contar();
    }), 6);
  }

  await varrerAcervo(canaisPorVez, canaisPulados);

  // ======================= fase 3: a busca no catalogo, so se faltar =======
  //
  // Ultimo recurso. E a unica fonte que alcanca video de canal que nunca
  // apareceu em alta, mas cada pagina custa 100 e tem teto diario proprio.

  // A busca deixou de ser a estrada principal e virou o acostamento. Deixar
  // ela comer o orcamento inteiro num feed magro e o que matava a cota do dia:
  // damos a ela uma fatia, e o resto fica para as fontes baratas e para as
  // proximas pesquisas de hoje.
  let gastoEmBusca = 0;
  const cobrarBusca = (n) => { gastoEmBusca += n; quota += n; };

  if (!parou && aprovados.length < alvo && quota < orcamento) {
    fase = 'catalogo';
    feitas = 0;
    recomecarOFreio();

    // uma frente de busca por pais x categoria-alvo; a cada rodada todas avancam
    // uma pagina, para o resultado vir espalhado e nao todo de um pais so
    const frentes = [];
    // Com nicho por palavra, cada palavra vira uma frente de busca propria:
    // e assim que "mistério" acha mistério, em vez de achar Entretenimento.
    // Palavra-chave digitada vira a busca: e exatamente o que o usuario pediu
    // para procurar. Sem ela, valem os termos do nicho. O asterisco de raiz
    // sai aqui: no YouTube ele nao quer dizer nada.
    const buscas = termo ? [termo]
      : palavrasBuscadas.length ? palavrasBuscadas.map((t) => t.replace(/\*/g, ' ').replace(/\s+/g, ' ').trim())
        : termosDeBusca(nichoDePalavra, idiomasAlvo);
    for (const regiao of regioes) {
      const cats = catAlvo ? [catAlvo] : (nicho === 'todos' ? [null] : [null]);
      for (const categoria of cats) {
        for (const q of buscas) frentes.push({ regiao, categoria, q, token: '', fim: false });
      }
    }
    if (pulo) frentes.push(...frentes.splice(0, pulo % Math.max(frentes.length, 1)));

    total = frentes.length;
    contar();

    const RODADAS = 10;
    for (let rodada = 0; rodada < RODADAS; rodada++) {
      const vivas = frentes.filter((f) => !f.fim);
      // cada pagina de busca custa 100: so vale comecar se os 100 couberem
      if (!vivas.length || parou || aprovados.length >= alvo || !cavarAindaPaga() ||
          quota + CUSTO_BUSCA > orcamento || gastoEmBusca + CUSTO_BUSCA > tetoDeBusca) break;

      await emParalelo(vivas.map((frente) => async (fila) => {
        if (parou || aprovados.length >= alvo ||
            quota + CUSTO_BUSCA > orcamento || gastoEmBusca + CUSTO_BUSCA > tetoDeBusca) { fila.length = 0; return; }

        const parametros = {
          part: 'snippet',
          type: 'video',
          order: 'viewCount',
          // arredondado para a hora cheia: senao a data muda a cada chamada e
          // o guardado nunca serve para nada
          publishedAfter: new Date(Math.floor((Date.now() - dias * 86400000) / 3600000) * 3600000).toISOString(),
          videoCategoryId: frente.categoria || undefined,
          regionCode: frente.regiao,
          relevanceLanguage: idiomasAlvo ? idiomasAlvo[0] : undefined,
          q: frente.q || undefined,
          maxResults: 50,
          pageToken: frente.token || undefined,
        };

        let r;
        for (let tentativa = 0; tentativa < 2; tentativa++) {
          // Quem cobra agora e a propria chamar(), antes de sair para a rede e
          // antes de ceder a vez. Varias frentes correm juntas: se o custo so
          // entrasse depois, todas passariam na conferencia e o teto estouraria
          // pelo numero de frentes. Resposta guardada nao custa nada.
          try {
            r = await chamar('/search', parametros, chave, {
              cobrar: cobrarBusca, cache: VALIDADE.busca,
              aoAproveitar: (n) => { aproveitado += n; },
            });
            break;
          } catch (erro) {
            if (erro.motivo === 'quotaExceeded') {
              // teto so das buscas: a fase do acervo continua valendo
              if (soDasBuscas(erro.message)) {
                buscaBloqueada = erro.message;
              } else {
                parou = erro.message;
              }
              fila.length = 0;
              frente.fim = true;
              return;
            }
            // uma falha passageira nao pode matar a varredura inteira calada
            if (tentativa === 0) {
              await new Promise((ok) => setTimeout(ok, 700));
              continue;
            }
            problemas.push(`${frente.regiao}: ${erro.message}`);
            frente.fim = true;
            return;
          }
        }

        const ids = (r.items || []).map((i) => i.id?.videoId).filter(Boolean);
        frente.token = r.nextPageToken || '';
        if (!frente.token || !ids.length) frente.fim = true;

        for (const bloco of emBlocos(ids, 50)) {
          try {
            // 1 de cota por 50 videos, e id que raramente se repete:
            // guardar isso so incharia o arquivo sem economizar nada
            const d = await chamar('/videos', {
              part: 'snippet,statistics,contentDetails',
              id: bloco.join(','),
            }, chave, { cobrar });
            const itens = d.items || [];
            lidos += itens.length;
            await processar(itens, frente.regiao, frente.q || '');
          } catch (erro) {
            if (erro.motivo === 'quotaExceeded' && !soDasBuscas(erro.message)) {
              parou = erro.message;
              fila.length = 0;
            }
            break;
          }
        }

        feitas += 1;
        contar();
      }), 4);
    }
  }

  // ================= fase 4: o acervo dos canais que a busca revelou =======
  //
  // A busca custou caro para descobrir canais; varrer o acervo deles custa 2.
  // Seria desperdicio pagar os 100 e nao aproveitar o que veio junto.

  await varrerAcervo(canaisPorVez, 0);

  // ======================================================== resultado ======

  // nada foi lido e houve erro: o problema nao sao os filtros
  if (!lidos && !parou && ultimoErro) parou = ultimoErro;

  // O que a varredura descobriu sobre cada canal volta para os videos dele,
  // inclusive para os que apareceram la na fase do "em alta", antes da
  // varredura acontecer.
  for (const i of aprovados) {
    const a = acervoDoCanal.get(i.canalId);
    if (!a) continue;
    if (a.baseDoCanal > 0) {
      i.baseDoCanal = a.baseDoCanal;
      i.videosNaBase = a.videosNaBase;
      i.vsCanal = Math.round((i.views / a.baseDoCanal) * 100) / 100;
    }
    if (a.diasEntrePosts != null) {
      i.diasEntrePosts = a.diasEntrePosts;
      i.uploadsLidos = a.uploadsLidos;
    }
  }

  const itens = arrumarPara(ordenar(aprovados, ordem).slice(0, limite), opcoes);
  itens.forEach((i, n) => { i.posicao = n + 1; });

  return {
    itens,
    // o que de fato foi digitado na busca, e o que ficou so na peneira
    palavras: palavrasAlvo,
    palavrasBuscadas,
    palavrasSoNaPeneira,
    quota,
    lidos,
    anuncios,
    problemas: [...new Set(problemas)].slice(0, 5),
    parcial: Boolean(parou),
    aviso: parou,
    // o teto diario de buscas e separado do geral: avisamos sem alarmar
    buscaBloqueada,
    canaisRestantes,
    proximoCanal: canaisPulados + jaVarridos.size,
    // quanto o guardado poupou nesta rodada: e o que faz a cota durar o dia
    aproveitado,
    // tudo que foi lido hoje, para o acervo do dia; trocar de nicho vive disto
    medidos: [...medidosDoDia.values()],
    // avisou que parou de cavar porque nao estava mais rendendo
    freio,
    bateuOrcamento: !parou && quota >= orcamento && aprovados.length < alvo,
  };
}

/**
 * O historico recente do canal, para dizer se este video foi fora da curva
 * DENTRO da casa dele - que e a unica comparacao que presta. "44x os inscritos"
 * mistura canal que nunca postou com canal que posta todo dia; "18x a mediana
 * dos ultimos 30 videos" diz exatamente o que aconteceu.
 *
 * Custa umas 3 unidades de cota.
 */
async function historicoDoCanal(canalId, chave, { quantos = 30, videoId = '' } = {}) {
  if (!canalId) throw new ErroYouTube('Sem o canal não dá para comparar.');

  const c = await chamar('/channels', { part: 'contentDetails,statistics,snippet', id: canalId }, chave);
  const canal = c.items?.[0];
  if (!canal) throw new ErroYouTube('Esse canal não existe mais ou está fechado.');

  const playlist = canal.contentDetails?.relatedPlaylists?.uploads;
  if (!playlist) throw new ErroYouTube('Esse canal não deixa listar os vídeos dele.');

  // os ids dos ultimos uploads, em ordem de publicacao
  const ids = [];
  let token = '';
  while (ids.length < quantos) {
    const p = await chamar('/playlistItems', {
      part: 'contentDetails',
      playlistId: playlist,
      maxResults: Math.min(50, quantos - ids.length),
      pageToken: token || undefined,
    }, chave);
    for (const i of p.items || []) {
      const id = i.contentDetails?.videoId;
      if (id) ids.push(id);
    }
    token = p.nextPageToken || '';
    if (!token) break;
  }
  if (!ids.length) throw new ErroYouTube('Não achei vídeos nesse canal.');

  const videos = [];
  for (const bloco of emBlocos(ids, 50)) {
    const d = await chamar('/videos', {
      part: 'snippet,statistics,contentDetails',
      id: bloco.join(','),
    }, chave);
    videos.push(...(d.items || []));
  }

  const lista = videos.map((v) => ({
    id: v.id,
    titulo: v.snippet?.title || '',
    publicadoEm: v.snippet?.publishedAt || '',
    thumb: v.snippet?.thumbnails?.default?.url || '',
    views: Number(v.statistics?.viewCount || 0),
    likes: Number(v.statistics?.likeCount || 0),
    comentarios: Number(v.statistics?.commentCount || 0),
    segundos: duracaoEmSegundos(v.contentDetails?.duration),
    horas: horasDesde(v.snippet?.publishedAt),
    esteAqui: v.id === videoId,
  })).sort((a, b) => new Date(b.publicadoEm) - new Date(a.publicadoEm));

  // A mediana, e nao a media: um unico video de 20 milhoes puxaria a media para
  // cima e faria todo o resto do canal parecer fracasso.
  const medianaDe = (nums) => {
    const ok = nums.filter((n) => Number.isFinite(n)).sort((a, b) => a - b);
    if (!ok.length) return 0;
    const meio = Math.floor(ok.length / 2);
    return ok.length % 2 ? ok[meio] : (ok[meio - 1] + ok[meio]) / 2;
  };

  // o video analisado nao entra na propria referencia, senao ele se compara consigo
  const outros = lista.filter((v) => !v.esteAqui);
  const base = outros.length ? outros : lista;

  const medianaViews = medianaDe(base.map((v) => v.views));
  const medianaSegundos = medianaDe(base.map((v) => v.segundos));
  const medianaEngajamento = medianaDe(base.map((v) => (v.views ? (v.likes + v.comentarios) / v.views : 0)));

  // quantos dos recentes bateram 2x a mediana: diz se a casa acerta por metodo
  const recentesVirais = lista.filter((v) => medianaViews > 0 && v.views >= medianaViews * 2).length;

  const topRecentes = [...lista]
    .sort((a, b) => b.views - a.views)
    .slice(0, 4)
    .map((v) => ({ ...v, vsMediana: medianaViews > 0 ? v.views / medianaViews : null }));

  const esteAqui = lista.find((v) => v.esteAqui) || null;
  const porViews = [...lista].sort((a, b) => b.views - a.views);
  const posicao = esteAqui ? porViews.findIndex((v) => v.esteAqui) + 1 : 0;

  // de quanto em quanto tempo esse canal posta
  const datas = lista.map((v) => new Date(v.publicadoEm).getTime()).filter(Boolean).sort((a, b) => b - a);
  const vaos = [];
  for (let i = 0; i + 1 < datas.length; i++) vaos.push((datas[i] - datas[i + 1]) / 86400000);
  const cadenciaDias = medianaDe(vaos);

  return {
    canal: {
      id: canalId,
      nome: canal.snippet?.title || '',
      inscritos: Number(canal.statistics?.subscriberCount || 0),
      inscritosOcultos: Boolean(canal.statistics?.hiddenSubscriberCount),
      totalDeVideos: Number(canal.statistics?.videoCount || 0),
      totalDeViews: Number(canal.statistics?.viewCount || 0),
      pais: canal.snippet?.country || '',
      criadoEm: canal.snippet?.publishedAt || '',
    },
    lista,
    analisados: lista.length,
    medianaViews,
    medianaSegundos,
    medianaEngajamento,
    cadenciaDias,
    recentesVirais,
    topRecentes,
    // quantas vezes este video passou do normal da casa
    vezesAMediana: esteAqui && medianaViews > 0 ? esteAqui.views / medianaViews : null,
    posicao,
    melhorDoCanal: porViews[0] || null,
  };
}

/**
 * Outros videos que usaram a mesma formula e tambem estouraram. Serve para saber
 * se o formato se repete ou se foi sorte de uma vez so. Custa 100 de cota.
 */
async function parecidos(video, chave, { quantos = 12 } = {}) {
  const termo = palavrasChave(video.titulo);
  if (!termo) throw new ErroYouTube('Esse título não tem palavra que dê para buscar.');

  // 100 de cota por clique. Clicar duas vezes no mesmo video pagava duas vezes;
  // agora a segunda sai do guardado e a conta devolvida e a real.
  let quota = 0;
  const cobrar = (n) => { quota += n; };

  const r = await chamar('/search', {
    part: 'snippet',
    type: 'video',
    order: 'viewCount',
    q: termo,
    maxResults: 25,
    // arredondado para o dia: data crua muda a cada chamada e inutiliza o cache
    publishedAfter: new Date(Math.floor((Date.now() - 365 * 86400000) / 86400000) * 86400000).toISOString(),
  }, chave, { cobrar, cache: VALIDADE.busca });

  const ids = (r.items || []).map((i) => i.id?.videoId).filter((id) => id && id !== video.id);
  if (!ids.length) return { termo, itens: [], quota };

  const d = await chamar('/videos', { part: 'snippet,statistics,contentDetails', id: ids.join(',') },
    chave, { cobrar });
  const canais = new Map();
  const donos = [...new Set((d.items || []).map((v) => v.snippet?.channelId).filter(Boolean))];
  for (const bloco of emBlocos(donos, 50)) {
    const c = await chamar('/channels', { part: 'snippet,statistics', id: bloco.join(',') },
      chave, { cobrar, cache: VALIDADE.canais });
    for (const x of c.items || []) canais.set(x.id, x);
  }

  const itens = (d.items || []).map((v) => {
    const m = medir(v, canais.get(v.snippet?.channelId));
    return {
      id: v.id,
      titulo: v.snippet?.title || '',
      canal: v.snippet?.channelTitle || '',
      thumb: v.snippet?.thumbnails?.medium?.url || '',
      url: 'https://www.youtube.com/watch?v=' + v.id,
      publicadoEm: v.snippet?.publishedAt || '',
      ...m,
    };
  })
    .filter((v) => !v.provavelAnuncio)
    .sort((a, b) => (b.multiplicador ?? -1) - (a.multiplicador ?? -1))
    .slice(0, quantos);

  return { termo, itens, quota };
}

/** As palavras do titulo que valem uma busca: tira emoji, hashtag e palavra curta. */
const VAZIAS = new Set([
  'que', 'com', 'por', 'para', 'uma', 'meu', 'minha', 'esse', 'essa', 'isso', 'mais', 'mas',
  'the', 'and', 'for', 'you', 'your', 'this', 'that', 'with', 'from', 'what', 'how', 'why',
  'não', 'nao', 'sem', 'dos', 'das', 'nos', 'nas', 'ele', 'ela', 'eles', 'foi', 'ser', 'vai',
]);

function palavrasChave(titulo) {
  return String(titulo || '')
    .replace(/#\S+/g, ' ')
    .replace(/[^\p{L}\p{N}\s]/gu, ' ')
    .split(/\s+/)
    .filter((p) => p.length >= 4 && !VAZIAS.has(p.toLowerCase()))
    .slice(0, 6)
    .join(' ')
    .trim();
}

/** Pega um video so, pelo link ou pelo id, com as mesmas metricas. */
/**
 * O oEmbed publico do YouTube: nao precisa de chave e nao gasta cota, mas so
 * entrega titulo, canal e thumbnail. Serve para quando a chave acabou, errou
 * ou nem existe — melhor abrir o video com meia ficha do que nao abrir.
 */
async function porOembed(link) {
  const id = extrairId(link);
  if (!id) throw new ErroYouTube('Não consegui ler o id do vídeo nesse link.', 0, 'linkInvalido');
  const url = 'https://www.youtube.com/oembed?format=json&url='
    + encodeURIComponent('https://www.youtube.com/watch?v=' + id);

  let r;
  try {
    r = await fetch(url);
  } catch (erro) {
    throw new ErroYouTube('Sem internet para abrir esse vídeo: ' + erro.message, 0, 'semRede');
  }
  if (!r.ok) throw new ErroYouTube('Esse vídeo não existe, é privado ou foi removido.', r.status, 'naoAchado');
  const d = await r.json().catch(() => ({}));

  return {
    id,
    titulo: d.title || '',
    descricao: '',
    tags: [],
    canal: d.author_name || '',
    canalId: '',
    canalInscritos: 0,
    canalVideos: 0,
    publicadoEm: '',
    thumb: d.thumbnail_url || `https://i.ytimg.com/vi/${id}/hqdefault.jpg`,
    categoria: '',
    pais: '',
    url: 'https://www.youtube.com/watch?v=' + id,
    tamanhoCanal: '',
    views: 0, curtidas: 0, comentarios: 0, segundos: 0,
    semMedicao: true,
  };
}

async function porLink(link, chave) {
  const id = extrairId(link);
  if (!id) throw new ErroYouTube('Não consegui ler o id do vídeo nesse link.', 0, 'linkInvalido');

  const d = await chamar('/videos', { part: 'snippet,statistics,contentDetails', id }, chave);
  const v = (d.items || [])[0];
  if (!v) throw new ErroYouTube('Esse vídeo não existe, é privado ou foi removido.', 404, 'naoAchado');

  let c = null;
  if (v.snippet?.channelId) {
    const dc = await chamar('/channels', { part: 'snippet,statistics', id: v.snippet.channelId }, chave);
    c = (dc.items || [])[0] || null;
  }

  const m = medir(v, c);
  return {
    id: v.id,
    titulo: v.snippet?.title || '',
    descricao: v.snippet?.description || '',
    tags: v.snippet?.tags || [],
    canal: v.snippet?.channelTitle || '',
    canalId: v.snippet?.channelId || '',
    canalInscritos: Number(c?.statistics?.subscriberCount || 0),
    canalVideos: Number(c?.statistics?.videoCount || 0),
    publicadoEm: v.snippet?.publishedAt || '',
    thumb: v.snippet?.thumbnails?.high?.url || v.snippet?.thumbnails?.medium?.url || '',
    categoria: v.snippet?.categoryId || '',
    pais: c?.snippet?.country || '',
    url: 'https://www.youtube.com/watch?v=' + v.id,
    tamanhoCanal: tamanhoDoCanal(m.inscritos),
    ...m,
  };
}

function extrairId(entrada) {
  const s = String(entrada || '').trim();
  if (/^[\w-]{11}$/.test(s)) return s;
  const padroes = [
    /[?&]v=([\w-]{11})/,
    /youtu\.be\/([\w-]{11})/,
    /\/shorts\/([\w-]{11})/,
    /\/embed\/([\w-]{11})/,
    /\/live\/([\w-]{11})/,
  ];
  for (const p of padroes) {
    const m = p.exec(s);
    if (m) return m[1];
  }
  return '';
}

/** Confere se a chave funciona, gastando 1 de quota. */
async function testarChave(chave) {
  try {
    await chamar('/videos', { part: 'id', chart: 'mostPopular', regionCode: 'BR', maxResults: 1 }, chave);
    return { ok: true };
  } catch (erro) {
    return { ok: false, mensagem: erro.message };
  }
}

/**
 * O retrato do canal: o que a API realmente mede, antes de qualquer leitura
 * de IA. Resolve @handle, link do canal, UC... ou ate o link de um video —
 * nesse ultimo caso descobre o dono. Custa 3 de cota (canal, lista, videos)
 * ou 4 quando precisa descobrir o canal pelo video.
 */
async function retratoDoCanal(entrada, chave, { quantos = 25 } = {}) {
  let quota = 0;
  const cobrar = (n) => { quota += n; };
  const bruto = String(entrada || '').trim();
  if (!bruto) throw new ErroYouTube('Cole o @ do canal, o link do canal ou o link de um vídeo dele.');

  // ------------------------------------------------- de onde vem o canal --
  let canalId = '';
  let arroba = '';

  const porUc = bruto.match(/(UC[\w-]{22})/);
  if (porUc) canalId = porUc[1];

  if (!canalId) {
    const porArroba = bruto.match(/@([A-Za-z0-9._-]{2,})/);
    if (porArroba) arroba = porArroba[1];
    else if (/^[A-Za-z0-9._-]{2,}$/.test(bruto) && !/^[\w-]{11}$/.test(bruto)) arroba = bruto;
  }

  if (!canalId && !arroba) {
    // sobrou link de video: o dono dele e o canal que queremos
    const videoId = extrairId(bruto);
    if (!videoId) throw new ErroYouTube('Não reconheci esse endereço. Cole o @ do canal ou o link de um vídeo dele.');
    const d = await chamar('/videos', { part: 'snippet', id: videoId }, chave, { cobrar });
    canalId = d.items?.[0]?.snippet?.channelId || '';
    if (!canalId) throw new ErroYouTube('Esse vídeo não existe mais, ou é privado.');
  }

  const pedido = canalId
    ? { part: 'snippet,statistics,contentDetails,brandingSettings', id: canalId }
    : { part: 'snippet,statistics,contentDetails,brandingSettings', forHandle: '@' + arroba };

  const c = await chamar('/channels', pedido, chave, { cobrar, cache: VALIDADE.canais });
  const canal = c.items?.[0];
  if (!canal) throw new ErroYouTube('Não achei esse canal. Confira o @ ou o link.');

  const playlist = canal.contentDetails?.relatedPlaylists?.uploads;
  if (!playlist) throw new ErroYouTube('Esse canal não deixa listar os vídeos dele.');

  // ------------------------------------------------------- os ultimos N --
  const ids = [];
  let token = '';
  while (ids.length < quantos) {
    const p = await chamar('/playlistItems', {
      part: 'contentDetails',
      playlistId: playlist,
      maxResults: Math.min(50, quantos - ids.length),
      pageToken: token || undefined,
    }, chave, { cobrar, cache: VALIDADE.acervo });
    for (const i of p.items || []) {
      const id = i.contentDetails?.videoId;
      if (id) ids.push(id);
    }
    token = p.nextPageToken || '';
    if (!token) break;
  }

  const crus = [];
  for (const bloco of emBlocos(ids, 50)) {
    const d = await chamar('/videos', { part: 'snippet,statistics,contentDetails', id: bloco.join(',') }, chave, { cobrar });
    crus.push(...(d.items || []));
  }

  const videos = crus.map((v) => {
    const segundos = duracaoEmSegundos(v.contentDetails?.duration);
    const descricao = v.snippet?.description || '';
    return {
      id: v.id,
      titulo: v.snippet?.title || '',
      publicadoEm: v.snippet?.publishedAt || '',
      views: Number(v.statistics?.viewCount || 0),
      curtidas: Number(v.statistics?.likeCount || 0),
      comentarios: Number(v.statistics?.commentCount || 0),
      segundos,
      duracao: segundos >= 3600
        ? `${Math.floor(segundos / 3600)}:${String(Math.floor((segundos % 3600) / 60)).padStart(2, '0')}:${String(segundos % 60).padStart(2, '0')}`
        : `${String(Math.floor(segundos / 60)).padStart(2, '0')}:${String(segundos % 60).padStart(2, '0')}`,
      curto: segundos > 0 && segundos <= 60,
      descricaoTamanho: descricao.trim().length,
      tags: (v.snippet?.tags || []).length,
    };
  }).sort((a, b) => new Date(b.publicadoEm) - new Date(a.publicadoEm));

  // -------------------------------------------------- as contas medidas --
  const curtos = videos.filter((v) => v.curto);
  const longos = videos.filter((v) => !v.curto);
  const media = (lista, campo) => (lista.length
    ? Math.round(lista.reduce((s, v) => s + (v[campo] || 0), 0) / lista.length)
    : 0);

  const comViews = videos.filter((v) => v.views > 0);
  const engajamento = comViews.length
    ? comViews.reduce((s, v) => s + ((v.curtidas + v.comentarios) / v.views) * 100, 0) / comViews.length
    : 0;

  const descricaoDoCanal = canal.snippet?.description || '';

  return {
    quota,
    canalId: canal.id,
    titulo: canal.snippet?.title || '',
    arroba: String(canal.snippet?.customUrl || (arroba ? '@' + arroba : '')).replace(/^@?/, '@'),
    pais: canal.snippet?.country || '',
    descricao: descricaoDoCanal,
    descricaoTamanho: descricaoDoCanal.trim().length,
    palavrasChave: canal.brandingSettings?.channel?.keywords || '',
    thumb: canal.snippet?.thumbnails?.medium?.url || canal.snippet?.thumbnails?.default?.url || '',
    inscritos: Number(canal.statistics?.subscriberCount || 0),
    inscritosOcultos: canal.statistics?.hiddenSubscriberCount === true,
    viewsTotais: Number(canal.statistics?.viewCount || 0),
    videosTotais: Number(canal.statistics?.videoCount || 0),
    criadoEm: canal.snippet?.publishedAt || '',
    videos,
    curtos: curtos.length,
    longos: longos.length,
    mediaCurtos: media(curtos, 'views'),
    mediaLongos: media(longos, 'views'),
    engajamento: Math.round(engajamento * 100) / 100,
    semDescricao: videos.filter((v) => v.descricaoTamanho < 40).length,
    semTags: videos.filter((v) => !v.tags).length,
  };
}

module.exports = {
  concorrentesNoBrasil,
  retratoDoCanal,
  porOembed,
  comentarios,
  baixarThumb,
  historicoDoCanal,
  parecidos,
  palavrasChave,
  NICHOS, PAISES, DURACOES, CANAIS, VIEWS,
  peneirar, regrasDoFiltro, passaNoFiltro,
  limparPalavras, casaComPalavras, nichosDoItem,
  descobrir, porLink, testarChave, extrairId, medir, duracaoEmSegundos, tamanhoDoCanal,
  ErroYouTube,
  usarCache,
};

// ============================================ comentarios e thumbnail ===

/**
 * Os comentarios mais curtidos do video. O que o publico escreve diz por que ele
 * compartilhou - e isso a gente le de verdade, em vez de supor.
 * Custa 1 de cota.
 */
async function comentarios(videoId, chave, { quantos = 60 } = {}) {
  // Comentario de video antigo nao muda de hora em hora: o guardado evita
  // pagar de novo quando a mesma autopsia ou os mesmos cortes sao refeitos.
  let quota = 0;
  try {
    const d = await chamar('/commentThreads', {
      part: 'snippet',
      videoId,
      order: 'relevance',
      maxResults: Math.min(100, quantos),
      textFormat: 'plainText',
    }, chave, { cobrar: (n) => { quota += n; }, cache: VALIDADE.acervo });

    const itens = (d.items || []).map((t) => {
      const c = t.snippet?.topLevelComment?.snippet || {};
      return {
        autor: c.authorDisplayName || '',
        texto: String(c.textDisplay || '').slice(0, 400),
        likes: Number(c.likeCount || 0),
        respostas: Number(t.snippet?.totalReplyCount || 0),
      };
    }).sort((a, b) => b.likes - a.likes);

    return { ok: true, itens, total: Number(d.pageInfo?.totalResults || itens.length), quota };
  } catch (erro) {
    // comentario desligado nao e falha do app
    const desligado = /disabled/i.test(erro.message) || erro.status === 403;
    return { ok: false, desligado, quota, mensagem: desligado ? 'Esse vídeo está com os comentários desligados.' : erro.message, itens: [] };
  }
}

/**
 * Baixa a thumbnail para a IA poder OLHAR ela, em vez de adivinhar pelo titulo.
 * Tenta a maxres primeiro; nem todo video tem.
 */
async function baixarThumb(videoId, urlDeReserva = '') {
  const tentativas = [
    `https://i.ytimg.com/vi/${videoId}/maxresdefault.jpg`,
    `https://i.ytimg.com/vi/${videoId}/sddefault.jpg`,
    `https://i.ytimg.com/vi/${videoId}/hqdefault.jpg`,
    urlDeReserva,
  ].filter(Boolean);

  for (const url of tentativas) {
    try {
      const r = await fetch(url);
      if (!r.ok) continue;
      const buf = Buffer.from(await r.arrayBuffer());
      if (buf.length < 2000) continue;   // o placeholder cinza do YouTube
      return {
        base64: buf.toString('base64'),
        mime: r.headers.get('content-type') || 'image/jpeg',
        bytes: buf.length,
        url,
      };
    } catch { /* tenta a proxima */ }
  }
  return null;
}

/**
 * Quem ja faz isso no Brasil. E o teste de oceano azul: se o tema ja esta
 * lotado aqui, entrar e briga; se nao tem quase nada, e espaco aberto.
 * Custa 102 de cota.
 */
async function concorrentesNoBrasil(busca, chave, { quantos = 10 } = {}) {
  // tambem 100 por chamada: a mesma pergunta nao pode custar duas vezes
  let quota = 0;
  const cobrar = (n) => { quota += n; };

  const r = await chamar('/search', {
    part: 'snippet',
    type: 'video',
    order: 'viewCount',
    regionCode: 'BR',
    relevanceLanguage: 'pt',
    q: busca,
    maxResults: 20,
  }, chave, { cobrar, cache: VALIDADE.busca });

  const ids = (r.items || []).map((i) => i.id?.videoId).filter(Boolean);
  if (!ids.length) return { busca, itens: [], quota };

  const d = await chamar('/videos', { part: 'snippet,statistics,contentDetails', id: ids.join(',') },
    chave, { cobrar });

  const itens = (d.items || []).map((v) => ({
    id: v.id,
    titulo: v.snippet?.title || '',
    canal: v.snippet?.channelTitle || '',
    thumb: v.snippet?.thumbnails?.medium?.url || '',
    url: 'https://www.youtube.com/watch?v=' + v.id,
    views: Number(v.statistics?.viewCount || 0),
    publicadoEm: v.snippet?.publishedAt || '',
  }))
    .sort((a, b) => b.views - a.views)
    .slice(0, quantos);

  return { busca, itens, quota };
}
