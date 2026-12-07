package com.rtzd.jogodavelha.java;

import android.app.Activity;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.opengl.GLSurfaceView;
import android.os.Bundle;
import android.os.Handler;
import android.util.TypedValue;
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

import java.util.ArrayList;
import java.util.List;

/**
 * Jogo da Velha em Java puro para Android / Meta Quest 3.
 *
 * Tabuleiro 3D em OpenGL ES (BoardRenderer) + HUD nativa Android em pt-BR,
 * visual "dark glass": paineis azul-marinho com cantos arredondados, placar
 * em chips (X ciano, empates cinza, O ambar), status em pill colorida e
 * botoes de modo em controle segmentado com estado selecionado.
 * Modos: vs IA (facil/medio), 2 jogadores no mesmo aparelho e multiplayer
 * LAN (um aparelho cria a sala, outro entra pelo mesmo Wi-Fi).
 */
public class MainActivity extends Activity {

    private static final int MODE_IA_FACIL = 0;
    private static final int MODE_IA_MEDIO = 1;
    private static final int MODE_DOIS = 2;
    private static final int MODE_LAN = 3;

    // Estados do pill de status.
    private static final int STATUS_TURN_X = 0;
    private static final int STATUS_TURN_O = 1;
    private static final int STATUS_AI = 2;
    private static final int STATUS_WIN = 3;
    private static final int STATUS_DRAW = 4;
    private static final int STATUS_INFO = 5;

    // ---- Paleta (dark glass) ----
    private static final int PANEL_BG = 0xE60F1B2E;      // azul-marinho profundo, semi-opaco
    private static final int PANEL_BORDER = 0xFF2E4360;
    private static final int CARD_BG = 0xFF16273F;       // cartao interno (LAN)
    private static final int FIELD_BG = 0xFF0B1526;      // campo de texto
    private static final int SEG_BG = 0xFF0B1526;        // fundo do controle segmentado
    private static final int CYAN = 0xFF22D3EE;          // X
    private static final int CYAN_DARK = 0xFF0891B2;     // X (fundo de botao/pill)
    private static final int AMBER = 0xFFF59E0B;         // O
    private static final int AMBER_DARK = 0xFFD97706;    // O (fundo de botao/pill)
    private static final int GREEN = 0xFF22C55E;         // vitoria
    private static final int GREEN_DARK = 0xFF16A34A;
    private static final int GREY = 0xFF94A3B8;          // empates
    private static final int GREY_DARK = 0xFF64748B;
    private static final int SLATE = 0xFF334155;         // info
    private static final int TEXT_PRIMARY = 0xFFFFFFFF;
    private static final int TEXT_MUTED = 0xFFB8C4D6;
    private static final int TEXT_HINT = 0xFF7C8AA0;
    private static final int TEXT_DARK = 0xFF0B1526;
    private static final int DANGER = 0xFFF87171;

    private GLSurfaceView glView;
    private BoardRenderer renderer;
    private TextView scoreXNum;
    private TextView scoreONum;
    private TextView scoreDrawNum;
    private TextView statusView;
    private TextView lanIpView;
    private TextView lanStatusView;
    private EditText lanIpInput;
    private LinearLayout lanPanel;
    private final List<Button> modeButtons = new ArrayList<Button>();
    private final List<Button> actionButtons = new ArrayList<Button>();
    private final List<Button> lanButtons = new ArrayList<Button>();
    private final List<TextView> scoreLabels = new ArrayList<TextView>();
    private final List<LinearLayout> scoreChips = new ArrayList<LinearLayout>();
    private LinearLayout topPanel;
    private LinearLayout bottomPanel;
    private LinearLayout scoreRowView;
    private LinearLayout statusWrapView;
    private LinearLayout modeRowView;
    private LinearLayout actionRowView;
    private LinearLayout lanRowView;
    private LinearLayout lanRow2View;
    private TextView titleView;
    private TextView subtitleView;
    private TextView lanTitleView;
    private String lastStatusText = "";
    private int lastStatusState = STATUS_INFO;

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
                    setStatus(isHost
                            ? "Conectado! Você é o X — sua vez."
                            : "Conectado! Você é o O — aguarde o X.",
                            isHost ? STATUS_TURN_X : STATUS_TURN_O);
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
                        setStatus("Oponente saiu. Modo vs IA médio.", STATUS_INFO);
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
                    setStatus("Nova rodada! Vez do X.", STATUS_TURN_X);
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

