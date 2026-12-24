# ViralLens

Laboratório de viralização do YouTube, para Windows. Acha o que estourou, mostra **por que**
estourou e diz **como refazer** — com os números reais da plataforma e a leitura de uma IA.

Versão de PC do app Android de mesmo nome.

## O que é medido e o que é leitura da IA

Essa separação é o coração do app. Ela aparece na tela, não só aqui.

**Medido** — vem da API do YouTube, é número, não opinião:

| O quê | De onde | Custo em cota |
|---|---|---|
| Views, curtidas, comentários, duração, data | `videos.list` | 1 por página de 50 |
| Inscritos do canal, país | `channels.list` | 1 |
| Mediana real dos últimos 30 vídeos do canal | `playlistItems` + `videos` | 3 |
| Quantos dos recentes bateram 2x a mediana | o mesmo | — |
| Os comentários mais curtidos, com autor e likes | `commentThreads.list` | 1 |
| Quem já faz isso no Brasil | `search.list` | 101 |
| A thumbnail em si, que vai junto no prompt | `i.ytimg.com` | 0 |

**Leitura da IA** — interpretação em cima desses dados, apresentada como tal:
as seis notas dos pilares, os gatilhos, o gancho, a retenção, o plano Brasil,
o manual de ângulo e a nota de CTR.

**Por que não existe 100%.** O YouTube não publica retenção nem CTR de canal
alheio — nem no Studio de terceiros, nem na API. Qualquer app que mostre esses
dois como dado está estimando. Aqui eles aparecem como estimativa, com o aviso
na própria seção. O que dá para fazer, e é o que foi feito, é empurrar o máximo
de coisa para o lado medido: a mediana do canal em vez de "parece que explodiu",
os comentários reais em vez de "o público deve ter gostado", a concorrência
brasileira real em vez de "o nicho parece livre".

**Dois cortes que o app faz e o original não fazia:**

- **Anúncio pago fora do ranking.** Vídeo com 200 mil views ou mais e menos de
  0,05% de engajamento é tráfego comprado, não viral. Medido num caso real:
  44,1 milhões de views com 4 curtidas, contra 0,349%–1,362% nos orgânicos.
- **Base oculta não vira outlier.** Canal que esconde os inscritos aparece como
  "base oculta", não como "24608x a base".

## As três telas

### Explorar
O feed do que está estourando agora, com filtros por nicho, país, duração, tamanho do canal
e views mínimas. Cada vídeo vem com:

- **multiplicador** — quantas vezes o vídeo passou do tamanho do canal (`views ÷ inscritos`).
  Canal que esconde o número de inscritos aparece como *base oculta*, não como um número inventado;
- **chance ao recriar** — nota de 0 a 100 do app, misturando o multiplicador, o tamanho do
  canal, a velocidade, o engajamento, o formato e o frescor;
- **velocidade** — views por hora desde que subiu;
- **engajamento** — `(likes + comentários) ÷ views`;
- **explosão fora da bolha** — quando o vídeo passou de 10× a própria base de inscritos.

O card *Qual recriar agora?* pega esse ranking e pede à IA o vídeo número 1 e o ângulo vencedor,
com títulos prontos e o primeiro passo.

O card *O que está viralizando por nicho* lê os vídeos da tela e extrai as fórmulas que se
repetem, os padrões de título, o que já saturou e onde ainda tem brecha.

**De onde vêm os vídeos.** São duas fontes, nessa ordem. A lista de *em alta* de cada país e
categoria custa 1 de cota por página de 50, mas é rasa; o app varre todas as combinações em
paralelo, o que já rende mais de mil vídeos para um país. Quando isso não enche, ele passa a
vasculhar o catálogo por views, que é fundo de verdade mas custa 100 por página — e aí respeita
o *orçamento de cota por busca* que você definiu. O rodapé do feed tem *Carregar mais* e
*Busca profunda* para cavar além.

**O que o app joga fora sozinho.** Anúncio pago comprado em massa — milhões de views com quase
nenhum like — sai do feed, e o rodapé diz quantos saíram. O corte é em 0,05% de engajamento
acima de 200 mil views; nos testes, anúncios ficaram em 0,00% e vídeo orgânico entre 0,3% e 1,4%.
Escolher um país também filtra por idioma, senão "Brasil" vem cheio de vídeo em tailandês.

### Analisar
Cola o link de um vídeo e sai a autópsia: o veredito do que puxou, os gatilhos com peso, a
nota do título, quem assistiu, se a janela ainda está aberta, os riscos — e o plano de refazer
com ângulo, títulos, thumb, primeiros 15 segundos e estrutura.

