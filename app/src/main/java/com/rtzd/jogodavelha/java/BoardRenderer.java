package com.rtzd.jogodavelha.java;

import android.opengl.GLES20;
import android.opengl.GLSurfaceView;
import android.opengl.Matrix;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;

import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.opengles.GL10;

/**
 * Tabuleiro 3D em OpenGL ES 2.0, Java puro, sem bibliotecas externas.
 *
 * O tabuleiro flutua na frente da camera, levemente inclinado, com as pecas
 * X e O como formas 3D (X = duas barras cruzadas, O = anel). O toque na tela
 * (ou o raio do controle do Quest, que chega como toque) e convertido em
 * celula por ray picking contra o plano do tabuleiro.
 *
 * Escopo honesto: isto NAO e VR estereoscopico com controles rastreados
 * (isso exigiria OpenXR / Meta SDK nativo). E um tabuleiro 3D renderizado
 * em uma superficie Android, jogavel por toque / raio do controle no Quest
 * como painel, e no celular Android normal. Veja o README.
 */
public class BoardRenderer implements GLSurfaceView.Renderer {

    private static final String VERTEX_SHADER =
            "uniform mat4 uMVP;\n" +
            "attribute vec4 aPos;\n" +
            "void main() {\n" +
            "  gl_Position = uMVP * aPos;\n" +
            "}\n";

    private static final String FRAGMENT_SHADER =
            "precision mediump float;\n" +
            "uniform vec4 uColor;\n" +
            "void main() {\n" +
            "  gl_FragColor = uColor;\n" +
            "}\n";

    // Cubo unitario centrado na origem (36 vertices = 12 triangulos).
    private static final float[] CUBE_VERTS = {
            // frente (+z)
            -0.5f, -0.5f, 0.5f, 0.5f, -0.5f, 0.5f, 0.5f, 0.5f, 0.5f,
            -0.5f, -0.5f, 0.5f, 0.5f, 0.5f, 0.5f, -0.5f, 0.5f, 0.5f,
            // tras (-z)
            -0.5f, -0.5f, -0.5f, -0.5f, 0.5f, -0.5f, 0.5f, 0.5f, -0.5f,
            -0.5f, -0.5f, -0.5f, 0.5f, 0.5f, -0.5f, 0.5f, -0.5f, -0.5f,
            // topo (+y)
            -0.5f, 0.5f, -0.5f, -0.5f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f,
            -0.5f, 0.5f, -0.5f, 0.5f, 0.5f, 0.5f, 0.5f, 0.5f, -0.5f,
            // base (-y)
            -0.5f, -0.5f, -0.5f, 0.5f, -0.5f, -0.5f, 0.5f, -0.5f, 0.5f,
            -0.5f, -0.5f, -0.5f, 0.5f, -0.5f, 0.5f, -0.5f, -0.5f, 0.5f,
            // direita (+x)
            0.5f, -0.5f, -0.5f, 0.5f, 0.5f, -0.5f, 0.5f, 0.5f, 0.5f,
            0.5f, -0.5f, -0.5f, 0.5f, 0.5f, 0.5f, 0.5f, -0.5f, 0.5f,
            // esquerda (-x)
            -0.5f, -0.5f, -0.5f, -0.5f, -0.5f, 0.5f, -0.5f, 0.5f, 0.5f,
            -0.5f, -0.5f, -0.5f, -0.5f, 0.5f, 0.5f, -0.5f, 0.5f, -0.5f,
    };

    private static final int RING_SEGMENTS = 48;

    private int program;
    private int uMvpLoc;
    private int uColorLoc;
    private int aPosLoc;
    private FloatBuffer cubeBuffer;
    private FloatBuffer ringBuffer;

    private final float[] viewMatrix = new float[16];
    private final float[] projMatrix = new float[16];
    private final float[] modelMatrix = new float[16];

    // Copias visiveis para o picking (thread da UI). Volatil: escrita na
    // thread GL, lida na thread de toque.
    private volatile float[] viewCopy = new float[16];
    private volatile float[] projCopy = new float[16];
    private volatile float[] modelCopy = new float[16];
    private volatile int viewWidth = 1;
    private volatile int viewHeight = 1;

    // Escala do tabuleiro calculada em onSurfaceChanged: encaixa o
    // tabuleiro na tela (em retrato ele e mais largo que a faixa visivel;
    // em paisagem a HUD ocupa topo e base, entao ele precisa caber na
    // faixa livre do meio). O picking usa a matriz do modelo, entao a
    // escala nao quebra o toque nas celulas.
    private volatile float boardScale = 1.0f;

    private final Object stateLock = new Object();
    private int[] board = new int[9];
    private int[] winLine = null;
    private long startTimeMs;

    public BoardRenderer() {
        startTimeMs = System.currentTimeMillis();
    }

