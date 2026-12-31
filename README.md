# Nuvio MPV Bridge

Ponte Android entre o **Nuviofy** e players externos baseados em **MPV**. Recebe a URL da transmissão P2P por `Intent`, identifica o protocolo, testa a conexão e o suporte a HTTP Range, descobre os players instalados e encaminha a **URL original** ao player escolhido — sem copiar e colar links.

> **Regra fundamental:** o Bridge não baixa, não grava, não transcodifica e não abre uma segunda sessão P2P. O Nuviofy continua sendo a origem da transmissão; o Bridge é apenas o intermediário.

## Como funciona

```
Nuviofy (fonte P2P)
  └─ Intent ACTION_VIEW + URL + video/* + extra "title"
        └─ Nuvio MPV Bridge (MainActivity, singleTop)
              ├─ IntentReceiver       → extrai URL, título e cabeçalhos
              ├─ StreamAnalyzer       → protocolo, host, porta, caminho, parâmetros
              ├─ ConnectionChecker    → acessibilidade com timeout e tentativas limitadas
              ├─ HttpRangeTester      → HEAD + fallback GET Range: bytes=0-1023
              ├─ PlayerDiscovery      → players que aceitam VIEW de vídeo (PackageManager)
              └─ PlayerLauncher       → ACTION_VIEW video/* com a URL original
                    └─ MPV / MPV∞ / mpvNova / mpvEx / outro player compatível
```

O Bridge nunca substitui `127.0.0.1` pelo IP da rede Wi-Fi e nunca inventa uma URL alternativa: se o servidor local do Nuviofy estiver indisponível, ele informa o erro e permite tentar novamente.

## Estrutura

```
app/src/main/java/com/nuvio/mpvbridge/
  MainActivity.kt          Activity única (singleTop), trata onCreate e onNewIntent
  IntentReceiver.kt        Extrai URL/título/cabeçalhos do Intent (sem logar tokens)
  BridgeViewModel.kt       Estado da UI e verificações em Dispatchers.IO
  network/
    StreamAnalyzer.kt      Análise da URL e mascaramento de dados sensíveis
    ConnectionChecker.kt   Conexão com timeout, tentativas e classificação de erro
    HttpRangeTester.kt     Suporte a Range (HEAD e fallback GET)
  players/
    PlayerInfo.kt          Modelo do player
    PlayerClassifier.kt    Classificação MPV (pacotes conhecidos + heurística) — pura JVM
    PlayerDiscovery.kt     Descoberta via PackageManager/queryIntentActivities
    PlayerLauncher.kt      Encaminhamento por Intent + adaptador de pacote conhecido
  ui/
    Theme.kt               Tema escuro Material 3
    BridgeApp.kt           Navegação entre telas
    StreamStatusScreen.kt  Status, conexão, Range e diagnóstico
    PlayerSelectionScreen.kt Lista de players com ícone, nome e compatibilidade
    SettingsScreen.kt      Opção de ocultar dados sensíveis
app/src/test/java/com/nuvio/mpvbridge/   Testes unitários JVM
.github/workflows/build.yml              Compilação automática no GitHub Actions
```

## Compilação (GitHub Actions)

O APK é compilado automaticamente no GitHub a cada push na branch `main` ou por execução manual (`Actions → Build APK → Run workflow`).

Artefatos gerados em cada execução:
- `nuvio-mpv-bridge-debug` — APK debug instalável (`app-debug.apk`)
- `nuvio-mpv-bridge-release` — APK release; assinado se os segredos estiverem configurados, ou não assinado caso contrário
- `test-reports` — relatórios dos testes unitários

### Assinatura do release (opcional)

Configure em `Settings → Secrets and variables → Actions`:
- `RELEASE_KEYSTORE_BASE64` — keystore em base64 (`base64 -w0 release.keystore`)
- `RELEASE_KEYSTORE_PASSWORD`
- `RELEASE_KEY_ALIAS`
- `RELEASE_KEY_PASSWORD` (opcional, usa a senha do keystore se ausente)

Sem esses segredos o workflow continua gerando o APK debug e um release não assinado.

### Build local

```bash
./gradlew testDebugUnitTest
./gradlew assembleDebug
# APK em app/build/outputs/apk/debug/app-debug.apk
```

Requer JDK 17 e Android SDK com API 34.

## Instalação

