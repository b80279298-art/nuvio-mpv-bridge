# Avisos de terceiros — Nuvio MPV Bridge 2.0.0

O Nuvio MPV Bridge é distribuído sob a **GNU General Public License v3.0** (arquivo `LICENSE`), por
incluir e linkar a biblioteca nativa **libmpv** e seus componentes.

## Componentes nativos incluídos

O AAR `libs-android.aar` é baixado no build do GitHub Actions de um release público e pinado:

- Origem: https://github.com/AIOStreams/libs/releases/download/20261210-46d78a1/libs-android.aar
- SHA-256: `8f365be9cd4a8a1d90a2950daa74acb419620946865eebd75b782a494f977fb7`
- O AAR é uma versão de biblioteca do mpv-android e embarca libmpv, FFmpeg, libass, libplacebo,
  libdovi, dav1d, FreeType, FriBidi, libxml2, entre outros, além dos textos de licença em
  `assets/licenses/` (empacotados no APK automaticamente).

Os arquivos `assets/licenses/index.json` e `assets/licenses/<biblioteca>/` dentro do AAR listam cada
biblioteca e o commit exato de origem. As licenças incluem GPL/LGPL (mpv, FFmpeg), MIT/BSD/ISC e
outras licenças livres; os textos completos acompanham o APK. O código-fonte correspondente está
disponível nos repositórios públicos indicados por esses pins e no repositório deste aplicativo:

- Aplicativo: https://github.com/b80279298-art/nuvio-mpv-bridge
- libmpv/FFmpeg e demais bibliotecas: commits fixados em `assets/licenses/index.json` e scripts de
  build em https://github.com/AIOStreams/libs

## Código de terceiros estudado, não copiado

A integração foi escrita para este projeto. Serviram como referência técnica e de formato de Intent:

- Nuviofy (GPL-3.0), https://github.com/jyan1992/nuviofy — contrato de handoff do player externo.
- AIOStreams (AGPL-3.0), https://github.com/Viren070/AIOStreams — formato de Intent/headers e ideias
  de UX; nenhum código AGPL foi copiado para este aplicativo GPL-3.0.
- mpv-android (MIT), https://github.com/mpv-android/mpv-android — API pública do mpv.
