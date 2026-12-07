# Jogo da Velha VR — Meta Quest 3 (Unity)

Jogo da velha clássico 3×3 **imersivo em VR** para Meta Quest 3, feito em Unity
2022.3 LTS, com tabuleiro 3D flutuante, controles rastreados, modos solo vs IA,
2 jogadores no mesmo headset e **multiplayer local em LAN** (2 Quest 3 no mesmo
Wi-Fi, sem servidor externo e sem conta Meta obrigatória para jogar local).

> **Honestidade sobre o estado deste projeto:** ele **não foi compilado nem
> testado em Unity nesta máquina** — não há Unity instalado aqui, nem headset
> Quest conectado. O que está aqui é o projeto-fonte completo e revisado
> (lógica, scripts, cena, configurações e documentação), pronto para abrir no
> Unity Hub no PC do Roberto, compilar o APK e testar no headset. Não há APK
> neste repositório. O APK 2D anterior continua separado em
> `../jogo-da-velha-quest3/app.apk` e não foi alterado.

## Versões-alvo (verificadas na documentação)

| Item | Versão |
|---|---|
| Unity | **2022.3 LTS** (recomendado: 2022.3.61f1 ou o patch LTS mais recente da linha 2022.3) |
| XR Interaction Toolkit (`com.unity.xr.interaction.toolkit`) | **2.5.4** (linha 2.x verificada para 2022.3; 2.6.5 também é da linha 2.6 para 2022.3) |
| OpenXR Plugin (`com.unity.xr.openxr`) | **1.14.3** |
| XR Management (`com.unity.xr.management`) | **4.5.1** |
| Input System (`com.unity.inputsystem`) | **1.7.0** |
| Netcode for GameObjects (`com.unity.netcode.gameobjects`) | **1.8.1** (linha 1.x para Unity 2022.3 LTS; o Unity Transport vem junto) |
| Meta XR All-in-One SDK (`com.meta.xr.sdk.all`) | **81.0** — mínima Unity 2022.3.15f1. ⚠️ **Não vai no `Packages/manifest.json`**: é instalado pela Asset Store (ver passo 2). As versões 203+/205+ exigem Unity 6000 e **não** servem para este projeto 2022.3. |

## O que o jogo tem

- Tabuleiro 3D flutuante na frente do jogador, com células clicáveis pelo raio
  do controle (XR Ray Interactor) e vibração (haptics) ao marcar.
- X e O como malhas 3D geradas em código (X = duas barras cruzadas; O = toro).
- Modos: **vs IA Fácil** (aleatória), **vs IA Médio** (vence/bloqueia, senão
  centro/canto/aleatório), **2 jogadores no mesmo headset** e **LAN (2 headsets)**.
- Detecção de vitória/empate, destaque da linha vencedora, placar, reinício.
- UI em VR (canvas em world space, em pt-BR): menu, placar, vez de quem, e a
  tela de LAN (criar sala / entrar / IP / porta / salas encontradas).
- Pausa ao tirar o headset ou abrir o menu universal (foco perdido).
- Estrutura para a Meta Horizon Store: manifesto Android com a categoria VR,
  minSdk 29, targetSdk 34, ARM64, pacote `com.rtzd.jogodavelha.vr` e um stub
  de entitlement claramente marcado como TODO (ver abaixo).

## Multiplayer LAN — como funciona (escolha documentada)

**Escolha: Unity Netcode for GameObjects 1.8.1 + Unity Transport (UDP),
com descoberta local por broadcast UDP feita à mão.**
Por quê: é a solução oficial da Unity para 2022.3 LTS, funciona em LAN sem
nenhum serviço externo (sem Relay, sem Lobby, sem conta Meta), e o transporte
UDP já vem com o Netcode. O Netcode sozinho não tem descoberta de salas em
LAN — por isso o `LanDiscovery.cs` faz broadcast UDP na porta **7778**
(anúncio do host a cada 1 s) e o cliente lista as salas encontradas; quem
preferir pode digitar o IP do host manualmente (porta do jogo: **7777**).

- Um headset cria a sala (**host** = servidor + jogador X) e o outro entra
  (**cliente** = jogador O). O tabuleiro, a vez, a vitória/empate e o placar
  são sincronizados por `NetworkVariable`/`NetworkList` no
  `NetworkTicTacToe.cs`; só o servidor valida a jogada (`ServerRpc`).
- **Sem conta Meta obrigatória para jogar local**: a LAN usa só a rede Wi-Fi.
  A verificação de entitlement da Meta só entra no caminho de publicação na
  loja (ver `EntitlementCheck.cs`).
- Se um jogador desconectar, o outro vê “Oponente desconectou” e volta ao
  menu. Sair da sala desliga o Netcode e volta aos modos locais.

