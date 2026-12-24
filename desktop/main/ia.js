'use strict';

/**
 * Uma porta só para todas as IAs.
 *
 * A maioria dos provedores fala o mesmo dialeto da OpenAI (/chat/completions),
 * então eles compartilham o mesmo código. Gemini e Anthropic têm formato próprio
 * e ganham cada um o seu.
 *
 * Nada de lista de modelos chumbada: o app pergunta ao provedor quais existem.
 */

class ErroIA extends Error {}

// ----------------------------------------------------------- provedores ---

const PROVEDORES = [
  {
    id: 'gemini',
    nome: 'Google Gemini',
    tipo: 'gemini',
    base: 'https://generativelanguage.googleapis.com/v1beta',
    preco: 'grátis',
    nota: 'camada gratuita generosa; é a mesma chave do AI Studio',
    chaveEm: 'https://aistudio.google.com/apikey',
    padrao: 'gemini-2.5-flash',
  },
  {
    id: 'groq',
    nome: 'Groq',
    tipo: 'openai',
    base: 'https://api.groq.com/openai/v1',
    preco: 'grátis',
    nota: 'o mais rápido de todos; roda Llama, Qwen e outros abertos',
    chaveEm: 'https://console.groq.com/keys',
    padrao: 'openai/gpt-oss-120b',
  },
  {
    id: 'cerebras',
    nome: 'Cerebras',
    tipo: 'openai',
    base: 'https://api.cerebras.ai/v1',
    preco: 'grátis',
    nota: 'camada gratuita com modelos abertos, bem rápido',
    chaveEm: 'https://cloud.cerebras.ai',
    padrao: 'gpt-oss-120b',
  },
  {
    id: 'openrouter',
    nome: 'OpenRouter',
    tipo: 'openai',
    base: 'https://openrouter.ai/api/v1',
    preco: 'grátis e pago',
    nota: 'uma chave só para centenas de modelos; os que terminam em :free não cobram',
    chaveEm: 'https://openrouter.ai/keys',
    padrao: '',
  },
  {
    id: 'ollama',
    nome: 'Ollama (no seu PC)',
    tipo: 'openai',
    base: 'http://localhost:11434/v1',
    preco: 'grátis',
    nota: 'roda local, sem chave e sem internet; precisa do Ollama aberto',
    chaveEm: 'https://ollama.com',
    semChave: true,
    padrao: '',
  },
  {
    id: 'lmstudio',
    nome: 'LM Studio (no seu PC)',
    tipo: 'openai',
    base: 'http://localhost:1234/v1',
    preco: 'grátis',
    nota: 'roda local, sem chave; ligue o servidor local no LM Studio',
    chaveEm: 'https://lmstudio.ai',
    semChave: true,
    padrao: '',
  },
  {
    id: 'openai',
    nome: 'OpenAI',
    tipo: 'openai',
    base: 'https://api.openai.com/v1',
    preco: 'pago',
    chaveEm: 'https://platform.openai.com/api-keys',
    padrao: 'gpt-5-mini',
  },
  {
    id: 'anthropic',
    nome: 'Claude (Anthropic)',
    tipo: 'anthropic',
    base: 'https://api.anthropic.com/v1',
    preco: 'pago',
    chaveEm: 'https://console.anthropic.com/settings/keys',
    padrao: 'claude-haiku-5-5',
  },
  {
    id: 'deepseek',
    nome: 'DeepSeek',
    tipo: 'openai',
    base: 'https://api.deepseek.com/v1',
    preco: 'pago, barato',
    chaveEm: 'https://platform.deepseek.com/api_keys',
    padrao: 'deepseek-chat',
  },
  {
    id: 'mistral',
    nome: 'Mistral',
    tipo: 'openai',
    base: 'https://api.mistral.ai/v1',
    preco: 'grátis e pago',
    chaveEm: 'https://console.mistral.ai/api-keys',
    padrao: 'mistral-small-latest',
  },
  {
    id: 'xai',
    nome: 'xAI (Grok)',
    tipo: 'openai',
    base: 'https://api.x.ai/v1',
    preco: 'pago',
    chaveEm: 'https://console.x.ai',
    padrao: 'grok-3-mini',
  },
  {
    id: 'together',
    nome: 'Together AI',
    tipo: 'openai',
    base: 'https://api.together.xyz/v1',
    preco: 'grátis e pago',
    chaveEm: 'https://api.together.ai/settings/api-keys',
    padrao: '',
  },
  {
    id: 'custom',
    nome: 'Outro (compatível com OpenAI)',
    tipo: 'openai',
    base: '',
    preco: 'depende',
    nota: 'qualquer endpoint que fale /chat/completions',
    padrao: '',
  },
];

const acharProvedor = (id) => PROVEDORES.find((p) => p.id === id) || PROVEDORES[0];

/** Junta provedor + preferências do usuário numa configuração usável. */
function resolver(cfg) {
  const prov = acharProvedor(cfg?.provedor);
  const base = (prov.id === 'custom' ? cfg?.baseCustom : prov.base) || prov.base;
  const chave = cfg?.chaves?.[prov.id] || '';
  const modelo = cfg?.modelos?.[prov.id] || prov.padrao || '';
  return { prov, base: String(base || '').replace(/\/+$/, ''), chave, modelo };
}

// -------------------------------------------------------------- chamada ---

async function pedir(url, opcoes, nomeDoProvedor) {
  let resposta;
  try {
    resposta = await fetch(url, opcoes);
  } catch (erro) {
    throw new ErroIA(`Não consegui falar com ${nomeDoProvedor}: ${erro.message}`);
  }

  const texto = await resposta.text();
  let dados = {};
  try {
    dados = JSON.parse(texto);
  } catch {
    if (!resposta.ok) throw new ErroIA(`${nomeDoProvedor} respondeu ${resposta.status}.`);
  }

  if (!resposta.ok) {
    const msg = dados?.error?.message || dados?.message || `${nomeDoProvedor} respondeu ${resposta.status}.`;
    const erro = (texto) => {
      const e = new ErroIA(texto);
      e.status = resposta.status;   // o revezamento olha isto, nao a frase
      return e;
    };
    if (resposta.status === 401 || resposta.status === 403) throw erro(`${nomeDoProvedor} não aceitou a chave: ${msg}`);
    if (resposta.status === 429) throw erro(`${nomeDoProvedor} está limitando o uso agora. Espere um pouco ou troque de provedor.`);
    if (resposta.status === 404) throw erro(`${nomeDoProvedor} não achou esse modelo. Clique em "Ver modelos" e escolha um da lista.`);
    throw erro(msg);
  }
  return dados;
}

/** Gera texto com o provedor escolhido. Devolve string, ou objeto quando json. */
/**
 * Modelos que pensam antes de responder (Gemini 3, o-series, Claude com thinking)
 * gastam parte do teto de tokens so no raciocinio, que nem aparece na resposta.
 * Medido: um "responda {"ok":true}" gastou 203 tokens pensando e 9 respondendo.
 * Por isso o teto aqui e folgado - teto curto devolve JSON cortado no meio.
 */
/**
 * Modelos que ja recusaram imagem. Sem isso, toda analise paga o pedagio de
 * errar uma vez antes de descobrir de novo que aquele modelo so le texto.
 */
const CEGOS = new Set();

// o teto de saida que cada modelo ja recusou passar, aprendido do proprio erro
const TETO_DE_SAIDA = new Map();

async function gerarEm(prompt, cfg, { json = true, temperatura = 0.7, maxTokens = 16384, imagem = null, promptSemImagem = null } = {}) {
  // Uma imagem ou varias no mesmo pedido: o teste A/B de capas manda duas.
  let fotos = imagem ? (Array.isArray(imagem) ? imagem.filter(Boolean) : [imagem]) : [];
  const { prov, base, chave, modelo } = resolver(cfg);

  if (!base) throw new ErroIA('Falta o endereço do provedor. Preencha a base URL em Configurações.');
  if (!chave && !prov.semChave) throw new ErroIA(`Falta a chave do ${prov.nome}.`);
  if (!modelo) throw new ErroIA(`Falta escolher o modelo do ${prov.nome}. Clique em "Ver modelos".`);

  let texto = '';

  if (prov.tipo === 'gemini') {
    const d = await pedir(`${base}/models/${encodeURIComponent(modelo)}:generateContent?key=${encodeURIComponent(chave)}`, {
      method: 'POST',
      headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify({
        contents: [{
          role: 'user',
          parts: fotos.length
            ? [...fotos.map((f) => ({ inlineData: { mimeType: f.mime, data: f.base64 } })), { text: prompt }]
            : [{ text: prompt }],
        }],
        generationConfig: {
          temperature: temperatura,
          maxOutputTokens: maxTokens,
          ...(json ? { responseMimeType: 'application/json' } : {}),
        },
      }),
    }, prov.nome);
    const candidato = d?.candidates?.[0];
    // as partes marcadas como pensamento nao sao a resposta
    texto = (candidato?.content?.parts || []).filter((x) => !x.thought).map((x) => x.text || '').join('');
    conferirCorte(candidato?.finishReason, prov.nome, texto);

  } else if (prov.tipo === 'anthropic') {
    const d = await pedir(`${base}/messages`, {
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'x-api-key': chave,
        'anthropic-version': '2023-06-01',
      },
      body: JSON.stringify({
        model: modelo,
        max_tokens: maxTokens,
        temperature: temperatura,
        messages: [{
          role: 'user',
          content: fotos.length
            ? [...fotos.map((f) => ({ type: 'image', source: { type: 'base64', media_type: f.mime, data: f.base64 } })), { type: 'text', text: prompt }]
            : prompt,
        }],
      }),
    }, prov.nome);
    texto = (d?.content || []).filter((x) => x.type !== 'thinking').map((x) => x.text || '').join('');
    conferirCorte(d?.stop_reason, prov.nome, texto);

  } else {
    // se esse modelo ja recusou imagem antes, nem tentamos: vai o texto honesto
    if (fotos.length && CEGOS.has(`${prov.id}:${modelo}`)) {
      fotos = [];
      if (promptSemImagem) prompt = promptSemImagem;
    }

    // Groq, OpenAI e companhia recusam o modo JSON se a palavra "json" nao
    // aparecer no texto: "'messages' must contain the word 'json' in some form".
    const texto0 = json && !/json/i.test(prompt)
      ? prompt + '\n\nResponda em JSON puro, sem texto em volta.'
      : prompt;

    // Cada modelo tem o seu teto de saida: o Groq recusa acima de 4.096 e
    // devolve erro em vez de cortar. Quando um ja recusou, lembramos o teto
    // dele e nem tentamos de novo.
    const chaveDoModelo = `${prov.id}:${modelo}`;
    const tetoLembrado = TETO_DE_SAIDA.get(chaveDoModelo);
    const tokensDaVez = tetoLembrado ? Math.min(maxTokens, tetoLembrado) : maxTokens;

    const corpo = {
      model: modelo,
      temperature: temperatura,
      max_tokens: tokensDaVez,
      messages: [{
        role: 'user',
        content: fotos.length
          ? [
              ...fotos.map((f) => ({ type: 'image_url', image_url: { url: `data:${f.mime};base64,${f.base64}` } })),
              { type: 'text', text: texto0 },
            ]
          : texto0,
      }],
    };
    // nem todo provedor compatível aceita response_format; só pedimos onde costuma funcionar
    if (json && ['openai', 'openrouter', 'deepseek', 'groq', 'mistral', 'together'].includes(prov.id)) {
      corpo.response_format = { type: 'json_object' };
    }

    const cabecalhos = { 'Content-Type': 'application/json' };
    if (chave) cabecalhos.Authorization = 'Bearer ' + chave;
    if (prov.id === 'openrouter') {
      cabecalhos['HTTP-Referer'] = 'https://github.com/marao21/ViralLens';
      cabecalhos['X-Title'] = 'ViralLens';
    }

    let d;
    try {
      d = await pedir(`${base}/chat/completions`, {
        method: 'POST', headers: cabecalhos, body: JSON.stringify(corpo),
      }, prov.nome);
    } catch (erro) {
      const m = erro.message || '';

      // os modelos de raciocinio da OpenAI trocaram max_tokens por max_completion_tokens
      if (/max_tokens/i.test(m) && !/less than or equal|menor ou igual/i.test(m)) {
        delete corpo.max_tokens;
        corpo.max_completion_tokens = tokensDaVez;
        d = await pedir(`${base}/chat/completions`, {
          method: 'POST', headers: cabecalhos, body: JSON.stringify(corpo),
        }, prov.nome);

      // Teto de saida proprio do provedor. A mensagem traz o numero: em vez de
      // quebrar na cara do usuario, obedecemos e guardamos para a proxima.
      } else if (/max_(completion_)?tokens/i.test(m) && /less than or equal|menor ou igual/i.test(m)) {
        const achou = m.match(/(?:less than or equal to|menor ou igual a)\D{0,3}(\d{3,7})/i);
        const teto = Math.max(256, Math.min(tokensDaVez, Number(achou?.[1]) || 4096));
        TETO_DE_SAIDA.set(chaveDoModelo, teto);
        if (corpo.max_completion_tokens) corpo.max_completion_tokens = teto;
        else corpo.max_tokens = teto;
        d = await pedir(`${base}/chat/completions`, {
          method: 'POST', headers: cabecalhos, body: JSON.stringify(corpo),
        }, prov.nome);

      // modelo so de texto recebendo imagem: refaz sem a thumbnail em vez de falhar.
      // Vai o texto alternativo, senao o modelo descreveria uma imagem que nao viu.
      } else if (fotos.length && SEM_VISAO.test(m)) {
        CEGOS.add(`${prov.id}:${modelo}`);
        const semImg = promptSemImagem || prompt;
        corpo.messages[0].content = json && !/json/i.test(semImg)
          ? semImg + '\n\nResponda em JSON puro, sem texto em volta.'
          : semImg;
        d = await pedir(`${base}/chat/completions`, {
          method: 'POST', headers: cabecalhos, body: JSON.stringify(corpo),
        }, prov.nome);

      // provedor que nao tem modo JSON: pede do mesmo jeito, so com o texto mandando
      } else if (corpo.response_format && /response_format|json_object|json_schema/i.test(m)) {
        delete corpo.response_format;
        d = await pedir(`${base}/chat/completions`, {
          method: 'POST', headers: cabecalhos, body: JSON.stringify(corpo),
        }, prov.nome);

      } else {
        throw erro;
      }
    }
    texto = d?.choices?.[0]?.message?.content || '';
    conferirCorte(d?.choices?.[0]?.finish_reason, prov.nome, texto);
  }

  if (!texto.trim()) throw new ErroIA(`${prov.nome} respondeu vazio. Tente outro modelo.`);
  if (!json) return texto;
  return lerJson(texto, prov.nome);
}

// ================================================ o revezamento =======

/**
 * Falha que vale trocar de IA: cota, limite, credito, chave ruim, fora do ar.
 * O problema e a casa, nao o pedido, entao a casa seguinte pode atender.
 */
const VALE_TROCAR = new RegExp([
  '429', '50[234]', 'quota', 'rate.?limit', 'too many requests',
  'exhaust', 'resource.?exhausted', 'overload', 'unavailable', 'capacity',
  'insufficient', 'credit', 'balance', 'billing', 'payment',
  'invalid.*api.?key', 'unauthorized', '401', '403', 'permission',
  'expired', 'suspend', 'timeout', 'timed out',
  'fetch failed', 'ECONNREFUSED', 'ENOTFOUND', 'socket', 'network',
  'decommission', 'does not exist', 'not found', 'unknown model', 'deprecat',
  // provedor escolhido que nem esta configurado: passa a vez em vez de travar
  'falta a chave', 'falta o endereço', 'respondeu vazio',
].join('|'), 'i');

/**
 * Quem pode atender, em ordem: primeiro o escolhido, depois todo provedor com
 * chave guardada, e por ultimo os que rodam na propria maquina. Assim o
 * revezamento usa o que o usuario ja configurou, sem pedir nada de novo.
 */
function fila(cfg) {
  const existe = (id) => PROVEDORES.some((p) => p.id === id);
  const escolhido = (cfg.provedor && existe(cfg.provedor)) ? cfg.provedor : 'gemini';
  if (cfg.revezar === false) return [escolhido];

  const temChave = (id) => Boolean(String((cfg.chaves || {})[id] || '').trim());
  const resto = PROVEDORES.filter((p) => p.id !== escolhido && p.id !== 'custom');

  return [
    escolhido,
    // De graca primeiro, sempre. So quando nenhum gratuito responder e que o
    // app encosta no que cobra — antes, qualquer provedor com chave entrava
    // na frente, e um pago podia ser chamado tendo gratuito disponivel.
    ...resto.filter((p) => deGraca(p) && temChave(p.id) && !p.semChave).map((p) => p.id),
    // os que rodam na sua maquina nao custam nem chave
    ...resto.filter((p) => p.semChave).map((p) => p.id),
    // por ultimo, e so se precisar, o que cobra
    ...resto.filter((p) => !deGraca(p) && temChave(p.id)).map((p) => p.id),
  ];
}

