// LanNetworkManager.cs — host/cliente LAN com Netcode for GameObjects 1.8.1
// + Unity Transport (UDP). Sem Relay, sem Lobby, sem servidor externo:
// o host é o servidor. Porta do jogo 7777, descoberta por broadcast 7778
// (ver LanDiscovery.cs). Sem conta Meta obrigatória para jogar local.
using System.Net;
using System.Net.Sockets;
using Unity.Netcode;
using Unity.Netcode.Transports.UTP;
using UnityEngine;

namespace RTZD.JogoDaVelha
{
    public class LanNetworkManager : MonoBehaviour
    {
        public const ushort GamePort = 7777;
        public const ushort DiscoveryPort = 7778;

        NetworkManager netManager;
        TicTacToeGame game;
        VRUIManager ui;
        LanDiscovery discovery;
        NetworkTicTacToe netGame;

        void Awake()
        {
            game = GetComponent<TicTacToeGame>();
            ui = GetComponent<VRUIManager>();
            discovery = GetComponent<LanDiscovery>();
            netGame = GetComponent<NetworkTicTacToe>();
            EnsureNetworkManager();
            ui.OnCreateLanRoomRequested += CreateRoom;
            ui.OnJoinLanRoomRequested += JoinByAddress;
            ui.OnRefreshLanRoomsRequested += () => discovery.StartListening(OnRoomsFound);
        }

        void EnsureNetworkManager()
        {
            netManager = GetComponent<NetworkManager>();
            if (netManager == null) netManager = gameObject.AddComponent<NetworkManager>();
            var transport = GetComponent<UnityTransport>();
            if (transport == null) transport = gameObject.AddComponent<UnityTransport>();
            transport.SetConnectionData("127.0.0.1", GamePort);
            netManager.NetworkConfig.NetworkTransport = transport;
            netManager.OnClientConnectedCallback += OnClientConnected;
            netManager.OnClientDisconnectCallback += OnClientDisconnected;
        }

        public string LocalIpAddress()
        {
            foreach (IPAddress ip in Dns.GetHostEntry(Dns.GetHostName()).AddressList)
                if (ip.AddressFamily == AddressFamily.InterNetwork && !IPAddress.IsLoopback(ip))
                    return ip.ToString();
            return "127.0.0.1";
        }

        /// <summary>Headset 1: vira host (servidor + jogador X) e anuncia a sala.</summary>
        public void CreateRoom()
        {
            if (netManager.IsListening) return;
            var transport = GetComponent<UnityTransport>();
            transport.SetConnectionData("0.0.0.0", GamePort);
            if (!netManager.StartHost())
            {
                ui.ShowLanInfo("Não consegui criar a sala. Verifique o Wi-Fi e tente de novo.");
                return;
            }
            game.LocalLanPlayer = TicTacToeLogic.X;
            game.SetMode(GameMode.LanMultiplayer);
            discovery.StartAdvertising(LocalIpAddress());
            ui.ShowLanInfo($"Sala criada — IP: {LocalIpAddress()} : {GamePort}\nAguardando oponente…");
            ui.ShowStatus("Você é o X — aguardando oponente…");
        }

        /// <summary>Headset 2: entra pelo IP (digitado ou vindo da descoberta).</summary>
        public void JoinByAddress(string address)
        {
            if (string.IsNullOrWhiteSpace(address)) { ui.ShowLanInfo("Digite o IP do host."); return; }
            string ip = address.Trim();
            // A descoberta devolve "nome (IP)"; extrai só o IP.
            int open = ip.LastIndexOf('('), close = ip.LastIndexOf(')');
            if (open >= 0 && close > open) ip = ip.Substring(open + 1, close - open - 1);
            if (netManager.IsListening) return;
            var transport = GetComponent<UnityTransport>();
            transport.SetConnectionData(ip, GamePort);
            if (!netManager.StartClient())
            {
                ui.ShowLanInfo("Não consegui conectar. Confira o IP e se os 2 estão no mesmo Wi-Fi.");
                return;
            }
            game.LocalLanPlayer = TicTacToeLogic.O;
            game.SetMode(GameMode.LanMultiplayer);
            ui.ShowLanInfo($"Conectando em {ip}:{GamePort}…");
            ui.ShowStatus("Conectando…");
        }

        void OnClientConnected(ulong clientId)
        {
            // Host: o oponente entrou — o jogo começa (X joga primeiro).
            if (netManager.IsHost)
            {
                discovery.StopAdvertising();
                netGame.BeginLanMatch();
                ui.ShowLanPanel(false);
                ui.ShowStatus("Oponente entrou! Você é o X — sua vez.");
            }
            else
            {
                ui.ShowLanPanel(false);
                ui.ShowStatus("Conectado! Você é o O — aguarde o X.");
            }
        }

        void OnClientDisconnected(ulong clientId)
        {
            // Quem ficou recebe o aviso e volta ao menu (sem travar o jogo).
            if (!netManager.IsListening) return;
            discovery.StopAdvertising();
            discovery.StopListening();
            ui.ShowStatus("Oponente desconectou.");
            ui.ShowLanInfo("Oponente desconectou. Volte ao menu e crie/entre em outra sala.");
            game.SetMode(GameMode.SoloVsAiMedium);
        }

        void OnRoomsFound(System.Collections.Generic.List<string> rooms) =>
            ui.ShowDiscoveredRooms(rooms);

        public void LeaveLanGame()
        {
            discovery.StopAdvertising();
            discovery.StopListening();
            if (netManager != null && netManager.IsListening) netManager.Shutdown();
        }

        void OnDestroy() => LeaveLanGame();
    }
}