> **Não testado em 2 headsets** — não há hardware aqui. O fluxo foi revisado
> no código, mas a primeira validação real precisa ser feita com 2 Quest 3
> no mesmo Wi-Fi (ver “Testar com 2 Quest 3”).

## 1. Abrir no Unity Hub

1. Instale o **Unity Hub** e, por ele, o **Unity 2022.3 LTS**
   (ex.: 2022.3.61f1) com os módulos **Android Build Support** (Android SDK
   & NDK Tools + OpenJDK).
2. No Hub: **Add → selecione esta pasta** (`jogo-da-velha-quest3-unity`).
   Na primeira abertura o Unity importa o projeto e pode pedir para atualizar
   pacotes — aceite e deixe terminar.
3. Abra a cena **Assets/Scenes/Main.unity**.

### Cena — como ela é montada

A cena é propositalmente fina: só tem a câmera, a luz e o objeto
`GameBootstrap`. Tudo o resto é criado em tempo de execução pelo
`GameBootstrap.cs` (tabuleiro 3D, UI em VR, XR Origin com os controles,
NetworkManager + Unity Transport). Isso evita depender de GUIDs de pacotes
no arquivo da cena e deixa o projeto robusto a reimportações. Opcionalmente,
no editor, use **Jogo da Velha → Configurar Cena VR** (menu criado por
`Assets/Editor/SceneSetup.cs`) para criar os objetos de XR/ rede já na cena.

## 2. Instalar os pacotes

No Unity, **Window → Package Manager**:

1. **Unity Registry**: instale `XR Interaction Toolkit` (2.5.4),
   `OpenXR Plugin` (1.14.3), `XR Plugin Management` (4.5.1),
   `Input System` (1.7.0) e `Netcode for GameObjects` (1.8.1) — as versões
   já estão fixadas em `Packages/manifest.json`; se o Package Manager
   resolver para outra versão da mesma linha, confira a tabela acima.
2. **Meta XR All-in-One SDK 81.0** (Asset Store, não vai no manifest):
   adicione à sua biblioteca em
   <https://assetstore.unity.com/packages/tools/integration/meta-xr-all-in-one-sdk-269657>,
   depois em **Package Manager → My Assets → Meta XR All-in-One SDK → Install**.
   Versões 203+/205+ exigem Unity 6000 — **não instale** neste projeto.
3. **XR Plug-in Management** (**Edit → Project Settings → XR Plug-in
   Management → Android**): marque **OpenXR** e, em **OpenXR → Interaction
   Profiles**, adicione **Oculus Touch Controller Profile**. Em
   **Project Settings → XR Plug-in Management → OpenXR → Features**, ative
   o que o Meta XR SDK pedir (ex.: Meta Quest Support).
4. **Player Settings (Android)**: já vêm em `ProjectSettings/` — confira:
   pacote `com.rtzd.jogodavelha.vr`, **Minimum API Level 29**, **Target API
   Level 34**, **Scripting Backend IL2CPP**, **Target Architectures ARM64**
   (desmarque ARMv7/x86), **Api Compatibility .NET Standard 2.1**,
   **Active Input Handler: Input System Package (New)**.
5. **Qualidade / desempenho (alvo 90 Hz no Quest 3, mínimo 72 Hz)**:
   **Project Settings → XR Plug-in Management → OpenXR → Render Mode:
   Single Pass Instanced**, **Project Settings → Quality → Very Low/Low
   para Android**, VSync desligado no XR (o display manda), e
   `Application.targetFrameRate = 90` (já feito em `XRSetup.cs`).

## 3. Compilar o APK para o Quest 3

1. **File → Build Settings → Android → Switch Platform**.
2. Em **Player Settings → Publishing Settings**, crie/use um keystore
   **próprio de release** para a versão final (guarde o keystore e a senha —
   perder a chave impede atualizar o app na loja). Para teste local, o
   keystore de debug do Unity serve.
3. Marque a cena **Main** em **Scenes In Build** e clique em **Build**
   (ou **Build And Run** com o Quest ligado por USB).
4. O APK sai em `Builds/` (sugestão: `Builds/JogoDaVelhaVR.apk`).

## 4. Testar no Quest 3 (sideload, 1 headset)

1. No app Meta Horizon no celular: **Dispositivos → seu Quest 3 → Modo
   desenvolvedor → ON** (precisa de conta de desenvolvedor em
   developers.meta.com — só criar a conta, sem publicar nada).
2. Ligue o Quest no PC por USB-C, autorize a depuração USB.
3. `adb install -r Builds/JogoDaVelhaVR.apk` (ou arraste o APK no SideQuest /
   Meta Developer Hub).
4. No Quest: **Biblioteca → Fontes desconhecidas → Jogo da Velha VR**.
5. Aponte o controle para o tabuleiro e aperte o gatilho para marcar.

## 5. Testar com 2 Quest 3 na mesma rede (LAN)

