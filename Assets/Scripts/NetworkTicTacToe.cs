// NetworkTicTacToe.cs — estado do jogo sincronizado em LAN (Netcode 1.8.1).
// Autoridade: só o servidor (host) valida e aplica jogadas, via ServerRpc.
// O tabuleiro, a vez, o placar e o fim de jogo são NetworkVariables /
// NetworkList e chegam aos dois headsets; o cliente só envia a jogada.
// Requer NetworkObject no mesmo GameObject (adicionado em runtime se faltar).
using Unity.Netcode;
using UnityEngine;

namespace RTZD.JogoDaVelha
{
    public class NetworkTicTacToe : NetworkBehaviour
    {
        readonly NetworkList<int> netBoard = new NetworkList<int>();
        readonly NetworkVariable<int> netCurrentPlayer = new NetworkVariable<int>(TicTacToeLogic.X);
        readonly NetworkVariable<int> netWinnerLine = new NetworkVariable<int>(-1);
        readonly NetworkVariable<int> netScoreX = new NetworkVariable<int>(0);
        readonly NetworkVariable<int> netScoreO = new NetworkVariable<int>(0);
        readonly NetworkVariable<int> netDraws = new NetworkVariable<int>(0);
        readonly NetworkVariable<bool> netIsOver = new NetworkVariable<bool>(false);
        readonly NetworkVariable<int> netWinner = new NetworkVariable<int>(TicTacToeLogic.Empty);

        TicTacToeGame game;
        VRUIManager ui;

        void Awake()
        {
            if (GetComponent<NetworkObject>() == null) gameObject.AddComponent<NetworkObject>();
            game = GetComponent<TicTacToeGame>();
            ui = GetComponent<VRUIManager>();
        }

        public override void OnNetworkSpawn()
        {
            netBoard.OnListChanged += _ => PushStateToGame();
            netCurrentPlayer.OnValueChanged += (_, _) => PushStateToGame();
            netIsOver.OnValueChanged += (_, _) => PushStateToGame();
            netScoreX.OnValueChanged += (_, _) => PushStateToGame();
            netScoreO.OnValueChanged += (_, _) => PushStateToGame();
            netDraws.OnValueChanged += (_, _) => PushStateToGame();
            if (IsServer) ResetBoardOnServer();
            PushStateToGame();
        }

        /// <summary>Host: inicia a partida LAN com o tabuleiro zerado.</summary>
        public void BeginLanMatch()
        {
            if (!IsServer) return;
            ResetBoardOnServer();
        }

        void ResetBoardOnServer()
        {
            netBoard.Clear();
            for (int i = 0; i < 9; i++) netBoard.Add(TicTacToeLogic.Empty);
            netCurrentPlayer.Value = TicTacToeLogic.X;
            netWinnerLine.Value = -1;
            netWinner.Value = TicTacToeLogic.Empty;
            netIsOver.Value = false;
        }

        /// <summary>Cliente (ou host) pede uma jogada. O servidor valida.</summary>
        public void RequestPlaceMark(int cell)
        {
            if (!IsSpawned) return;
            if (IsServer) ApplyMoveOnServer(cell, (int)OwnerClientId);
            else PlaceMarkServerRpc(cell);
        }

        [ServerRpc(RequireOwnership = false)]
        void PlaceMarkServerRpc(int cell, ServerRpcParams rpcParams = default)
        {
            ApplyMoveOnServer(cell, rpcParams.Receive.SenderClientId);
        }

        void ApplyMoveOnServer(int cell, ulong senderClientId)
        {
            if (netIsOver.Value) return;
            int player = senderClientId == NetworkManager.ServerClientId
                ? TicTacToeLogic.X : TicTacToeLogic.O;
            if (player != netCurrentPlayer.Value) return; // não é a vez dele
            if (cell < 0 || cell >= 9 || netBoard[cell] != TicTacToeLogic.Empty) return;

            netBoard[cell] = player;
            int[] board = new int[9];
            for (int i = 0; i < 9; i++) board[i] = netBoard[i];

            int winLine = TicTacToeLogic.GetWinningLine(board);
            if (winLine >= 0)
            {
                netWinnerLine.Value = winLine;
                netWinner.Value = player;
                netIsOver.Value = true;
                if (player == TicTacToeLogic.X) netScoreX.Value++;
                else netScoreO.Value++;
                return;
            }
            if (TicTacToeLogic.IsDraw(board))
            {
                netIsOver.Value = true;
                netDraws.Value++;
                return;
            }
            netCurrentPlayer.Value = TicTacToeLogic.Other(player);
        }

        /// <summary>Host: nova rodada LAN (qualquer jogador pode pedir; o servidor aplica).</summary>
        public void RequestRestartLan()
        {
            if (IsServer) ResetBoardOnServer();
            else RestartLanServerRpc();
        }

        [ServerRpc(RequireOwnership = false)]
        void RestartLanServerRpc() => ResetBoardOnServer();

        void PushStateToGame()
        {
            if (game == null || !game.IsLanGame) return;
            int[] board = new int[9];
            for (int i = 0; i < 9 && i < netBoard.Count; i++) board[i] = netBoard[i];
            string status;
            if (netIsOver.Value)
                status = netWinner.Value == TicTacToeLogic.Empty ? "Empate!"
                    : (netWinner.Value == TicTacToeLogic.X ? "X venceu!" : "O venceu!");
            else
                status = netCurrentPlayer.Value == game.LocalLanPlayer ? "Sua vez!" : "Vez do oponente…";
            game.ApplyNetworkState(board, netCurrentPlayer.Value, netWinnerLine.Value,
                netScoreX.Value, netScoreO.Value, netDraws.Value, netIsOver.Value, status);
        }
    }
}
