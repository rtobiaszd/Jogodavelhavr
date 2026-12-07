// TicTacToeGame.cs — orquestra os modos de jogo e o placar.
// Modos: Solo vs IA (fácil/médio), 2 jogadores no mesmo headset e LAN.
// No modo LAN, o estado autoritativo vive no NetworkTicTacToe (servidor);
// aqui só espelhamos o estado da rede para o tabuleiro e a UI.
using System;
using UnityEngine;

namespace RTZD.JogoDaVelha
{
    public enum GameMode { SoloVsAiEasy, SoloVsAiMedium, LocalTwoPlayer, LanMultiplayer }

    public class TicTacToeGame : MonoBehaviour
    {
        public GameMode Mode { get; private set; } = GameMode.SoloVsAiMedium;
        public int[] Board { get; private set; } = new int[9];
        public int CurrentPlayer { get; private set; } = TicTacToeLogic.X;
        public bool IsOver { get; private set; }
        public int ScoreX { get; private set; }
        public int ScoreO { get; private set; }
        public int ScoreDraws { get; private set; }

        /// <summary>No modo LAN: qual símbolo este headset joga (X = host, O = cliente).</summary>
        public int LocalLanPlayer { get; set; } = TicTacToeLogic.X;
        public bool IsLanGame => Mode == GameMode.LanMultiplayer;

        BoardBuilder board;
        VRUIManager ui;
        NetworkTicTacToe net;
        readonly System.Random rng = new System.Random();

        public void Initialise(BoardBuilder boardBuilder, VRUIManager uiManager)
        {
            board = boardBuilder;
            ui = uiManager;
            net = GetComponent<NetworkTicTacToe>();
            board.OnCellChosen += TryPlaceMark;
            ui.OnModeSelected += SetMode;
            ui.OnRestartRequested += RestartRound;
            ui.OnResetScoreRequested += ResetScores;
            StartNewRound();
        }

        public void SetMode(GameMode mode)
        {
            if (IsLanGame && mode != GameMode.LanMultiplayer)
                FindObjectOfType<LanNetworkManager>()?.LeaveLanGame();
            Mode = mode;
            ResetScores();
            StartNewRound();
            ui.ShowStatus(StatusText());
        }

        public void StartNewRound()
        {
            Board = new int[9];
            CurrentPlayer = TicTacToeLogic.X;
            IsOver = false;
            board.RenderBoard(Board, -1);
            ui.ShowStatus(StatusText());
            ui.UpdateScore(ScoreX, ScoreO, ScoreDraws);
        }

        void RestartRound() => StartNewRound();

        void ResetScores()
        {
            ScoreX = 0; ScoreO = 0; ScoreDraws = 0;
            ui.UpdateScore(ScoreX, ScoreO, ScoreDraws);
        }

        /// <summary>Jogada local (solo / 2 jogadores). No LAN, a jogada vai pelo NetworkTicTacToe.</summary>
        public void TryPlaceMark(int cell)
        {
            if (IsOver) return;
            if (IsLanGame)
            {
                net?.RequestPlaceMark(cell);
                return;
            }
            if (!TicTacToeLogic.IsValidMove(Board, cell)) return;
            ApplyMove(cell, CurrentPlayer);
            if (IsOver) return;
            if (Mode == GameMode.SoloVsAiEasy || Mode == GameMode.SoloVsAiMedium)
            {
                // Vez da IA (O). Pequeno atraso via Invoke para parecer natural.
                Invoke(nameof(PlayAiMove), 0.45f);
            }
        }

        void PlayAiMove()
        {
            if (IsOver || CurrentPlayer != TicTacToeLogic.O) return;
            int cell = Mode == GameMode.SoloVsAiEasy
                ? TicTacToeLogic.AiEasyMove(Board, rng)
                : TicTacToeLogic.AiMediumMove(Board, TicTacToeLogic.O, rng);
            if (cell >= 0) ApplyMove(cell, TicTacToeLogic.O);
        }

        void ApplyMove(int cell, int player)
        {
            Board[cell] = player;
            XRSetup.SendHapticPulse(0.4f, 0.15f);
            int winLine = TicTacToeLogic.GetWinningLine(Board);
            if (winLine >= 0)
            {
                IsOver = true;
                if (player == TicTacToeLogic.X) ScoreX++; else ScoreO++;
                board.RenderBoard(Board, winLine);
                ui.UpdateScore(ScoreX, ScoreO, ScoreDraws);
                ui.ShowStatus(player == TicTacToeLogic.X ? "X venceu!" : "O venceu!");
                return;
            }
            if (TicTacToeLogic.IsDraw(Board))
            {
                IsOver = true;
                ScoreDraws++;
                board.RenderBoard(Board, -1);
                ui.UpdateScore(ScoreX, ScoreO, ScoreDraws);
                ui.ShowStatus("Empate!");
                return;
            }
            CurrentPlayer = TicTacToeLogic.Other(player);
            board.RenderBoard(Board, -1);
            ui.ShowStatus(StatusText());
        }

        // ---- Chamadas vindas da rede (NetworkTicTacToe) ----

        /// <summary>Aplica um estado completo vindo do servidor (LAN).</summary>
        public void ApplyNetworkState(int[] boardState, int currentPlayer, int winnerLine,
            int scoreX, int scoreO, int draws, bool over, string status)
        {
            Board = (int[])boardState.Clone();
            CurrentPlayer = currentPlayer;
            IsOver = over;
            ScoreX = scoreX; ScoreO = scoreO; ScoreDraws = draws;
            board.RenderBoard(Board, winnerLine);
            ui.UpdateScore(ScoreX, ScoreO, ScoreDraws);
            ui.ShowStatus(status);
        }

        public bool IsMyTurnLan() => IsLanGame && !IsOver && CurrentPlayer == LocalLanPlayer;

        string StatusText()
        {
            if (IsOver) return "Fim de rodada — toque em Nova rodada";
            if (IsLanGame) return IsMyTurnLan() ? "Sua vez!" : "Vez do oponente…";
            if (Mode == GameMode.LocalTwoPlayer)
                return CurrentPlayer == TicTacToeLogic.X ? "Vez do X" : "Vez do O";
            return CurrentPlayer == TicTacToeLogic.X ? "Sua vez (X)" : "Vez da IA (O)…";
        }
    }
}
