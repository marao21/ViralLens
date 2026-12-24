'use strict';

const { contextBridge, ipcRenderer, webUtils } = require('electron');

contextBridge.exposeInMainWorld('api', {
  // ambiente
  checarAmbiente: () => ipcRenderer.invoke('ambiente:checar'),
  cotaDoDia: () => ipcRenderer.invoke('cota:estado'),
  instalar: () => ipcRenderer.invoke('setup:instalar'),

  // youtube
  descobrir: (filtros) => ipcRenderer.invoke('yt:descobrir', filtros),
  peneirarAcervo: (filtros) => ipcRenderer.invoke('acervo:peneirar', filtros),
  estadoDoAcervo: () => ipcRenderer.invoke('acervo:estado'),
  porqueVeioPouco: (filtros) => ipcRenderer.invoke('acervo:porque', filtros),
  esquecerAcervo: () => ipcRenderer.invoke('acervo:esquecer'),
  feedGuardado: (assinatura) => ipcRenderer.invoke('feed:ler', assinatura),
  guardarFeed: (assinatura, feed) => ipcRenderer.invoke('feed:gravar', assinatura, feed),
  esquecerFeeds: () => ipcRenderer.invoke('feed:esquecer'),
  porLink: (link) => ipcRenderer.invoke('yt:porLink', link),
  testarChaveYoutube: (chave) => ipcRenderer.invoke('yt:testarChave', chave),

  // ia
  autopsia: (video, refazer, contexto) => ipcRenderer.invoke('ia:autopsia', { video, refazer, contexto }),
  historicoDoCanal: (canalId, videoId) => ipcRenderer.invoke('yt:canal', canalId, videoId),
  parecidos: (video) => ipcRenderer.invoke('yt:parecidos', video),
  comentarios: (videoId) => ipcRenderer.invoke('yt:comentarios', videoId),

  // o dossie completo da tela de Analisar
  dossie: (video, nicho, refazer) => ipcRenderer.invoke('ia:dossie', { video, nicho, refazer }),
  investigar: (video, autopsia, contexto, comentarios, nicho) =>
    ipcRenderer.invoke('ia:profundaDados', { video, autopsia, contexto, comentarios, nicho }),
  planoPorNicho: (video, nicho, autopsia, contexto) =>
    ipcRenderer.invoke('ia:planoPorNicho', { video, nicho, autopsia, contexto }),
  notaDeCtr: (titulo, referencia, nicho, concorrentes) =>
    ipcRenderer.invoke('ia:ctr', { titulo, referencia, nicho, concorrentes }),
  manualDeAngulo: (video, angulo, contexto, autopsia, nicho) =>
    ipcRenderer.invoke('ia:manualDeAngulo', { video, angulo, contexto, autopsia, nicho }),
  estrategista: (pergunta, video, contexto, comentarios, autopsia, historico) =>
    ipcRenderer.invoke('ia:estrategista', { pergunta, video, contexto, comentarios, autopsia, historico }),
  aoAndarDossie: (cb) => {
    const o = (_e, p) => cb(p);
    ipcRenderer.on('dossie:passo', o);
    return () => ipcRenderer.removeListener('dossie:passo', o);
  },
  anguloVencedor: (itens) => ipcRenderer.invoke('ia:angulo', itens),
  diagnosticoDeNicho: (nicho, itens) => ipcRenderer.invoke('ia:nicho', { nicho, itens }),
  autopsiaProfunda: (video) => ipcRenderer.invoke('ia:profunda', video),
  testarIA: () => ipcRenderer.invoke('ia:testar'),
  listarModelosIA: () => ipcRenderer.invoke('ia:modelos'),
  cancelar: (id) => ipcRenderer.invoke('tarefa:cancelar', id),

  // salvos e quebras
  listarSalvos: () => ipcRenderer.invoke('salvos:listar'),
  alternarSalvo: (video) => ipcRenderer.invoke('salvos:alternar', video),
  listarQuebras: () => ipcRenderer.invoke('quebras:listar'),
  apagarQuebra: (pasta) => ipcRenderer.invoke('quebras:apagar', pasta),

  // atalhos
  cortesParaShorts: (video, roteiro, quantos, comentarios, itens) =>
    ipcRenderer.invoke('ia:cortes', { video, roteiro, quantos, comentarios, itens }),
  // O renderer nao ve mais o caminho do arquivo sozinho desde o Electron 32.
  caminhoDoArquivo: (arquivo) => webUtils.getPathForFile(arquivo),
  painelDoNicho: (itens, nome) => ipcRenderer.invoke('painel:contar', { itens, nome }),
  auditarAntesDePublicar: (video, autopsia, intel, plano) =>
    ipcRenderer.invoke('ia:prePublicacao', { video, autopsia, intel, plano }),
  medirVideo: (caminho) => ipcRenderer.invoke('video:medir', caminho),
  auditarMeuVideo: (opcoes) => ipcRenderer.invoke('video:auditar', opcoes || {}),
  converterParaMp4: (caminho) => ipcRenderer.invoke('video:converter', caminho),
  aoAndarVideo: (cb) => {
    ipcRenderer.removeAllListeners('video:andando');
    ipcRenderer.on('video:andando', (_e, linha) => cb(linha));
  },
  estudioDeCapa: (opcoes) => ipcRenderer.invoke('ia:estudioCapa', opcoes || {}),
  auditoriaDeCapa: (imagem, opcoes) => ipcRenderer.invoke('ia:capa', { imagem, ...(opcoes || {}) }),
  testeDeCapas: (a, b, opcoes) => ipcRenderer.invoke('ia:capasAB', { a, b, ...(opcoes || {}) }),
  lerPrintsDoStudio: (imagens, contexto) => ipcRenderer.invoke('ia:studio', { imagens, contexto }),
  perfilDoMeuCanal: (entrada) => ipcRenderer.invoke('ia:meuCanal', { entrada }),
  diagnosticoDoCanal: (entrada) => ipcRenderer.invoke('ia:canal', { entrada }),
  kitDePublicacao: (video, opcoes) => ipcRenderer.invoke('ia:kit', { video, ...(opcoes || {}) }),
  exportarMd: (nome, texto, ext) => ipcRenderer.invoke('exportar:md', { nome, texto, ext }),
  lerArquivo: (caminho) => ipcRenderer.invoke('arquivo:ler', caminho),
  abrirPasta: (alvo) => ipcRenderer.invoke('abrir:pasta', alvo),
  abrirLink: (url) => ipcRenderer.invoke('abrir:link', url),
  abrirRelatorio: (caminho) => ipcRenderer.invoke('abrir:relatorio', caminho),

  // prefs
  lerPrefs: () => ipcRenderer.invoke('prefs:ler'),
  gravarPrefs: (novas) => ipcRenderer.invoke('prefs:gravar', novas),

  // producao de video em codigo (HyperFrames, sem GPU e sem modelo pago)
  prodEstado: () => ipcRenderer.invoke('prod:estado'),
  prodNovo: (nome, formato) => ipcRenderer.invoke('prod:novo', nome, formato),
  prodConferir: (pasta) => ipcRenderer.invoke('prod:conferir', pasta),
  prodRender: (pasta, opcoes) => ipcRenderer.invoke('prod:render', pasta, opcoes),
  prodAbrir: (pasta) => ipcRenderer.invoke('prod:abrir', pasta),
  prodDoRitmo: (pastaDaQuebra, nome) => ipcRenderer.invoke('prod:doRitmo', pastaDaQuebra, nome),

  // log em tempo real
  aoReceberLog: (callback) => {
    const ouvinte = (_e, carga) => callback(carga);
    ipcRenderer.on('log', ouvinte);
    return () => ipcRenderer.removeListener('log', ouvinte);
  },

  // o feed chega aos poucos, enquanto a varredura roda
  aoProgredirFeed: (callback) => {
    const ouvinte = (_e, carga) => callback(carga);
    ipcRenderer.on('feed:progresso', ouvinte);
    return () => ipcRenderer.removeListener('feed:progresso', ouvinte);
  },
  aoChegarLote: (callback) => {
    const ouvinte = (_e, itens) => callback(itens);
    ipcRenderer.on('feed:lote', ouvinte);
    return () => ipcRenderer.removeListener('feed:lote', ouvinte);
  },
});