1. Instale o **mesmo APK nos 2 headsets** (passo 4 em cada um).
2. Ligue os 2 no **mesmo Wi-Fi** (mesma rede, sem “isolamento de clientes”/
   AP isolation — se o roteador isolar os aparelhos, a descoberta e o jogo
   não se enxergam; nesse caso use o IP manual).
3. No headset 1: menu → **Multiplayer LAN → Criar Sala**. A tela mostra
   **“Sala criada — IP: 192.168.x.x : 7777 — aguardando oponente…”**.
4. No headset 2: menu → **Multiplayer LAN → Procurar Salas** — a sala do
   headset 1 deve aparecer em até ~2 s (broadcast na porta 7778). Toque
   nela para entrar. Se não aparecer, toque em **Entrar por IP** e digite o
   IP mostrado no headset 1 (porta 7777).
5. Quando o segundo jogador entra, o jogo começa: host = **X**, cliente = **O**.
   O placar e a vez são sincronizados; a vitória/empate aparece nos dois.
6. Para testar desconexão: feche o app (ou desligue o Wi-Fi) em um headset
   — o outro deve mostrar “Oponente desconectou” e voltar ao menu.
7. **O que ainda falta validar em hardware real** (não dá para validar aqui):
   latência e estabilidade do Unity Transport no Wi-Fi do Quest, se o
   broadcast UDP passa no roteador usado, se o `NetworkManager` sobrevive a
   trocar de cena/menu, haptics nos dois controles, e o comportamento ao
   tirar o headset no meio de uma partida LAN (o jogo pausa localmente; a
   conexão deve ser retomada ou encerrada com aviso — validar).

## Estrutura do projeto

```
jogo-da-velha-quest3-unity/
├── README.md
├── .gitignore
├── Packages/manifest.json          # pacotes Unity (XRI, OpenXR, Netcode…)
├── ProjectSettings/                # versão, player, XR, qualidade, etc.
├── Assets/
│   ├── Scenes/Main.unity           # cena fina: câmera, luz, GameBootstrap
│   ├── Scripts/
│   │   ├── GameBootstrap.cs        # cria tudo em runtime (board, UI, XR, rede)
│   │   ├── TicTacToeLogic.cs       # lógica pura 3x3 + IA (sem Unity)
│   │   ├── TicTacToeGame.cs        # orquestra modos local / LAN, placar
│   │   ├── BoardBuilder.cs         # tabuleiro 3D, células, X/O 3D, ray
│   │   ├── VRUIManager.cs          # UI em VR (menu, placar, tela LAN) pt-BR
│   │   ├── XRSetup.cs              # XR Origin, 90 Hz, pausa, haptics
│   │   ├── EntitlementCheck.cs     # TODO loja: entitlement (não implementado)
│   │   ├── LanNetworkManager.cs    # Netcode host/cliente, IP local, portas
│   │   ├── LanDiscovery.cs         # broadcast UDP 7778 (host anuncia / cliente escuta)
│   │   └── NetworkTicTacToe.cs     # estado sincronizado (tabuleiro, vez, placar)
│   └── Editor/SceneSetup.cs        # menu “Jogo da Velha → Configurar Cena VR”
└── Assets/Plugins/Android/AndroidManifest.xml   # manifesto VR (categoria VR, SDKs)
```

## O que ainda falta para a Meta Horizon Store

- [ ] Conta de desenvolvedor Meta **verificada** (documento com foto ou
      documentos da empresa) — só o Roberto pode fazer.
- [ ] `EntitlementCheck.cs`: ligar a chamada real do Meta Platform SDK
      (`Entitlements.IsUserEntitledToApplication`) — hoje é um stub com TODO
      e o jogo roda sem ela em teste local. A loja reprova sem ela.
- [ ] Assinatura **release** com keystore próprio (não debug).
- [ ] Passar nos **VRCs** (Virtual Reality Checks): sem travamentos, pausa
      ao tirar o headset, 72 Hz mínimo (alvo 90 Hz), tempo de carregamento,
      suporte correto aos controles Touch.
- [ ] Listagem da loja: ícone, capturas em VR, descrição, faixa etária,
      preço, Data Use Checkup.
- [ ] Enviar para revisão com **≥ 2 semanas** de antecedência da data alvo.
- [ ] Validar o multiplayer LAN em 2 headsets reais (seção 5).

## GitHub

Repositório-alvo: `https://github.com/rtobiaszd/jogo-da-velha-quest3-unity`
— **ainda não existe no GitHub**: a criação de repositório pelo app Muse
falhou antes com `403 Resource not accessible by integration`, então não foi
tentada de novo. O projeto está commitado localmente nesta pasta (branch
`main`). Para publicar: crie o repositório **vazio** com esse nome no site do
GitHub, garanta que ele está na instalação do app Muse, e rode
`git push -u origin main` nesta pasta.