Logo abaixo tem a **autópsia profunda**: o app baixa o vídeo e quebra ele cena a cena com o
[rea-video](https://github.com/JuneYaooo/rea-video) — o que foi filmado, o que é IA, o que é
render de código, onde estão os cortes, como a trilha foi montada — e junta isso com os números
para dizer o que é obrigatório copiar e o que é só enfeite.

### Salvos
Os vídeos que você guardou e as autópsias profundas já rodadas, com o relatório e o `VIDEO.md`
de cada uma.

## O que você precisa

| | Para quê | Onde pegar |
|---|---|---|
| **Chave da YouTube Data API v3** | o feed e os números | [console.cloud.google.com](https://console.cloud.google.com/apis/library/youtube.googleapis.com) |
| **Uma IA qualquer** | as autópsias e os ângulos | tem opção grátis, veja abaixo |
| Python 3.10+ e ffmpeg | só para a autópsia profunda | python.org e ffmpeg.org |

As chaves vão em *Configurações* e ficam só na sua máquina. Para a autópsia profunda, clique
uma vez em *Preparar ambiente*: ele monta um Python só dele e instala o rea-video e o yt-dlp
(uns 300 MB, uma vez só).

### Qual IA usar

O app fala com treze provedores e pergunta a cada um quais modelos ele tem agora, então nada
fica desatualizado. Grátis de verdade:

| Provedor | Como é grátis |
|---|---|
| **Google Gemini** | camada gratuita generosa, mesma chave do AI Studio |
| **Groq** | camada gratuita, e é o mais rápido de todos |
| **Cerebras** | camada gratuita com modelos abertos |
| **OpenRouter** | os modelos terminados em `:free` não cobram |
| **Ollama** e **LM Studio** | rodam no seu próprio PC, sem chave e sem internet |

Pagos: OpenAI, Claude, DeepSeek, Mistral, xAI, Together — e *Outro*, para qualquer endereço
que fale o dialeto da OpenAI.

### Sobre a cota do YouTube

A chave tem 10.000 unidades por dia, e o YouTube ainda limita as buscas no catálogo à parte.
Uma recarga normal do feed custa dezenas de unidades; uma busca funda custa centenas. Quando a
cota acaba, o app diz isso na cara em vez de voltar vazio — e ela volta à meia-noite no horário
do Pacífico.

## Onde ficam as coisas

| O quê | Onde |
|---|---|
| Chaves e filtros | `%APPDATA%\virallens\prefs.json` |
| Salvos | `%APPDATA%\virallens\salvos.json` |
| Autópsias profundas | `%APPDATA%\virallens\analises\` |
| Cache das respostas da IA | `%APPDATA%\virallens\cache-ia.json` |
| Ambiente Python | `%APPDATA%\virallens\venv\` |

## Desenvolvimento

```powershell
npm install
npm run vendor   # clona o rea-video em vendor/
npm run icon     # gera build/icon.ico a partir de build/icon.svg
npm start        # abre o app
npm run dist     # gera o instalador e o portátil em dist/
```

```
main/main.js      processo principal: IPC, ambiente, roda o Python
main/youtube.js   YouTube Data API v3 e o cálculo das métricas
main/ia.js        a porta única para todas as IAs, e as quatro análises
main/preload.js   ponte segura para a interface
renderer/         a interface (HTML, CSS, JS puro, sem framework)
vendor/rea-video/ o motor da autópsia profunda (clone)
build/icon.svg    o ícone, fonte de tudo que o make-icon.js gera
```

Para fotografar uma tela sem abrir a mão: `VIRALLENS_SHOT=saida.png VIRALLENS_SHOT_ABA=config npx electron .`

## Uma ressalva honesta

**Chance ao recriar** e o multiplicador são contas deste app em cima dos dados públicos da
YouTube Data API — não são números oficiais do YouTube. O corte de anúncio pago é um palpite
calibrado, não um dado da plataforma: pode errar nos dois sentidos. As leituras de IA são
palpite do modelo, não medição. Use como bússola, não como laudo.

## Licença

Interface: MIT. O motor da autópsia profunda (rea-video) é Apache-2.0 e mantém a licença dele.

## Produzir: vídeo feito em código, no seu PC

A aba **Produzir** renderiza vídeo sem GPU e sem modelo pago. O HyperFrames desenha
os quadros num navegador (Chrome, ou o Edge que já vem no Windows) e o ffmpeg fecha
o arquivo. Tudo na CPU.

O que vai embutido no instalador:

| Peça | Para quê |
|---|---|
| `rea_video` | a perícia cena a cena |
| `ffmpeg` + `ffprobe` | abrir e fechar vídeo; o rea-video também usa |
| `hyperframes` | o motor de render |

O Node que o HyperFrames exige (≥ 22.19) vem do próprio Electron, rodado como Node
puro. **Ninguém precisa instalar Node.** O que ainda é montado na primeira execução
é só o ambiente Python (`%APPDATA%\virallens\venv`), porque venv não é relocável.

### A ponte entre medir e produzir

Na lista de autópsias profundas, o botão **Produzir** abre um projeto já com
`ritmo.json` dentro: os cortes medidos com início, fim e duração, a média por corte,
o BPM, se os cortes batem no tempo da música, e a contagem de legendas. Se a autópsia
extraiu legendas, elas vão junto como `legendas-do-original.srt`.

Só o medido entra nesse arquivo. Nada de leitura da IA e nada de conteúdo do original:
o que se aproveita é o esqueleto que prendeu a atenção, e o conteúdo é seu.

### O que isso não faz

Não gera filmagem. Nada de pessoa falando, cena gravada ou vídeo de IA — isso exige
modelo de vídeo pago (via `capsule-cinema`, que não vai embutido). A rota que funciona
aqui é a das cenas que o rea-video classifica como `code_render` e `still_motion`:
motion graphics, texto animado, gráfico, cartela e foto com movimento.

### Quanto demora

Medido nesta máquina (i3-3220, 8 GB, sem GPU utilizável): **10 segundos de vídeo
vertical 1080×1920 em 43 segundos**, com render por software. O app limita quantos
navegadores abrem ao mesmo tempo pela RAM e pelos núcleos disponíveis, porque cada
um come cerca de 256 MB.

## De onde vêm os vídeos, e quanto custa cada um

A YouTube Data API cobra por chamada, e os preços não são parecidos:

| fonte | chamadas | custo por 50 vídeos |
|---|---|---|
| em alta (`videos.list?chart`) | 1 | **1** |
| acervo de um canal (`playlistItems` + `videos`) | 2 | **2** |
| busca no catálogo (`search` + `videos`) | 2 | **101** |

Buscar é cinquenta vezes mais caro que varrer o acervo de um canal — e não traz
cinquenta vezes mais. Por isso a ordem das fontes é esta:

1. **em alta** — barato e imediato, mas é um poço raso
2. **acervo dos canais que apareceram** — barato e fundo; quem estourou uma vez
   costuma ter mais de onde veio
3. **busca no catálogo** — só se ainda faltar, e no máximo 6 páginas por
   pesquisa; é a única fonte que alcança canal que nunca apareceu em alta
4. **acervo dos canais que a busca revelou** — já que se pagou caro por
   descobri-los, varrer o que vieram trazendo custa 2

Até a versão anterior a busca cara vinha em segundo lugar e gastava o orçamento
antes de as fontes baratas terem chance. Medido num feed simulado, com as mesmas
regras de preço da API de verdade:

| situação | antes | agora | vídeos |
|---|---|---|---|
| feed cheio | 1084 | **78** | 410 → 425 |
| feed magro | 1156 | **824** | 282 → 422 |
| repetir a mesma pesquisa | 1156 | **100** | igual |

### O feed fica guardado

O resultado da busca é gravado em `feeds.json`, por combinação de filtros (até 8
combinações, as mais recentes). Com isso:

- **abrir o app não custa cota** — o último feed volta para a tela como estava
- **trocar de nicho e voltar não custa cota** — cada combinação tem o seu
- **"Carregar mais" continua de onde parou**, mesmo depois de fechar o app
- **só "Recarregar" vai à rede**, e é o único botão que gasta

O guardado não vence. Quem decide quando o feed está velho é você: o rodapé diz
a idade dele ("guardado há 3 h") e o botão está ali do lado.

### O que mais fica guardado

As respostas ficam em `cache-youtube.json`, dentro da pasta de dados do app, com
prazo por rota: em alta 3 h, acervo de canal 6 h, dados de canal 12 h, busca 12 h.
Só a chamada que de fato sai para a rede desconta cota — repetir a mesma pesquisa,
ou clicar duas vezes em "parecidos" no mesmo vídeo, não custa nada.

Vídeo por id não é guardado de propósito: custa 1 de cota por 50, quase nunca se
repete, e guardar só incharia o arquivo.

## Várias chaves do YouTube

Cada projeto do Google Cloud tem o seu próprio teto de 10.000 por dia. Duas
chaves de projetos diferentes valem 20.000, três valem 30.000.

Em **Configurações → YouTube** o campo virou lista: *+ Outra chave* acrescenta
uma linha, o `×` tira. Cada linha tem o seu olho para conferir o que foi
colado, e o número à esquerda diz a ordem de uso — vermelho quando aquela
chave já bateu no teto.

O app usa a primeira até o Google responder `quotaExceeded` e então **refaz a
mesma chamada com a seguinte**, sem avisar nem perder o resultado. O medidor
soma todas:

```
cota hoje: 10.000 / 20.000 · chave 2 de 2
```

A contabilidade é **por chave**, não no total: `cota.json` guarda quanto cada
uma gastou, identificada pelos últimos caracteres. Assim o app sabe qual ainda
tem espaço, em vez de parar tudo quando a soma chega ao teto de uma só.

O campo antigo, de uma chave só, continua valendo: ela entra como a primeira
da lista.

### Testado

Com a primeira chave no teto e a segunda zerada, o medidor mostrou
`10.000 / 20.000 · chave 2 de 2`, a primeira linha ficou vermelha e ainda
sobravam 9.000. E no motor, simulando o `quotaExceeded`:

```
chaves tentadas, na ordem: CHAVE_A -> CHAVE_B
gasto por chave: CHAVE_A: 1, CHAVE_B: 1
a chamada funcionou no fim? sim
```

## Grátis primeiro, sempre

A ordem de revezamento entre as IAs passou a ser:

1. o provedor que você escolheu
2. os **gratuitos** com chave guardada
3. os que rodam na sua máquina (Ollama, LM Studio)
4. só então os **pagos**

Antes, qualquer provedor com chave entrava em segundo lugar — então um pago
podia ser chamado existindo gratuito disponível.

### Quem vai olhar a imagem

Modelo cego recebendo imagem descreveria uma capa que nunca viu, e isso é pior
que não responder. Antes, o app caía direto no Gemini assim que o modelo da vez
fosse cego:

```
>> Groq (allam-2-7b) não aceita imagem; quem vai olhar as cenas é o Gemini.
```

Agora ele **procura um modelo com visão dentro da própria casa gratuita** —
perguntando a lista de modelos ao provedor, não por nome chutado no código — e
percorre as outras gratuitas antes de encostar no que cobra. A tela diz quem
acabou olhando e se é grátis:

```
>> Groq (allam-2-7b) não aceita imagem. Quem vai olhar é Google Gemini
   (gemini-3-flash-preview), que é gratuito.
```

Vale para a autópsia profunda, o auditor de capa, o teste A/B, os prints do
Studio e o auditor do seu vídeo — todos usam a mesma caçada.

### O teto de saída de cada modelo

O Groq recusa pedidos acima de 4.096 tokens de saída, e o erro aparecia cru na
tela do usuário:

```
`max_completion_tokens` must be less than or equal to `4096`
```

Agora o app lê o número na própria mensagem, repete o pedido dentro do teto e
guarda o limite daquele modelo para não tropeçar de novo.

### Botão que não faz nada é pior que botão apagado

Nos cards de capa, teste A/B, prints e vídeo, o botão ficava desabilitado até
você escolher um arquivo. Só que botão desabilitado nesta tela continua verde,
só com metade da opacidade — parece clicável. Quem clicava não via nada
acontecer e concluía que o card estava quebrado.

Agora o botão nunca fica desligado: **sem arquivo escolhido, ele abre o
seletor**.

## O acervo do dia

A busca **lê** mais de mil vídeos e **mostra** algumas dezenas: o resto não
passou nos filtros daquele momento. Esses outros iam para o lixo — e eram
baixados de novo, pagos de novo, no nicho seguinte.

Agora tudo que foi medido fica em `acervo-do-dia.json`. Ao trocar de nicho, o
app **peneira esse acervo antes de tocar na rede**, com a mesma regra que a
busca usa. Zero de cota, instantâneo. O rodapé diz de onde veio:

```
240 peneirados dos 240 que já foram lidos hoje · nenhuma cota gasta · Recarregar para cavar mais
```

Só vai à rede quando a peneira vem magra (menos de 12 vídeos) ou quando você
clica em **Recarregar**.

O acervo **esvazia junto com a cota**, no mesmo fuso que o YouTube usa para
zerar o teto: ele vale exatamente enquanto a cota que o pagou. Teto de 6.000
vídeos, para o arquivo não crescer sem fim.

### Com a cota estourada, a tela não fica vazia

Quando a busca falha — cota no teto, internet caída, chave recusada — o app
peneira o acervo do dia antes de mostrar o aviso. Testado com a cota em
9.000/10.000: trocar entre cinco nichos devolveu 40 vídeos em cada um, sem
gastar nada e sem nenhum erro na tela.

### O freio de retorno fraco

Nicho estreito nunca enche o alvo de 400 vídeos, e sem freio a busca cavava até
o orçamento de 3.000 acabar. Medido: `Todos` gastava ~130 porque enchia o alvo
na primeira lista; `Histórias & Mistérios` gastava **3.000 para trazer 45
vídeos**.

Agora, a cada 500 de cota gastos, o app confere o que isso rendeu. Se vieram
menos de 20 vídeos novos, ele para e explica:

> Parei de cavar: as últimas 500 de cota trouxeram só 8 vídeos. Esse nicho tem
> pouco vídeo mesmo, e o resto da sua cota fica para outra busca.

Na simulação com os números reais: nicho largo segue até os 3.000 e traz 2.400
vídeos; nicho estreito para em 500.

## Painel do nicho: só o que foi contado

No Explorar, embaixo do diagnóstico por nicho. **Não passa por IA e não gasta
cota nenhuma**: conta os vídeos que o feed já baixou. A mesma resposta da API
que o app já pagava e jogava fora agora é guardada — tag, legenda, forma da
descrição, data e hora exata, idade do canal.

Ele responde, com número contado, não com palpite:

- **Quanto é preciso estourar aqui** — quantos passaram de 10x os próprios
  inscritos, e quantos bateram 3x a mediana do próprio canal
- **A duração que paga** — por faixa, quantos vídeos existem, quantos estão no
  topo, e a *concentração*: de cada 100 vídeos daquela duração, quantos
  estouraram
- **Quando os que estouraram subiram**, em horário de Brasília, pela data real
  de publicação
- **A forma do título** — caracteres, palavras, % que começa com número, %
  com pergunta, % com CAIXA ALTA, % com dois-pontos, sempre comparando quem
  estourou com o resto
- **As palavras e duplas** que se repetem nos títulos do topo
- **As tags** que aparecem mais no topo do que no resto, com a diferença
- **Legenda e capítulos**, topo contra resto
- **Os canais do topo** — vídeos por mês e idade do canal

Cada linha diz quantos vídeos a sustentam. Faixa com menos de 3 vídeos não
aparece, e tag que só apareceu uma vez não entra.

### Por que isso vale mais que a nota da IA

Numa medição real de 1.187 vídeos em alta no Brasil, o painel mostrou que quem
estourou usa **menos** CAIXA ALTA no título (32,9% contra 58,6%) e tem **menos**
capítulos na descrição (1,3% contra 2,4%). As duas coisas são o contrário do que
todo mundo repete. Nenhuma IA ia dizer isso — ela repetiria o conselho de
sempre. A contagem não tem opinião.

### De onde vem a base do canal e o ritmo

A fase 2 da busca varre o acervo dos canais que apareceram. Essa mesma resposta
já trazia, e jogava fora, duas coisas que agora ficam:

- **A mediana de views do canal**, dos 50 últimos uploads. É com ela que o app
  diz "esse vídeo fez 2.876.303 views num canal que costuma fazer 168" — 17.120
  vezes a própria base. Sem isso, o painel comparava com os poucos vídeos
  daquele canal que estavam no feed, e quase nenhum canal tem mais de um.
- **O intervalo real entre as postagens**, da data de cada upload. Abaixo de um
  dia aparece em horas. Isso é o ritmo de agora; "vídeos por mês" continua ao
  lado, mas é média da vida inteira e faz canal parado parecer ativo.

Nenhum dos dois custa chamada nova.

### A capa, medida no pixel

O auditor de capa agora roda o `signalstats` do ffmpeg antes de a IA abrir a
boca, e mede **brilho, contraste e saturação**. Depois baixa a capa dos 12
vídeos que mais estouraram no seu feed — de `i.ytimg.com`, fora da API, sem
cota — e mede do mesmo jeito. O card mostra os dois lados:

```
Contraste    41     quem estourou: 89
Brilho       30     quem estourou: 33
Saturação     9     quem estourou: 14
```

Os números medidos entram no pedido à IA, com a ordem de não contrariar a
medição. Antes, "sua capa tem pouco contraste" era palpite; agora é conta.

### Os cinco nichos por palavra

A API do YouTube não tem categoria de mistério, de psicologia nem de finanças —
só as categorias largas. Então **Histórias & Mistérios, Psicologia, Hábitos &
Foco, Finanças e Tech & IA** filtram por palavra no título, e usam a categoria
larga apenas para escolher de onde puxar.

Três decisões que vieram de medir, não de achar:

- **Só o título conta, nunca a tag.** Testando com tag, o feed de Histórias &
  Mistérios veio com trailer de Zelda e short de comédia: quatro dos sete piores
  entraram por tag, e nenhum tinha a palavra no título. Tag quem escreve é o
  dono do vídeo.
- **Forte sozinha vale; fraca precisa de duas.** Cada nicho tem duas listas.
  *Forte* é expressão que só existe no tema — "caso real", "juros compostos",
  "inteligência artificial" — e basta uma. *Fraca* é palavra que o tema usa mas
  o resto do YouTube também: "mistério", "dinheiro", "foco". Uma fraca sozinha
  não entra.

  Isso veio de um erro real: o nicho devolveu **um vídeo, e era
  `RESOLVENDO MISTÉRIOS 🔍`**, um vlog infantil de livro de atividades. Tem
  "mistérios" no título e nada do tema. Com a regra nova ele cai, e
  `O MISTÉRIO DA MORTE QUE PARALISOU O BRASIL` fica — porque tem duas fracas,
  "mistério" e "morte".
- **Cada nicho tem lista de corte.** `MANSÃO MISTÉRIO`, `MÚSICA ZIGGY`,
  `LIGA MISTÉRIO`, `rotina de skincare`, `achei dinheiro (pegadinha)`.

Medido em 29 títulos pelos cinco nichos: 29 certos.

Não é perfeito: palavra não entende contexto, e algum vídeo torto ainda passa.

### O que digitar na busca, por idioma

Buscar e filtrar são coisas diferentes: `mystery documentary full` é uma ótima
busca e um péssimo filtro de título. Então cada nicho tem as duas listas
separadas, e a de busca vem em três idiomas:

| país | o que vai no campo de busca |
|---|---|
| BR, PT | `mistérios não resolvidos documentário`, `casos reais inexplicáveis`… |
| ES, MX | `misterios sin resolver documental`, `casos reales inexplicables`… |
| US, GB, IN, JP, KR, ID, PH, NG | `mystery documentary full`, `true unexplained mysteries`… |
| Todos | intercala português e inglês |

O inglês é o padrão de quem não fala português nem espanhol — é onde há mais
documentário do tema, e o título em inglês continua passando no filtro porque
as palavras inglesas estão nas listas.

### Três jeitos de casar, e o termo diz qual

```
"caso real"             expressão: aparece inteira
"assombrad*"            raiz: assombrado, assombrada, assombrados
"civilizac* perdid*"    raiz no meio: civilizações perdidas
"piramide"              palavra: pirâmide e pirâmides, mas não piramidal
```

Os dois últimos vieram de bugs reais: `piramide` não achava `pirâmides`, e
`assombrad` não achava nada. Metade das listas estava morta sem ninguém
perceber. Medido depois do conserto: 26 títulos pelos cinco nichos, 26 certos.

### Busca por palavras-chave, um conjunto por nicho

Acima dos filtros há um campo de palavras. Você digita quantas quiser —
Enter ou vírgula separa — e cada uma vira um chip que fica guardado. **Cada
nicho guarda a sua lista**: monte uma vez a de Histórias & Mistérios, outra a
de Finanças, e trocar de nicho troca a lista junto. Fica no `prefs.json`, então
sobrevive a fechar o app.

Com palavras na lista:

- **entra o que a busca por elas trouxer**, mais o que tiver elas no título. As
  três formas de casar valem aqui (`buraco negro`, `piramide*`,
  `civilizac* perdid*`), e frase longa não exige casamento exato: basta metade
  das palavras, em qualquer ordem;
- **as 6 primeiras viram busca paga no YouTube**, uma frente cada. As demais
  continuam peneirando o que já foi lido hoje, de graça. O rodapé diz
  exatamente qual palavra foi buscada e qual só peneirou;
- **a palavra manda, não o nicho.** Pedir "buraco negro" dentro de Tech & IA e
  ainda exigir duas palavras da lista do nicho não sobraria nada — e o usuário
  já disse o que queria. O nicho passa a valer só para dizer de onde puxar.

Sem palavra nenhuma, nada muda: o app busca pelos termos do próprio nicho, como
antes.

O lixo universal continua cortado (clipe, trailer, gameplay, Minecraft).
Medido: `universo` sozinho trazia *"Mestres Do Universo | Trailer Dublado"* e um
short de Minecraft no topo — 46 aprovados viraram 43 sem eles. Mas se a palavra
que **você** digitou for desse mundo, o corte inteiro sai do caminho: quem pede
`minecraft` quer minecraft.

#### O bug que a primeira versão tinha

Entregue, o campo voltava vazio. O usuário colou os **termos de busca** do
nicho (`mystery documentary full`, `lost civilizations documentary`) e o app
exigia que a frase aparecesse **inteira no título** — só passaria um título que
fosse literalmente a frase buscada. Pagávamos 100 de cota para perguntar e
jogávamos a resposta fora porque o título não repetia a pergunta.

Dois lados consertados:

1. **Quem veio da busca passa pela busca.** Todo vídeo sai marcado com a
   palavra que o trouxe (`achadoPor`), e isso basta. Fica guardado no acervo do
   dia, então a marca continua valendo amanhã — e só vale para a palavra que
   realmente buscou aquele vídeo.
2. **Frase longa deixa de exigir casamento exato**: conta quantas palavras da
   frase estão no título, em qualquer ordem, e cobra metade, nunca menos que
   duas. `buraco negro` ainda pede as duas; `mystery documentary full` pede
   duas de três. Frase com `*` continua exata — ali você desenhou o que queria.

Medido no caso exato que falhou, 774 de cota: **117 aprovados, contra 0
antes**, todos vindos da busca.

### Os nichos estavam devolvendo zero, e não era culpa das palavras

Com os cinco nichos de palavra, o feed vinha vazio. Medido sobre 6.000 vídeos
reais já lidos no dia:

| nicho | passavam | passam |
|---|---|---|
| Histórias & Mistérios | 109 | 133 |
| Psicologia | **0** | 124 |
| Hábitos & Foco | **0** | — |
| Finanças | **0** | — |
| Tech & IA | 2 (os dois, lixo) | — |

Três causas, todas consertadas:

**1. A busca dirigida nunca começava.** As fases são: em alta (barata e
genérica) → acervo dos canais (barata e genérica) → busca no catálogo (cara e
dirigida). Num nicho estreito as duas primeiras leem o mundo inteiro e quase
nada serve, então elas comiam o orçamento e a terceira — a única que alcança
vídeo do nicho — começava sem dinheiro. Medido em Histórias & Mistérios: 9.544
vídeos lidos, **1 aprovado**, e das 48 frentes de busca só 1 chegou a rodar.
Agora a fatia da busca fica **reservada** desde o começo, e o freio de retorno
fraco recomeça a cada fase: cada uma prova sozinha que paga.

Depois disso, com o mesmo orçamento: Psicologia 36, Hábitos 23, Finanças 41,
Tech & IA 21 — onde antes eram 0, 0, 0 e 2.

**2. `mystery` não casava com `mysteries`.** Plural inglês de `y` vira `ies`, e
a regra só aceitava `s`/`es`. Metade dos títulos em inglês está no plural.
Todas as palavras inglesas viraram raiz (`myster*`, `disappear*`, `vanish*`,
`haunt*`), e o espanhol — que tinha quase nada — ganhou as suas
(`inexplicabl*`, `desaparici*`, `sin resolver`).

**3. Duas entradas da lista pegando a MESMA palavra contavam como duas.**
`secret*` e `secreto*` casam os dois com "amigo secreto", e isso dava as duas
fracas que o nicho pede: um amigo secreto de fim de ano entrava em Histórias &
Mistérios. Agora a conta é por palavra **do título**, não por entrada da lista.

Também saíram de "forte" dois rabos de clickbait que valiam sozinhos —
`what happened to` (trazia um short de comédia indiano com 19M de views) e
`caught on camera`. Viraram fracos, que precisam de companhia.

### O filtro de views era o último corte

Dos 124 vídeos de Psicologia que o app lê num dia, **1 chega a 1 milhão de
views**. O padrão de fábrica era 1M+, e ele sozinho esvaziava a tela depois de
todo o resto funcionar. O padrão passou a ser 100K+ — o que interessa aqui é o
multiplicador, não o número absoluto.

E o aviso de feed magro deixou de só apontar: agora ele traz o botão que
**solta aquele filtro** e repeneira o que já está no disco, sem gastar cota.

### "Todos" agora mostra vídeo de cada nicho

Antes, "Todos" era uma lista onde o nicho mais barulhento tomava a tela
inteira. Agora cada vídeo sai marcado com o nicho em que ele cai, o cartão
mostra esse selo, e a lista **intercala**: um de Histórias, um de Psicologia,
um de Finanças, e assim por diante. A ordem dentro de cada nicho continua a
mesma — o que muda é que a primeira tela tem um de cada.

Com palavra-chave digitada não intercala: ali você pediu os melhores *daquela
palavra*, não um de cada prateleira.

### Quando vem pouco vídeo, o app diz qual filtro soltar

Feed com menos de 12 vídeos deixou de receber o genérico "afrouxe os filtros".
Agora o app peneira o acervo do dia afrouxando **um filtro de cada vez** e
conta quanto cada um está custando:

> Do que já foi lido hoje, 50 vídeos são desse nicho, e os seus filtros deixam
> 3. Soltando as views mínimas sobem para 7.

As palavras-chave entram nessa conta: se forem elas que estão cortando, é o
nome delas que aparece no aviso.

Também não gasta cota: é contagem sobre o que já está no disco.

### O limite, dito na própria tela

Isto descreve **quem já ganhou**. É amostra enviesada por construção: vídeo que
ninguém viu não entra em lista nenhuma. Vídeo publicado às 19h não ganhou por
causa das 19h. Serve para estreitar escolha, não para prometer resultado — e o
app escreve isso embaixo do painel, não no rodapé em letra miúda.

### A hora de postar deixou de ser inventada

O card de cortes para Shorts dava horário vindo do modelo, que chutava "pico
padrão do público brasileiro". Agora, quando o feed tem base, a janela sai
medida da hora real em que os vídeos que estouraram foram publicados, e o card
diz **em quantos vídeos** ela foi medida. Sem base, ele continua dando o palpite
— mas em cima, com o título "Horários supostos pela IA — não medidos", e em
amarelo.

## Os cards que vieram do app Android

Portados de `marao21/ViralLens` (Kotlin) com os mesmos pedidos à IA, os mesmos
campos e as mesmas contas. Nenhum deles foi reconstruído por print.

| card | onde está | o que custa de cota |
|---|---|---|
| Diagnóstico do canal inteiro | Analisar, no topo | 3 |
| Virais para o meu canal | Explorar | 3 |
| Auditor do meu vídeo (ffprobe + 12 quadros) | Analisar | 0 |
| Auditor de capa | Analisar | 0 |
| Teste A/B de capas e títulos | Analisar | 0 |
| Prints do YouTube Studio | Analisar | 0 |
| Cortes para Shorts + horários de Brasília | Analisar, com um vídeo aberto | 1 |
| Kit de publicação + `.srt` | dentro do dossiê | 0 |
| Estúdio de capas | dentro do dossiê | 0 |
| Antes de publicar | dentro do dossiê | 0 |
| Identidade do canal | Configurações | 0 |

### As contas são nossas, não do modelo

O `ScoringMath.kt` do app Android calcula a nota a partir dos pilares. Aqui era
o modelo que chutava o número do topo, e dava para ver 95 em cima com barras de
57 embaixo. Agora:

```
nota viral   = gancho·0,20 + capa·0,18 + título·0,17
             + emoção·0,15 + retenção·0,18 + compartilhamento·0,12
nota de clique = curiosidade·0,35 + clareza·0,40 + emoção·0,25
```

O rótulo sai da nota, sempre: Fenômeno Viral a partir de 88, Explosão de
Alcance a partir de 74, Alta Tração a partir de 58, Crescimento Sólido abaixo
disso. O mesmo vale para o veredito de clique, o de oceano azul, a saúde do
canal e a vencedora do teste A/B.

### O semáforo do seu vídeo

No auditor do seu arquivo e na auditoria antes de publicar:

- **65% ou mais** → PODE POSTAR ASSIM. O que vem depois é polimento.
- **48% a 64%** → AJUSTE RÁPIDO. Resolve no editor, sem regravar.
- **abaixo de 48%** → REFAZER. Só aqui o app fala em gravar de novo.

### Sem chave, o app ainda abre o vídeo

Link colado sem chave da YouTube Data API, com a cota estourada ou com a chave
recusada: o app cai no oEmbed público, que não custa nada e traz título, canal
e capa. A ficha diz, com todas as letras, que os números não vieram.

### O que precisa enxergar

Auditor de capa, teste A/B e prints do Studio dependem de o modelo OLHAR a
imagem. Se o provedor escolhido for cego, o app usa o Gemini, se houver chave,
e avisa na tela quem olhou. Sem ninguém que enxergue, o card recusa em vez de
descrever uma imagem que não viu.

### O que ficou de fora, de propósito

O app Android manda o arquivo inteiro para a IA quando o vídeo tem até 14 MB,
e aí ela também ouve o áudio. Aqui vão 12 quadros em qualquer tamanho de
arquivo, porque mandar vídeo inteiro só funciona no Gemini e o app fala com
treze provedores. A nota de áudio, então, sai do que o ffprobe mediu (existe
faixa, qual codec) e do roteiro colado, não da escuta.

## O teto de cota do YouTube

A chave tem 10.000 unidades por dia e zera à meia-noite no **horário do Pacífico**
(cerca de 5h da manhã no Brasil). Antes, o `orcamento` limitava só uma busca: três
buscas de 3.000 e o dia acabava. Agora existe um registro diário em
`%APPDATA%\virallens\cota.json`, com o dia contado no fuso do Pacífico.

| Ajuste | Padrão | Para quê |
|---|---|---|
| `cotaDiaria` | 10.000 | o teto do dia inteiro |
| `reservaDeCota` | 1.000 | guardado para análise de vídeo, que custa pouco mas não pode ficar sem |
| `orcamento` | 1.500 | o máximo de uma busca só |
| `canaisPorVez` | 60 | quantos canais a fase do acervo varre por clique |

O orçamento de cada busca é o **menor** entre o pedido e o que ainda sobrou do dia.
Chamada cara (busca, parecidos, concorrentes: 100+ cada) não encosta na reserva;
chamada barata (abrir um vídeo, ler comentários, histórico do canal) pode usá-la.

O custo de uma página de busca é cobrado **antes** da chamada e uma vez por tentativa.
As frentes de busca correm em paralelo: se o custo só entrasse depois, todas passariam
na conferência ao mesmo tempo e o teto estouraria pelo número de frentes. O registro
prefere contar a mais do que a menos, porque contar a menos fura o teto.

Medido: com orçamento de 150, uma busca gastou **76** e trouxe **1.037 vídeos** — as
fontes baratas ("em alta" custa 1 por 50 vídeos, o acervo dos canais custa 2 por 50)
fazem quase todo o trabalho; só `search.list` custa 100 por página.

**Limite honesto:** o registro só conhece o que passou por este app, neste perfil. Se a
mesma chave for usada em outro lugar, o número daqui fica menor que o real.