    public void setBoard(int[] board, int[] winLine) {
        synchronized (stateLock) {
            if (board != null && board.length == 9) {
                this.board = board.clone();
            }
            this.winLine = winLine == null ? null : winLine.clone();
        }
    }

    @Override
    public void onSurfaceCreated(GL10 gl, EGLConfig config) {
        GLES20.glClearColor(0.05f, 0.07f, 0.14f, 1.0f);
        GLES20.glEnable(GLES20.GL_DEPTH_TEST);
        GLES20.glEnable(GLES20.GL_BLEND);
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA);

        int vs = compileShader(GLES20.GL_VERTEX_SHADER, VERTEX_SHADER);
        int fs = compileShader(GLES20.GL_FRAGMENT_SHADER, FRAGMENT_SHADER);
        program = GLES20.glCreateProgram();
        GLES20.glAttachShader(program, vs);
        GLES20.glAttachShader(program, fs);
        GLES20.glLinkProgram(program);
        uMvpLoc = GLES20.glGetUniformLocation(program, "uMVP");
        uColorLoc = GLES20.glGetUniformLocation(program, "uColor");
        aPosLoc = GLES20.glGetAttribLocation(program, "aPos");

        cubeBuffer = makeBuffer(CUBE_VERTS);
        ringBuffer = makeRingBuffer(0.38f, 0.26f);
    }

    @Override
    public void onSurfaceChanged(GL10 gl, int width, int height) {
        GLES20.glViewport(0, 0, width, height);
        viewWidth = width;
        viewHeight = height;
        float ratio = (float) width / (float) height;
        Matrix.perspectiveM(projMatrix, 0, 50f, ratio, 0.1f, 50f);
        // Altura visivel aproximada no plano do tabuleiro: ~4,1 unidades
        // (camera a ~4,4 de distancia, FOV vertical de 50 graus). O
        // tabuleiro tem ~3,4 de largura/altura com moldura.
        float fit = Math.min(1.0f, (4.1f * ratio) / 3.6f);
        if (width > height) {
            // Paisagem: a HUD ocupa topo e base; sobra ~60% da altura
            // para o tabuleiro, entao encolhe mais 38%.
            fit *= 0.62f;
        }
        boardScale = fit;
        Matrix.setLookAtM(viewMatrix, 0,
                0f, 0.7f, 4.4f,   // olho
                0f, 0f, 0f,        // alvo
                0f, 1f, 0f);       // cima
    }

    @Override
    public void onDrawFrame(GL10 gl) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT | GLES20.GL_DEPTH_BUFFER_BIT);
        GLES20.glUseProgram(program);

        float t = (System.currentTimeMillis() - startTimeMs) / 1000f;
        float bob = (float) Math.sin(t * 0.8f) * 0.06f;
        float sway = (float) Math.sin(t * 0.5f) * 4f;

        // Modelo: flutua, inclina -18 graus em X e balanca +-4 graus em Y.
        Matrix.setIdentityM(modelMatrix, 0);
        Matrix.translateM(modelMatrix, 0, 0f, bob, 0f);
        Matrix.rotateM(modelMatrix, 0, -18f, 1f, 0f, 0f);
        Matrix.rotateM(modelMatrix, 0, sway, 0f, 1f, 0f);
        Matrix.scaleM(modelMatrix, 0, boardScale, boardScale, boardScale);

        viewCopy = viewMatrix.clone();
        projCopy = projMatrix.clone();
        modelCopy = modelMatrix.clone();

        int[] b;
        int[] win;
        synchronized (stateLock) {
            b = board.clone();
            win = winLine == null ? null : winLine.clone();
        }

        // Base do tabuleiro (placa escura atras das pecas).
        drawBox(0f, 0f, -0.10f, 3.3f, 3.3f, 0.12f, 0.13f, 0.16f, 0.32f, 1f);
        // Moldura.
        drawBox(0f, 1.62f, 0f, 3.34f, 0.08f, 0.10f, 0.25f, 0.45f, 0.85f, 1f);
        drawBox(0f, -1.62f, 0f, 3.34f, 0.08f, 0.10f, 0.25f, 0.45f, 0.85f, 1f);
        drawBox(1.62f, 0f, 0f, 0.08f, 3.34f, 0.10f, 0.25f, 0.45f, 0.85f, 1f);
        drawBox(-1.62f, 0f, 0f, 0.08f, 3.34f, 0.10f, 0.25f, 0.45f, 0.85f, 1f);
        // Linhas da grade.
        drawBox(0.5f, 0f, 0.02f, 0.07f, 3.0f, 0.06f, 0.55f, 0.60f, 0.75f, 1f);
        drawBox(-0.5f, 0f, 0.02f, 0.07f, 3.0f, 0.06f, 0.55f, 0.60f, 0.75f, 1f);
        drawBox(0f, 0.5f, 0.02f, 3.0f, 0.07f, 0.06f, 0.55f, 0.60f, 0.75f, 1f);
        drawBox(0f, -0.5f, 0.02f, 3.0f, 0.07f, 0.06f, 0.55f, 0.60f, 0.75f, 1f);

        // Pecas.
        for (int cell = 0; cell < 9; cell++) {
            if (b[cell] == TicTacToeLogic.EMPTY) {
                continue;
            }
            float cx = cellCenterX(cell);
            float cy = cellCenterY(cell);
            if (b[cell] == TicTacToeLogic.X) {
                drawX(cx, cy);
            } else {
                drawO(cx, cy);
            }
        }

        // Linha da vitoria, com pulso.
        if (win != null) {
            float pulse = 0.75f + 0.25f * (float) Math.sin(t * 5f);
            drawWinLine(win, pulse);
        }
    }

    private void drawX(float cx, float cy) {
        // Duas barras cruzadas, em 3D (caixas rotacionadas em Z) — ciano, como o chip X da HUD.
        drawBoxRotatedZ(cx, cy, 0.12f, 0.78f, 0.17f, 0.17f, 45f, 0.13f, 0.83f, 0.93f, 1f);
        drawBoxRotatedZ(cx, cy, 0.12f, 0.78f, 0.17f, 0.17f, -45f, 0.13f, 0.83f, 0.93f, 1f);
    }

    private void drawO(float cx, float cy) {
        // Anel 3D — ambar, como o chip O da HUD.
        drawRing(cx, cy, 0.12f, 0.96f, 0.62f, 0.04f, 1f);
    }

    private void drawWinLine(int[] win, float alpha) {
        float x1 = cellCenterX(win[0]);
        float y1 = cellCenterY(win[0]);
        float x2 = cellCenterX(win[2]);
        float y2 = cellCenterY(win[2]);
        float cx = (x1 + x2) / 2f;
        float cy = (y1 + y2) / 2f;
        float angle = (float) Math.toDegrees(Math.atan2(y2 - y1, x2 - x1));
        float len = (float) Math.hypot(x2 - x1, y2 - y1) + 0.9f;
        drawBoxRotatedZ(cx, cy, 0.22f, len, 0.14f, 0.10f, angle, 0.20f, 1f, 0.35f, alpha);
    }

    private static float cellCenterX(int cell) {
        return -1f + (cell % 3);
    }

    private static float cellCenterY(int cell) {
        return 1f - (cell / 3);
    }

    // ---------- primitivas ----------

    private void drawBox(float cx, float cy, float cz,
                         float sx, float sy, float sz,
                         float r, float g, float b, float a) {
        float[] m = new float[16];
        Matrix.setIdentityM(m, 0);
        Matrix.translateM(m, 0, cx, cy, cz);
        Matrix.scaleM(m, 0, sx, sy, sz);
        drawWithModel(m, cubeBuffer, 36, r, g, b, a);
    }

    private void drawBoxRotatedZ(float cx, float cy, float cz,
                                  float sx, float sy, float sz, float angleDeg,
                                  float r, float g, float b, float a) {
        float[] m = new float[16];
        Matrix.setIdentityM(m, 0);
        Matrix.translateM(m, 0, cx, cy, cz);
        Matrix.rotateM(m, 0, angleDeg, 0f, 0f, 1f);
        Matrix.scaleM(m, 0, sx, sy, sz);
        drawWithModel(m, cubeBuffer, 36, r, g, b, a);
    }

    private void drawRing(float cx, float cy, float cz,
                          float r, float g, float b, float a) {
        float[] m = new float[16];
        Matrix.setIdentityM(m, 0);
        Matrix.translateM(m, 0, cx, cy, cz);
        drawWithModel(m, ringBuffer, (RING_SEGMENTS + 1) * 2,
                GLES20.GL_TRIANGLE_STRIP, r, g, b, a);
    }

    private void drawWithModel(float[] local, FloatBuffer verts, int count,
                               float r, float g, float b, float a) {
        drawWithModel(local, verts, count, GLES20.GL_TRIANGLES, r, g, b, a);
    }

    private void drawWithModel(float[] local, FloatBuffer verts, int count, int mode,
                               float r, float g, float b, float a) {
        float[] mv = new float[16];
        float[] mvp = new float[16];
        Matrix.multiplyMM(mv, 0, viewMatrix, 0, modelMatrix, 0);
        Matrix.multiplyMM(mv, 0, mv, 0, local, 0);
        Matrix.multiplyMM(mvp, 0, projMatrix, 0, mv, 0);
        GLES20.glUniformMatrix4fv(uMvpLoc, 1, false, mvp, 0);
        GLES20.glUniform4f(uColorLoc, r, g, b, a);
        GLES20.glEnableVertexAttribArray(aPosLoc);
        GLES20.glVertexAttribPointer(aPosLoc, 3, GLES20.GL_FLOAT, false, 0, verts);
        GLES20.glDrawArrays(mode, 0, count);
        GLES20.glDisableVertexAttribArray(aPosLoc);
    }

    // ---------- picking (toque -> celula) ----------

    /**
     * Converte um toque na tela em indice de celula 0..8, ou -1 se fora do tabuleiro.
     * Usa as matrizes do ultimo quadro desenhado.
     */
    public int pickCell(float touchX, float touchY) {
        float[] view = viewCopy;
        float[] proj = projCopy;
        float[] model = modelCopy;
        if (view == null || proj == null || model == null) {
            return -1;
        }
        float ndcX = (touchX / (float) viewWidth) * 2f - 1f;
        float ndcY = 1f - (touchY / (float) viewHeight) * 2f;

        float[] invVP = new float[16];
        float[] vp = new float[16];
        Matrix.multiplyMM(vp, 0, proj, 0, view, 0);
        if (!Matrix.invertM(invVP, 0, vp, 0)) {
            return -1;
        }
        float[] near = unproject(ndcX, ndcY, -1f, invVP);
        float[] far = unproject(ndcX, ndcY, 1f, invVP);
        if (near == null || far == null) {
            return -1;
        }
        // Raio mundo -> espaco local do tabuleiro (inverso do modelo).
        float[] invModel = new float[16];
        if (!Matrix.invertM(invModel, 0, model, 0)) {
            return -1;
        }
        float[] ln = transformPoint(invModel, near);
        float[] lf = transformPoint(invModel, far);
        if (ln == null || lf == null) {
            return -1;
        }
        // Interseccao com o plano z = 0 local.
        float dz = lf[2] - ln[2];
        if (Math.abs(dz) < 1e-6f) {
            return -1;
        }
        float t = -ln[2] / dz;
        if (t < 0f || t > 1f) {
            return -1;
        }
        float x = ln[0] + t * (lf[0] - ln[0]);
        float y = ln[1] + t * (lf[1] - ln[1]);
        if (x < -1.5f || x > 1.5f || y < -1.5f || y > 1.5f) {
            return -1;
        }
        int col = (int) ((x + 1.5f) / 1.0f);
        int row = (int) ((1.5f - y) / 1.0f);
        if (col < 0) col = 0;
        if (col > 2) col = 2;
        if (row < 0) row = 0;
        if (row > 2) row = 2;
        return row * 3 + col;
    }

    private static float[] unproject(float ndcX, float ndcY, float ndcZ, float[] invVP) {
        float[] v = {ndcX, ndcY, ndcZ, 1f};
        float[] out = new float[4];
        Matrix.multiplyMV(out, 0, invVP, 0, v, 0);
        if (Math.abs(out[3]) < 1e-6f) {
            return null;
        }
        return new float[]{out[0] / out[3], out[1] / out[3], out[2] / out[3]};
    }

    private static float[] transformPoint(float[] m, float[] p) {
        float[] v = {p[0], p[1], p[2], 1f};
        float[] out = new float[4];
        Matrix.multiplyMV(out, 0, m, 0, v, 0);
        if (Math.abs(out[3]) < 1e-6f) {
            return null;
        }
        return new float[]{out[0] / out[3], out[1] / out[3], out[2] / out[3]};
    }

    // ---------- util ----------

    private static int compileShader(int type, String src) {
        int shader = GLES20.glCreateShader(type);
        GLES20.glShaderSource(shader, src);
        GLES20.glCompileShader(shader);
        return shader;
    }

    private static FloatBuffer makeBuffer(float[] data) {
        ByteBuffer bb = ByteBuffer.allocateDirect(data.length * 4);
        bb.order(ByteOrder.nativeOrder());
        FloatBuffer fb = bb.asFloatBuffer();
        fb.put(data);
        fb.position(0);
        return fb;
    }

    private static FloatBuffer makeRingBuffer(float rOuter, float rInner) {
        float[] verts = new float[(RING_SEGMENTS + 1) * 2 * 3];
        int idx = 0;
        for (int i = 0; i <= RING_SEGMENTS; i++) {
            double a = 2.0 * Math.PI * i / RING_SEGMENTS;
            float c = (float) Math.cos(a);
            float s = (float) Math.sin(a);
            verts[idx++] = rOuter * c;
            verts[idx++] = rOuter * s;
            verts[idx++] = 0f;
            verts[idx++] = rInner * c;
            verts[idx++] = rInner * s;
            verts[idx++] = 0f;
        }
        return makeBuffer(verts);
    }
}