/** Quem tem camada gratuita de verdade, pelo que esta na ficha do provedor. */
const deGraca = (p) => /gr[áa]tis/i.test(p?.preco || '');

// a lista de modelos de cada provedor, para nao perguntar a mesma coisa
// varias vezes na mesma sessao
const MODELOS_LEMBRADOS = new Map();

async function modelosDe(cfg, id) {
  if (MODELOS_LEMBRADOS.has(id)) return MODELOS_LEMBRADOS.get(id);
  let lista = [];
  try {
    const r = await listarModelos({ ...cfg, provedor: id });
    lista = r.ok ? r.modelos : [];
  } catch { lista = []; }
  MODELOS_LEMBRADOS.set(id, lista);
  return lista;
}

/**
 * Quem vai OLHAR as cenas.
 *
 * O modelo da vez pode ser cego — allam-2-7b nao aceita imagem. Antes disso
 * derrubava tudo no Gemini na hora. Agora o app vasculha os modelos do proprio
 * provedor gratuito, e dos outros gratuitos, atras de um que enxergue; so
 * depois cai no Gemini, e so por ultimo no que cobra.
 */
async function casaQueEnxerga(cfg) {
  const daVez = resolver(cfg);

  // 1. o que o usuario escolheu, se ele mesmo enxergar
  if (daVez.prov.tipo === 'gemini' && daVez.chave) return { prov: daVez.prov, alvo: daVez, modelo: daVez.modelo, trocado: false };
  if (daVez.prov.tipo === 'openai' && daVez.base && daVez.modelo && enxerga(daVez.modelo) === true) {
    return { prov: daVez.prov, alvo: daVez, modelo: daVez.modelo, trocado: false };
  }

  // 2. varre as casas na ordem da fila: gratis primeiro, pago no fim. Dentro
  //    de cada uma, procura QUALQUER modelo que enxergue, nao so o escolhido.
  for (const id of fila({ ...cfg, revezar: true })) {
    const prov = acharProvedor(id);
    if (!prov || prov.id === 'custom') continue;
    const alvo = resolver({ ...cfg, provedor: id });
    if (!alvo.chave && !prov.semChave) continue;

    let achado = enxerga(alvo.modelo) === true ? alvo.modelo : '';
    if (!achado && prov.tipo === 'gemini') achado = alvo.modelo;   // o Gemini enxerga em toda linha
    if (!achado) {
      const lista = await modelosDe(cfg, id);
      achado = lista.find((m) => enxerga(m) === true) || '';
    }
    if (!achado) continue;
    return { prov, alvo, modelo: achado, trocado: true, daVez };
  }
  return null;
}

function recadoDaTroca(daVez, prov, modelo) {
  return `${daVez.prov.nome} (${daVez.modelo || 'sem modelo'}) não aceita imagem. `
    + `Quem vai olhar é ${prov.nome} (${modelo})`
    + (deGraca(prov) ? ', que é gratuito.' : ' — o único com visão entre as suas chaves, e ele é pago.');
}

/** O ambiente que o rea-video precisa para enxergar as cenas. */
async function acharOlho(cfg) {
  const daVez = resolver(cfg);
  const casa = await casaQueEnxerga(cfg);

  if (!casa) {
    return {
      ok: false, trocado: false, ambiente: {},
      aviso: `${daVez.prov.nome} (${daVez.modelo || 'sem modelo'}) não aceita imagem, e não achei nenhum modelo com visão `
        + 'nas chaves que você guardou. A autópsia roda só com a medição: ela acerta render, código, tela e frame '
        + 'parado, mas fica fraca justo em separar filmado de IA.',
    };
  }

  const aviso = casa.trocado ? recadoDaTroca(daVez, casa.prov, casa.modelo) : '';
  if (casa.prov.tipo === 'gemini') {
    return { ok: true, trocado: casa.trocado, aviso, ambiente: { GEMINI_API_KEY: casa.alvo.chave } };
  }
  return {
    ok: true, trocado: casa.trocado, aviso,
    ambiente: { REA_VLM_BASE_URL: casa.alvo.base, REA_VLM_API_KEY: casa.alvo.chave || 'sem-chave', REA_VLM_MODEL: casa.modelo },
  };
}

/**
 * Pede a analise. Se a casa escolhida estiver sem cota, fora do ar ou com a
 * chave vencida, passa para a proxima sem perguntar nada. Erro de conteudo
 * (resposta cortada, JSON quebrado) nao reveza: trocar de IA nao conserta.
 */
async function gerar(prompt, cfg, opcoes = {}) {
  const casas = fila(cfg);
  const tropecos = [];
  let ultimo = null;

  for (let i = 0; i < casas.length; i++) {
    const id = casas[i];
    try {
      const r = await gerarEm(prompt, { ...cfg, provedor: id }, opcoes);

      // quem respondeu vai junto, para a tela poder contar ao usuario
      if (r && typeof r === 'object' && !Array.isArray(r)) {
        r.__ia = {
          provedor: acharProvedor(id).nome,
          modelo: resolver({ ...cfg, provedor: id }).modelo,
          trocou: i > 0,
          tropecos,
        };
      }
      return r;

    } catch (erro) {
      ultimo = erro;
      // O codigo HTTP decide primeiro; a frase e so o plano B. O 400 fica de
      // fora de proposito: quase sempre e defeito do nosso pedido, e trocar de
      // IA so esconderia o problema. A excecao e quando ele fala da chave.
      const pelaHttp = [401, 403, 404, 408, 429, 500, 502, 503, 504].includes(erro.status);
      const chaveRuim = erro.status === 400 && /api.?key|credential|unauthenticated|permission/i.test(erro.message);
      const vale = pelaHttp || chaveRuim || (!erro.status && VALE_TROCAR.test(erro.message));
      if (!vale || i === casas.length - 1) throw erro;
      tropecos.push({ provedor: acharProvedor(id).nome, motivo: erro.message });
    }
  }
  throw ultimo;
}

/**
 * Resposta cortada no teto de tokens chega como JSON pela metade. Sem isso o erro
 * sai como "nao devolveu JSON valido", que manda procurar o defeito no lugar errado.
 */
const CORTES = ['MAX_TOKENS', 'max_tokens', 'length'];

/** O jeito que cada provedor diz "esse modelo nao le imagem". */
const SEM_VISAO = new RegExp([
  'image', 'vision', 'multimodal', 'image_url',
  'content must be a string',        // Groq
  'not support', 'unsupported',
  'invalid.*content', 'expected a string',
].join('|'), 'i');

function conferirCorte(motivo, nomeDoProvedor, texto) {
  if (!motivo || !CORTES.includes(motivo)) return;
  throw new ErroIA(
    `${nomeDoProvedor} cortou a resposta no limite de tokens` +
    (texto ? ` (chegou so ate "${texto.slice(0, 40).trim()}...")` : '') +
    '. Em modelo que raciocina antes de responder, o raciocinio come o teto. Tente um modelo sem raciocínio, ou um mais rápido.'
  );
}

/** Alguns modelos embrulham o JSON em texto ou em ```json. */
function lerJson(texto, nomeDoProvedor) {
  const tentativas = [
    texto,
    texto.replace(/^[\s\S]*?```(?:json)?\s*/i, '').replace(/```[\s\S]*$/, ''),
  ];
  const abre = texto.indexOf('{');
  const fecha = texto.lastIndexOf('}');
  if (abre >= 0 && fecha > abre) tentativas.push(texto.slice(abre, fecha + 1));

  for (const t of tentativas) {
    try {
      return JSON.parse(t.trim());
    } catch { /* tenta a próxima */ }
  }
  throw new ErroIA(`${nomeDoProvedor} não devolveu JSON válido. Em modelos pequenos isso acontece; tente um maior.`);
}

// --------------------------------------------------------------- modelos --

/** Pergunta ao provedor quais modelos ele tem agora. */
/** Nem todo modelo da lista serve: áudio, embedding, moderação e afins saem. */
const RUINS = /embed|whisper|tts|speech|audio|voxtral|transcribe|realtime|orpheus|image|dall-e|imagen|veo|sora|ocr|moderation|rerank|guard|safeguard|prompt-guard/i;

/**
 * A lista crua vem em qualquer ordem, e o primeiro nome do alfabeto costuma ser
 * um modelo minúsculo. Isso aqui põe na frente o que de fato aguenta a autópsia:
 * modelo grande, recente e de uso geral.
 */
function nota(id) {
  const m = id.toLowerCase();
  let n = 0;

  // tamanho declarado no nome: 120b vale mais que 7b
  const b = m.match(/(\d{1,3})\s*b\b/);
  if (b) n += Math.min(60, Number(b[1]));

  // famílias que sabem seguir instrução e devolver JSON
  if (/gpt-oss|gpt-5|gpt-4|o[34]-|claude|gemini|deepseek|qwen3|llama-?[34]|mistral-large|grok-[34]/.test(m)) n += 40;
  if (/flash|mini|small|lite|turbo|instant/.test(m)) n += 8;   // rápidos e baratos, ainda bons
  if (/nano|tiny|micro|1b|3b|7b|8b/.test(m)) n -= 25;          // pequenos demais para isso
  if (/preview|experimental|exp-|alpha|beta/.test(m)) n -= 6;
  if (/allam|arabic|-ar\b|chinese-only/.test(m)) n -= 50;      // treinados para outra língua
  if (/:free$/.test(m)) n += 4;

  return n;
}

