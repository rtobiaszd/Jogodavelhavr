// TicTacToeLogic.cs — lógica pura do jogo da velha 3x3, sem dependência de Unity.
// Pode ser testada fora do Unity (é só C# puro, sem UnityEngine).
// Valores das células: 0 = vazia, 1 = X, 2 = O.
using System;

namespace RTZD.JogoDaVelha
{
    public static class TicTacToeLogic
    {
        public const int Empty = 0;
        public const int X = 1;
        public const int O = 2;

        // Linhas vencedoras: 3 horizontais, 3 verticais, 2 diagonais.
        public static readonly int[][] WinLines = new[]
        {
            new[] {0, 1, 2}, new[] {3, 4, 5}, new[] {6, 7, 8},
            new[] {0, 3, 6}, new[] {1, 4, 7}, new[] {2, 5, 8},
            new[] {0, 4, 8}, new[] {2, 4, 6},
        };

        /// <summary>Retorna o índice da linha vencedora (0-7), ou -1 se ninguém venceu.</summary>
        public static int GetWinningLine(int[] board)
        {
            if (board == null || board.Length != 9) return -1;
            for (int i = 0; i < WinLines.Length; i++)
            {
                int[] l = WinLines[i];
                int v = board[l[0]];
                if (v != Empty && v == board[l[1]] && v == board[l[2]]) return i;
            }
            return -1;
        }

        public static int GetWinner(int[] board)
        {
            int line = GetWinningLine(board);
            return line < 0 ? Empty : board[WinLines[line][0]];
        }

        public static bool IsDraw(int[] board)
        {
            if (board == null || board.Length != 9) return false;
            if (GetWinner(board) != Empty) return false;
            for (int i = 0; i < 9; i++) if (board[i] == Empty) return false;
            return true;
        }

        public static bool IsGameOver(int[] board) =>
            GetWinner(board) != Empty || IsDraw(board);

        public static bool IsValidMove(int[] board, int cell) =>
            board != null && cell >= 0 && cell < 9 && board[cell] == Empty;

        public static int Other(int player) => player == X ? O : X;

        /// <summary>IA fácil: jogada aleatória entre as células livres.</summary>
        public static int AiEasyMove(int[] board, Random rng)
        {
            int free = 0;
            for (int i = 0; i < 9; i++) if (board[i] == Empty) free++;
            if (free == 0) return -1;
            int pick = rng.Next(free);
            for (int i = 0; i < 9; i++)
            {
                if (board[i] != Empty) continue;
                if (pick-- == 0) return i;
            }
            return -1;
        }

        /// <summary>
        /// IA média: 1) vence se puder; 2) bloqueia a vitória do oponente;
        /// 3) centro; 4) canto livre; 5) aleatória.
        /// </summary>
        public static int AiMediumMove(int[] board, int aiPlayer, Random rng)
        {
            int move = FindWinningMove(board, aiPlayer);
            if (move >= 0) return move;
            move = FindWinningMove(board, Other(aiPlayer));
            if (move >= 0) return move;
            if (board[4] == Empty) return 4;
            int[] corners = { 0, 2, 6, 8 };
            int[] freeCorners = Array.FindAll(corners, c => board[c] == Empty);
            if (freeCorners.Length > 0) return freeCorners[rng.Next(freeCorners.Length)];
            return AiEasyMove(board, rng);
        }

        private static int FindWinningMove(int[] board, int player)
        {
            for (int i = 0; i < 9; i++)
            {
                if (board[i] != Empty) continue;
                board[i] = player;
                bool wins = GetWinner(board) == player;
                board[i] = Empty;
                if (wins) return i;
            }
            return -1;
        }
    }
}