        // ---- topo: titulo, placar em chips e pill de status ----
        topPanel = new LinearLayout(this);
        topPanel.setOrientation(LinearLayout.VERTICAL);
        topPanel.setPadding(dp(20), dp(14), dp(20), dp(14));
        topPanel.setBackground(panelBg(new float[]{0, 0, 0, 0, dp(20), dp(20), dp(20), dp(20)}));

        titleView = new TextView(this);
        titleView.setText("Jogo da Velha 3D");
        titleView.setTextColor(TEXT_PRIMARY);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24);
        titleView.setTypeface(Typeface.DEFAULT_BOLD);
        titleView.setGravity(Gravity.CENTER);
        topPanel.addView(titleView);

        subtitleView = new TextView(this);
        subtitleView.setText("JAVA PURO  •  ANDROID / QUEST 3");
        subtitleView.setTextColor(TEXT_MUTED);
        subtitleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        subtitleView.setTypeface(Typeface.DEFAULT_BOLD);
        subtitleView.setGravity(Gravity.CENTER);
        subtitleView.setPadding(0, dp(2), 0, dp(10));
        topPanel.addView(subtitleView);

        // Placar: tres chips — X (ciano), Empates (cinza), O (ambar).
        scoreRowView = new LinearLayout(this);
        scoreRowView.setOrientation(LinearLayout.HORIZONTAL);
        scoreXNum = addScoreChip(scoreRowView, "X", CYAN);
        scoreDrawNum = addScoreChip(scoreRowView, "EMPATES", GREY);
        scoreONum = addScoreChip(scoreRowView, "O", AMBER);
        topPanel.addView(scoreRowView);

        // Pill de status, centralizada.
        statusWrapView = new LinearLayout(this);
        statusWrapView.setOrientation(LinearLayout.HORIZONTAL);
        statusWrapView.setGravity(Gravity.CENTER_HORIZONTAL);
        statusWrapView.setPadding(0, dp(10), 0, dp(2));
        statusView = new TextView(this);
        statusView.setTextColor(TEXT_PRIMARY);
        statusView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        statusView.setTypeface(Typeface.DEFAULT_BOLD);
        statusView.setGravity(Gravity.CENTER);
        statusView.setPadding(dp(16), dp(8), dp(16), dp(8));
        statusWrapView.addView(statusView);
        topPanel.addView(statusWrapView);

        FrameLayout.LayoutParams topParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        topParams.gravity = Gravity.TOP;
        root.addView(topPanel, topParams);

        // ---- base: modos (segmentado), acoes e painel LAN ----
        bottomPanel = new LinearLayout(this);
        bottomPanel.setOrientation(LinearLayout.VERTICAL);
        bottomPanel.setPadding(dp(16), dp(12), dp(16), dp(16));
        bottomPanel.setBackground(panelBg(new float[]{dp(20), dp(20), dp(20), dp(20), 0, 0, 0, 0}));

        // Controle segmentado de modos.
        modeRowView = new LinearLayout(this);
        modeRowView.setOrientation(LinearLayout.HORIZONTAL);
        modeRowView.setBackground(roundedBg(SEG_BG, 0, 0, 12));
        modeRowView.setPadding(dp(4), dp(4), dp(4), dp(4));
        addModeButton(modeRowView, "IA Fácil", MODE_IA_FACIL);
        addModeButton(modeRowView, "IA Médio", MODE_IA_MEDIO);
        addModeButton(modeRowView, "2 Jogadores", MODE_DOIS);
        addModeButton(modeRowView, "LAN", MODE_LAN);
        bottomPanel.addView(modeRowView);

        actionRowView = new LinearLayout(this);
        actionRowView.setOrientation(LinearLayout.HORIZONTAL);
        actionRowView.setPadding(0, dp(10), 0, 0);
        Button newRoundBtn = makeButton("Nova Rodada", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (mode == MODE_LAN) {
                    lan.sendRestart();
                }
                newRound();
                setStatus("Nova rodada! Vez do X.", STATUS_TURN_X);
            }
        });
        stylePrimaryButton(newRoundBtn);
        actionButtons.add(newRoundBtn);
        actionRowView.addView(newRoundBtn, rowParams());
        Button clearBtn = makeButton("Zerar Placar", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                scoreX = 0;
                scoreO = 0;
                scoreDraw = 0;
                refreshUi();
            }
        });
        styleSecondaryButton(clearBtn);
        actionButtons.add(clearBtn);
        actionRowView.addView(clearBtn, rowParams());
        bottomPanel.addView(actionRowView);

        // Painel LAN (oculto ate escolher o modo LAN) — cartao proprio.
        lanPanel = new LinearLayout(this);
        lanPanel.setOrientation(LinearLayout.VERTICAL);
        lanPanel.setVisibility(View.GONE);
        lanPanel.setBackground(roundedBg(CARD_BG, PANEL_BORDER, 1, 14));
        lanPanel.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams lanParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        lanParams.setMargins(0, dp(12), 0, 0);
        lanPanel.setLayoutParams(lanParams);

        lanTitleView = new TextView(this);
        lanTitleView.setText("MULTIPLAYER LAN — MESMA REDE WI-FI");
        lanTitleView.setTextColor(TEXT_MUTED);
        lanTitleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        lanTitleView.setTypeface(Typeface.DEFAULT_BOLD);
        lanPanel.addView(lanTitleView);

        lanIpView = new TextView(this);
        lanIpView.setTextColor(TEXT_PRIMARY);
        lanIpView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        lanIpView.setTypeface(Typeface.MONOSPACE);
        lanIpView.setPadding(0, dp(6), 0, dp(8));
        lanIpView.setText("Seu IP: " + LanManager.localIp());
        lanPanel.addView(lanIpView);

        lanRowView = new LinearLayout(this);
        lanRowView.setOrientation(LinearLayout.HORIZONTAL);
        lanIpInput = new EditText(this);
        lanIpInput.setHint("IP do host (ex: 192.168.0.10)");
        lanIpInput.setTextColor(TEXT_PRIMARY);
        lanIpInput.setHintTextColor(TEXT_HINT);
        lanIpInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        lanIpInput.setTypeface(Typeface.MONOSPACE);
        lanIpInput.setBackground(roundedBg(FIELD_BG, PANEL_BORDER, 1, 10));
        lanIpInput.setPadding(dp(12), dp(10), dp(12), dp(10));
        lanIpInput.setMinHeight(dp(48));
        lanRowView.addView(lanIpInput, rowParams());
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
        stylePrimaryButton(joinBtn);
        lanButtons.add(joinBtn);
        lanRowView.addView(joinBtn, rowParams());
        lanPanel.addView(lanRowView);

        lanRow2View = new LinearLayout(this);
        lanRow2View.setOrientation(LinearLayout.HORIZONTAL);
        lanRow2View.setPadding(0, dp(8), 0, 0);
        Button hostBtn = makeButton("Criar Sala", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                mode = MODE_LAN;
                myLanPlayer = TicTacToeLogic.X;
                lanIpView.setText("Seu IP: " + LanManager.localIp()
                        + "  •  porta 7777");
                lanStatusView.setText("Sala criada. Aguardando oponente...");
                setStatus("Sala criada. Você é o X.", STATUS_INFO);
                lan.startHost();
            }
        });
        stylePrimaryButton(hostBtn);
        lanButtons.add(hostBtn);
        lanRow2View.addView(hostBtn, rowParams());
        Button discoverBtn = makeButton("Procurar Salas", new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                lanStatusView.setText("Procurando salas na rede (3 s)...");
                lan.discoverOnce();
            }
        });
        styleSecondaryButton(discoverBtn);
        lanButtons.add(discoverBtn);
        lanRow2View.addView(discoverBtn, rowParams());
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
        styleDangerButton(leaveBtn);
        lanButtons.add(leaveBtn);
        lanRow2View.addView(leaveBtn, rowParams());
        lanPanel.addView(lanRow2View);

        lanStatusView = new TextView(this);
        lanStatusView.setTextColor(TEXT_MUTED);
        lanStatusView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        lanStatusView.setPadding(0, dp(8), 0, 0);
        lanPanel.addView(lanStatusView);
        bottomPanel.addView(lanPanel);

        FrameLayout.LayoutParams bottomParams = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        bottomParams.gravity = Gravity.BOTTOM;
        root.addView(bottomPanel, bottomParams);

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

        updateModeButtons();
        refreshUi();
        setStatus("Sua vez (X). Toque em uma casa do tabuleiro.", STATUS_TURN_X);
        applyOrientationLayout();
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        // A activity declara configChanges="orientation|screenSize", entao
        // o onCreate nao roda de novo na rotacao: reaplica o layout aqui.
        applyOrientationLayout();
    }

    private boolean isLandscape() {
        return getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_LANDSCAPE;
    }

    /**
     * HUD responsiva: em paisagem o celular tem pouca altura, entao o topo
     * e a base sao drasticamente compactados (sem subtitulo, numeros e
     * botoes menores) para o tabuleiro 3D caber na faixa livre do meio.
     * Em retrato, volta o layout original da v1.1. Chamado no onCreate e
     * a cada rotacao (onConfigurationChanged).
     */
    private void applyOrientationLayout() {
        boolean land = isLandscape();

        // ---- topo ----
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, land ? 16 : 24);
        subtitleView.setVisibility(land ? View.GONE : View.VISIBLE);
        topPanel.setPadding(dp(16), dp(land ? 6 : 14), dp(16), dp(land ? 6 : 14));
        for (LinearLayout chip : scoreChips) {
            // Paisagem: rotulo e numero lado a lado (chip baixo); retrato: empilhados.
            chip.setOrientation(land ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
            chip.setPadding(dp(6), dp(land ? 2 : 6), dp(6), dp(land ? 2 : 6));
        }
        for (TextView lbl : scoreLabels) {
            lbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, land ? 9 : 11);
            lbl.setPadding(0, 0, dp(land ? 6 : 0), 0);
        }
        scoreXNum.setTextSize(TypedValue.COMPLEX_UNIT_SP, land ? 15 : 22);
        scoreONum.setTextSize(TypedValue.COMPLEX_UNIT_SP, land ? 15 : 22);
        scoreDrawNum.setTextSize(TypedValue.COMPLEX_UNIT_SP, land ? 15 : 22);
        statusWrapView.setPadding(0, dp(land ? 4 : 10), 0, dp(land ? 1 : 2));
        statusView.setTextSize(TypedValue.COMPLEX_UNIT_SP, land ? 12 : 14);
        statusView.setPadding(dp(land ? 10 : 16), dp(land ? 4 : 8),
                dp(land ? 10 : 16), dp(land ? 4 : 8));

        // ---- base ----
        bottomPanel.setPadding(dp(12), dp(land ? 6 : 12), dp(12), dp(land ? 8 : 16));
        modeRowView.setPadding(dp(3), dp(3), dp(3), dp(3));
        actionRowView.setPadding(0, dp(land ? 4 : 10), 0, 0);
        int btnH = dp(land ? 36 : 48);
        int btnPadV = dp(land ? 2 : 8);
        for (Button b : modeButtons) {
            b.setMinHeight(btnH);
            b.setTextSize(TypedValue.COMPLEX_UNIT_SP, land ? 12 : 13);
            b.setPadding(dp(6), btnPadV, dp(6), btnPadV);
        }
        for (Button b : actionButtons) {
            b.setMinHeight(btnH);
            b.setTextSize(TypedValue.COMPLEX_UNIT_SP, land ? 12 : 13);
            b.setPadding(dp(10), btnPadV, dp(10), btnPadV);
        }
        for (Button b : lanButtons) {
            b.setMinHeight(btnH);
            b.setTextSize(TypedValue.COMPLEX_UNIT_SP, land ? 12 : 13);
            b.setPadding(dp(8), btnPadV, dp(8), btnPadV);
        }

        // ---- painel LAN compacto em paisagem ----
        lanPanel.setPadding(dp(land ? 10 : 14), dp(land ? 6 : 12),
                dp(land ? 10 : 14), dp(land ? 6 : 12));
        lanTitleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, land ? 10 : 11);
        lanIpView.setTextSize(TypedValue.COMPLEX_UNIT_SP, land ? 12 : 14);
        lanIpView.setPadding(0, dp(land ? 2 : 6), 0, dp(land ? 4 : 8));
        lanIpInput.setMinHeight(dp(land ? 36 : 48));
        lanIpInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, land ? 12 : 14);
        lanIpInput.setPadding(dp(10), dp(land ? 6 : 10), dp(10), dp(land ? 6 : 10));
        lanStatusView.setTextSize(TypedValue.COMPLEX_UNIT_SP, land ? 11 : 13);
        lanRow2View.setPadding(0, dp(land ? 4 : 8), 0, 0);

        // Reaplica o status com o texto curto/longo da orientacao atual.
        setStatus(lastStatusText, lastStatusState);
    }

    /** Versao curta do status para a pill em paisagem (menos texto). */
    private String shortStatus(String text) {
        if (text == null) {
            return "";
        }
        if (text.startsWith("Sua vez (X). Toque")) {
            return "Sua vez (X)";
        }
        if (text.startsWith("X venceu")) {
            return "X venceu!";
        }
        if (text.startsWith("O venceu")) {
            return "O venceu!";
        }
        if (text.startsWith("Empate")) {
            return "Empate!";
        }
        if (text.startsWith("Nova rodada")) {
            return "Nova rodada!";
        }
        if (text.startsWith("Modo LAN")) {
            return "Modo LAN";
        }
        if (text.startsWith("Oponente saiu")) {
            return "Oponente saiu.";
        }
        if (text.startsWith("Sala criada")) {
            return "Sala criada.";
        }
        if (text.startsWith("Conectado! Você é o X")) {
            return "Conectado! Você é o X.";
        }
        if (text.startsWith("Conectado! Você é o O")) {
            return "Conectado! Você é o O.";
        }
        return text;
    }

    // ---------- HUD: construcao ----------

    /** Um chip do placar: rotulo pequeno + numero grande na cor da peca. */
    private TextView addScoreChip(LinearLayout row, String label, int accent) {
        LinearLayout chip = new LinearLayout(this);
        chip.setOrientation(LinearLayout.VERTICAL);
        chip.setGravity(Gravity.CENTER);
        chip.setBackground(roundedBg(FIELD_BG, accent, 1, 12));
        chip.setPadding(dp(8), dp(6), dp(8), dp(6));
        LinearLayout.LayoutParams chipParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        chipParams.setMargins(dp(4), 0, dp(4), 0);
        chip.setLayoutParams(chipParams);

        TextView lbl = new TextView(this);
        lbl.setText(label);
        lbl.setTextColor(accent);
        lbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        lbl.setTypeface(Typeface.DEFAULT_BOLD);
        lbl.setGravity(Gravity.CENTER);
        chip.addView(lbl);
        scoreLabels.add(lbl);

        TextView num = new TextView(this);
        num.setText("0");
        num.setTextColor(TEXT_PRIMARY);
        num.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        num.setTypeface(Typeface.DEFAULT_BOLD);
        num.setGravity(Gravity.CENTER);
        chip.addView(num);

        scoreChips.add(chip);
        row.addView(chip);
        return num;
    }

    private void addModeButton(LinearLayout row, String label, final int m) {
        Button b = makeButton(label, new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (m == MODE_LAN) {
                    mode = MODE_LAN;
                    lanPanel.setVisibility(View.VISIBLE);
                    lanIpView.setText("Seu IP: " + LanManager.localIp());
                    setStatus("Modo LAN: crie uma sala ou entre pelo IP.", STATUS_INFO);
                } else {
                    mode = m;
                    lanPanel.setVisibility(View.GONE);
                    if (lan.isRunning()) {
                        lan.stop();
                    }
                    newRound();
                    setStatus(m == MODE_DOIS
                            ? "2 jogadores. Vez do X."
                            : "Você é o X. Sua vez.", STATUS_TURN_X);
                }
                updateModeButtons();
            }
        });
        b.setTag(Integer.valueOf(m));
        modeButtons.add(b);
        row.addView(b, rowParams());
    }

    /** Reestiliza os botoes de modo: o selecionado fica preenchido em ciano. */
    private void updateModeButtons() {
        for (Button b : modeButtons) {
            Object tag = b.getTag();
            boolean selected = tag instanceof Integer
                    && ((Integer) tag).intValue() == mode;
            styleModeButton(b, selected);
        }
    }

    /** Pill de status: texto + cor de fundo conforme o estado do jogo. */
    private void setStatus(String text, int state) {
        lastStatusText = text;
        lastStatusState = state;
        String shown = isLandscape() ? shortStatus(text) : text;
        int bg;
        switch (state) {
            case STATUS_TURN_X:
                bg = CYAN_DARK;
                break;
            case STATUS_TURN_O:
                bg = AMBER_DARK;
                break;
            case STATUS_AI:
                bg = AMBER_DARK;
                break;
            case STATUS_WIN:
                bg = GREEN_DARK;
                break;
            case STATUS_DRAW:
                bg = GREY_DARK;
                break;
            default:
                bg = SLATE;
                break;
        }
        statusView.setText(shown);
        statusView.setBackground(pillBg(bg));
    }

    // ---------- HUD: estilos ----------

    private Button makeButton(String label, View.OnClickListener l) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        b.setTypeface(Typeface.DEFAULT_BOLD);
        b.setMinHeight(dp(48));
        b.setPadding(dp(10), dp(8), dp(10), dp(8));
        b.setOnClickListener(l);
        return b;
    }

    private void styleModeButton(Button b, boolean selected) {
        if (selected) {
            b.setBackground(roundedBg(CYAN_DARK, 0, 0, 8));
            b.setTextColor(TEXT_PRIMARY);
        } else {
            b.setBackground(roundedBg(0x00000000, 0, 0, 8));
            b.setTextColor(TEXT_MUTED);
        }
    }

    private void stylePrimaryButton(Button b) {
        b.setBackground(roundedBg(CYAN_DARK, 0, 0, 12));
        b.setTextColor(TEXT_PRIMARY);
    }

    private void styleSecondaryButton(Button b) {
        b.setBackground(roundedBg(0x00000000, GREY_DARK, 1, 12));
        b.setTextColor(TEXT_PRIMARY);
    }

    private void styleDangerButton(Button b) {
        b.setBackground(roundedBg(0x00000000, DANGER, 1, 12));
        b.setTextColor(DANGER);
    }

    /** Fundo de painel: cor solida + borda + cantos arredondados (raios por canto). */
    private GradientDrawable panelBg(float[] cornerRadii) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(PANEL_BG);
        d.setStroke(dp(1), PANEL_BORDER);
        d.setCornerRadii(cornerRadii);
        return d;
    }

    /** Fundo arredondado generico: preenchimento + borda opcional. */
    private GradientDrawable roundedBg(int fill, int strokeColor, int strokeDp, float radiusDp) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        if (strokeDp > 0) {
            d.setStroke(dp(strokeDp), strokeColor);
        }
        d.setCornerRadius(dp(radiusDp));
        return d;
    }

    /** Fundo de pill (cantos totalmente redondos). */
    private GradientDrawable pillBg(int fill) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(fill);
        d.setCornerRadius(dp(24));
        return d;
    }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private LinearLayout.LayoutParams rowParams() {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        p.setMargins(dp(4), dp(4), dp(4), dp(4));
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
        setStatus("IA pensando...", STATUS_AI);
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
            setStatus("X venceu! Toque em Nova Rodada.", STATUS_WIN);
        } else if (winner == TicTacToeLogic.O) {
            scoreO++;
            setStatus("O venceu! Toque em Nova Rodada.", STATUS_WIN);
        } else if (logic.isDraw()) {
            scoreDraw++;
            setStatus("Empate! Toque em Nova Rodada.", STATUS_DRAW);
        } else {
            turn = TicTacToeLogic.other(turn);
            if (mode == MODE_LAN) {
                boolean mine = turn == myLanPlayer;
                setStatus(mine
                        ? "Sua vez (" + piece(turn) + ")."
                        : "Vez do oponente (" + piece(turn) + ").",
                        turn == TicTacToeLogic.X ? STATUS_TURN_X : STATUS_TURN_O);
            } else if (mode == MODE_DOIS) {
                setStatus("Vez do " + piece(turn) + ".",
                        turn == TicTacToeLogic.X ? STATUS_TURN_X : STATUS_TURN_O);
            } else {
                setStatus(turn == TicTacToeLogic.X
                        ? "Sua vez (X)." : "Vez da IA (O).",
                        turn == TicTacToeLogic.X ? STATUS_TURN_X : STATUS_AI);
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
        scoreXNum.setText(String.valueOf(scoreX));
        scoreONum.setText(String.valueOf(scoreO));
        scoreDrawNum.setText(String.valueOf(scoreDraw));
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