1. Baixe o APK do artefato mais recente da Action (ou do release).
2. No celular, permita instalar aplicativos de fontes desconhecidas para o app usado no download (ex.: navegador ou gerenciador de arquivos).
3. Abra o `app-debug.apk` e instale.

Sem root. Funciona em Android 10+ (minSdk 29), arquitetura ARM64. O layout é pensado para smartphone; a estrutura (Activity única, telas Compose, ViewModel) está pronta para uma futura variante Android TV/Leanback.

## Uso

1. Abra o Nuviofy e selecione um filme ou episódio com fonte P2P.
2. Escolha a reprodução externa (ou configure o player externo nas opções do Nuviofy).
3. Selecione **Nuvio MPV Bridge** na lista de aplicativos.
4. O Bridge analisa a URL recebida e mostra: protocolo, estado da conexão e suporte a HTTP Range.
5. Toque em **Escolher player**, selecione o MPV desejado e a reprodução inicia.

Se a conexão falhar, o Bridge explica o motivo (conexão recusada, tempo esgotado, erro HTTP ou endereço inválido) e oferece **Tentar novamente**. Se o player não abrir a URL, o erro é exibido e há um botão para voltar à lista.

No **diagnóstico** dá para ocultar os dados sensíveis (tokens em query e segmentos longos do caminho) com um toque.

## Investigação do Nuviofy (código-fonte oficial)

Repositório consultado: `https://github.com/jyan1992/nuviofy` (commit `e1e3f6e`, 2026-12-29). O projeto original não foi modificado.

### Como o Nuviofy envia a transmissão

`android/app/src/main/java/casa/nuviofy/tv/NuvioActivity.kt` (`abrirExterno`):

```kotlin
fun abrirExterno(url: String, titulo: String, pacote: String): Boolean = try {
    val i = Intent(Intent.ACTION_VIEW).setDataAndType(Uri.parse(url), "video/*")
        .putExtra("title", titulo).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    if (pacote.isNotEmpty()) i.setPackage(pacote)
    startActivity(i)
    true
} catch (e: Exception) { false }
```

Chamado por `src/extplayer.c` → `android_abrir_externo(nv_media_url(url), titulo, pkg)`.

Achados:
- **Intent:** `ACTION_VIEW`, dados = URL resolvida por `nv_media_url(url)` (inclui a URL local do P2P quando aplicável), tipo MIME `video/*`, flag `FLAG_ACTIVITY_NEW_TASK`.
- **Extras:** apenas `title` (título do conteúdo). O Nuviofy **não envia cabeçalhos HTTP** para players externos.
- **Restrição própria:** `extplayer_decidir` (`src/extplayer.c`) força o player interno quando a fonte tem cabeçalhos (`video_cabecalhos()` não vazio). Ou seja, fontes P2P com header customizado não chegam ao player externo pelo Nuviofy.
- **Lista de players do Nuviofy:** `listarPlayers()` consulta `ACTION_VIEW` + `video/*` para `https://example.com/v.mp4`; qualquer app que declare esse filtro aparece — inclusive o Nuvio MPV Bridge.
- **Pacote fixo:** se o usuário escolher um app específico nas opções do Nuviofy, o Intent leva `setPackage(...)`; nesse caso o Bridge só é aberto se for o app escolhido.

### O servidor P2P permanece ativo durante o player externo?

**Não, pelo código atual.** Em `src/extplayer.c`, após `android_abrir_externo(...)` retornar verdadeiro, o Nuviofy chama `sair()` (`sairParaExterno` em `src/player.c`), que fecha o player interno. Em `src/app.c`:

```c
if (!p2pmotor_segurado() && !player_aberto() && !player_mini_ativo() && p2pmotor_ativo()) {
    if (fioTorrentVivo) p2pmotor_cancelar();
    else p2pmotor_parar_fundo();
}
```

`p2pmotor_parar_fundo()` destrói o motor e o servidor HTTP local (`pararFio`: "destrói o motor e o servidor HTTP"). `p2pmotor_segurar()` só é usado no teste de P2P dos ajustes (`src/main.c`), não no caminho do player externo.

Consequência: a URL `http://127.0.0.1:<porta>/...` deixa de responder logo que o Nuviofy encerra o player interno — exatamente o problema corrigido no NuvioMobile pelo PR #2156 ("keeps PlayerScreen mounted ... so P2pStreamingEngine.shutdown() is not triggered prematurely"). O Bridge não pode (e não deve) manter o servidor de outro aplicativo vivo por mecanismos não autorizados.