async function listarModelos(cfg) {
  const { prov, base, chave } = resolver(cfg);
  if (!base) return { ok: false, mensagem: 'Falta o endereço do provedor.' };
  if (!chave && !prov.semChave) return { ok: false, mensagem: `Falta a chave do ${prov.nome}.` };

  try {
    let modelos = [];

    if (prov.tipo === 'gemini') {
      const d = await pedir(`${base}/models?key=${encodeURIComponent(chave)}&pageSize=200`, {}, prov.nome);
      modelos = (d.models || [])
        .filter((m) => (m.supportedGenerationMethods || []).includes('generateContent'))
        .map((m) => String(m.name).replace(/^models\//, ''));

    } else if (prov.tipo === 'anthropic') {
      const d = await pedir(`${base}/models?limit=100`, {
        headers: { 'x-api-key': chave, 'anthropic-version': '2023-06-01' },
      }, prov.nome);
      modelos = (d.data || []).map((m) => m.id);

    } else {
      const cabecalhos = {};
      if (chave) cabecalhos.Authorization = 'Bearer ' + chave;
      const d = await pedir(`${base}/models`, { headers: cabecalhos }, prov.nome);
      modelos = (d.data || d.models || []).map((m) => m.id || m.name).filter(Boolean);
    }

    // modelos de imagem, áudio e embedding não servem aqui
    modelos = modelos.filter((m) => !RUINS.test(m));
    modelos.sort((a, b) => nota(b) - nota(a) || a.localeCompare(b));

    return {
      ok: true,
      modelos,
      // o melhor da casa, para a tela já deixar escolhido em vez de o usuário adivinhar
      recomendado: modelos[0] || '',
      gratis: modelos.filter((m) => /:free$/.test(m)),
    };
  } catch (erro) {
    return { ok: false, mensagem: erro.message };
  }
}

/** Provedor que aposentou o modelo responde assim. */
const MODELO_SUMIU = /model|decommission|does not exist|not found|no such|unknown model|deprecat/i;

const PEDIDO_DE_TESTE = 'Responda exatamente o JSON {"ok":true} e nada mais.';

async function testar(cfg) {
  const opcoes = { json: true, temperatura: 0, maxTokens: 4096 };
  try {
    return { ok: true, resposta: await gerar(PEDIDO_DE_TESTE, cfg, opcoes) };
  } catch (erro) {
    // Catálogo muda: o modelo que funcionava mês passado pode ter sido aposentado.
    // Em vez de só reclamar, pergunta o que o provedor serve hoje e tenta o melhor.
    if (!MODELO_SUMIU.test(erro.message)) return { ok: false, mensagem: erro.message };

    const lista = await listarModelos(cfg);
    const novo = lista.ok && lista.recomendado;
    if (!novo) return { ok: false, mensagem: erro.message };

    const { prov } = resolver(cfg);
    const antigo = cfg.modelos?.[prov.id] || prov.padrao;
    if (novo === antigo) return { ok: false, mensagem: erro.message };

    try {
      const r = await gerar(PEDIDO_DE_TESTE, {
        ...cfg,
        modelos: { ...(cfg.modelos || {}), [prov.id]: novo },
      }, opcoes);
      return { ok: true, resposta: r, modeloTrocado: novo, modeloAntigo: antigo };
    } catch (erro2) {
      return { ok: false, mensagem: erro2.message };
    }
  }
}

/**
 * O que passar para o rea-video enxergar as cenas. Ele aceita a chave do Gemini
 * ou um endpoint compatível com OpenAI.
 */
/**
 * Modelos que NAO aceitam imagem. O rea-video gasta minutos tentando e leva
 * 404 "No endpoints found that support image input" em cada cena; melhor nao
 * mandar e deixar a autopsia rodar so com a medicao.
 */
const MODELO_CEGO = new RegExp([
  'glm', 'allam', 'gpt-oss', 'deepseek', 'kimi',
  'whisper', 'voxtral', 'transcribe', 'embed', 'tts', 'guard',
  'llama-3\\.[13]', 'llama3-', 'mixtral', 'ministral',
  'qwen[^-]*-(?!vl)', 'o[13]-mini',
].join('|'), 'i');

/** O que sabidamente enxerga, pelo nome. */
const MODELO_VE = /vision|-vl\b|vl-|gemini|gpt-4o|gpt-4\.1|gpt-5|claude|pixtral|llava|internvl|molmo|llama-(3\.2|4)/i;

const enxerga = (modelo) => {
  const m = String(modelo || '');
  if (MODELO_VE.test(m)) return true;
  if (MODELO_CEGO.test(m)) return false;
  return null;   // desconhecido: nao arrisco minutos de 404
};

function ambienteParaRea(cfg) {
  const { prov, base, chave, modelo } = resolver(cfg);

  // 1. o provedor da vez, se ele realmente enxergar
  if (prov.tipo === 'gemini' && chave) return { GEMINI_API_KEY: chave };
  if (prov.tipo === 'openai' && base && modelo && enxerga(modelo) === true) {
    return { REA_VLM_BASE_URL: base, REA_VLM_API_KEY: chave || 'sem-chave', REA_VLM_MODEL: modelo };
  }

  // 2. nao enxerga: cai para o Gemini, se houver chave. Ver a thumbnail vale
  //    mais do que manter o provedor escolhido.
  const chaveGemini = String((cfg?.chaves || {}).gemini || '').trim();
  if (chaveGemini) return { GEMINI_API_KEY: chaveGemini, REA_VLM_TROCADO: '1' };

  // 3. ninguem enxerga: melhor rodar so com a medicao do que gastar o tempo
  //    da quebra levando 404 em cada cena.
  return {};
}

/** O que a tela precisa dizer ao usuario antes de ele clicar em Rodar. */
function quemVaiEnxergar(cfg) {
  const { prov, modelo } = resolver(cfg);
  const amb = ambienteParaRea(cfg);
  if (!Object.keys(amb).length) {
    return { ok: false, motivo: 'ninguem',
      aviso: `${prov.nome} (${modelo}) não aceita imagem, e não há chave do Gemini guardada. `
        + 'A autópsia roda só com a medição: ela acerta render, código, tela e frame parado, '
        + 'mas fica fraca justo em separar filmado de IA.' };
  }
  if (amb.REA_VLM_TROCADO) {
    return { ok: true, trocado: true,
      aviso: `${prov.nome} (${modelo}) não aceita imagem; quem vai olhar as cenas é o Gemini.` };
  }
  return { ok: true, trocado: false, aviso: '' };
}

const temIA = (cfg) => {
  const { prov, base, chave, modelo } = resolver(cfg);
  return Boolean(base && modelo && (chave || prov.semChave));
};

// ------------------------------------------------------------- análises ---

const fmt = new Intl.NumberFormat('pt-BR');
const numero = (n) => fmt.format(Math.round(n || 0));
const vezes = (v) => (v.multiplicador == null ? 'base do canal oculta' : `${v.multiplicador.toFixed(1)}x a base`);

function fichaDoVideo(v) {
  return [
    `Título: ${v.titulo}`,
    `Canal: ${v.canal} (${numero(v.inscritos)} inscritos)`,
    `Publicado em: ${v.publicadoEm} (${Math.round(v.horas)} horas atrás)`,
    `Duração: ${Math.floor(v.segundos / 60)}min ${v.segundos % 60}s`,
    `Views: ${numero(v.views)}`,
    `Likes: ${numero(v.likes)} · Comentários: ${numero(v.comentarios)}`,
    `Engajamento: ${(v.engajamento * 100).toFixed(1)}%`,
    v.multiplicador == null
      ? 'O canal esconde o número de inscritos, então não dá para dizer quantas vezes o vídeo passou da base dele.'
      : `Multiplicador sobre a base do canal: ${v.multiplicador.toFixed(1)}x`,
    `Velocidade: ${numero(v.velocidade)} views por hora`,
    v.foraDaBolha ? 'Estourou muito além da própria base de inscritos.' : '',
    v.tags?.length ? `Tags: ${v.tags.slice(0, 25).join(', ')}` : '',
    v.descricao ? `Descrição (início): ${String(v.descricao).slice(0, 900)}` : '',
  ].filter(Boolean).join('\n');
}

const REGRAS = `
Você é um analista de viralização do YouTube. Escreva em português do Brasil, direto,
sem enrolação e sem adjetivo de vendedor. Nada de "incrível", "poderoso", "game changer".
Baseie cada afirmação nos números que recebeu; quando for palpite seu, diga que é leitura
sua e não dado. Responda só o JSON pedido, sem texto em volta e sem markdown.
`.trim();

/** O historico do canal vira texto, para a IA parar de chutar o que e medivel. */
function fichaDoCanal(ctx) {
  if (!ctx) return '';
  const h = Math.round(ctx.medianaSegundos / 60);
  return [
    '',
    'O NORMAL DESSE CANAL (medido nos últimos ' + ctx.analisados + ' vídeos):',
    `Mediana de views: ${numero(ctx.medianaViews)}`,
    ctx.vezesAMediana != null
      ? `Este vídeo fez ${ctx.vezesAMediana.toFixed(1)}x a mediana do canal.`
      : '',
    ctx.posicao ? `É o ${ctx.posicao}º vídeo mais visto entre os ${ctx.analisados} analisados.` : '',
    `Duração mediana: ${h} min · Engajamento mediano: ${(ctx.medianaEngajamento * 100).toFixed(1)}%`,
    ctx.cadenciaDias ? `O canal posta a cada ${ctx.cadenciaDias.toFixed(1)} dias.` : '',
    ctx.melhorDoCanal ? `O maior do canal é "${ctx.melhorDoCanal.titulo}" com ${numero(ctx.melhorDoCanal.views)} views.` : '',
    'Use isso: separe o que é mérito DESTE vídeo do que é o patamar normal da casa.',
  ].filter(Boolean).join('\n');
}

async function autopsia(video, cfg, contexto) {
  return gerar(`${REGRAS}

Faça a autópsia deste vídeo do YouTube: por que ele explodiu e o que dá para reaproveitar.

${fichaDoVideo(video)}
${fichaDoCanal(contexto)}

Responda neste JSON:
{
  "veredito": "uma frase dizendo o que de fato puxou esse vídeo",
  "forca": "titulo" | "thumb" | "formato" | "tema" | "timing" | "canal" | "algoritmo",
  "gatilhos": [
    { "nome": "nome curto do gatilho", "explicacao": "uma ou duas frases", "forca": 1 a 5 }
  ],
  "titulo": { "nota": 0 a 10, "porque": "o que o título faz bem ou mal" },
  "publico": "quem assistiu isso e por quê",
  "janela": "a oportunidade ainda está aberta ou já passou, e por quê",
  "foiOCanalOuOVideo": "o que puxou: o tamanho do canal ou o vídeo em si. Se você recebeu o normal da casa, use esses números na resposta",
  "oQueMudouAqui": "o que este vídeo fez de diferente dos outros do mesmo canal",
  "riscos": ["o que pode dar errado para quem tentar refazer"],
  "erros": ["o que ESTE vídeo fez mal e você faria melhor"],
  "comoRefazer": {
    "angulo": "o ângulo que eu usaria para refazer isso em outro nicho ou país",
    "titulos": ["3 títulos prontos, no mesmo gatilho"],
    "thumb": "o que a thumb precisa mostrar",
    "primeiros15s": "o que acontece nos primeiros 15 segundos",
    "estrutura": ["os blocos do vídeo, em ordem"]
  },
  "chanceDeRepetir": 0 a 100
}`, cfg, { temperatura: 0.65 });
}

async function anguloVencedor(itens, cfg) {
  const lista = itens.slice(0, 12).map((v, i) => `${i + 1}. [${v.id}] ${v.titulo}
   canal ${v.canal} (${numero(v.inscritos)} insc.) · ${numero(v.views)} views · ${vezes(v)} · ${(v.engajamento * 100).toFixed(1)}% engaj. · ${Math.round(v.horas)}h no ar`).join('\n');

  return gerar(`${REGRAS}

Destes vídeos que estouraram, escolha o único que vale mais a pena refazer agora,
pensando em quem tem canal pequeno e precisa de resultado rápido.

${lista}

Responda neste JSON:
{
  "escolhidoId": "o id entre colchetes do vídeo escolhido",
  "porque": "por que esse e não os outros, em duas ou três frases",
  "angulo": "o ângulo vencedor para refazer, concreto",
  "titulos": ["3 títulos prontos"],
  "thumb": "o que a thumb precisa mostrar",
  "primeiroPasso": "o que gravar ou montar primeiro",
  "chance": 0 a 100,
  "descartados": [{ "id": "id", "motivo": "por que não esse" }]
}`, cfg, { temperatura: 0.7 });
}

async function diagnosticoDeNicho(nicho, itens, cfg) {
  const lista = itens.slice(0, 20).map((v, i) =>
    `${i + 1}. ${v.titulo} — ${numero(v.views)} views, ${vezes(v)}, ${Math.floor(v.segundos / 60)}min`
  ).join('\n');

  return gerar(`${REGRAS}

Estes são os vídeos que mais estouraram agora no nicho "${nicho}".
Ache as fórmulas que se repetem: o que esses vídeos têm em comum que o resto não tem.

${lista}

Responda neste JSON:
{
  "resumo": "duas frases sobre o que está dominando esse nicho agora",
  "formulas": [
    { "nome": "nome da fórmula", "comoFunciona": "duas frases", "exemplos": ["títulos da lista que seguem ela"], "forca": 1 a 5 }
  ],
  "padroesDeTitulo": ["os padrões de título que se repetem"],
  "duracaoQueFunciona": "a faixa de duração que está indo melhor e por quê",
  "oQueJaSaturou": ["o que já está batido nesse nicho"],
  "brechas": ["onde ainda tem espaço para entrar"]
}`, cfg, { temperatura: 0.7 });
}

async function autopsiaProfunda(video, quebra, cfg) {
  const cenas = (quebra?.shots || []).slice(0, 40).map((s, i) =>
    `${i + 1}. ${s.start?.toFixed?.(1) ?? s.start}s–${s.end?.toFixed?.(1) ?? s.end}s · ${s.verdict || s.label || ''}`
  ).join('\n');

  return gerar(`${REGRAS}

Você tem os números deste vídeo e também a leitura cena a cena de como ele foi feito.
Junte as duas coisas: diga como a produção sustenta a retenção, e o que é obrigatório
copiar contra o que é só enfeite.

${fichaDoVideo(video)}

Veredito de produção: ${quebra?.verdict || 'não disponível'}
Cenas (${quebra?.shots?.length || 0} no total):
${cenas || 'sem detalhe de cenas'}

Responda neste JSON:
{
  "comoFoiFeito": "uma frase sobre o método de produção",
  "ritmo": "o que o corte e a duração das cenas fazem pela retenção",
  "obrigatorio": ["o que precisa ser copiado para funcionar"],
  "enfeite": ["o que dá para cortar sem perder nada"],
  "custoDeRefazer": "baixo" | "medio" | "alto",
  "comoRefazerBarato": "o caminho mais barato para chegar perto",
  "ferramentas": ["o que usar para cada parte"]
}`, cfg, { temperatura: 0.6 });
}

// ================================================= a autópsia viral ====

/** Os comentários mais curtidos viram texto, para a IA ler o que o público disse. */
function fichaDosComentarios(c) {
  if (!c?.itens?.length) return '';
  const lista = c.itens.slice(0, 30)
    .map((x) => `[${x.likes} likes] ${x.texto.replace(/\s+/g, ' ').slice(0, 220)}`)
    .join('\n');
  return `\nOS COMENTÁRIOS MAIS CURTIDOS (${c.total} no total) — o que o público DE FATO escreveu:\n${lista}\n`;
}

const INSTRUCAO = `
Você é um estrategista sênior de crescimento no YouTube e analista forense de viralização.
Escreva em português do Brasil com profundidade real, linguagem clara e editorial, zero clichê
vago. Nada de "incrível", "poderoso", "game changer". Ligue cada afirmação aos dados reais que
recebeu — título, canal, views, curtidas, comentários, engajamento, duração, descrição e tags.
Quando for leitura sua e não medição, diga que é leitura sua. Responda só o JSON pedido, sem
texto em volta e sem markdown.
`.trim();

/**
 * A autópsia completa, numa chamada só, com a imagem da thumbnail junto.
 *
 * Retenção e CTR de canal alheio não existem na API pública do YouTube: as notas
 * desses dois pilares são estimativa do modelo, e a tela diz isso.
 */
// ==================================================== as contas fecham ====
// A nota geral nao e palpite solto do modelo: ela SAI dos seis pilares, com os
// mesmos pesos do ViralLens original. Antes, o modelo podia dar 82 no topo e
// barras que somavam 61 logo abaixo — a tela se contradizia sozinha. Agora o
// modelo julga cada pilar, que e o que ele sabe fazer, e a conta e nossa.

const entre = (n) => Math.min(100, Math.max(0, Math.round(Number(n) || 0)));

function notaViral(s = {}) {
  return entre(
    entre(s.hookScore) * 0.20 +
    entre(s.thumbnailScore) * 0.18 +
    entre(s.titleScore) * 0.17 +
    entre(s.emotionScore) * 0.15 +
    entre(s.retentionScore) * 0.18 +
    entre(s.shareabilityScore) * 0.12
  );
}

const rotuloViral = (n) => (n >= 88 ? 'Fenômeno Viral'
  : n >= 74 ? 'Explosão de Alcance'
  : n >= 58 ? 'Alta Tração' : 'Crescimento Sólido');

const notaDeClique = (c, cl, e) => entre(entre(c) * 0.35 + entre(cl) * 0.40 + entre(e) * 0.25);

const rotuloDeClique = (n) => (n >= 82 ? 'Clique Magnético'
  : n >= 68 ? 'Bom Potencial'
  : n >= 50 ? 'Mediano' : 'Fraco no Feed');

const rotuloDeOceano = (n) => (n >= 70 ? 'Oceano Azul'
  : n >= 40 ? 'Espaço Aberto' : 'Mercado Saturado');

function fecharViral(d) {
  if (d && d.scores) {
    d.overallViralScore = notaViral(d.scores);
    d.classification = rotuloViral(d.overallViralScore);
  }
  return d;
}

function fecharClique(d) {
  if (d) {
    d.ctrScore = notaDeClique(d.curiosityScore, d.clarityScore, d.emotionScore);
    d.verdict = rotuloDeClique(d.ctrScore);
  }
  return d;
}

function fecharOceano(d) {
  if (d && d.blueOceanScore != null) {
    d.blueOceanScore = entre(d.blueOceanScore);
    d.saturationVerdict = rotuloDeOceano(d.blueOceanScore);
  }
  return d;
}

async function autopsiaCompleta(video, cfg, { imagem, nicho = '', contexto, comentarios } = {}) {
  // Dois textos: um para quando a imagem chega junto, outro para quando o modelo
  // e so de texto. Sem o segundo, o modelo DESCREVERIA uma thumbnail que nao viu.
  const COM_IMAGEM = 'A imagem acima é a thumbnail REAL deste vídeo: analise cores, contraste, texto, expressão facial, foco visual e composição com detalhes concretos do que você está vendo.';
  const SEM_IMAGEM = 'Você NÃO recebeu a thumbnail. Em thumbnailVisualAnalysis, comece dizendo exatamente "Não recebi a imagem desta thumbnail." e depois diga apenas o que uma thumbnail precisaria ter para sustentar este título no feed. NÃO descreva cores, rostos, textos nem composição como se tivesse visto: isso seria invenção.';
  const sobreAThumb = imagem ? COM_IMAGEM : SEM_IMAGEM;

  const texto = `${INSTRUCAO}

Faça uma autópsia viral COMPLETA e rica em detalhes deste vídeo do YouTube. Não importa o nicho:
ache os mecanismos invisíveis de atenção, psicologia, retenção e distribuição algorítmica.

${sobreAThumb}

${fichaDoVideo(video)}
${fichaDoCanal(contexto)}
${fichaDosComentarios(comentarios)}
${nicho
      ? `O nicho que o usuário quer adaptar (foque customNicheTip e o plano nele): ${nicho}`
      : 'O usuário não informou nicho; em customNicheTip sugira como adaptar essa fórmula para outro nicho forte.'}

Em brazilBlueprint: imagine que o usuário quer fazer a versão BRASILEIRA disso com um canal de
0 INSCRITOS, onde ninguém o conhece. Tudo precisa caber em quem não tem audiência, equipe nem
dinheiro.

Responda neste JSON:
{
  "overallViralScore": 0 a 100,
  "classification": "rótulo curto: Fenômeno Viral, Explosão de Alcance, Alta Tração ou Crescimento Sólido",
  "detectedNiche": "nicho principal e subnicho",
  "originCountry": "o país de origem do vídeo ou do canal, por extenso",
  "keyTakeawayQuote": "uma frase marcante que resume o segredo deste viral",
  "executiveSummary": "a tese central em 3 a 4 frases, dizendo exatamente por que ele viralizou, com os números",
  "subscriberFactorAnalysis": "o efeito do tamanho do canal, com honestidade: se é canal pequeno ou médio que passou da própria base, explique como rompeu a bolha sem depender de fama; se é canal grande, separe o impulso natural da audiência fiel do mérito real que atraiu quem não é inscrito",
  "thumbnailVisualAnalysis": "paleta, contraste, sujeito focal, legibilidade, enquadramento, curiosidade visual e o que faz o dedo parar",
  "titlePsychology": "dissecação palavra por palavra: lacuna de curiosidade, promessa, especificidade, tensão, gatilhos semânticos",
  "clickSynergy": "como título e thumb se completam sem repetir a mesma informação",
  "emotionalTriggers": [
    { "name": "Curiosidade | Espanto | Prova Social | Identificação | Urgência | Controvérsia | outro", "intensity": 0 a 100, "explanation": "como ESTE vídeo ativa esse gatilho" }
  ],
  "hookFirst30Seconds": "como a abertura prende, valida a promessa do clique e impede o abandono",
  "retentionStructure": "a arquitetura que segura até o fim: loops abertos, escalada, micro-recompensas, payoff",
  "algorithmSignals": "por que o algoritmo recomendou em massa: cliques, tempo de exibição, velocidade inicial, satisfação",
  "commentAndShareDrivers": "o que leva a pessoa a comentar, debater e mandar isso num grupo de WhatsApp",
  "replicablePlaybook": [
    { "stepNumber": 1, "title": "passo curto e direto", "action": "a instrução prática para aplicar isso em outro vídeo" }
  ],
  "saturationAndAdaptation": "o risco de saturação desse formato e como diferenciar para não parecer cópia",
  "customNicheTip": "como adaptar a fórmula para o nicho pedido",
  "scores": {
    "hookScore": 0 a 100, "thumbnailScore": 0 a 100, "titleScore": 0 a 100,
    "emotionScore": 0 a 100, "retentionScore": 0 a 100, "shareabilityScore": 0 a 100
  },
  "brazilBlueprint": {
    "adaptableNiches": ["exatamente 4 nichos brasileiros, nomes de 1 a 3 palavras"],
    "culturalBridge": "como adaptar conceito, referências, humor e ritmo do país de origem para o público brasileiro, sem parecer tradução literal",
    "howToMakeItBetter": ["exatamente 3 melhorias concretas para superar o original"],
    "zeroSubTitleSuggestions": ["exatamente 3 títulos prontos em PT-BR para quem não tem fama"],
    "zeroSubThumbnailConcept": "a thumb exata — texto de no máximo 3 palavras, cores, composição, contraste e foco — para vencer no feed brasileiro sem rosto famoso",
    "zeroSubFirst15Seconds": "o roteiro dos primeiros 15 segundos, pronto para ler na câmera",
    "zeroSubLaunchStrategy": "duração ideal entre 3 e 20 min, busca contra navegação, os primeiros vídeos para treinar o algoritmo e a chamada natural",
    "biggestMistakeToAvoid": "o maior erro que faz adaptação internacional afundar no Brasil em canal do zero"
  }
}

Dê de 4 a 5 gatilhos e exatamente 4 passos no playbook.`;

  return gerar(texto, cfg, {
    temperatura: 0.65,
    imagem,
    promptSemImagem: imagem ? texto.replace(COM_IMAGEM, SEM_IMAGEM) : undefined,
  }).then(fecharViral);
}

// ============================================= inteligência profunda ===

/**
 * O que o APK chama de "Inteligência Agressiva · Dados Reais": o outlier contra a
 * mediana do canal, a mineração dos comentários e a concorrência brasileira.
 * Tudo isso entra como DADO coletado, e a IA só interpreta.
 */
async function inteligenciaProfunda(video, cfg, { contexto, comentarios, busca, concorrentes = [] } = {}) {
  const canal = contexto
    ? [
      `Amostra de vídeos recentes: ${contexto.analisados}`,
      `Mediana real do canal: ${numero(contexto.medianaViews)} views`,
      contexto.vezesAMediana != null ? `Outlier real deste vídeo (views ÷ mediana): ${contexto.vezesAMediana.toFixed(1)}x` : '',
      `Vídeos recentes que bateram 2x a mediana ou mais: ${contexto.recentesVirais ?? '—'}`,
      ...(contexto.topRecentes || []).map((v) =>
        `• "${v.titulo}" — ${numero(v.views)} views [${v.vsMediana ? v.vsMediana.toFixed(1) + 'x' : '—'}]`),
    ].filter(Boolean).join('\n')
    : 'Histórico recente do canal indisponível; comente isso com honestidade, sem inventar números.';

  const coment = comentarios?.itens?.length
    ? comentarios.itens.slice(0, 30).map((c) => `[${c.likes} likes] ${c.texto.replace(/\s+/g, ' ')}`).join('\n')
    : 'Nenhum comentário público disponível (podem estar desligados). Diga isso em commentSentimentSummary e dê 3 lacunas estratégicas a partir do tema.';

  const br = concorrentes.length
    ? concorrentes.map((c) => `• "${c.titulo}" — ${c.canal} (${numero(c.views)} views)`).join('\n')
    : `Pouco ou nada encontrado no Brasil para "${busca}" — sinal forte de oceano azul.`;

  return gerar(`${INSTRUCAO}

Você é analista forense de canais outliers, mineração de comentários e inteligência competitiva
no Brasil. Use APENAS os dados reais abaixo. Não invente número nem comentário.

VÍDEO: ${video.titulo}
CANAL: ${video.canal}
VIEWS: ${numero(video.views)}

=== 1. DADOS REAIS DO CANAL (OUTLIER CONTRA A MEDIANA) ===
${canal}

=== 2. COMENTÁRIOS REAIS DO PÚBLICO (${comentarios?.itens?.length || 0} coletados) ===
${coment}

=== 3. CONCORRÊNCIA REAL NO BRASIL (busca: "${busca}") ===
${br}

Responda neste JSON:
{
  "commentSentimentSummary": "o clima emocional real dos comentários, direto",
  "whatAudienceLoved": ["3 coisas concretas que o público mais amou ou se identificou"],
  "unansweredGaps": ["3 lacunas, críticas, dúvidas ou pedidos de parte 2 que apareceram — é aqui que se supera o original"],
  "recurringPhrases": ["3 a 5 expressões curtas que se repetem, para usar em título e gancho"],
  "blueOceanScore": 0 (saturado) a 100 (virgem),
  "saturationVerdict": "Oceano Azul | Espaço Aberto | Mercado Saturado",
  "saturationAdvice": "comparando o original com os concorrentes brasileiros reais, como entrar vencendo",
  "channelPatternSummary": "esse canal acerta por método repetido ou foi um viral solto? baseie-se nos vídeos recentes",
  "repeatableFormat": "a fórmula repetível que aparece nos títulos e temas de maior desempenho do canal",
  "bestDurationSweetSpot": "a faixa de duração comprovada pelos vídeos de maior view do canal, ex.: 8–12 min"
}`, cfg, { temperatura: 0.55 }).then(fecharOceano);
}

/** Uma busca curta em português para achar a concorrência brasileira. */
async function buscaBrasileira(video, cfg, { nicho = '' } = {}) {
  try {
    const r = await gerar(
      `Devolva APENAS uma frase curta de busca no YouTube do Brasil, de 2 a 5 palavras, sem aspas
e sem pontuação final, para achar vídeos brasileiros sobre o mesmo tema deste aqui.

Título: ${video.titulo}
${nicho ? `Nicho: ${nicho}` : ''}

Responda neste JSON: { "busca": "as 2 a 5 palavras" }`,
      cfg, { temperatura: 0.3, maxTokens: 2048 }
    );
    const b = String(r?.busca || '').trim();
    if (b) return b.slice(0, 60);
  } catch { /* cai no plano B */ }

  // plano B: as próprias palavras do título
  return String(video.titulo || '').replace(/#\S+/g, '').trim().split(/\s+/).slice(0, 5).join(' ');
}

// ================================================= manual de um ângulo ==

async function manualDeAngulo(video, cfg, { angulo = '', contexto, autopsia, nicho = '' } = {}) {
  return gerar(`${INSTRUCAO}

Monte um MANUAL COMPLETO E DIDÁTICO para o usuário pegar este viral de referência e MUDAR O
ÂNGULO, criando um vídeo original que viralize no Brasil — inclusive começando com 0 inscritos.
Ele quer entender o porquê de cada decisão. Seja completo e executável, com exemplo pronto.

${angulo
      ? `DIREÇÃO DE ÂNGULO ESCOLHIDA PELO USUÁRIO: ${angulo}`
      : 'NENHUM ÂNGULO INFORMADO: invente e desenvolva o ângulo com maior chance no Brasil, que se diferencie totalmente do original.'}
${nicho ? `NICHO DE QUEM VAI GRAVAR: ${nicho}` : ''}

VÍDEO ORIGINAL:
${fichaDoVideo(video)}
${fichaDoCanal(contexto)}
${autopsia ? `
Por que viralizou: ${autopsia.executiveSummary || ''}
Psicologia do título original: ${autopsia.titlePsychology || ''}
Gancho original: ${autopsia.hookFirst30Seconds || ''}
Retenção original: ${autopsia.retentionStructure || ''}` : ''}

Responda neste JSON:
{
  "originalAngle": "o ângulo do vídeo original: o que promete, para quem fala, que tensão explora",
  "newAngleName": "nome forte e claro do novo ângulo",
  "whyNewAngleWins": "por que esse ângulo tem alta chance sem parecer cópia, mesmo em canal pequeno",
  "whatToKeep": ["3 a 4 elementos psicológicos ou estruturais do original que DEVEM ficar"],
  "whatToChange": ["3 a 4 elementos que DEVEM mudar para o vídeo ser 100% original e mais forte"],
  "titleOptions": [
    { "title": "título pronto em PT-BR com o novo ângulo", "clickLogic": "em uma frase, por que esse gera clique" }
  ],
  "thumbnailMasterplan": "direção visual completa: elemento principal e expressão, lado esquerdo contra direito, contraste, texto de no máximo 3 palavras, e o que NÃO colocar",
  "scriptBlocks": [
    {
      "phaseLabel": "0:00 – 0:15 • Gancho",
      "goal": "o objetivo deste bloco na cabeça de quem assiste",
      "scriptAndDirection": "a fala pronta ou a direção exata do que mostrar e dizer",
      "retentionTrick": "o micro-gancho, loop aberto ou corte que impede o abandono aqui"
    }
  ],
  "editingAndPacing": "ritmo de cortes, B-roll, legenda, zoom, variação de energia, música e uso do silêncio",
  "commentPromptInVideo": "a provocação exata para falar no vídeo e gerar comentário de debate",
  "pinnedCommentTemplate": "o texto pronto para fixar nos comentários assim que publicar",
  "publishingPlan": "plano de publicação para canal pequeno: duração, SEO com descrição e capítulos, como engrenar as primeiras impressões, qual vídeo sugerir no fim",
  "executionChecklist": ["6 itens verificáveis para conferir antes de apertar Publicar"],
  "commonTraps": ["exatamente 3 erros fatais de quem muda o ângulo de um viral"],
  "metricsToWatch": "o que olhar no YouTube Studio nas primeiras 24h e nos 7 dias — CTR, retenção aos 30s, tempo médio — e o que mudar se cada um estiver baixo"
}

Dê exatamente 4 títulos e exatamente 6 blocos cronológicos cobrindo do 0:00 ao encerramento,
numa escala de 3 a 20 minutos.`, cfg, { temperatura: 0.75 });
}

// ============================================ plano Brasil por nicho ====

async function planoBrasilPorNicho(video, cfg, { nicho = '', autopsia, contexto } = {}) {
  return gerar(`${INSTRUCAO}

Reescreva o PLANO BRASIL · CANAL 0 INSCRITOS deste viral, adaptando 100% para o nicho do usuário.

${nicho
      ? `NICHO ESCOLHIDO (obrigatório adaptar tudo para ele): ${nicho}`
      : 'Nenhum nicho informado — adapte para o nicho mais promissor e sugira 4 nichos extras.'}

${fichaDoVideo(video)}
${fichaDoCanal(contexto)}
${autopsia ? `Por que viralizou: ${autopsia.executiveSummary || ''}\nPsicologia do título: ${autopsia.titlePsychology || ''}` : ''}

Responda neste JSON:
{
  "adaptableNiches": ["exatamente 4 nichos brasileiros, nomes de 1 a 3 palavras"],
  "culturalBridge": "como adaptar conceito, referências, humor e ritmo para o Brasil dentro desse nicho",
  "howToMakeItBetter": ["exatamente 3 melhorias concretas para superar o original nesse nicho"],
  "zeroSubTitleSuggestions": ["exatamente 3 títulos prontos em PT-BR para canal com 0 inscritos nesse nicho"],
  "zeroSubThumbnailConcept": "a thumb completa para vencer no feed brasileiro sem rosto famoso, nesse nicho",
  "zeroSubFirst15Seconds": "o roteiro pronto dos primeiros 15 segundos nesse nicho",
  "zeroSubLaunchStrategy": "lançamento para 0 inscritos: duração de 3 a 20 min, SEO, sequência de vídeos",
  "biggestMistakeToAvoid": "o maior erro ao adaptar essa fórmula para esse nicho no Brasil"
}`, cfg, { temperatura: 0.75 });
}

// ============================================ simulador de feed / CTR ===

async function notaDeCtr(titulo, cfg, { video, nicho = '', concorrentes = [] } = {}) {
  const limpo = String(titulo || '').trim();
  if (!limpo) throw new ErroIA('Digite um título para testar.');

  return gerar(`${INSTRUCAO}

Você é implacável com CTR e psicologia de feed no YouTube do Brasil. Avalie o título do usuário
com honestidade, comparando com os concorrentes reais do feed. Ele tem canal pequeno ou 0
inscritos: o nome do canal não ajuda, o título carrega tudo.

TÍTULO TESTADO: "${limpo}"
${nicho ? `Nicho: ${nicho}` : ''}
${video ? `Referência viral original: "${video.titulo}" (${numero(video.views)} views)` : ''}
${concorrentes.length ? `Títulos concorrentes no mesmo feed:\n${concorrentes.slice(0, 5).map((t) => `• "${t}"`).join('\n')}` : ''}

Elogio fácil não ajuda ninguém: título fraco leva nota baixa. A nota é leitura sua sobre o texto,
não CTR medido — o YouTube não publica CTR de canal alheio.

Responda neste JSON:
{
  "ctrScore": 0 a 100,
  "verdict": "Clique Magnético | Bom Potencial | Mediano | Fraco no Feed",
  "curiosityScore": 0 a 100,
  "clarityScore": 0 a 100,
  "emotionScore": 0 a 100,
  "diagnosis": "comparando direto com os concorrentes: o que prende e o que está perdendo clique",
  "upgradedTitles": ["exatamente 3 versões mais agressivas e clicáveis em PT-BR"]
}`, cfg, { temperatura: 0.6 }).then(fecharClique);
}

// ============================================== radar do nicho =========

async function radarDeNicho(nicho, cfg, { itens = [] } = {}) {
  const lista = itens.slice(0, 20).map((v, i) =>
    `${i + 1}. ${v.titulo} — ${numero(v.views)} views${v.multiplicador != null ? `, ${v.multiplicador.toFixed(1)}x a base` : ''}, ${Math.floor(v.segundos / 60)}min`
  ).join('\n');

  return gerar(`${INSTRUCAO}

Você está analisando o nicho "${nicho}" no YouTube. Diga as 3 fórmulas virais mais fortes hoje
nesse nicho: ângulo, psicologia, modelo de título e a emoção principal. Seja específico —
nada de "faça uma boa thumbnail".
${lista ? `\nOs vídeos que mais estouraram agora nesse nicho:\n${lista}` : ''}

Responda neste JSON:
{
  "headline": "o diagnóstico em uma frase do que está explodindo nesse nicho",
  "formulas": [
    {
      "formulaName": "nome criativo da fórmula",
      "whyItWorks": "por que prende atenção e gera clique ou compartilhamento",
      "titleTemplate": "o modelo de título, com lacunas para preencher",
      "emotionalHook": "a emoção principal que ela aciona"
    }
  ],
  "goldenRule": "a regra de ouro para se destacar nesse nicho",
  "oQueJaSaturou": ["o que já está batido"],
  "brechas": ["onde ainda tem espaço"]
}

Dê exatamente 3 fórmulas.`, cfg, { temperatura: 0.7 });
}

// ================================================= pergunta aberta =====

async function estrategista(pergunta, cfg, { video, contexto, comentarios, autopsia, historico = [] } = {}) {
  const conversa = historico.slice(-6)
    .map((m) => `${m.deQuem === 'usuario' ? 'USUÁRIO' : 'VOCÊ'}: ${m.texto}`)
    .join('\n');

  return gerar(`${INSTRUCAO}

Você é o estrategista viral do ViralLens. Responda direto, prático e com exemplo, usando o vídeo
analisado como referência. Se a resposta não estiver nos dados, diga que é leitura sua.

${fichaDoVideo(video)}
${fichaDoCanal(contexto)}
${autopsia ? `
Nicho detectado: ${autopsia.detectedNiche || ''}
Score viral: ${autopsia.overallViralScore || ''}/100 (${autopsia.classification || ''})
Resumo: ${autopsia.executiveSummary || ''}
Psicologia do título: ${autopsia.titlePsychology || ''}
Gancho 30s: ${autopsia.hookFirst30Seconds || ''}` : ''}
${fichaDosComentarios(comentarios)}
${conversa ? `\nO QUE JÁ FOI CONVERSADO:\n${conversa}\n` : ''}

PERGUNTA: ${pergunta}

Responda neste JSON:
{
  "resposta": "a resposta, em até 3 parágrafos curtos",
  "pontos": ["os pontos práticos, quando couber em lista"],
  "proximoPasso": "o que fazer agora, em uma frase"
}`, cfg, { temperatura: 0.7 });
}

// ============================================= cortes para Shorts =========
// O YouTube publica titulo, duracao, descricao, views, curtidas e comentarios.
// Nao publica o audio nem a curva de retencao do Studio. Entao o corte sai de
// evidencia de verdade quando ela existe — capitulo na descricao, tempo que o
// publico citou num comentario, roteiro colado pelo usuario — e, quando nao
// existe, de leitura estrutural pela duracao e pelo tema. O card diz na cara
// em qual das duas ele esta, para ninguem confundir medicao com palpite.

const TEMPO_NA_LINHA = /\b(\d{1,2}:\d{2}(?::\d{2})?)\b\s*[-–—|]?\s*(.{0,80})/;

const presoEntre = (n, min, max) => Math.min(max, Math.max(min, Math.round(Number(n) || 0)));

function paraMmSs(total) {
  const s = Math.max(0, Math.round(Number(total) || 0));
  const dois = (n) => String(n).padStart(2, '0');
  const h = Math.floor(s / 3600);
  return h > 0
    ? `${h}:${dois(Math.floor((s % 3600) / 60))}:${dois(s % 60)}`
    : `${dois(Math.floor(s / 60))}:${dois(s % 60)}`;
}

function paraSegundos(bruto) {
  const p = String(bruto || '').trim().split(':').map((n) => parseInt(n, 10));
  if (p.some((n) => !Number.isFinite(n))) return 0;
  if (p.length === 2) return Math.max(0, p[0] * 60 + p[1]);
  if (p.length === 3) return Math.max(0, p[0] * 3600 + p[1] * 60 + p[2]);
  return 0;
}

/** Os capitulos que o dono do video escreveu na descricao. */
function capitulosDaDescricao(descricao) {
  const fora = [];
  for (const linha of String(descricao || '').split('\n')) {
    const m = linha.trim().match(TEMPO_NA_LINHA);
    if (!m) continue;
    const resto = (m[2] || '').trim();
    if (resto.length >= 2) fora.push(`${m[1]} ${resto}`);
    if (fora.length >= 20) break;
  }
  return fora;
}

/** Os minutos que o proprio publico citou nos comentarios: evidencia de graca. */
function temposNosComentarios(itens = []) {
  const fora = [];
  for (const c of itens) {
    const texto = String(c?.texto || '');
    const m = texto.match(TEMPO_NA_LINHA);
    if (!m) continue;
    fora.push(`${m[1]} (${c.likes || 0} curtidas): ${texto.replace(/\s+/g, ' ').trim().slice(0, 120)}`);
    if (fora.length >= 15) break;
  }
  return fora;
}

async function cortesParaShorts(video, cfg, { comentarios = [], roteiro = '', quantos = 4, medidos = null } = {}) {
  const total = Math.max(30, Number(video?.segundos) || 0);
  const pedidos = presoEntre(quantos, 2, 5);
  const capitulos = capitulosDaDescricao(video?.descricao);
  const citados = temposNosComentarios(comentarios);
  const colado = String(roteiro || '').trim();
  const comTempo = capitulos.length > 0 || citados.length > 0;

  const base = colado && comTempo ? 'Roteiro + capítulos/comentários + dados da API'
    : colado ? 'Roteiro informado + dados da API'
    : comTempo ? 'Capítulos/comentários + dados da API'
    : 'Leitura estrutural + dados da API (cole o roteiro para acertar o segundo)';

  const pedido = `${INSTRUCAO}

Você é editor de cortes: transforma vídeo longo do YouTube em Short de 25 a 59 segundos.
Seja honesto até doer. A API pública do YouTube entrega título, duração, descrição com
capítulos, views, curtidas e comentários. Ela NÃO entrega o áudio, o vídeo nem a curva de
retenção do Studio. Use primeiro os tempos reais que vierem do roteiro, dos capítulos ou dos
comentários. Sem nenhum deles, proponha janelas estruturais plausíveis — tensão da abertura,
virada do meio, clímax antes do fim — e diga isso na nota de transparência.
Nunca passe da duração real. Nunca dê chance acima de 86%.

Sugira exatamente ${pedidos} cortes.

=== O QUE A API MEDIU ===
Título: ${video?.titulo || ''}
Canal: ${video?.canal || ''}
Duração real: ${paraMmSs(total)} (${total} segundos)
Views: ${video?.views || 0} | Curtidas: ${video?.curtidas || 0} | Comentários: ${video?.comentarios || 0}
${video?.descricao ? `Descrição (trecho): ${String(video.descricao).slice(0, 900)}` : ''}
${capitulos.length ? `\n=== CAPÍTULOS REAIS DA DESCRIÇÃO ===\n${capitulos.map((c) => '- ' + c).join('\n')}` : ''}
${citados.length ? `\n=== TEMPOS CITADOS PELO PÚBLICO NOS COMENTÁRIOS ===\n${citados.map((c) => '- ' + c).join('\n')}` : ''}
${colado ? `\n=== ROTEIRO / LEGENDA COLADA PELO CRIADOR ===\n${colado.slice(0, 6500)}` : ''}

REGRAS:
- Todos os tempos entre 00:00 e ${paraMmSs(total)}.
- Cada corte de 25 a 59 segundos.
- Vídeo curto (até 65s): proponha 2 cortes de 15 a 40s, ou variações de gancho.
- Ordene do maior potencial para o menor.
- Canal novo, 0 inscritos, 0 comentários: não recuse e não devolva vazio. Use duração,
  título, descrição e tema para montar os cortes, e preencha os horários mesmo assim.
- Evidência disponível agora: ${base}.
${medidos ? `- Os horários abaixo foram MEDIDOS nos ${medidos.base} vídeos que mais estouraram neste nicho,
  pela hora real de publicação. Em "horarios", repita EXATAMENTE estes e não invente outros:
  vídeo longo: ${medidos.videoLongo}
  Shorts: ${medidos.shorts.join(' | ')}` : '- Não há hora medida deste nicho: diga na nota que o horário é pico padrão, e não medição.'}

Responda neste JSON:
{
  "notaDeHonestidade": "uma frase dizendo qual evidência sustentou estes cortes e o que a API não entrega",
  "cortes": [
    {
      "inicio": "MM:SS dentro da duração real",
      "fim": "MM:SS, formando corte de 25 a 59 segundos",
      "chance": 15 a 86,
      "titulo": "título curto e forte para o Short em PT-BR, até 65 caracteres",
      "gancho": "a frase exata ou o texto na tela dos primeiros 3 segundos",
      "porque": "por que este trecho segura atenção e puxa para o vídeo completo",
      "edicao": "o que fazer no CapCut ou VN: enquadramento 9:16, legenda, corte de pausa, zoom",
      "hashtags": ["exatamente 3 hashtags curtas começando com #"]
    }
  ],
  "horarios": {
    "shorts": ["2 a 3 janelas de dia e hora em Brasília, ex.: 'Ter/Qui • 18:30–20:30'"],
    "videoLongo": "melhor dia e hora em Brasília para o vídeo longo deste nicho",
    "espacamento": "como espaçar os cortes, ex.: 1 Short a cada 24h depois do vídeo longo",
    "nota": "diga que, em canal novo, estes horários vêm do pico padrão do público brasileiro no nicho até o Studio ter dados próprios"
  }
}`;

  const d = await gerar(pedido, cfg, { temperatura: 0, maxTokens: 8192 });

  // O modelo erra segundo: estoura a duracao, pede corte de 3 minutos. Aqui a
  // conta e nossa, entao o que chega na tela cabe sempre dentro do video.
  const crus = Array.isArray(d?.cortes) ? d.cortes : [];
  const cortes = [];
  for (const c of crus) {
    const inicio = presoEntre(paraSegundos(c?.inicio), 0, Math.max(0, total - 15));
    const tetoDoFim = Math.min(total, inicio + 59);
    const fim = presoEntre(paraSegundos(c?.fim), Math.min(inicio + 15, tetoDoFim), tetoDoFim);
    const tags = (Array.isArray(c?.hashtags) ? c.hashtags : [])
      .map((t) => String(t || '').trim().replace(/\s+/g, ''))
      .filter(Boolean)
      .map((t) => (t.startsWith('#') ? t : '#' + t))
      .slice(0, 3);

    cortes.push({
      inicio: paraMmSs(inicio),
      fim: paraMmSs(fim),
      inicioSeg: inicio,
      fimSeg: fim,
      segundos: Math.max(1, fim - inicio),
      chance: presoEntre(c?.chance ?? 55, 15, 86),
      titulo: String(c?.titulo || '').trim() || 'Corte do vídeo',
      gancho: String(c?.gancho || '').trim(),
      porque: String(c?.porque || '').trim(),
      edicao: String(c?.edicao || '').trim(),
      hashtags: tags.length ? tags : ['#shorts'],
    });
  }

  if (!cortes.length) throw new ErroIA('A IA não devolveu nenhum corte para este vídeo. Tente de novo.');

  cortes.sort((a, b) => b.chance - a.chance);
  const escolhidos = cortes.slice(0, 5).map((c, i) => ({ ...c, posicao: i + 1 }));

  const h = d?.horarios || {};
  const janelas = (Array.isArray(h.shorts) ? h.shorts : [])
    .map((s) => String(s || '').trim()).filter(Boolean).slice(0, 4);

  // Havendo hora medida, ela manda. O modelo so entra no espacamento, que e
  // conselho, nao dado. Antes disso o card dava hora inventada com cara de
  // medicao, e era a pior mentira que o app contava.
  const horarios = medidos
    ? {
      medido: true,
      base: medidos.base,
      shorts: medidos.shorts,
      videoLongo: medidos.videoLongo,
      espacamento: String(h.espacamento || '').trim() || 'Solte 1 Short a cada 24h depois do vídeo longo. Nunca todos de uma vez.',
      nota: medidos.nota,
    }
    : {
      medido: false,
      base: 0,
      shorts: janelas.length ? janelas : ['Seg a Sex • 18:30–20:30 (Brasília)', 'Sáb/Dom • 11:00–13:00 (Brasília)'],
      videoLongo: String(h.videoLongo || '').trim() || 'Qua/Sáb/Dom • 19:00–20:00 (Brasília)',
      espacamento: String(h.espacamento || '').trim() || 'Solte 1 Short a cada 24h depois do vídeo longo. Nunca todos de uma vez.',
      nota: 'ATENÇÃO: este horário NÃO foi medido. É o pico padrão que o modelo supõe para o nicho. '
        + 'Carregue o feed e abra o painel do nicho para o app medir a hora real de quem estourou.',
    };

  return {
    __ia: d?.__ia,
    videoId: video?.id || '',
    titulo: video?.titulo || '',
    duracao: paraMmSs(total),
    segundos: total,
    thumb: video?.thumb || '',
    views: video?.views || 0,
    curtidas: video?.curtidas || 0,
    comentarios: video?.comentarios || 0,
    base,
    capitulosAchados: capitulos.length,
    temposAchados: citados.length,
    notaDeHonestidade: String(d?.notaDeHonestidade || '').trim()
      || 'A API pública do YouTube dá título, duração, capítulos, views, curtidas e comentários. Ela não dá o áudio nem a curva de retenção.',
    cortes: escolhidos,
    horarios,
    em: Date.now(),
  };
}

// ========================================== kit de publicação ============
// O que vai no Studio na hora de subir: descricao, capitulos, tags separadas
// por virgula dentro dos 500 caracteres, comentario fixado, os ganchos de
// abertura e o mapa de loops abertos. As contas de tamanho sao nossas, nao do
// modelo, porque o YouTube corta em 500 sem avisar e gancho de 60 palavras
// nao cabe em 15 segundos por mais que a IA jure que cabe.

const SEPARADOR_DE_ARROBA = /[,;\s\n]+/;
const FORA_DO_ARROBA = /[^A-Za-z0-9_.-]/g;

/** Le "@canal1, canal2" e devolve ['@canal1', '@canal2'], sem repetir. */
function arrobas(bruto) {
  const vistos = [];
  for (const pedaco of String(bruto || '').split(SEPARADOR_DE_ARROBA)) {
    const corte = pedaco.trim().replace(/[.,;:)\]]+$/, '').replace(/^@/, '').trim();
    if (!corte) continue;
    const limpo = corte.normalize('NFD').replace(/[\u0300-\u036f]/g, '').replace(FORA_DO_ARROBA, '');
    if (limpo.length < 2) continue;
    const arroba = '@' + limpo;
    if (!vistos.some((v) => v.toLowerCase() === arroba.toLowerCase())) vistos.push(arroba);
  }
  return vistos;
}

/** Tags separadas por virgula, sem repetir, cabendo nos 500 do YouTube. */
function tagsEmLinha(tags, teto = 500) {
  const vistos = [];
  for (const cru of tags || []) {
    for (const parte of String(cru || '').split(/[,;\n]/)) {
      const limpo = parte.trim().replace(/^#/, '').trim().replace(/\s+/g, ' ');
      if (limpo.length >= 2 && !vistos.some((v) => v.toLowerCase() === limpo.toLowerCase())) vistos.push(limpo);
    }
  }
  const ficam = [];
  let tamanho = 0;
  for (const t of vistos) {
    const custo = ficam.length ? t.length + 2 : t.length;
    if (tamanho + custo > teto) break;
    ficam.push(t);
    tamanho += custo;
  }
  return { linha: ficam.join(', '), tags: ficam, caracteres: tamanho, cortadas: vistos.length - ficam.length };
}

function blocoDeCreditos(mencoes, nota) {
  const limpas = arrobas((mencoes || []).join(' '));
  const texto = String(nota || '').trim();
  if (!limpas.length && !texto) return '';
  const faltando = limpas.filter((m) => !texto.toLowerCase().includes(m.toLowerCase()));
  const linha = texto
    ? (faltando.length ? `${texto} ${faltando.join(' ')}` : texto)
    : `Trechos, referências ou inspiração: ${limpas.join(' ')}`;
  return `Créditos / Canais mencionados:\n${linha}`;
}

/**
 * O validador de gancho: 2,5 palavras por segundo. 28 a 38 palavras cabem nos
 * 12 a 15 segundos que o YouTube usa para decidir se a pessoa fica.
 */
function medirGancho(fala) {
  const palavras = String(fala || '').trim().split(/\s+/).filter(Boolean).length;
  const segundos = Math.round((palavras / 2.5) * 10) / 10;
  const comecoFraco = /^\s*(oi\s+gente|ol[áa]\s+pessoal|e\s*a[íi]\s+galera|fala\s+galera|sejam\s+bem[\s-]vindos)/i.test(String(fala || ''));
  return {
    palavras,
    segundos,
    cabe: palavras >= 28 && palavras <= 38,
    comecoFraco,
    recado: palavras < 28 ? 'curto demais: sobra silêncio ou pressa'
      : palavras > 38 ? 'longo demais: não cabe em 15 segundos'
      : comecoFraco ? 'o tamanho está certo, mas a abertura é saudação — o dedo já rolou'
      : 'cabe nos 12 a 15 segundos',
  };
}

function paraSrt(bruto) {
  const p = String(bruto || '').trim().split(':').map((n) => parseInt(n, 10) || 0);
  const [h, m, s] = p.length === 3 ? p : p.length === 2 ? [0, p[0], p[1]] : [0, 0, 0];
  const dois = (n) => String(n).padStart(2, '0');
  return `${dois(h)}:${dois(m)}:${dois(s)},000`;
}

const maisSegundos = (bruto, quanto) => paraMmSs(paraSegundos(bruto) + quanto);

/** Uma legenda de partida: o gancho nos 15 primeiros segundos e os capitulos. */
function legendasSrt(kit) {
  const linhas = [];
  let n = 1;
  const gancho = kit.ganchos?.[0]?.fala || '';
  if (gancho.trim()) {
    linhas.push(String(n++), '00:00:00,000 --> 00:00:15,000', gancho.trim(), '');
  }
  (kit.capitulos || []).forEach((c, i) => {
    const fim = kit.capitulos[i + 1]?.tempo || maisSegundos(c.tempo, 45);
    linhas.push(String(n++), `${paraSrt(c.tempo)} --> ${paraSrt(fim)}`, String(c.titulo || '').trim(), '');
  });
  return linhas.join('\n').trim() + '\n';
}

async function kitDePublicacao(video, cfg, { autopsia = {}, canais = '', titulo = '', duracao = '', nicho = '' } = {}) {
  const mencoes = arrobas(canais);
  const alvo = String(titulo || '').trim()
    || autopsia?.brazilBlueprint?.zeroSubTitleSuggestions?.[0]
    || video?.titulo || '';
  const tempoAlvo = String(duracao || '').trim() || paraMmSs(video?.segundos || 480);
  const lacunas = autopsia?.unansweredGaps || autopsia?.commentMining?.unansweredGaps || [];

  const pedido = `${INSTRUCAO}

Você monta a publicação de um canal pequeno ou novo no Brasil. O kit tem que estar pronto para
colar no YouTube Studio, sem edição: descrição natural, capítulos que dão vontade de ficar,
exatamente 3 hashtags, comentário fixado, a fala da tela final, 3 aberturas de 28 a 38 palavras
e o mapa de tensões abertas a cada 45 a 60 segundos.

${resumoDaIdentidade(cfg) ? `Identidade fixa do canal, que vale para tudo aqui: ${resumoDaIdentidade(cfg)}\n` : ''}
Vídeo de referência: ${video?.titulo || ''}
Nosso título: ${alvo}
Nicho: ${nicho || autopsia?.detectedNiche || ''}
Duração planejada: ${tempoAlvo}
${autopsia?.newAngleName ? `Nosso ângulo: ${autopsia.newAngleName}` : ''}
${lacunas.length ? `Dúvidas reais que o público deixou: ${lacunas.slice(0, 3).join('; ')}` : ''}
${mencoes.length ? `Canais usados ou mencionados, para entrar na linha de créditos: ${mencoes.join(', ')}` : ''}

REGRAS DURAS:
- Exatamente 3 hashtags.
- De 12 a 18 tags curtas, sem #, que somadas caibam em 500 caracteres.
- Cada abertura com 28 a 38 palavras. Nunca comece com "oi gente" nem com saudação.
- Capítulos começando em 00:00 e cobrindo a duração planejada.
- Tensões abertas a cada 45 a 60 segundos.
- NUNCA invente um @canal que não foi informado. Sem canal informado, deixe os créditos vazios.

Responda neste JSON:
{
  "descricao": "3 a 5 linhas em PT-BR, naturais, com as palavras do nicho sem parecer spam",
  "creditos": "a linha educada de crédito citando exatamente os @canais informados, ou vazio se não houve nenhum",
  "capitulos": [{ "tempo": "00:00", "titulo": "nome curto que não entrega o final" }],
  "hashtags": ["exatamente 3, começando com #"],
  "tags": ["de 12 a 18 tags de busca, curtas, sem #"],
  "comentarioFixado": "comentário fixado com uma pergunta que divide opinião",
  "ganchoDeTelaFinal": "a fala dos últimos 10 a 15 segundos puxando para o próximo vídeo, sem 'acabou' nem 'tchau'",
  "proximoEpisodio": "a ideia do próximo episódio da mesma série, para maratonar",
  "ganchos": [{ "estilo": "Mistério | Choque direto | Inversão", "fala": "a abertura exata, de 28 a 38 palavras" }],
  "loops": [{ "tempo": "00:45", "pergunta": "a tensão que impede de fechar o vídeo", "resolucao": "onde e como ela se resolve" }]
}`;

  const d = await gerar(pedido, cfg, { temperatura: 0.55, maxTokens: 12288 });

  const capitulos = (Array.isArray(d?.capitulos) ? d.capitulos : [])
    .map((c) => ({ tempo: String(c?.tempo || '00:00').trim(), titulo: String(c?.titulo || '').trim() }))
    .filter((c) => c.titulo);

  const hashtags = (Array.isArray(d?.hashtags) ? d.hashtags : [])
    .map((h) => String(h || '').trim().replace(/\s+/g, ''))
    .filter(Boolean)
    .map((h) => (h.startsWith('#') ? h : '#' + h))
    .slice(0, 3);

  const t = tagsEmLinha(d?.tags || []);

  const ganchos = (Array.isArray(d?.ganchos) ? d.ganchos : [])
    .map((g) => {
      const fala = String(g?.fala || '').trim();
      return { estilo: String(g?.estilo || '').trim(), fala, medida: medirGancho(fala) };
    })
    .filter((g) => g.fala)
    .slice(0, 3);

  const loops = (Array.isArray(d?.loops) ? d.loops : [])
    .map((l) => ({
      tempo: String(l?.tempo || '').trim(),
      pergunta: String(l?.pergunta || '').trim(),
      resolucao: String(l?.resolucao || '').trim(),
    }))
    .filter((l) => l.pergunta)
    .slice(0, 7);

  const creditos = blocoDeCreditos(mencoes, d?.creditos);

  // A descricao que vai para o Studio ja sai montada: texto, creditos,
  // capitulos e hashtags, na ordem em que o YouTube le.
  const descricao = [
    String(d?.descricao || '').trim(),
    creditos,
    capitulos.length ? capitulos.map((c) => `${c.tempo} ${c.titulo}`).join('\n') : '',
    hashtags.join(' '),
  ].filter(Boolean).join('\n\n');

  const kit = {
    __ia: d?.__ia,
    videoId: video?.id || '',
    titulo: alvo,
    duracao: tempoAlvo,
    descricaoCrua: String(d?.descricao || '').trim(),
    descricao,
    creditos,
    mencoes,
    capitulos,
    hashtags,
    tags: t.tags,
    tagsLinha: t.linha,
    tagsCaracteres: t.caracteres,
    tagsCortadas: t.cortadas,
    comentarioFixado: String(d?.comentarioFixado || '').trim(),
    ganchoDeTelaFinal: String(d?.ganchoDeTelaFinal || '').trim(),
    proximoEpisodio: String(d?.proximoEpisodio || '').trim(),
    ganchos,
    loops,
    em: Date.now(),
  };
  kit.srt = legendasSrt(kit);
  return kit;
}

// ======================================== diagnóstico do canal inteiro ====
// Tudo aqui parte do que a API mediu: inscritos, views, Shorts contra longos,
// descricao vazia, video sem tag. CTR e retencao nao entram, porque o YouTube
// so mostra isso no Studio do dono — para esses dois existe o card de prints.

const rotuloDeSaude = (n) => (n >= 75 ? 'Canal bem posicionado'
  : n >= 55 ? 'Crescendo, com ajustes'
  : n >= 35 ? 'Travando no algoritmo' : 'Início crítico');

async function diagnosticoDoCanal(r, cfg) {
  const lista = (r.videos || []).slice(0, 20).map((v, i) =>
    `${i + 1}. [${v.curto ? 'SHORT' : 'LONGO'} | ${v.duracao}] "${v.titulo}" | ${v.views} views | ${v.curtidas} curtidas | ${v.comentarios} com. | descrição=${v.descricaoTamanho}c | tags=${v.tags} | ${String(v.publicadoEm).slice(0, 10)}`
  ).join('\n');

  const pedido = `${INSTRUCAO}

Você é consultor de crescimento de canal no YouTube do Brasil, e trabalha sobretudo com canal
novo e pequeno. Analise SÓ os dados abaixo, que são medidos. Nunca invente CTR nem retenção:
esses dois só existem no Studio do dono. Diga o que está errado, o que já está certo, e se este
canal deve ir de Shorts, de vídeos longos ou dos dois.

=== O CANAL, MEDIDO PELA API ===
Nome: ${r.titulo}
${r.arroba ? `Handle: ${r.arroba}` : ''}
País: ${r.pais || 'não informado'}
Inscritos: ${r.inscritosOcultos ? 'ocultos pelo dono' : r.inscritos}
Views somadas: ${r.viewsTotais}
Vídeos públicos: ${r.videosTotais}
Descrição do canal (${r.descricaoTamanho} caracteres): ${r.descricao.trim().slice(0, 500) || '(VAZIA)'}
${r.palavrasChave ? `Palavras-chave hoje: ${String(r.palavrasChave).slice(0, 300)}` : 'Palavras-chave do canal: nenhuma'}

=== A AMOSTRA RECENTE (${(r.videos || []).length} vídeos) ===
Shorts (até 60s): ${r.curtos} vídeos, média de ${r.mediaCurtos} views
Longos (acima de 60s): ${r.longos} vídeos, média de ${r.mediaLongos} views
Engajamento médio ((curtidas+comentários)/views): ${String(r.engajamento).replace('.', ',')}%
Vídeos com descrição curta ou vazia (menos de 40 caracteres): ${r.semDescricao}
Vídeos sem nenhuma tag: ${r.semTags}

=== OS ÚLTIMOS VÍDEOS ===
${lista || '(nenhum vídeo público apareceu)'}

REGRAS:
- Canal muito novo: seja acolhedor e realista ao mesmo tempo. O YouTube ainda está testando
  público. Aponte erro concreto de título, descrição, tag e constância.
- Compare Shorts e longos pelos números acima. Se só existir um dos dois, diga o que testar.
- Nunca chute CTR nem retenção.

Responda neste JSON:
{
  "nota": 10 a 95, a saúde honesta do canal pelos dados acima,
  "resumo": "2 a 3 frases diretas sobre o momento real do canal e o gargalo principal",
  "estrategia": "Híbrido (longos + cortes para Shorts) | Focar em vídeos longos | Focar em Shorts",
  "porqueEstrategia": "2 frases dizendo por que essa é a melhor para ESTE canal agora",
  "acertos": ["de 2 a 4 pontos que o canal já faz bem, tirados dos dados"],
  "erros": [
    { "area": "Títulos | Formato | Frequência | Descrição | Tags | Constância | Posicionamento",
      "gravidade": "ALTA | MÉDIA | BAIXA",
      "problema": "o erro exato que aparece nos dados",
      "correcao": "o que fazer já no próximo vídeo" }
  ],
  "plano7dias": ["de 4 a 5 passos concretos, em ordem, para os próximos 7 dias"],
  "descricaoDoCanal": "descrição pronta de 3 a 5 linhas para a aba Sobre",
  "palavrasChave": ["de 10 a 15 palavras-chave curtas, sem #, para as configurações do canal"]
}

De 3 a 6 erros, do mais grave para o menos grave.`;

  const d = await gerar(pedido, cfg, { temperatura: 0, maxTokens: 12288 });

  // O veredito SAI da nota. Se viesse do modelo, dava para ter 28 de saude com
  // "canal bem posicionado" escrito do lado — foi o que ja aconteceu antes.
  const nota = presoEntre(d?.nota ?? 45, 10, 95);

  const erros = (Array.isArray(d?.erros) ? d.erros : [])
    .map((e) => ({
      area: String(e?.area || 'Geral').trim() || 'Geral',
      gravidade: String(e?.gravidade || 'MÉDIA').trim().toUpperCase(),
      problema: String(e?.problema || '').trim(),
      correcao: String(e?.correcao || '').trim(),
    }))
    .filter((e) => e.problema || e.correcao)
    .slice(0, 6);

  const chaves = tagsEmLinha(d?.palavrasChave || []);

  return {
    __ia: d?.__ia,
    canalId: r.canalId,
    titulo: r.titulo,
    arroba: r.arroba,
    thumb: r.thumb,
    nota,
    veredito: rotuloDeSaude(nota),
    resumo: String(d?.resumo || '').trim(),
    estrategia: String(d?.estrategia || '').trim(),
    porqueEstrategia: String(d?.porqueEstrategia || '').trim(),
    acertos: (Array.isArray(d?.acertos) ? d.acertos : []).map((x) => String(x).trim()).filter(Boolean),
    erros,
    plano7dias: (Array.isArray(d?.plano7dias) ? d.plano7dias : []).map((x) => String(x).trim()).filter(Boolean),
    descricaoDoCanal: String(d?.descricaoDoCanal || '').trim(),
    palavrasChave: chaves.tags,
    palavrasChaveLinha: chaves.linha,
    palavrasChaveCaracteres: chaves.caracteres,
    medido: {
      inscritos: r.inscritos,
      inscritosOcultos: r.inscritosOcultos,
      viewsTotais: r.viewsTotais,
      videosTotais: r.videosTotais,
      amostra: (r.videos || []).length,
      curtos: r.curtos,
      longos: r.longos,
      mediaCurtos: r.mediaCurtos,
      mediaLongos: r.mediaLongos,
      engajamento: r.engajamento,
      semDescricao: r.semDescricao,
      semTags: r.semTags,
      descricaoTamanho: r.descricaoTamanho,
    },
    em: Date.now(),
  };
}

// ========================= identidade do canal e virais para o meu canal ==
// A identidade fica gravada uma vez e entra em todo pedido que gera texto ou
// imagem, para o canal nao mudar de voz a cada video. O "virais para o meu
// canal" le o canal de verdade pela API e so entao escolhe o filtro do feed.

/** O resumo da identidade que vai colado dentro dos outros pedidos. */
function resumoDaIdentidade(prefs) {
  const i = prefs?.identidade || {};
  const partes = [];
  if (i.canal) partes.push(`Canal: ${i.canal}.`);
  if (i.nicho) partes.push(`Nicho: ${i.nicho}.`);
  if (i.estilo) partes.push(`Estilo visual fixo: ${i.estilo}.`);
  if (i.paleta) partes.push(`Paleta: ${i.paleta}.`);
  if (i.tom) partes.push(`Tom de voz e narração: ${i.tom}.`);
  if (i.personagens) partes.push(`Personagens fixos, para manter a consistência: ${i.personagens}.`);
  if (i.telaFinal) partes.push(`Assinatura de tela final: ${i.telaFinal}.`);
  return partes.join(' ');
}

const NICHOS_DO_FEED = [
  ['todos', 'Todos'], ['24', 'Entretenimento'], ['20', 'Games'], ['23', 'Comédia'],
  ['22', 'Pessoas e vlogs'], ['27', 'Educação'], ['28', 'Tecnologia'], ['26', 'Como fazer'],
  ['17', 'Esportes'], ['1', 'Filmes e animação'], ['25', 'Notícias'],
];

/**
 * Le o canal do usuario e diz em que prateleira do feed ele vive. O retrato ja
 * veio medido da API; aqui a IA so nomeia o nicho, o tom e as palavras.
 */
async function perfilDoMeuCanal(r, cfg) {
  const titulos = (r.videos || []).slice(0, 12).map((v, i) => `${i + 1}. ${v.titulo}`).join('\n');

  const pedido = `${INSTRUCAO}

Este é o canal do próprio usuário. Diga em que nicho ele vive, com que voz fala e que palavras
usam quem procura esse conteúdo. Nada de elogio: é para configurar um filtro de busca.

Canal: ${r.titulo}${r.arroba && r.arroba !== '@' ? ` (${r.arroba})` : ''}
Inscritos: ${r.inscritosOcultos ? 'ocultos' : r.inscritos} | Vídeos: ${r.videosTotais}
Descrição do canal: ${r.descricao.trim().slice(0, 400) || '(vazia)'}
Shorts na amostra: ${r.curtos} | Longos: ${r.longos}

Os últimos títulos publicados:
${titulos || '(nenhum)'}

As prateleiras possíveis no nosso feed são estas, e você tem que escolher UMA pelo id:
${NICHOS_DO_FEED.map(([id, nome]) => `${id} = ${nome}`).join(' | ')}

Responda neste JSON:
{
  "nicho": "o nicho e o subnicho por extenso, em até 6 palavras",
  "prateleira": "o id exato de uma das prateleiras acima",
  "tom": "a voz do canal em uma frase: ritmo, humor, formalidade",
  "publico": "quem assiste, em uma frase",
  "palavrasChave": ["de 5 a 8 termos que essa audiência digita na busca"],
  "duracaoQueCabe": "curto | medio | longo | qualquer — a faixa de duração que combina com este canal",
  "porque": "uma frase dizendo no que você se baseou"
}`;

  const d = await gerar(pedido, cfg, { temperatura: 0.3, maxTokens: 4096 });

  const ids = NICHOS_DO_FEED.map(([id]) => id);
  const prateleira = ids.includes(String(d?.prateleira || '').trim()) ? String(d.prateleira).trim() : 'todos';
  const duracoes = ['curto', 'medio', 'longo', 'qualquer'];
  const duracao = duracoes.includes(String(d?.duracaoQueCabe || '').trim()) ? String(d.duracaoQueCabe).trim() : 'qualquer';

  return {
    __ia: d?.__ia,
    canalId: r.canalId,
    canal: r.titulo,
    arroba: r.arroba,
    thumb: r.thumb,
    inscritos: r.inscritos,
    nicho: String(d?.nicho || '').trim(),
    prateleira,
    prateleiraNome: (NICHOS_DO_FEED.find(([id]) => id === prateleira) || [, 'Todos'])[1],
    tom: String(d?.tom || '').trim(),
    publico: String(d?.publico || '').trim(),
    palavrasChave: (Array.isArray(d?.palavrasChave) ? d.palavrasChave : []).map((x) => String(x).trim()).filter(Boolean).slice(0, 8),
    duracao,
    porque: String(d?.porque || '').trim(),
    em: Date.now(),
  };
}

// ========================== capas, teste A/B e prints do Studio ==========
// Tudo aqui depende de o modelo OLHAR a imagem. Modelo cego descreveria uma
// capa que nunca viu, e isso e pior do que nao responder: entao, quando o
// provedor escolhido nao enxerga, caimos no Gemini, e sem Gemini o card diz
// que nao da, em vez de inventar.

async function cfgQueEnxerga(cfg) {
  const daVez = resolver(cfg);
  const casa = await casaQueEnxerga(cfg);

  if (!casa) {
    throw new ErroIA(`${daVez.prov.nome} (${daVez.modelo || 'sem modelo'}) não aceita imagem, e não achei nenhum `
      + 'modelo com visão nas suas chaves. Sem alguém que enxergue, esta leitura seria chute: '
      + 'escolha um modelo com visão nas Configurações.');
  }
  if (!casa.trocado) return { cfg, trocado: false, aviso: '' };

  return {
    cfg: { ...cfg, provedor: casa.prov.id, modelos: { ...(cfg.modelos || {}), [casa.prov.id]: casa.modelo } },
    trocado: true,
    aviso: recadoDaTroca(daVez, casa.prov, casa.modelo),
  };
}

const rotuloDeCapa = (n) => (n >= 68 ? 'Capa forte'
  : n >= 45 ? 'Boa, com ajustes'
  : n >= 25 ? 'Arriscada' : 'Precisa refazer');

/** Auditoria de uma capa real, olhada como ela aparece no feed do celular. */
async function auditoriaDeCapa(imagem, cfg, { titulo = '', nicho = '', referencia = null, arquivo = {}, medida = null, padrao = null } = {}) {
  const visao = await cfgQueEnxerga(cfg);
  const acima = Number(arquivo.bytes || 0) > 2 * 1024 * 1024;

  const pedido = `${INSTRUCAO}

Você é designer sênior de capa de YouTube e audita com rigor, pensando em CTR no celular.
Olhe a capa que veio junto. Não elogie por educação: aponte poluição visual, texto pequeno ou
demais, repetição do título, contraste fraco, falta de foco, proporção errada e o risco de o
carimbo de duração, no canto de baixo à direita, cobrir algo que importa.

=== O ARQUIVO ===
Nome: ${arquivo.nome || 'capa'}
Resolução: ${arquivo.largura || '?'}x${arquivo.altura || '?'}${arquivo.largura && arquivo.altura ? ` (${(arquivo.largura / arquivo.altura).toFixed(2)}:1)` : ''}
Tamanho: ${arquivo.bytes ? Math.round(arquivo.bytes / 1024) + ' KB' : 'desconhecido'}${acima ? ' — ACIMA do limite de 2 MB do YouTube' : ''}
${titulo ? `Título que vai junto com esta capa: "${titulo}"` : 'Título ainda não informado: avalie a capa sozinha e sugira o que escrever.'}
${nicho ? `Nicho do canal: ${nicho}` : ''}
${referencia?.titulo ? `\nReferência viral para comparar: "${referencia.titulo}". Diga se esta capa para o dedo tanto quanto a de um viral do mesmo tema, sem parecer cópia.` : ''}
${medida ? `
=== O QUE O FFMPEG MEDIU NESTA CAPA (não é opinião, é pixel contado) ===
Brilho: ${medida.brilho}/100 | Contraste: ${medida.contraste}/100 | Saturação: ${medida.saturacao}/100
${padrao ? `Nas capas dos ${padrao.amostra} vídeos que mais estouraram no feed do usuário, medidas do mesmo jeito:
Brilho: ${padrao.brilho} | Contraste: ${padrao.contraste} | Saturação: ${padrao.saturacao}
Compare os três números e diga, com eles na mão, onde esta capa fica atrás ou à frente. Não contrarie a medição: se o contraste medido está acima do padrão, não escreva que falta contraste.` : 'Não há capas do nicho medidas para comparar: use estes números como leitura absoluta, sem inventar comparação.'}` : ''}

CONFIRA, SEM PULAR:
1. Se o texto ainda se lê quando a capa vira miniatura no celular. Acima de 4 palavras costuma perder clique.
2. Se o texto só repete o título, o que joga fora a curiosidade.
3. Contraste, saturação e nitidez contra o fundo escuro e contra o claro do YouTube.
4. Se o canto de baixo à direita, onde entra a duração, cobre algo importante.
5. Se a proporção é 16:9 e se o arquivo cabe nos 2 MB.

Responda neste JSON:
{
  "oQueEuVejo": "descrição fiel e curta do que está na capa",
  "textoNaCapa": "o texto exato escrito na capa, ou vazio se não houver",
  "nota": 5 a 92, a força plausível de clique. Poluída, ilegível ou genérica fica entre 10 e 40; mediana entre 45 e 64; contraste forte com curiosidade clara e boa no celular entre 68 e 92,
  "resumo": "2 a 3 frases de veredito, pensando no feed do celular",
  "contraste": 0 a 100,
  "legibilidade": 0 a 100,
  "curiosidade": 0 a 100,
  "composicao": 0 a 100,
  "acertos": ["de 2 a 4 pontos fortes reais desta capa"],
  "correcoes": [
    { "gravidade": "ALTA | MÉDIA | BAIXA", "area": "Texto | Contraste | Composição | Emoção | Proporção | Canto da duração",
      "problema": "o erro específico desta capa", "comoArrumar": "o que fazer no Canva, Photoshop, CapCut ou IA",
      "ganho": "ganho realista, ex.: +10% de clique" }
  ],
  "textoSugerido": "o texto curto que deveria estar na capa, até 4 palavras",
  "promptEmIngles": "prompt detalhado em inglês para recriar uma capa melhor: 16:9, cinematic YouTube thumbnail, high contrast, focal point, clean layout, space for text",
  "checklist": ["exatamente 3 conferências rápidas antes de publicar"]
}

De 3 a 5 correções, da mais grave para a menos grave.`;

  const d = await gerar(pedido, visao.cfg, { temperatura: 0.2, maxTokens: 8192, imagem });

  const nota = presoEntre(d?.nota ?? 45, 5, 92);
  return {
    __ia: d?.__ia,
    aviso: visao.aviso,
    acimaDoLimite: acima,
    arquivo,
    medida,
    padrao,
    nota,
    veredito: rotuloDeCapa(nota),
    oQueEuVejo: String(d?.oQueEuVejo || '').trim(),
    textoNaCapa: String(d?.textoNaCapa || '').trim(),
    resumo: String(d?.resumo || '').trim(),
    contraste: presoEntre(d?.contraste ?? 0, 0, 100),
    legibilidade: presoEntre(d?.legibilidade ?? 0, 0, 100),
    curiosidade: presoEntre(d?.curiosidade ?? 0, 0, 100),
    composicao: presoEntre(d?.composicao ?? 0, 0, 100),
    acertos: (Array.isArray(d?.acertos) ? d.acertos : []).map((x) => String(x).trim()).filter(Boolean),
    correcoes: (Array.isArray(d?.correcoes) ? d.correcoes : []).map((c) => ({
      gravidade: String(c?.gravidade || 'MÉDIA').trim().toUpperCase(),
      area: String(c?.area || 'Geral').trim(),
      problema: String(c?.problema || '').trim(),
      comoArrumar: String(c?.comoArrumar || '').trim(),
      ganho: String(c?.ganho || '').trim(),
    })).filter((c) => c.problema || c.comoArrumar).slice(0, 5),
    textoSugerido: String(d?.textoSugerido || '').trim(),
    promptEmIngles: String(d?.promptEmIngles || '').trim(),
    checklist: (Array.isArray(d?.checklist) ? d.checklist : []).map((x) => String(x).trim()).filter(Boolean).slice(0, 3),
    em: Date.now(),
  };
}

/** Duas capas e dois títulos brigando no mesmo feed. */
async function testeDeCapas(capaA, capaB, cfg, { tituloA = '', tituloB = '', nicho = '' } = {}) {
  const visao = await cfgQueEnxerga(cfg);

  const pedido = `${INSTRUCAO}

Teste A/B de feed do YouTube, sem dó. Vieram duas imagens: a PRIMEIRA é a opção A, a SEGUNDA
é a opção B. Avalie contraste no feed escuro e no claro, legibilidade quando a capa fica
pequena, curiosidade, e se capa e título se completam em vez de repetir a mesma informação.

OPÇÃO A — título: ${tituloA || '(não informado)'}
OPÇÃO B — título: ${tituloB || '(não informado)'}
${nicho ? `Nicho: ${nicho}` : ''}

Responda neste JSON:
{
  "vencedora": "A | B | empate",
  "notaA": 0 a 100,
  "notaB": 0 a 100,
  "vantagem": "a vantagem plausível, ex.: '+12% de chance de clique' ou 'quase empatadas'",
  "resumo": "2 a 3 frases dizendo qual faz mais gente parar de rolar no celular, e por quê",
  "porqueVence": ["de 2 a 4 motivos concretos da vencedora"],
  "ajustesNaVencedora": ["2 ajustes rápidos para ela ficar ainda mais forte"],
  "errosDaPerdedora": ["de 2 a 3 pontos fracos que custaram clique"]
}`;

  const d = await gerar(pedido, visao.cfg, { temperatura: 0.2, maxTokens: 8192, imagem: [capaA, capaB] });

  const notaA = presoEntre(d?.notaA ?? 50, 0, 100);
  const notaB = presoEntre(d?.notaB ?? 50, 0, 100);
  // A vencedora SAI das notas: ja aconteceu de o modelo dar 71 contra 48 e
  // escrever "empate" na linha de cima.
  const dif = notaA - notaB;
  const vencedora = Math.abs(dif) < 5 ? 'empate' : (dif > 0 ? 'A' : 'B');

  return {
    __ia: d?.__ia,
    aviso: visao.aviso,
    notaA,
    notaB,
    vencedora,
    rotulo: vencedora === 'empate' ? 'Empate: melhore as duas' : `Opção ${vencedora} vence`,
    vantagem: String(d?.vantagem || '').trim(),
    resumo: String(d?.resumo || '').trim(),
    porqueVence: (Array.isArray(d?.porqueVence) ? d.porqueVence : []).map((x) => String(x).trim()).filter(Boolean),
    ajustesNaVencedora: (Array.isArray(d?.ajustesNaVencedora) ? d.ajustesNaVencedora : []).map((x) => String(x).trim()).filter(Boolean),
    errosDaPerdedora: (Array.isArray(d?.errosDaPerdedora) ? d.errosDaPerdedora : []).map((x) => String(x).trim()).filter(Boolean),
    em: Date.now(),
  };
}

/** Os prints do Studio: o unico lugar de onde CTR e retencao reais podem vir. */
async function lerPrintsDoStudio(imagens, cfg, { contexto = '' } = {}) {
  const visao = await cfgQueEnxerga(cfg);
  const quantos = imagens.length;

  const pedido = `${INSTRUCAO}

Chegaram ${quantos} print${quantos > 1 ? 's' : ''} do YouTube Studio do próprio criador. É daqui que
saem CTR e retenção de verdade: a API pública não entrega nenhum dos dois. Leia os números que
aparecem na imagem, ache o gargalo real e diga o que mudar neste vídeo ou no próximo.
Se um número não estiver visível, diga que não está — não estime.

${contexto ? `Contexto que o criador deu: ${contexto}` : ''}

Responda neste JSON:
{
  "numerosQueAparecem": "resumo fiel dos números visíveis: impressões, CTR, views, duração média. Diga quais não aparecem",
  "gargalo": "Capa e título (CTR baixo) | Início 0–30s (queda brusca) | Meio do vídeo (perda de ritmo) | Pouca distribuição | Está saudável",
  "ondeCai": "o minuto aproximado da maior queda, ou vazio se não houver gráfico de retenção",
  "nota": 0 a 100, a saúde deste vídeo pelo que os prints mostram,
  "diagnostico": "2 a 3 frases, só com o que está na imagem",
  "acoes": [
    { "gravidade": "ALTA | MÉDIA | BAIXA", "area": "Capa | Título | Gancho 0–30s | Ritmo | Distribuição | Tela final",
      "achado": "o que exatamente os números mostram", "oQueMudar": "o que fazer diferente no próximo vídeo",
      "ganho": "ex.: +2% de CTR ou +10% de retenção" }
  ],
  "novoTitulo": "um título para testar, se o CTR estiver baixo",
  "novaCapa": "o ajuste de capa para testar"
}

De 3 a 5 ações, da mais grave para a menos grave.`;

  const d = await gerar(pedido, visao.cfg, { temperatura: 0.2, maxTokens: 8192, imagem: imagens });

  const nota = presoEntre(d?.nota ?? 50, 0, 100);
  return {
    __ia: d?.__ia,
    aviso: visao.aviso,
    prints: quantos,
    nota,
    veredito: nota >= 70 ? 'Saudável, dá para escalar'
      : nota >= 50 ? 'Bom, ajustar no próximo'
      : nota >= 30 ? 'Gargalo claro' : 'Crítico, refazer a estratégia',
    numerosQueAparecem: String(d?.numerosQueAparecem || '').trim(),
    gargalo: String(d?.gargalo || '').trim(),
    ondeCai: String(d?.ondeCai || '').trim(),
    diagnostico: String(d?.diagnostico || '').trim(),
    acoes: (Array.isArray(d?.acoes) ? d.acoes : []).map((a) => ({
      gravidade: String(a?.gravidade || 'MÉDIA').trim().toUpperCase(),
      area: String(a?.area || 'Geral').trim(),
      achado: String(a?.achado || '').trim(),
      oQueMudar: String(a?.oQueMudar || '').trim(),
      ganho: String(a?.ganho || '').trim(),
    })).filter((a) => a.achado || a.oQueMudar).slice(0, 5),
    novoTitulo: String(d?.novoTitulo || '').trim(),
    novaCapa: String(d?.novaCapa || '').trim(),
    em: Date.now(),
  };
}

// ================================================ estúdio de capas ======
// O pedido em ingles e montado aqui, no codigo, a partir do que a autopsia ja
// disse — nao custa IA nenhuma e sempre sai. Gerar a imagem e opcional: se o
// Gemini recusar, o card entrega o texto do pedido para o usuario colar onde
// quiser, que e o que o app Android tambem faz.

const CAPA_PADRAO = 'gemini-2.5-flash-image';

function pedidoDeCapa(video, a, { personagem = '', titulo = '', angulo = '', temReferencia = false, temFoto = false, identidade = '' } = {}) {
  const l = [];
  l.push('Create a higher-CTR 16:9 YouTube thumbnail, made to beat the competitor cover in the mobile feed.');
  if (temReferencia) {
    l.push("Use the FIRST attached image (the competitor's viral thumbnail) to read what grabs attention: framing, "
      + 'dramatic lighting, emotional tension, visual hierarchy. Keep what stops the scroll, but upgrade contrast, '
      + 'clarity, subject separation and storytelling so OUR cover looks sharper and more clickable. '
      + 'Do NOT copy the original people, logos or foreign text verbatim.');
  }
  if (a?.thumbnailVisualAnalysis) l.push(`Competitor cover to outperform: ${String(a.thumbnailVisualAnalysis).slice(0, 450)}`);
  if (temFoto) {
    l.push(`Use the ${temReferencia ? 'SECOND' : 'FIRST'} attached image as the main character reference. `
      + "Preserve this person's face, hair, age, skin tone and recognizable identity faithfully, "
      + 'with a more expressive reaction and matching cinematic lighting.');
  }
  if (personagem) l.push(`Main character identity and style lock: ${personagem}.`);
  if (identidade) l.push(`Channel identity to respect: ${identidade}`);
  const anguloFinal = angulo || a?.newAngleName || '';
  if (anguloFinal) l.push(`The angle this cover must land in half a second: ${anguloFinal}.`);
  const gatilhos = (a?.emotionalTriggers || []).slice(0, 3).map((g) => g?.name).filter(Boolean).join(', ');
  if (gatilhos) l.push(`Target emotional triggers: ${gatilhos}.`);
  if (titulo) {
    l.push(`Include ONLY this short, ultra-bold, ultra-legible Brazilian Portuguese text overlay, with strong outline `
      + `and drop shadow: "${titulo}". Do NOT add any other words, watermarks, fake view counters or foreign text.`);
  } else {
    l.push('Do NOT put any text, letters, numbers, logos, watermarks or fake view badges inside the image.');
  }
  l.push(`Topic: ${a?.detectedNiche || ''} — ${video?.titulo || ''}.`);
  if (a?.brazilBlueprint?.zeroSubThumbnailConcept) {
    l.push(`Concept for a brand-new Brazilian channel: ${String(a.brazilBlueprint.zeroSubThumbnailConcept).slice(0, 300)}`);
  }
  l.push('Mandatory: 16:9 at 1280x720 or more, at most 2 focal elements, deep contrast that pops in both the dark and '
    + "the light YouTube theme, bottom-right corner left clean for YouTube's duration badge, legible at tiny "
    + 'thumbnail size on a phone.');
  return l.join('\n');
}

/** Pede a imagem ao Gemini. Devolve a capa em base64, ou diz por que nao deu. */
async function gerarCapaNoGemini(pedido, cfg, imagens = []) {
  const chave = String((cfg?.chaves || {}).gemini || '').trim();
  if (!chave) {
    return { ok: false, motivo: 'semGemini',
      mensagem: 'Gerar a imagem aqui dentro precisa de uma chave do Gemini. Sem ela, copie o pedido e gere onde preferir.' };
  }

  const partes = [...imagens.filter(Boolean).map((f) => ({ inlineData: { mimeType: f.mime, data: f.base64 } })), { text: pedido }];
  const modelos = [cfg?.modelos?.geminiImagem, CAPA_PADRAO].filter(Boolean);

  // Se o nome do modelo de imagem mudar de novo, perguntamos a lista ao proprio
  // Gemini em vez de deixar o card quebrado.
  try {
    const l = await fetch(`https://generativelanguage.googleapis.com/v1beta/models?key=${encodeURIComponent(chave)}`);
    const d = await l.json().catch(() => ({}));
    for (const m of d.models || []) {
      const nome = String(m.name || '').replace(/^models\//, '');
      if (/image/i.test(nome) && !/embed/i.test(nome) && !modelos.includes(nome)) modelos.push(nome);
    }
  } catch { /* sem lista, tentamos so os nomes que conhecemos */ }

  let ultimo = '';
  for (const modelo of modelos.slice(0, 4)) {
    try {
      const r = await fetch(
        `https://generativelanguage.googleapis.com/v1beta/models/${encodeURIComponent(modelo)}:generateContent?key=${encodeURIComponent(chave)}`,
        {
          method: 'POST',
          headers: { 'Content-Type': 'application/json' },
          body: JSON.stringify({ contents: [{ role: 'user', parts: partes }] }),
        },
      );
      const d = await r.json().catch(() => ({}));
      if (!r.ok) { ultimo = d?.error?.message || `erro ${r.status}`; continue; }
      const foto = (d?.candidates?.[0]?.content?.parts || []).find((p) => p.inlineData?.data);
      if (foto) {
        return { ok: true, modelo, mime: foto.inlineData.mimeType || 'image/png', base64: foto.inlineData.data };
      }
      ultimo = 'o modelo respondeu, mas sem imagem';
    } catch (erro) {
      ultimo = erro.message;
    }
  }
  return { ok: false, motivo: 'recusado',
    mensagem: `O Gemini não gerou a capa (${ultimo}). Copie o pedido abaixo e gere onde você preferir.` };
}

// ====================================== auditoria do meu próprio vídeo ===
// Aqui o app olha o SEU arquivo antes de ele subir. O ffprobe mede e o ffmpeg
// tira 12 quadros; a IA olha os quadros e o que voce contou. O semaforo no
// fim nao e enfeite: acima de 65 o app manda postar como esta, entre 48 e 64
// pede ajuste rapido, e so abaixo de 48 fala em refazer. Isso impede o
// conselho eterno de "grava tudo de novo" que nao ajuda ninguem.

const semaforoDeVideo = (n) => (n >= 65
  ? { cor: 'verde', rotulo: 'PODE POSTAR ASSIM', recado: 'o que vier abaixo é polimento, não obrigação' }
  : n >= 48
    ? { cor: 'ambar', rotulo: 'AJUSTE RÁPIDO, NÃO REFAÇA', recado: 'dá para resolver no editor, sem gravar de novo' }
    : { cor: 'vermelho', rotulo: 'REFAZER ANTES DE POSTAR', recado: 'o problema é de base, e ajuste no editor não cobre' });

const rotuloDeChance = (n) => (n >= 65 ? 'Alto potencial'
  : n >= 48 ? 'Bom potencial, com ajustes'
  : n >= 25 ? 'Arriscado' : 'Baixo potencial');

async function auditarMeuVideo(medida, quadros, cfg, { titulo = '', nicho = '', roteiro = '', canais = '', referencia = null } = {}) {
  const semQuadros = !quadros.length;
  const visao = semQuadros ? { cfg, aviso: '' } : await cfgQueEnxerga(cfg);
  const mencoes = arrobas(canais);

  const pedido = `${INSTRUCAO}

Você audita o vídeo de um criador de canal pequeno ou novo, ANTES de ele publicar. Seja
sincero até doer, mas justo: canal pequeno nunca tem chance acima de 88%.
${resumoDaIdentidade(cfg) ? `Identidade fixa do canal: ${resumoDaIdentidade(cfg)}` : ''}

=== O ARQUIVO, MEDIDO PELO FFPROBE ===
Nome: ${medida.nome}
Duração: ${medida.duracao} (${Math.round(medida.segundos)}s)
Resolução: ${medida.largura}x${medida.altura} — ${medida.formato}
Codec: ${medida.codec}${medida.fps ? ` · ${medida.fps} fps` : ''}
Áudio: ${medida.temAudio ? `sim (${medida.codecDoAudio})` : 'NÃO TEM FAIXA DE ÁUDIO'}
Tamanho: ${Math.round(medida.bytes / 1048576)} MB
${titulo ? `Título planejado: "${titulo}"` : 'Título ainda não escolhido.'}
${nicho ? `Nicho: ${nicho}` : ''}
${mencoes.length ? `Canais mencionados pelo criador: ${mencoes.join(', ')}` : ''}
${referencia?.titulo ? `Viral de referência: "${referencia.titulo}"` : ''}
${roteiro ? `\n=== A FALA / ROTEIRO QUE O CRIADOR COLOU ===\n${String(roteiro).slice(0, 6000)}` : ''}

${semQuadros
  ? '=== SEM QUADROS ===\nO codec não deixou ler nenhum quadro deste arquivo. Avalie o título, a fala e o que o ffprobe mediu. Deixe claro no resumo que você NÃO viu a imagem, dê 50 em "imagemESom" e peça para converter para MP4 (H.264).'
  : `=== OS ${quadros.length} QUADROS REAIS ===\nVêm na ordem do vídeo, nestes tempos: ${quadros.map((q) => q.tempo).join(', ')}. Olhe cada um.`}

REGRAS:
- Se o formato, a falta de áudio, texto ilegível, começo lento ou imagem genérica atrapalharem,
  penalize e aponte o tempo exato.
- Cada correção diz O QUE está errado e COMO arrumar no CapCut ou no VN.
- Chance a partir de 65: NÃO mande refazer. Escreva que está pronto para postar e liste só
  polimento, com gravidade BAIXA ou MÉDIA.
- Chance entre 48 e 64: só ajuste rápido, sem regravar.
- Abaixo de 48: aí sim pode falar em refazer.
- Nunca invente um @canal que não foi informado.

Responda neste JSON:
{
  "oQueE": "o que este vídeo mostra ou fala, em uma frase",
  "osPrimeiros15": "o que acontece, de verdade, nos primeiros 15 segundos",
  "chance": 5 a 88, a chance plausível de este vídeo estourar num canal pequeno. Amador, lento ou confuso fica entre 10 e 35; bom com ajustes entre 40 e 64; gancho e ritmo fortes entre 65 e 88,
  "resumo": "2 a 3 frases de veredito, só com o que você viu, ouviu ou leu",
  "gancho": 0 a 100,
  "ritmo": 0 a 100,
  "imagemESom": 0 a 100,
  "promessa": 0 a 100,
  "acertos": ["de 2 a 4 pontos fortes reais"],
  "correcoes": [
    { "tempo": "o trecho, ex.: 00:00–00:08 ou 01:12 ou Final",
      "gravidade": "ALTA | MÉDIA | BAIXA",
      "area": "Gancho | Ritmo | Visual | Legendas | Áudio | Retenção | Final",
      "problema": "o erro exato naquele momento",
      "comoArrumar": "o que fazer no editor",
      "ganho": "ganho realista, ex.: +8% a +14%" }
  ],
  "tituloMelhor": "um título mais forte em PT-BR, até 70 caracteres",
  "ganchoMelhor": "a abertura pronta dos 15 primeiros segundos, sem saudação",
  "descricaoPronta": "3 a 5 linhas prontas para colar no Studio, sem entregar o final",
  "hashtags": ["exatamente 3, começando com #"],
  "tags": ["de 12 a 18 tags curtas, sem #"],
  "checklist": ["de 3 a 5 conferências antes de publicar"]
}

De 3 a 6 correções, da mais grave para a menos grave.`;

  const d = await gerar(pedido, visao.cfg, {
    temperatura: 0,
    maxTokens: 12288,
    imagem: semQuadros ? null : quadros.map((q) => ({ mime: q.mime, base64: q.base64 })),
  });

  const chance = presoEntre(d?.chance ?? 45, 5, 88);
  const t = tagsEmLinha(d?.tags || []);
  const hashtags = (Array.isArray(d?.hashtags) ? d.hashtags : [])
    .map((h) => String(h || '').trim().replace(/\s+/g, ''))
    .filter(Boolean)
    .map((h) => (h.startsWith('#') ? h : '#' + h))
    .slice(0, 3);

  const creditos = blocoDeCreditos(mencoes, '');
  const descricao = [String(d?.descricaoPronta || '').trim(), creditos, hashtags.join(' ')]
    .filter(Boolean).join('\n\n');

  const medidaDoGancho = medirGancho(d?.ganchoMelhor || '');

  return {
    __ia: d?.__ia,
    aviso: visao.aviso,
    semQuadros,
    quadros: quadros.length,
    tempos: quadros.map((q) => q.tempo),
    medida,
    chance,
    veredito: rotuloDeChance(chance),
    semaforo: semaforoDeVideo(chance),
    oQueE: String(d?.oQueE || '').trim(),
    osPrimeiros15: String(d?.osPrimeiros15 || '').trim(),
    resumo: String(d?.resumo || '').trim(),
    gancho: presoEntre(d?.gancho ?? 0, 0, 100),
    ritmo: presoEntre(d?.ritmo ?? 0, 0, 100),
    imagemESom: semQuadros ? 50 : presoEntre(d?.imagemESom ?? 0, 0, 100),
    promessa: presoEntre(d?.promessa ?? 0, 0, 100),
    acertos: (Array.isArray(d?.acertos) ? d.acertos : []).map((x) => String(x).trim()).filter(Boolean),
    correcoes: (Array.isArray(d?.correcoes) ? d.correcoes : []).map((c) => ({
      tempo: String(c?.tempo || '').trim(),
      gravidade: String(c?.gravidade || 'MÉDIA').trim().toUpperCase(),
      area: String(c?.area || 'Geral').trim(),
      problema: String(c?.problema || '').trim(),
      comoArrumar: String(c?.comoArrumar || '').trim(),
      ganho: String(c?.ganho || '').trim(),
    })).filter((c) => c.problema || c.comoArrumar).slice(0, 6),
    tituloMelhor: String(d?.tituloMelhor || '').trim(),
    ganchoMelhor: String(d?.ganchoMelhor || '').trim(),
    medidaDoGancho,
    descricao,
    hashtags,
    mencoes,
    tags: t.tags,
    tagsLinha: t.linha,
    tagsCaracteres: t.caracteres,
    checklist: (Array.isArray(d?.checklist) ? d.checklist : []).map((x) => String(x).trim()).filter(Boolean).slice(0, 5),
    em: Date.now(),
  };
}

// ====================================== auditoria antes de publicar =====
// A última conferência: o plano do SEU vídeo contra o viral que você estudou.
// Não é a autópsia do outro, é a nota do que você vai fazer — e, sem título,
// sem gancho ou sem ângulo novo, a nota cai, porque na vida real cai também.

async function auditarAntesDePublicar(video, a, cfg, { titulo = '', mudei = '', gancho = '', capa = '', duracao = '', intel = null } = {}) {
  const pedido = `${INSTRUCAO}

Avalie, sem dó, se este vídeo que ainda vai ser feito tem chance real num canal novo ou pequeno.
${resumoDaIdentidade(cfg) ? `Identidade fixa do canal: ${resumoDaIdentidade(cfg)}` : ''}

=== O VIRAL DE REFERÊNCIA, MEDIDO PELA API ===
Título: ${video?.titulo || ''}
Canal: ${video?.canal || ''} | País: ${video?.pais || 'não informado'}
Views: ${video?.views || 0} | Engajamento: ${video?.engajamento != null ? video.engajamento : '—'}
Duração: ${video?.segundos ? paraMmSs(video.segundos) : 'não informada'} | Nicho: ${a?.detectedNiche || ''}
Score viral do original: ${a?.overallViralScore ?? '—'}/100
${intel?.blueOceanScore != null ? `Oceano azul no Brasil: ${intel.blueOceanScore}/100 (${intel.saturationVerdict || ''})` : ''}
${intel?.unansweredGaps?.length ? `Lacunas que o público pediu nos comentários: ${intel.unansweredGaps.slice(0, 4).join('; ')}` : ''}

=== O PLANO DO MEU VÍDEO ===
Meu título: ${titulo || '(ainda não definido — penalize o clique)'}
O que eu mudei, o ângulo novo: ${mudei || '(não informado — penalize a diferenciação, porque sem isso é cópia)'}
Meu gancho dos 15 primeiros segundos: ${gancho || '(ainda não definido — penalize a retenção)'}
Minha capa: ${capa || '(não informada — penalize o clique)'}
Duração planejada: ${duracao || 'não informada'}

REGRAS:
- Canal pequeno nunca passa de 88%.
- Cópia direta ou título genérico fica entre 10 e 35. Ângulo bom com falhas, entre 40 e 64.
  Bem diferenciado, com gancho forte e mercado livre, entre 65 e 88.
- Cada correção diz o problema e como resolver agora, antes de gravar.

Responda neste JSON:
{
  "chance": 5 a 88,
  "resumo": "2 a 3 frases dizendo por que a chance é essa, para um canal pequeno",
  "diferenciacao": 0 a 100, o quanto o ângulo mudou de verdade em relação ao original,
  "clique": 0 a 100, a força de título e capa juntos no celular,
  "retencao": 0 a 100, o quanto o gancho dos 15 primeiros segundos prende,
  "mercado": 0 a 100, considerando a saturação real do tema no Brasil,
  "acertos": ["de 2 a 4 pontos já resolvidos no plano"],
  "correcoes": [
    { "gravidade": "ALTA | MÉDIA | BAIXA",
      "area": "Título | Gancho 15s | Ângulo novo | Capa | Duração | Mercado",
      "problema": "o que está errado no plano, agora",
      "comoArrumar": "o que mudar antes de gravar",
      "ganho": "ex.: +8% a +12%" }
  ],
  "tituloMelhor": "uma versão mais forte do título, até 70 caracteres",
  "ganchoMelhor": "a abertura pronta dos 15 primeiros segundos, sem saudação",
  "checklist": ["de 3 a 5 conferências antes de publicar"]
}

De 3 a 6 correções, da mais grave para a menos grave.`;

  const d = await gerar(pedido, cfg, { temperatura: 0, maxTokens: 10240 });

  const chance = presoEntre(d?.chance ?? 45, 5, 88);
  return {
    __ia: d?.__ia,
    chance,
    veredito: rotuloDeChance(chance),
    semaforo: semaforoDeVideo(chance),
    resumo: String(d?.resumo || '').trim(),
    diferenciacao: presoEntre(d?.diferenciacao ?? 0, 0, 100),
    clique: presoEntre(d?.clique ?? 0, 0, 100),
    retencao: presoEntre(d?.retencao ?? 0, 0, 100),
    mercado: presoEntre(d?.mercado ?? 0, 0, 100),
    acertos: (Array.isArray(d?.acertos) ? d.acertos : []).map((x) => String(x).trim()).filter(Boolean),
    correcoes: (Array.isArray(d?.correcoes) ? d.correcoes : []).map((c) => ({
      gravidade: String(c?.gravidade || 'MÉDIA').trim().toUpperCase(),
      area: String(c?.area || 'Geral').trim(),
      problema: String(c?.problema || '').trim(),
      comoArrumar: String(c?.comoArrumar || '').trim(),
      ganho: String(c?.ganho || '').trim(),
    })).filter((c) => c.problema || c.comoArrumar).slice(0, 6),
    tituloMelhor: String(d?.tituloMelhor || '').trim(),
    ganchoMelhor: String(d?.ganchoMelhor || '').trim(),
    medidaDoGancho: medirGancho(d?.ganchoMelhor || ''),
    checklist: (Array.isArray(d?.checklist) ? d.checklist : []).map((x) => String(x).trim()).filter(Boolean).slice(0, 5),
    em: Date.now(),
  };
}

module.exports = {
  quemVaiEnxergar,
  autopsiaCompleta, inteligenciaProfunda, buscaBrasileira, manualDeAngulo,
  planoBrasilPorNicho, notaDeCtr, radarDeNicho, estrategista,
  PROVEDORES, acharProvedor, resolver,
  gerar, listarModelos, testar, ambienteParaRea, acharOlho, temIA,
  autopsia, anguloVencedor, diagnosticoDeNicho, autopsiaProfunda,
  cortesParaShorts, paraMmSs, paraSegundos,
  kitDePublicacao, arrobas, tagsEmLinha, medirGancho, legendasSrt,
  diagnosticoDoCanal,
  perfilDoMeuCanal, resumoDaIdentidade,
  auditoriaDeCapa, testeDeCapas, lerPrintsDoStudio,
  pedidoDeCapa, gerarCapaNoGemini,
  auditarMeuVideo,
  auditarAntesDePublicar,
  ErroIA,
};
