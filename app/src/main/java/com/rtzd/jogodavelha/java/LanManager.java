package com.rtzd.jogodavelha.java;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.Enumeration;

/**
 * Multiplayer em rede local (LAN) com sockets Java puros, sem bibliotecas.
 *
 * Protocolo (linhas de texto, porta TCP 7777):
 *   MOVE linha coluna   - jogada na celula (linha 0..2, coluna 0..2)
 *   RESTART             - nova rodada
 *   QUIT                - oponente saiu
 *
 * Descoberta: o host anuncia "JDV-JAVA|<ip>" por broadcast UDP na porta
 * 7778 a cada 1 s. O cliente escuta e recebe o IP do host. Se o roteador
 * bloquear broadcast (AP isolation), entra-se com o IP digitado.
 *
 * O host joga com X e o cliente com O. Quem recebe uma jogada valida a
 * celula e a vez pela logica local (TicTacToeLogic) na Activity.
 */
public class LanManager {

    public static final int GAME_PORT = 7777;
    public static final int DISCOVERY_PORT = 7778;
    public static final String DISCOVERY_PREFIX = "JDV-JAVA|";

    public interface Listener {
        void onConnected(boolean isHost);
        void onDisconnected(String reason);
        void onMoveReceived(int row, int col);
        void onRestartReceived();
        void onHostDiscovered(String ip);
        void onError(String message);
    }

    private final Listener listener;
    private volatile boolean running = false;
    private volatile boolean isHost = false;

    private ServerSocket serverSocket;
    private Socket socket;
    private BufferedWriter out;

    private Thread acceptThread;
    private Thread readThread;
    private Thread broadcastThread;
    private Thread discoveryThread;
    private DatagramSocket discoverySocket;

    public LanManager(Listener listener) {
        this.listener = listener;
    }

    public boolean isRunning() {
        return running;
    }

    public boolean isHost() {
        return isHost;
    }

    /** IP local (IPv4) deste aparelho, ou "" se nao encontrar. */
    public static String localIp() {
        try {
            Enumeration<NetworkInterface> ifs = NetworkInterface.getNetworkInterfaces();
            while (ifs.hasMoreElements()) {
                NetworkInterface ni = ifs.nextElement();
                if (!ni.isUp() || ni.isLoopback()) {
                    continue;
                }
                Enumeration<InetAddress> addrs = ni.getInetAddresses();
                while (addrs.hasMoreElements()) {
                    InetAddress a = addrs.nextElement();
                    if (a instanceof Inet4Address && !a.isLoopbackAddress()) {
                        return a.getHostAddress();
                    }
                }
            }
        } catch (Exception ignored) {
        }
        return "";
    }

