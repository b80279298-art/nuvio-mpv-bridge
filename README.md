# Nuvio MPV Bridge 2.0

Player **MPV integrado** para Android e Android TV que recebe transmissões do **Nuviofy** (e de
outros apps por `ACTION_VIEW`/`ACTION_SEND`) e reproduz diretamente, sem redirecionar para outro
aplicativo.

## Como funciona

1. O Nuviofy envia um Intent `VIEW` com a URL original, tipo `video/*`, título e, opcionalmente,
   cabeçalhos ou posição inicial.
2. O Bridge abre a tela de reprodução e chama `loadfile` do libmpv **imediatamente**, sem sondas
   obrigatórias e sem segundo Intent.
3. A tela usa Compose sobre um `SurfaceView` do libmpv, com controles para toque e controle remoto
   (Android TV): play/pause, ±10s, áudio, legendas, player externo, diagnóstico e sair.

## Fontes suportadas

- **HTTP/HTTPS**, links diretos e **Debrid** (URL original preservada).
- **HLS** (`.m3u8`), DASH e formatos suportados pelo FFmpeg/libmpv.
- **P2P local** (`127.0.0.1`/`localhost`, ex.: servidor local do Nuviofy) e **TCP/streaming**
  (`tcp://`, `rtsp://`, `rtmp://`, `udp://`, entre outros do FFmpeg).
- **Magnet/torrent**: detectado, mas ainda não reproduzido pelo motor integrado (não há cliente
  torrent embutido); oferece cópia/encaminhamento para player externo.

## Arquitetura

```
app/src/main/java/com/nuvio/mpvbridge/
  MainActivity.kt              recebe Intent, cria o player e mantém a sessão (singleTask)
  IntentReceiver.kt            parsing da URL, título, posição e cabeçalhos
  network/HeaderParser.kt      cabeçalhos nos formatos "Nome: valor" e pares nome/valor
  network/StreamAnalyzer.kt    análise/mascaramento de URL (diagnóstico)
  network/ConnectionChecker.kt teste de conexão sob demanda
  network/HttpRangeTester.kt   teste de Range sob demanda
  player/SourceClassifier.kt   classificação da fonte (HLS, HTTP, P2P local, TCP, magnet)
  player/MpvController.kt      libmpv: opções, loadfile, superfície, faixas, eventos e log
  player/MpvSurfaceView.kt     SurfaceView ligado ao libmpv
  ui/PlayerScreen.kt           player, controles, diálogos de faixas/externo/diagnóstico
  ui/HomeScreen.kt             tela inicial quando aberto sem transmissão
  players/PlayerDiscovery.kt   descoberta de players externos
  players/PlayerLauncher.kt    encaminhamento opcional para player externo/seletor do sistema
```

O motor é o **libmpv** do AAR `AIOStreams/libs` (versão de biblioteca do mpv-android, com FFmpeg,
libass, libplacebo etc.), baixado no build e verificado por SHA-256. O pacote Kotlin do MPV é
`is.xyz.mpv`.

Configuração padrão do libmpv: `hwdec=mediacodec,mediacodec-copy`, `vo=gpu` com
`gpu-context=android`, cache de rede (`cache=yes`, `demuxer-max-bytes=512MiB`,
`demuxer-max-back-bytes=32MiB`, `demuxer-readahead-secs=600`), TLS com o repositório de CAs do
Android copiado para arquivo, `ytdl=no`, `keep-open=no`, `idle=yes`.

## Build

O build oficial roda no **GitHub Actions** (`.github/workflows/build.yml`), em JDK 17, Gradle 8.14,
AGP 8.13.2 e Kotlin 2.3.21:

1. baixa `libs/libs-android.aar` do release pinado `20261210-46d78a1` e confere o SHA-256;
2. roda `gradle testDebugUnitTest --no-daemon`;
3. gera APKs por ABI (`arm64-v8a`, `armeabi-v7a`) em debug e release (release assinado se os
   segredos de keystore estiverem configurados).

Para build local, crie `libs/` e baixe o AAR:

```bash
mkdir -p libs
curl -fsSL -o libs/libs-android.aar \
  https://github.com/AIOStreams/libs/releases/download/20261210-46d78a1/libs-android.aar
echo "8f365be9cd4a8a1d90a2950daa74acb419620946865eebd75b782a494f977fb7  libs/libs-android.aar" | sha256sum -c -
```

O `libs/` é ignorado pelo git (48 MB).

## Testes

- JVM: `HeaderParserTest`, `SourceClassifierTest`, `StreamAnalyzerTest`, `ConnectionCheckerTest`,
  `HttpRangeTesterTest`, `PlayerClassifierTest` (39 testes).
- Testes de aparelho necessários: abertura real do player via Intent do Nuviofy, HLS, Debrid,
  P2P local (`127.0.0.1`) e TV remota.

## Limitações honestas desta versão

- Sem player interno de torrent/magnet: isso exige libtorrent/nuvio-engine ou equivalente.
- A reprodução integrada cobre o contrato testado do Nuviofy (URL HTTP(S), HLS, Debrid, P2P local
  HTTP/TCP). Tipos exóticos continuam disponíveis via player externo.
- O comportamento em aparelho/TV ainda precisa de validação manual (não há emulador Android no
  ambiente de desenvolvimento).

## Licença

**GPL-3.0** (`LICENSE`), devido ao empacotamento do libmpv/FFmpeg. Os textos das bibliotecas de
terceiros vêm no AAR em `assets/licenses/` e são incluídos no APK; detalhes em
`THIRD_PARTY_NOTICES.md`.
