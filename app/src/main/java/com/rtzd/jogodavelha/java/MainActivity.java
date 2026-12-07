package com.rtzd.jogodavelha.java;

import android.app.Activity;
import android.graphics.Color;
import android.opengl.GLSurfaceView;
import android.os.Bundle;
import android.os.Handler;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

/**
 * Jogo da Velha em Java puro para Android / Meta Quest 3.
 *
 * Tabuleiro 3D em OpenGL ES (BoardRenderer) + UI nativa Android em pt-BR.
 * Modos: vs IA (facil/medio), 2 jogadores no mesmo aparelho e multiplayer
 * LAN (um aparelho cria a sala, outro entra pelo mesmo Wi-Fi).
 */
public class MainActivity extends Activity {

    private static final int MODE_IA_FACIL = 0;
    private static final int MODE_IA_MEDIO = 1;
    private static final int MODE_DOIS = 2;
    private static final int MODE_LAN = 3;

    private GLSurfaceView glView;
    private BoardRenderer renderer;
    private TextView scoreView;
    private TextView statusView;
    private TextView lanIpView;
    private TextView lanStatusView;
    private EditText lanIpInput;
    private LinearLayout lanPanel;

    private final TicTacToeLogic logic = new TicTacToeLogic();
    private final Handler handler = new Handler();
    private final LanManager lan = new LanManager(new LanManager.Listener() {
        @Override
        public void onConnected(final boolean isHost) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    mode = MODE_LAN;
                    myLanPlayer = isHost ? TicTacToeLogic.X : TicTacToeLogic.O;
                    newRound();
                    statusView.setText(isHost
                            ? "Conectado! Voce e o X. Sua vez."
                            : "Conectado! Voce e o O. Aguarde o X.");
                    lanStatusView.setText("Conectado como "
                            + (isHost ? "host (X)" : "cliente (O)"));
                    updateModeButtons();
                }
            });
        }

        @Override
        public void onDisconnected(final String reason) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    if (mode == MODE_LAN) {
                        mode = MODE_IA_MEDIO;
                        lanStatusView.setText("Desconectado: " + reason);
                        statusView.setText("Oponente saiu. Modo vs IA medio.");
                        updateModeButtons();
                        refreshUi();
                    }
                }
            });
        }

        @Override
        public void onMoveReceived(final int row, final int col) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    if (mode != MODE_LAN) {
                        return;
                    }
                    int cell = row * 3 + col;
                    if (logic.isGameOver() || !logic.isEmpty(cell)) {
                        return;
                    }
                    logic.place(cell, logicTurn());
                    afterMove();
                }
            });
        }

        @Override
        public void onRestartReceived() {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    newRound();
                    statusView.setText("Nova rodada! Vez do X.");
                }
            });
        }

        @Override
        public void onHostDiscovered(final String ip) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    lanIpInput.setText(ip);
                    lanStatusView.setText("Sala encontrada: " + ip
                            + " — toque em Entrar por IP.");
                }
            });
        }

        @Override
        public void onError(final String message) {
            runOnUiThread(new Runnable() {
                @Override
                public void run() {
                    lanStatusView.setText(message);
                    Toast.makeText(MainActivity.this, message, Toast.LENGTH_LONG).show();
                }
            });
        }
    });

    private int mode = MODE_IA_MEDIO;
    private int turn = TicTacToeLogic.X;
    private int myLanPlayer = TicTacToeLogic.X;
    private int scoreX = 0;
    private int scoreO = 0;
    private int scoreDraw = 0;
    private boolean aiThinking = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        glView = new GLSurfaceView(this);
        glView.setEGLContextClientVersion(2);
        renderer = new BoardRenderer();
        glView.setRenderer(renderer);
        glView.setRenderMode(GLSurfaceView.RENDERMODE_CONTINUOUSLY);

        FrameLayout root = new FrameLayout(this);
        root.addView(glView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));

        // ---- topo: titulo, placar e status ----
        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.VERTICAL);
        top.setPadding(24, 24, 24, 12);
        top.setBackgroundColor(Color.argb(140, 0, 0, 0));
        TextView title = new TextView(this);
        title.setText("Jogo da Velha 3D  •  Java");
        title.setTextColor(Color.WHITE);
        title.setTextSize(20);
        title.setGravity(Gravity.CENTER);
        top.addView(title);
        scoreView = new TextView(this);
        scoreView.setTextColor(Color.WHITE);
        scoreView.setTextSize(16);
        scoreView.setGravity(Gravity.CENTER);
        top.addView(scoreView);
        statusView = new TextView(this);
        statusView.setTextColor(Color.WHITE);
        statusView.setTextSize(15);
        statusView.setGravity(Gravity.CENTER);
        top.addView(statusView);
        FrameLayout.LayoutParams topParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        topParams.gravity = Gravity.TOP;
        root.addView(top, topParams);

        // ---- base: botoes de modo, acoes e painel LAN ----
        LinearLayout bottom = new LinearLayout(this);
        bottom.setOrientation(LinearLayout.VERTICAL);
        bottom.setPadding(16, 8, 16, 16);
        bottom.setBackgroundColor(Color.argb(140, 0, 0, 0));

        LinearLayout modeRow = new LinearLayout(this);
        modeRow.setOrientation(LinearLayout.HORIZONTAL);
        addModeButton(modeRow, "IA Facil", MODE_IA_FACIL);
        addModeButton(modeRow, "IA Medio", MODE_IA_MEDIO);
        addModeButton(modeRow, "2 Jogadores", MODE_DOIS);
        addModeButton(modeRow, "LAN", MODE_LAN);
        bottom.addView(modeRow);

        LinearLayout actionRow = new LinearLayout(this);
        actionRow.setOrientation(LinearLayout.HORIZONTAL);
        Button newRoundBtn = makeButton("Nova Rodada", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (mode == MODE_LAN) {
                    lan.sendRestart();
                }
                newRound();
                statusView.setText("Nova rodada! Vez do X.");
            }
        });
        actionRow.addView(newRoundBtn, rowParams());
        Button clearBtn = makeButton("Zerar Placar", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                scoreX = 0;
                scoreO = 0;
                scoreDraw = 0;
                refreshUi();
            }
        });
        actionRow.addView(clearBtn, rowParams());
        bottom.addView(actionRow);

        // Painel LAN (oculto ate escolher o modo LAN).
        lanPanel = new LinearLayout(this);
        lanPanel.setOrientation(LinearLayout.VERTICAL);
        lanPanel.setVisibility(View.GONE);
        lanIpView = new TextView(this);
        lanIpView.setTextColor(Color.WHITE);
        lanIpView.setTextSize(14);
        lanIpView.setText("Seu IP: " + LanManager.localIp());
        lanPanel.addView(lanIpView);
        LinearLayout lanRow = new LinearLayout(this);
        lanRow.setOrientation(LinearLayout.HORIZONTAL);
        lanIpInput = new EditText(this);
        lanIpInput.setHint("IP do host (ex: 192.168.0.10)");
        lanIpInput.setTextColor(Color.WHITE);
        lanIpInput.setHintTextColor(Color.LTGRAY);
        lanIpInput.setTextSize(14);
        lanRow.addView(lanIpInput, rowParams());
        Button joinBtn = makeButton("Entrar por IP", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                String ip = lanIpInput.getText().toString().trim();
                if (ip.isEmpty()) {
                    Toast.makeText(MainActivity.this,
                            "Digite o IP do host.", Toast.LENGTH_SHORT).show();
                    return;
                }
                mode = MODE_LAN;
                lanStatusView.setText("Conectando em " + ip + "...");
                lan.connectTo(ip);
            }
        });
        lanRow.addView(joinBtn, rowParams());
        lanPanel.addView(lanRow);
        LinearLayout lanRow2 = new LinearLayout(this);
        lanRow2.setOrientation(LinearLayout.HORIZONTAL);
        Button hostBtn = makeButton("Criar Sala", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                mode = MODE_LAN;
                myLanPlayer = TicTacToeLogic.X;
                lanIpView.setText("Seu IP: " + LanManager.localIp()
                        + "  •  porta 7777");
                lanStatusView.setText("Sala criada. Aguardando oponente...");
                statusView.setText("Sala criada. Voce e o X.");
                lan.startHost();
            }
        });
        lanRow2.addView(hostBtn, rowParams());
        Button discoverBtn = makeButton("Procurar Salas", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                lanStatusView.setText("Procurando salas na rede (3 s)...");
                lan.discoverOnce();
            }
        });
        lanRow2.addView(discoverBtn, rowParams());
        Button leaveBtn = makeButton("Sair da Sala", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                lan.stop();
                mode = MODE_IA_MEDIO;
                lanStatusView.setText("Sala encerrada.");
                newRound();
                updateModeButtons();
            }
        });
        lanRow2.addView(leaveBtn, rowParams());
        lanPanel.addView(lanRow2);
        lanStatusView = new TextView(this);
        lanStatusView.setTextColor(Color.WHITE);
        lanStatusView.setTextSize(13);
        lanPanel.addView(lanStatusView);
        bottom.addView(lanPanel);

        FrameLayout.LayoutParams bottomParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        bottomParams.gravity = Gravity.BOTTOM;
        root.addView(bottom, bottomParams);

        setContentView(root);

        glView.setOnTouchListener(new View.OnTouchListener() {
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                if (event.getAction() == MotionEvent.ACTION_DOWN) {
                    int cell = renderer.pickCell(event.getX(), event.getY());
                    if (cell >= 0) {
                        onCellTapped(cell);
                    }
                    return true;
                }
                return false;
            }
        });

        refreshUi();
        statusView.setText("Sua vez (X). Toque em uma casa do tabuleiro.");
    }

    private void addModeButton(LinearLayout row, String label, final int m) {
        Button b = makeButton(label, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (m == MODE_LAN) {
                    mode = MODE_LAN;
                    lanPanel.setVisibility(View.VISIBLE);
                    lanIpView.setText("Seu IP: " + LanManager.localIp());
                    statusView.setText("Modo LAN: crie uma sala ou entre pelo IP.");
                } else {
                    mode = m;
                    lanPanel.setVisibility(View.GONE);
                    if (lan.isRunning()) {
                        lan.stop();
                    }
                    newRound();
                    statusView.setText(m == MODE_DOIS
                            ? "2 jogadores. Vez do X."
                            : "Voce e o X. Sua vez.");
                }
                updateModeButtons();
            }
        });
        b.setTag(Integer.valueOf(m));
        row.addView(b, rowParams());
    }

    private void updateModeButtons() {
        // Sem estado visual por botao (botoes simples); o modo atual aparece no status.
    }

    private Button makeButton(String label, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(label);
        b.setTextSize(13);
        b.setOnClickListener(l);
        return b;
    }

    private LinearLayout.LayoutParams rowParams() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        p.setMargins(4, 4, 4, 4);
        return p;
    }

    private int logicTurn() {
        return turn;
    }

    private void onCellTapped(int cell) {
        if (logic.isGameOver()) {
            return;
        }
        if (!logic.isEmpty(cell)) {
            return;
        }
        if (mode == MODE_LAN && turn != myLanPlayer) {
            Toast.makeText(this, "Aguarde a vez do oponente.", Toast.LENGTH_SHORT).show();
            return;
        }
        if ((mode == MODE_IA_FACIL || mode == MODE_IA_MEDIO) && turn == TicTacToeLogic.O) {
            return; // vez da IA
        }
        logic.place(cell, turn);
        if (mode == MODE_LAN) {
            lan.sendMove(cell / 3, cell % 3);
        }
        afterMove();
        maybeAiMove();
    }

    private void maybeAiMove() {
        if (logic.isGameOver()) {
            return;
        }
        if (mode != MODE_IA_FACIL && mode != MODE_IA_MEDIO) {
            return;
        }
        if (turn != TicTacToeLogic.O || aiThinking) {
            return;
        }
        aiThinking = true;
        statusView.setText("IA pensando...");
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                aiThinking = false;
                if (logic.isGameOver()) {
                    return;
                }
                int cell = mode == MODE_IA_FACIL
                        ? logic.aiMoveEasy()
                        : logic.aiMoveMedium(TicTacToeLogic.O);
                if (cell >= 0) {
                    logic.place(cell, TicTacToeLogic.O);
                    afterMove();
                }
            }
        }, 600);
    }

    private void afterMove() {
        int winner = logic.winner();
        if (winner == TicTacToeLogic.X) {
            scoreX++;
            statusView.setText("X venceu! Toque em Nova Rodada.");
        } else if (winner == TicTacToeLogic.O) {
            scoreO++;
            statusView.setText("O venceu! Toque em Nova Rodada.");
        } else if (logic.isDraw()) {
            scoreDraw++;
            statusView.setText("Empate! Toque em Nova Rodada.");
        } else {
            turn = TicTacToeLogic.other(turn);
            if (mode == MODE_LAN) {
                statusView.setText(turn == myLanPlayer
                        ? "Sua vez (" + piece(turn) + ")."
                        : "Vez do oponente (" + piece(turn) + ").");
            } else if (mode == MODE_DOIS) {
                statusView.setText("Vez do " + piece(turn) + ".");
            } else {
                statusView.setText(turn == TicTacToeLogic.X
                        ? "Sua vez (X)." : "Vez da IA (O).");
            }
        }
        refreshUi();
    }

    private String piece(int p) {
        return p == TicTacToeLogic.X ? "X" : "O";
    }

    private void newRound() {
        logic.reset();
        turn = TicTacToeLogic.X;
        aiThinking = false;
        refreshUi();
    }

    private void refreshUi() {
        scoreView.setText("X: " + scoreX + "    •    O: " + scoreO
                + "    •    Empates: " + scoreDraw);
        if (renderer != null) {
            renderer.setBoard(logic.getBoard(), logic.winningLine());
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        glView.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        glView.onResume();
    }

    @Override
    protected void onDestroy() {
        lan.stop();
        super.onDestroy();
    }
}
