# Jogo da Velha 3D — Java puro — Meta Quest 3 / Android

Jogo da velha clássico 3×3, **só em Java**, sem Unity, sem Godot, sem Kotlin.
Pacote `com.rtzd.jogodavelha.java`, versão 1.2, minSdk 29, targetSdk 34, ARM64.

## Novidades da 1.2 — HUD jogável em paisagem no celular

- **Rotação liberada:** o manifesto não força mais `sensorLandscape`
  (era isso que travava o celular deitado). O celular agora pode girar
  para retrato, e a paisagem continua funcionando — no Quest 3, que é
  paisagem por natureza, nada muda.
- **HUD compacta em paisagem** (reaplicada a cada rotação): sem o
  subtítulo, título menor (16sp), chips do placar em linha única
  (rótulo + número lado a lado, números de 15sp), pill de status
  menor e com texto curto ("Sua vez (X)", "X venceu!"), botões de
  modo/ação/LAN com 36dp de altura em vez de 48dp. Em retrato, volta
  o layout original da 1.1.
- **Tabuleiro encaixado na faixa livre:** o `BoardRenderer` calcula
  uma escala em `onSurfaceChanged` — em paisagem o tabuleiro é
  desenhado com ~62% do tamanho, cabendo entre o painel de cima e o
  de baixo; em retrato ele também é encolhido o suficiente para não
  cortar nas laterais. O toque continua funcionando porque o picking
  usa a mesma matriz do modelo.

## Novidades da 1.1 — HUD redesenhada

- Visual "dark glass": paineis azul-marinho com cantos arredondados e
  borda sutil sobre o tabuleiro 3D.
- Placar em três chips: **X** em ciano, **Empates** em cinza, **O** em
  âmbar, com números grandes em negrito.
- Status em pill colorida: sua vez = ciano, vez do O = âmbar, IA
  pensando = âmbar, vitória = verde, empate = cinza.
- Modos em controle segmentado: o modo selecionado fica preenchido em
  ciano com texto branco em negrito.
- Botões de ação com cantos arredondados e altura mínima de 48dp:
  **Nova Rodada** (primário, ciano) e **Zerar Placar** (secundário).
- Painel LAN em cartão próprio, com IP em fonte monoespaçada e campo
  de IP com fundo arredondado.
- Tabuleiro 3D com as mesmas cores da HUD: X ciano, O âmbar.

## O que é — e o que NÃO é

- **É:** um app Android nativo em Java que renderiza o tabuleiro em **3D
  com OpenGL ES 2.0** (`GLSurfaceView` + `BoardRenderer`): tabuleiro
  flutuante e inclinado, pecas X e O como formas 3D, linha da vitória
  destacada, placar e interface em português (pt-BR). Jogável por toque
  na tela do celular e, no Quest 3, pelo raio do controle sobre o painel.
  - Contra a IA: Fácil (aleatória) e Médio (vence/bloqueia, centro, canto)
  - 2 jogadores no mesmo aparelho
  - **Multiplayer LAN:** um aparelho cria a sala (host, porta TCP 7777) e
    o outro entra pelo mesmo Wi-Fi — por descoberta automática (broadcast
    UDP 7778) ou digitando o IP do host. Tabuleiro, vez, vitória e placar
    sincronizados. Se o roteador bloquear broadcast (AP isolation), use o
    IP manual.
- **NÃO é:** VR estereoscópico com controles rastreados. Java sozinho não
  tem VR pronto: isso exigiria OpenXR via NDK / Meta SDK nativo (C++), ou
  um motor (Unity/Godot). Este app é o máximo que Java puro entrega aqui:
  tabuleiro 3D em painel, não imersão total. **Não foi testado em headset
  nem em celular real** — a validação aqui foi estática (compilação,
  assinatura, manifesto e DEX).

## Como jogar

- Toque em uma casa do tabuleiro 3D para jogar.
- Botões no topo/base: **IA Fácil**, **IA Médio**, **2 Jogadores**,
  **LAN**, **Nova Rodada**, **Zerar Placar**.
- LAN: toque em **LAN** → **Criar Sala** em um aparelho (ele mostra o IP)
  e **Procurar Salas** ou **Entrar por IP** no outro. O host é o X, o
  cliente é o O.

## Build

Pré-requisitos: JDK 17, Android SDK (platform 34 + build-tools 34.0.0).

**No PC (normal):**

```bash
./gradlew assembleDebug
# APK em: app/build/outputs/apk/debug/app-arm64-v8a-debug.apk
```

**Nesta VM, o daemon do Gradle 8.7 falha no handshake de socket — por
isso o APK foi montado manualmente com as ferramentas do SDK
(aapt2 + javac + d8 + zipalign + apksigner), com o mesmo resultado.
Os arquivos Gradle estão no projeto para o build normal.**

```bash
bash build.sh
# APK em: app-java.apk
```

O APK é assinado com chave de debug gerada localmente (assinatura v3,
suficiente para Android 9+ / Quest 3) — serve para sideload e teste
local, **não** serve para publicar na loja (a loja exige assinatura
release com keystore próprio, guardado com cuidado).

## Instalar

**No celular Android:**

1. Baixe o `app-java.apk` no celular.
2. Abra o arquivo e permita “instalar de fontes desconhecidas” se pedir.
3. Abra o app **Jogo da Velha 3D**.

**No Quest 3 (sideload):**

1. No app Meta Horizon no celular: **Dispositivos > seu Quest 3 >
   Modo desenvolvedor > ON** (precisa de conta de desenvolvedor).
2. Ligue o Quest 3 no PC por USB-C e autorize a depuração USB.
3. `adb install -r app-java.apk` (ou arraste o APK no SideQuest).
4. No Quest: biblioteca > **Fontes desconhecidas** > **Jogo da Velha 3D**.

## Estrutura

```
app/src/main/
  AndroidManifest.xml                       # minSdk 29, targetSdk 34, permissoes de rede
  java/com/rtzd/jogodavelha/java/
    MainActivity.java                       # UI nativa + fluxo do jogo + LAN
    TicTacToeLogic.java                     # logica 3x3 + IA (sem Android)
    BoardRenderer.java                      # tabuleiro 3D OpenGL ES 2.0 + ray picking
    LanManager.java                         # TCP 7777 + descoberta UDP 7778
```

## Para VR imersivo de verdade — o que ainda falta

- OpenXR via NDK / Meta SDK nativo (C++), ou motor (Unity/Godot):
  renderização estereoscópica, controles rastreados, 72 Hz mínimo,
  pausa ao tirar o headset, entitlement check em até 10 s (VRCs).
- Conta de desenvolvedor Meta verificada, assinatura release, listagem
  da loja e revisão (pelo menos 2 semanas de antecedência).

Licença: MIT.
