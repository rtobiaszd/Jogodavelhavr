package com.rtzd.jogodavelha.java;

/**
 * Logica pura do jogo da velha 3x3, sem dependencias de Android.
 * Tabuleiro: int[9], 0 = vazio, 1 = X, 2 = O. Celulas 0..8, linha a linha.
 */
public class TicTacToeLogic {

    public static final int EMPTY = 0;
    public static final int X = 1;
    public static final int O = 2;

    public static final int[][] WIN_LINES = {
            {0, 1, 2}, {3, 4, 5}, {6, 7, 8}, // linhas
            {0, 3, 6}, {1, 4, 7}, {2, 5, 8}, // colunas
            {0, 4, 8}, {2, 4, 6}              // diagonais
    };

    private final int[] board = new int[9];

    public TicTacToeLogic() {
        reset();
    }

    public void reset() {
        for (int i = 0; i < 9; i++) {
            board[i] = EMPTY;
        }
    }

    public int[] getBoard() {
        return board.clone();
    }

    public void setBoard(int[] b) {
        if (b == null || b.length != 9) {
            return;
        }
        System.arraycopy(b, 0, board, 0, 9);
    }

    public boolean isEmpty(int cell) {
        return cell >= 0 && cell < 9 && board[cell] == EMPTY;
    }

    /** Coloca a peca; retorna false se a celula estiver ocupada ou fora do tabuleiro. */
    public boolean place(int cell, int player) {
        if (!isEmpty(cell)) {
            return false;
        }
        board[cell] = player;
        return true;
    }

    /** Linha vencedora {a, b, c} ou null. */
    public int[] winningLine() {
        for (int[] line : WIN_LINES) {
            int v = board[line[0]];
            if (v != EMPTY && v == board[line[1]] && v == board[line[2]]) {
                return new int[]{line[0], line[1], line[2]};
            }
        }
        return null;
    }

    public int winner() {
        int[] line = winningLine();
        return line == null ? EMPTY : board[line[0]];
    }

    public boolean isDraw() {
        if (winner() != EMPTY) {
            return false;
        }
        for (int v : board) {
            if (v == EMPTY) {
                return false;
            }
        }
        return true;
    }

    public boolean isGameOver() {
        return winner() != EMPTY || isDraw();
    }

    public static int other(int player) {
        return player == X ? O : X;
    }

    /** IA facil: jogada aleatoria entre as celulas livres. Retorna -1 se nao houver. */
    public int aiMoveEasy() {
        int free = 0;
        for (int v : board) {
            if (v == EMPTY) {
                free++;
            }
        }
        if (free == 0) {
            return -1;
        }
        int pick = (int) (Math.random() * free);
        for (int i = 0; i < 9; i++) {
            if (board[i] == EMPTY) {
                if (pick == 0) {
                    return i;
                }
                pick--;
            }
        }
        return -1;
    }

    /** Encontra uma celula que completa uma linha para o jogador dado, ou -1. */
    private int findWinningCell(int player) {
        for (int[] line : WIN_LINES) {
            int count = 0;
            int empty = -1;
            for (int c : line) {
                if (board[c] == player) {
                    count++;
                } else if (board[c] == EMPTY) {
                    empty = c;
                }
            }
            if (count == 2 && empty != -1) {
                return empty;
            }
        }
        return -1;
    }

    /**
     * IA media: 1) vence se puder; 2) bloqueia a vitoria do adversario;
     * 3) centro; 4) canto livre; 5) aleatoria.
     */
    public int aiMoveMedium(int aiPlayer) {
        int win = findWinningCell(aiPlayer);
        if (win != -1) {
            return win;
        }
        int block = findWinningCell(other(aiPlayer));
        if (block != -1) {
            return block;
        }
        if (board[4] == EMPTY) {
            return 4;
        }
        int[] corners = {0, 2, 6, 8};
        for (int c : corners) {
            if (board[c] == EMPTY) {
                return c;
            }
        }
        return aiMoveEasy();
    }
}
