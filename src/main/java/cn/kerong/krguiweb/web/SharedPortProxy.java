package cn.kerong.krguiweb.web;

import cn.kerong.krguiweb.KRGUIwebPlugin;
import cn.kerong.krguiweb.config.WebConfig;
import cn.kerong.krguiweb.log.FileLogger;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 实验性主端口共用：监听面板唯一的主端口，读取首包识别 HTTP / Minecraft，
 * 分别转发到内部网页端口与 MC 服务端端口。
 *
 * <p>使用前提：server.properties 的 server-port 必须改为 mc-target-port（默认 25566），
 * 面板只开放 shared-port（默认 25565）。</p>
 */
public final class SharedPortProxy {

    private final KRGUIwebPlugin plugin;
    private final WebConfig config;
    private final FileLogger fileLogger;
    private final Set<Socket> activeSockets = ConcurrentHashMap.newKeySet();
    private ServerSocket serverSocket;
    private ExecutorService executor;
    private volatile boolean running;

    public SharedPortProxy(KRGUIwebPlugin plugin, WebConfig config, FileLogger fileLogger) {
        this.plugin = plugin;
        this.config = config;
        this.fileLogger = fileLogger;
    }

    public void start() throws IOException {
        if (running) {
            stop();
        }
        ServerSocket socket = new ServerSocket();
        socket.setReuseAddress(true);
        socket.bind(new InetSocketAddress(config.getSharedIp(), config.getSharedPort()), 128);
        this.serverSocket = socket;

        AtomicInteger counter = new AtomicInteger(1);
        this.executor = Executors.newCachedThreadPool(runnable -> {
            Thread thread = new Thread(runnable, "KRGUIweb-Proxy-" + counter.getAndIncrement());
            thread.setDaemon(true);
            return thread;
        });
        this.running = true;
        this.executor.execute(this::acceptLoop);
        fileLogger.info("主端口共用已启动: " + config.getSharedIp() + ":" + config.getSharedPort()
                + " (HTTP -> 127.0.0.1:" + config.getInternalHttpPort()
                + ", MC -> 127.0.0.1:" + config.getMcTargetPort() + ")");
    }

    public void stop() {
        running = false;
        if (serverSocket != null && !serverSocket.isClosed()) {
            try {
                serverSocket.close();
            } catch (IOException ignored) {
                // 关闭失败忽略
            }
        }
        serverSocket = null;
        for (Socket socket : activeSockets) {
            try {
                socket.close();
            } catch (IOException ignored) {
                // 关闭失败忽略
            }
        }
        activeSockets.clear();
        if (executor != null) {
            executor.shutdownNow();
            executor = null;
        }
    }

    public boolean isRunning() {
        return running;
    }

    private void acceptLoop() {
        while (running) {
            try {
                Socket client = serverSocket.accept();
                activeSockets.add(client);
                executor.execute(() -> handle(client));
            } catch (Throwable t) {
                if (running) {
                    fileLogger.warn("主端口共用接受连接异常: " + t.getMessage());
                }
            }
        }
    }

    private void handle(Socket client) {
        long start = System.currentTimeMillis();
        String clientAddress = String.valueOf(client.getRemoteSocketAddress());
        Socket target = null;
        try {
            client.setTcpNoDelay(true);
            client.setSoTimeout(500);
            InputStream clientIn = client.getInputStream();
            byte[] peek = new byte[8];
            int read = 0;
            try {
                while (read < peek.length) {
                    int count = clientIn.read(peek, read, peek.length - read);
                    if (count < 0) {
                        break;
                    }
                    read += count;
                    if (read >= 4) {
                        break;
                    }
                }
            } catch (SocketTimeoutException ignored) {
                // 使用已读到的字节
            }
            if (read <= 0) {
                return;
            }

            boolean http = isHttp(peek, read);
            int targetPort = http ? config.getInternalHttpPort() : config.getMcTargetPort();
            target = new Socket();
            target.connect(new InetSocketAddress("127.0.0.1", targetPort),
                    config.getSharedConnectTimeoutMs());
            target.setTcpNoDelay(true);
            target.setSoTimeout(0);
            activeSockets.add(target);

            OutputStream targetOut = target.getOutputStream();
            targetOut.write(peek, 0, read);
            targetOut.flush();
            client.setSoTimeout(0);

            fileLogger.info("主端口共用 " + (http ? "HTTP" : "MC") + " " + clientAddress
                    + " -> 127.0.0.1:" + targetPort);
            InputStream targetIn = target.getInputStream();
            OutputStream clientOut = client.getOutputStream();
            executor.execute(() -> copy(clientIn, targetOut));
            copy(targetIn, clientOut);
        } catch (Throwable t) {
            if (running) {
                fileLogger.warn("主端口共用转发失败 " + clientAddress + ": " + t.getMessage());
            }
        } finally {
            close(client);
            close(target);
        }
        fileLogger.debug("主端口共用连接结束 " + clientAddress + " "
                + (System.currentTimeMillis() - start) + "ms");
    }

    private void copy(InputStream in, OutputStream out) {
        byte[] buffer = new byte[8192];
        try {
            int count;
            while ((count = in.read(buffer)) != -1) {
                out.write(buffer, 0, count);
                out.flush();
            }
        } catch (IOException ignored) {
            // 连接关闭
        } finally {
            try {
                out.flush();
            } catch (IOException ignored) {
                // 忽略
            }
            try {
                out.close();
            } catch (IOException ignored) {
                // 忽略
            }
        }
    }

    private static boolean isHttp(byte[] data, int length) {
        if (length < 4) {
            return false;
        }
        String text = new String(data, 0, Math.min(length, 8), StandardCharsets.US_ASCII);
        return text.startsWith("GET ") || text.startsWith("POST ") || text.startsWith("HEAD ")
                || text.startsWith("PUT ") || text.startsWith("DELETE ") || text.startsWith("OPTIONS ")
                || text.startsWith("PATCH ") || text.startsWith("CONNECT ") || text.startsWith("PRI ");
    }

    private void close(Socket socket) {
        if (socket == null) {
            return;
        }
        activeSockets.remove(socket);
        try {
            socket.close();
        } catch (IOException ignored) {
            // 关闭失败忽略
        }
    }
}