    /** Cria a sala: escuta TCP 7777 e anuncia por broadcast UDP 7778. */
    public void startHost() {
        if (running) {
            return;
        }
        running = true;
        isHost = true;
        acceptThread = new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    serverSocket = new ServerSocket(GAME_PORT);
                    Socket s = serverSocket.accept();
                    attachSocket(s);
                    listener.onConnected(true);
                } catch (IOException e) {
                    if (running) {
                        listener.onError("Nao foi possivel criar a sala: " + e.getMessage());
                    }
                    running = false;
                }
            }
        }, "lan-accept");
        acceptThread.start();
        startBroadcast();
    }

    /** Entra na sala do host informado. */
    public void connectTo(final String ip) {
        if (running) {
            return;
        }
        running = true;
        isHost = false;
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    Socket s = new Socket(ip, GAME_PORT);
                    attachSocket(s);
                    listener.onConnected(false);
                } catch (IOException e) {
                    running = false;
                    listener.onError("Nao foi possivel conectar em " + ip + ": " + e.getMessage());
                }
            }
        }, "lan-connect").start();
    }

    /** Escuta anuncios de hosts na rede local por 3 s (uma unica varredura). */
    public void discoverOnce() {
        if (discoveryThread != null && discoveryThread.isAlive()) {
            return;
        }
        discoveryThread = new Thread(new Runnable() {
            @Override
            public void run() {
                DatagramSocket ds = null;
                try {
                    ds = new DatagramSocket(DISCOVERY_PORT);
                    ds.setSoTimeout(3000);
                    byte[] buf = new byte[256];
                    long end = System.currentTimeMillis() + 3000;
                    while (System.currentTimeMillis() < end) {
                        DatagramPacket p = new DatagramPacket(buf, buf.length);
                        try {
                            ds.receive(p);
                        } catch (java.net.SocketTimeoutException e) {
                            break;
                        }
                        String msg = new String(p.getData(), 0, p.getLength(), "UTF-8");
                        if (msg.startsWith(DISCOVERY_PREFIX)) {
                            String ip = msg.substring(DISCOVERY_PREFIX.length()).trim();
                            if (!ip.isEmpty()) {
                                listener.onHostDiscovered(ip);
                            }
                        }
                    }
                } catch (IOException ignored) {
                } finally {
                    if (ds != null) {
                        ds.close();
                    }
                }
            }
        }, "lan-discover");
        discoveryThread.start();
    }

    private void startBroadcast() {
        broadcastThread = new Thread(new Runnable() {
            @Override
            public void run() {
                DatagramSocket ds = null;
                try {
                    ds = new DatagramSocket();
                    ds.setBroadcast(true);
                    String msg = DISCOVERY_PREFIX + localIp();
                    byte[] data = msg.getBytes("UTF-8");
                    DatagramPacket p = new DatagramPacket(data, data.length,
                            InetAddress.getByName("255.255.255.255"), DISCOVERY_PORT);
                    while (running && isHost) {
                        try {
                            ds.send(p);
                        } catch (IOException ignored) {
                        }
                        try {
                            Thread.sleep(1000);
                        } catch (InterruptedException e) {
                            break;
                        }
                    }
                } catch (Exception ignored) {
                } finally {
                    if (ds != null) {
                        ds.close();
                    }
                }
            }
        }, "lan-broadcast");
        broadcastThread.start();
    }

    private void attachSocket(Socket s) throws IOException {
        socket = s;
        out = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), "UTF-8"));
        final BufferedReader in = new BufferedReader(
                new InputStreamReader(socket.getInputStream(), "UTF-8"));
        readThread = new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    String line;
                    while ((line = in.readLine()) != null) {
                        handleLine(line.trim());
                    }
                } catch (IOException ignored) {
                } finally {
                    if (running) {
                        listener.onDisconnected("Conexao encerrada.");
                    }
                }
            }
        }, "lan-read");
        readThread.start();
    }

    private void handleLine(String line) {
        if (line.startsWith("MOVE ")) {
            String[] parts = line.split(" ");
            if (parts.length == 3) {
                try {
                    int row = Integer.parseInt(parts[1]);
                    int col = Integer.parseInt(parts[2]);
                    listener.onMoveReceived(row, col);
                } catch (NumberFormatException ignored) {
                }
            }
        } else if (line.equals("RESTART")) {
            listener.onRestartReceived();
        } else if (line.equals("QUIT")) {
            listener.onDisconnected("Oponente saiu da sala.");
        }
    }

    private synchronized void sendLine(String line) {
        if (out == null) {
            return;
        }
        try {
            out.write(line);
            out.write("\n");
            out.flush();
        } catch (IOException e) {
            listener.onError("Falha ao enviar: " + e.getMessage());
        }
    }

    public void sendMove(int row, int col) {
        sendLine("MOVE " + row + " " + col);
    }

    public void sendRestart() {
        sendLine("RESTART");
    }

    public void stop() {
        running = false;
        try {
            sendLine("QUIT");
        } catch (Exception ignored) {
        }
        try {
            if (socket != null) {
                socket.close();
            }
        } catch (IOException ignored) {
        }
        try {
            if (serverSocket != null) {
                serverSocket.close();
            }
        } catch (IOException ignored) {
        }
        try {
            if (discoverySocket != null) {
                discoverySocket.close();
            }
        } catch (Exception ignored) {
        }
        socket = null;
        serverSocket = null;
        out = null;
    }
}