### Modificação necessária no Nuviofy (não aplicada nesta versão)

Para o P2P continuar disponível enquanto o player externo reproduz, o Nuviofy precisa segurar o motor P2P durante a sessão externa. Mudança mínima sugerida em `src/extplayer.c` (`abrirExterno`), antes de chamar `android_abrir_externo`:

```c
if (p2pmotor_ativo()) p2pmotor_segurar(1);   // mantém o servidor local vivo
```

e liberar com `p2pmotor_segurar(0)` quando o Nuviofy voltar ao primeiro plano (`NuvioActivity.onResume` → chamada JNI) ou após um tempo limite, e não chamar `sair()` até que a sessão externa termine. Sem essa alteração, o Bridge funciona para fontes HTTP diretas, mas uma fonte P2P local só continua tocando enquanto o servidor do Nuviofy estiver de pé.

## Testes

Testes unitários JVM (`app/src/test/...`), executados no CI antes do build:

| # | Cenário | Onde |
|---|---------|------|
| 1 | URL HTTP recebida e analisada | `StreamAnalyzerTest.httpUrlIsParsedCorrectly` |
| 2 | URL HTTPS (porta 443 padrão) | `StreamAnalyzerTest.httpsUrlDefaultsToPort443` |
| 3 | URL com parâmetros e detecção de autenticação | `StreamAnalyzerTest.queryParametersArePreservedAndAuthDetected` |
| 4 | `127.0.0.1` acessível | `ConnectionCheckerTest.accessibleLocalServerReturnsSuccess` |
| 5 | `127.0.0.1` indisponível (recusada) | `ConnectionCheckerTest.refusedConnectionIsDistinguished` |
| 6 | Servidor com suporte a HTTP Range | `HttpRangeTesterTest.serverWithRangeSupportIsDetectedViaHead` e `headFailureFallsBackToGetRange` |
| 7 | Servidor sem suporte a HTTP Range | `HttpRangeTesterTest.serverWithoutRangeSupportIsDetected` |
| 8 | MPV instalado | `PlayerClassifierTest.installedMpvIsDetectedAsMpvCompatible` |
| 9 | MPV não instalado | `PlayerClassifierTest.noPlayersInstalledYieldsEmptyList` |
| 10 | Vários players MPV instalados | `PlayerClassifierTest.multipleMpvPlayersAreAllListed` |
| 11 | URL inválida | `StreamAnalyzerTest.invalidUrlIsRejected`, `ConnectionCheckerTest.invalidUrlIsRejectedBeforeConnecting` |
| 12 | Servidor encerrado durante a preparação | `ConnectionCheckerTest.serverStoppedDuringPreparationIsReported` |

Cobertura extra: timeout, erro HTTP, tentativas limitadas, fallback de HEAD para GET, mascaramento de URL, player genérico e pacote MPV sem filtro de Intent.

**O que os testes JVM não cobrem:** a abertura real de um player instalado e o recebimento real de um Intent do Nuviofy exigem aparelho Android (ou emulador). O Bridge está pronto para esse teste; a integração ponta a ponta com o Nuviofy só pode ser declarada concluída após testar em aparelho real com uma fonte P2P ativa.

## Segurança e privacidade

- Nenhum link é salvo em disco nem enviado a servidores externos.
- Logs não imprimem a URL completa; o diagnóstico mascara tokens e segmentos longos sob demanda.
- Permissão única: `INTERNET`.
- `usesCleartextTraffic` habilitado porque o P2P local usa HTTP em `127.0.0.1`.
- Sem root, sem acesso a arquivos privados de outros apps, sem serviços externos obrigatórios.
- `singleTop` + `onNewIntent` evitam reiniciar a Activity e repetir verificações ao retornar ao Bridge.

## Limitações conhecidas (v1.0.0)

- Não tenta corrigir codecs nem transcodificar vídeo.
- Não mantém o processo do Nuviofy vivo; veja a seção sobre o Nuviofy.
- HTTP/HTTPS são os únicos esquemas aceitos; outros são rejeitados com mensagem clara.
- Testes de UI/instrumentados e a validação em aparelho real ficam para a próxima etapa.
