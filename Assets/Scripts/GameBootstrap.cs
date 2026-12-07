// GameBootstrap.cs — ponto de entrada da cena Main.unity.
// A cena é propositalmente fina (câmera, luz e este objeto). Tudo o resto é
// criado em tempo de execução aqui: tabuleiro 3D, UI em VR, XR Origin com os
// controles, NetworkManager + Unity Transport e o gerenciador do jogo.
// Motivo: não depender de GUIDs de pacotes no arquivo .unity e deixar o
// projeto robusto a reimportações. Não há Unity instalado nesta máquina —
// este código foi revisado à mão, não compilado no editor (ver README).
using UnityEngine;

namespace RTZD.JogoDaVelha
{
    public class GameBootstrap : MonoBehaviour
    {
        [Header("Referências (opcional — se vazias, são criadas em runtime)")]
        public BoardBuilder boardBuilder;
        public VRUIManager uiManager;
        public TicTacToeGame game;

        void Awake()
        {
            // Ordem importa: XR primeiro (controles), depois tabuleiro/UI, rede por último.
            gameObject.AddComponent<XRSetup>();
            gameObject.AddComponent<EntitlementCheck>();

            game = game ?? gameObject.AddComponent<TicTacToeGame>();
            boardBuilder = boardBuilder ?? gameObject.AddComponent<BoardBuilder>();
            uiManager = uiManager ?? gameObject.AddComponent<VRUIManager>();

            // Rede LAN (Netcode). Criado sempre; só liga quando o jogador
            // escolhe Criar Sala / Entrar na UI.
            gameObject.AddComponent<LanNetworkManager>();
            gameObject.AddComponent<LanDiscovery>();
            gameObject.AddComponent<NetworkTicTacToe>();

            game.Initialise(boardBuilder, uiManager);
        }
    }
}
