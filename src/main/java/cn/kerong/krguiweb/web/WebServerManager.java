package cn.kerong.krguiweb.web;

import cn.kerong.krguiweb.KRGUIwebPlugin;
import cn.kerong.krguiweb.config.WebConfig;
import cn.kerong.krguiweb.log.FileLogger;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 内置网页服务器：基于 JDK 自带 HttpServer，零第三方依赖。
 * 支持静态文件、变量替换、JSON API、自定义 404、目录列表。
 */
public final class WebServerManager {

    private final KRGUIwebPlugin plugin;
    private final WebConfig config;
    private final StatusService statusService;
    private final FileLogger fileLogger;
    private HttpServer server;
    private ExecutorService executor;
    private SharedPortProxy sharedProxy;
    private volatile boolean running;
    private final ThreadLocal<RequestLog> currentRequest = new ThreadLocal<>();

    public WebServerManager(KRGUIwebPlugin plugin, WebConfig config,
                            StatusService statusService, FileLogger fileLogger) {
        this.plugin = plugin;
        this.config = config;
        this.statusService = statusService;
        this.fileLogger = fileLogger;
    }

    public boolean isRunning() {
        return running;
    }

    public String getAddress() {
        if (config.isShareMainPort()) {
            return config.getPublicAddress();
        }
        return "http://" + config.getHttpBindIp() + ":" + config.getHttpBindPort();
    }

    public void start() throws IOException {
        if (running) {
            stop();
        }
        if (config.isShareMainPort() && config.getInternalHttpPort() <= 0) {
            throw new IOException("主端口共用内部 HTTP 端口未就绪，请重启服务器后再试");
        }
        InetSocketAddress address = new InetSocketAddress(
                config.getHttpBindIp(), config.getHttpBindPort());
        HttpServer httpServer = HttpServer.create(address, 64);
        httpServer.createContext("/", this::handle);

        AtomicInteger counter = new AtomicInteger(1);
        ThreadFactory threadFactory = runnable -> {
            Thread thread = new Thread(runnable, "KRGUIweb-HTTP-" + counter.getAndIncrement());
            thread.setDaemon(true);
            return thread;
        };
        this.executor = Executors.newFixedThreadPool(8, threadFactory);
        httpServer.setExecutor(executor);
        httpServer.start();
        this.server = httpServer;
        this.running = true;

        String addressText = "http://" + config.getHttpBindIp() + ":" + config.getHttpBindPort();
        if (config.isShareMainPort()) {
            addressText = config.getPublicAddress()
                    + " (内部 HTTP 127.0.0.1:" + config.getHttpBindPort() + ")";
        }
        plugin.getLogger().info("网页服务已启动: " + addressText
                + "  (网页目录: " + config.getWebuiFolder() + ")");
        fileLogger.info("网页服务已启动: " + addressText
                + " (网页目录: " + config.getWebuiFolder() + ")");

        if (config.isShareMainPort()) {
            sharedProxy = new SharedPortProxy(plugin, config, fileLogger);
            try {
                sharedProxy.start();
            } catch (IOException e) {
                plugin.getLogger().warning("主端口共用启动失败：" + e.getMessage());
                fileLogger.error("主端口共用启动失败: " + e.getMessage());
                if (config.getSharedPort() == parseServerPort()) {
                    String hint = "你的 server.properties 的 server-port 仍是 "
                            + config.getSharedPort() + "，请改为 mc-target-port（"
                            + config.getMcTargetPort() + "）并重启服务器后再试。";
                    plugin.getLogger().warning(hint);
                    fileLogger.warn(hint);
                }
                stop();
                throw e;
            }
        }
    }

    private int parseServerPort() {
        try {
            return Integer.parseInt(cn.kerong.krguiweb.util.ServerProperties.get("server-port"));
        } catch (RuntimeException e) {
            return -1;
        }
    }

    public void stop() {
        running = false;
        if (sharedProxy != null) {
            sharedProxy.stop();
            sharedProxy = null;
            fileLogger.info("主端口共用已停止");
        }
        if (server != null) {
            try {
                server.stop(0);
            } catch (Throwable ignored) {
                // 关闭时忽略
            }
            server = null;
            fileLogger.info("网页服务已停止");
        }
        if (executor != null) {
            executor.shutdownNow();
            executor = null;
        }
    }

    private void handle(HttpExchange exchange) throws IOException {
        long start = System.currentTimeMillis();
        String method = exchange.getRequestMethod();
        String path = exchange.getRequestURI().getPath();
        String remote = String.valueOf(exchange.getRemoteAddress());
        if (path == null || path.isEmpty()) {
            path = "/";
        }
        RequestLog requestLog = new RequestLog();
        currentRequest.set(requestLog);
        try {
            if (!"GET".equals(method) && !"HEAD".equals(method)) {
                sendText(exchange, 405, "405 Method Not Allowed", "text/plain; charset=utf-8", method);
                return;
            }

            // JSON API
            if (config.isApiEnabled() && ("/api/status".equals(path) || "/api/players".equals(path))) {
                String json = "/api/status".equals(path) ? buildStatusJson() : buildPlayersJson();
                sendBytes(exchange, 200, json.getBytes(StandardCharsets.UTF_8),
                        "application/json; charset=utf-8", method, true);
                logAccess(method, path, 200, start);
                return;
            }

            serveStatic(exchange, method, path, start);
        } catch (IOException ioException) {
            plugin.getLogger().warning("网页处理异常: " + ioException.getMessage());
            fileLogger.error("网页处理异常: " + ioException.getMessage());
            try {
                sendText(exchange, 500, "500 Internal Server Error",
                        "text/plain; charset=utf-8", method);
            } catch (IOException ignored) {
                // 客户端可能已断开
            }
        } catch (Throwable throwable) {
            plugin.getLogger().warning("网页处理异常: " + throwable);
            fileLogger.error("网页处理异常: " + throwable);
            try {
                sendText(exchange, 500, "500 Internal Server Error",
                        "text/plain; charset=utf-8", method);
            } catch (IOException ignored) {
                // 忽略
            }
        } finally {
            long duration = System.currentTimeMillis() - start;
            if (config.isLogRequests()) {
                fileLogger.info("HTTP " + method + " " + path + " -> " + requestLog.status
                        + " " + requestLog.bytes + "B " + duration + "ms " + remote);
            }
            logAccess(method, path, requestLog.status, start);
            currentRequest.remove();
            exchange.close();
        }
    }

    private void serveStatic(HttpExchange exchange, String method, String path, long start) throws IOException {
        Path root = config.getWebuiFolder();
        if (!Files.isDirectory(root)) {
            sendText(exchange, 500, "网页目录不存在: " + root, "text/plain; charset=utf-8", method);
            return;
        }

        String decodedPath = path.replace('\\', '/');
        if (decodedPath.contains("\u0000")) {
            sendText(exchange, 400, "400 Bad Request", "text/plain; charset=utf-8", method);
            return;
        }
        String normalized = PathsNormalize.normalize(decodedPath);
        if (normalized == null) {
            sendText(exchange, 400, "400 Bad Request", "text/plain; charset=utf-8", method);
            return;
        }

        Path target = root.resolve(normalized.substring(1)).toAbsolutePath().normalize();
        if (!target.startsWith(root)) {
            sendText(exchange, 403, "403 Forbidden", "text/plain; charset=utf-8", method);
            return;
        }

        if (Files.isDirectory(target)) {
            if (config.isDirectoryListing()) {
                String html = buildDirectoryListing(root, target, normalized);
                sendBytes(exchange, 200, html.getBytes(StandardCharsets.UTF_8),
                        "text/html; charset=utf-8", method, false);
                logAccess(method, path, 200, start);
                return;
            }
            Path index = target.resolve(config.getIndexFile());
            if (Files.isRegularFile(index)) {
                target = index;
            } else {
                sendNotFound(exchange, method);
                logAccess(method, path, 404, start);
                return;
            }
        }

        if (!Files.isRegularFile(target)) {
            sendNotFound(exchange, method);
            logAccess(method, path, 404, start);
            return;
        }

        byte[] bytes = Files.readAllBytes(target);
        String contentType = contentType(target.getFileName().toString());
        boolean replaceVariables = config.isVariableReplacement() && isTextType(contentType);
        if (replaceVariables) {
            String text = new String(bytes, StandardCharsets.UTF_8);
            text = VariableReplacer.replace(text, statusService.getSnapshot(), config);
            bytes = text.getBytes(StandardCharsets.UTF_8);
        }
        sendBytes(exchange, 200, bytes, contentType, method, false);
        logAccess(method, path, 200, start);
    }

    private void sendNotFound(HttpExchange exchange, String method) throws IOException {
        String notFoundName = config.getNotFoundFile();
        if (!notFoundName.isEmpty()) {
            Path notFound = config.getWebuiFolder().resolve(notFoundName).toAbsolutePath().normalize();
            if (notFound.startsWith(config.getWebuiFolder()) && Files.isRegularFile(notFound)) {
                byte[] bytes = Files.readAllBytes(notFound);
                String text = new String(bytes, StandardCharsets.UTF_8);
                if (config.isVariableReplacement()) {
                    text = VariableReplacer.replace(text, statusService.getSnapshot(), config);
                }
                sendBytes(exchange, 404, text.getBytes(StandardCharsets.UTF_8),
                        "text/html; charset=utf-8", method, false);
                return;
            }
        }
        String html = "<!DOCTYPE html><html lang=\"zh-CN\"><head><meta charset=\"utf-8\">"
                + "<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">"
                + "<title>404 - 页面不存在</title>"
                + "<style>body{margin:0;min-height:100vh;display:flex;align-items:center;justify-content:center;"
                + "background:#0f1419;color:#d7dde3;font-family:system-ui,-apple-system,'Microsoft YaHei',sans-serif;}"
                + ".box{text-align:center;padding:40px}h1{font-size:64px;margin:0 0 12px;color:#4da3ff}"
                + "p{color:#8b98a5;margin:6px 0}a{color:#4da3ff;text-decoration:none}</style></head>"
                + "<body><div class=\"box\"><h1>404</h1><p>页面不存在</p>"
                + "<p><a href=\"/\">返回首页</a></p></div></body></html>";
        sendBytes(exchange, 404, html.getBytes(StandardCharsets.UTF_8),
                "text/html; charset=utf-8", method, false);
    }

    private String buildStatusJson() {
        StatusSnapshot s = statusService.getSnapshot();
        StringBuilder json = new StringBuilder(512);
        json.append('{');
        json.append("\"online\":").append(s.getOnline()).append(',');
        json.append("\"max\":").append(s.getMax()).append(',');
        json.append("\"totalPlayers\":").append(s.getTotal()).append(',');
        json.append("\"players\":").append(jsonArray(s.getPlayers())).append(',');
        json.append("\"tps\":").append(s.getTps() >= 0 ? String.format(java.util.Locale.ROOT, "%.2f", s.getTps()) : "null").append(',');
        json.append("\"uptimeSeconds\":").append(s.getUptimeMillis() / 1000L).append(',');
        json.append("\"memoryUsedMb\":").append(s.getMemoryUsedMb()).append(',');
        json.append("\"memoryMaxMb\":").append(s.getMemoryMaxMb()).append(',');
        json.append("\"serverName\":").append(jsonString(s.getServerName())).append(',');
        json.append("\"motd\":").append(jsonString(VariableReplacer.stripColor(s.getMotd()))).append(',');
        json.append("\"mcVersion\":").append(jsonString(s.getMcVersion())).append(',');
        json.append("\"pluginVersion\":").append(jsonString(s.getPluginVersion())).append(',');
        json.append("\"whitelist\":").append(s.isWhitelist()).append(',');
        json.append("\"timestamp\":").append(s.getTimestamp());
        json.append('}');
        return json.toString();
    }

    private String buildPlayersJson() {
        StatusSnapshot s = statusService.getSnapshot();
        return "{\"count\":" + s.getOnline() + ",\"players\":" + jsonArray(s.getPlayers()) + '}';
    }

    private static String jsonArray(List<String> values) {
        StringBuilder builder = new StringBuilder(64);
        builder.append('[');
        for (int i = 0; i < values.size(); i++) {
            if (i > 0) {
                builder.append(',');
            }
            builder.append(jsonString(values.get(i)));
        }
        builder.append(']');
        return builder.toString();
    }

    private static String jsonString(String value) {
        if (value == null) {
            return "\"\"";
        }
        StringBuilder builder = new StringBuilder(value.length() + 8);
        builder.append('"');
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"' -> builder.append("\\\"");
                case '\\' -> builder.append("\\\\");
                case '\n' -> builder.append("\\n");
                case '\r' -> builder.append("\\r");
                case '\t' -> builder.append("\\t");
                default -> {
                    if (c < 0x20) {
                        builder.append(String.format("\\u%04x", (int) c));
                    } else {
                        builder.append(c);
                    }
                }
            }
        }
        builder.append('"');
        return builder.toString();
    }

    private void sendBytes(HttpExchange exchange, int status, byte[] bytes, String contentType,
                           String method, boolean cors) throws IOException {
        RequestLog requestLog = currentRequest.get();
        if (requestLog != null) {
            requestLog.status = status;
            requestLog.bytes = bytes.length;
        }
        exchange.getResponseHeaders().set("Content-Type", contentType);
        exchange.getResponseHeaders().set("Server", "KRGUIweb/" + plugin.getDescription().getVersion());
        exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        if (cors) {
            exchange.getResponseHeaders().set("Access-Control-Allow-Origin", "*");
            exchange.getResponseHeaders().set("Cache-Control", "no-store");
        } else {
            exchange.getResponseHeaders().set("Cache-Control", "no-cache");
        }
        if ("HEAD".equals(method)) {
            exchange.sendResponseHeaders(status, -1);
        } else {
            exchange.sendResponseHeaders(status, bytes.length == 0 ? -1 : bytes.length);
            try (OutputStream output = exchange.getResponseBody()) {
                output.write(bytes);
            }
        }
    }

    private void sendText(HttpExchange exchange, int status, String text, String contentType,
                          String method) throws IOException {
        sendBytes(exchange, status, text.getBytes(StandardCharsets.UTF_8), contentType, method, false);
    }

    private void logAccess(String method, String path, int status, long start) {
        if (config.isAccessLog()) {
            plugin.getLogger().info("[网页] " + method + " " + path + " -> " + status
                    + " (" + (System.currentTimeMillis() - start) + "ms)");
        }
    }

    private String buildDirectoryListing(Path root, Path directory, String normalized) {
        StringBuilder html = new StringBuilder(1024);
        html.append("<!DOCTYPE html><html lang=\"zh-CN\"><head><meta charset=\"utf-8\">");
        html.append("<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">");
        html.append("<title>目录: ").append(VariableReplacer.escape(normalized)).append("</title>");
        html.append("<style>body{background:#0f1419;color:#d7dde3;font-family:system-ui,'Microsoft YaHei',sans-serif;padding:32px;}");
        html.append("h1{font-size:20px}ul{list-style:none;padding:0}li{padding:8px 0;border-bottom:1px solid #232a33;}");
        html.append("a{color:#4da3ff;text-decoration:none}</style></head><body>");
        html.append("<h1>目录: ").append(VariableReplacer.escape(normalized)).append("</h1><ul>");
        try {
            List<Path> children = Files.list(directory).sorted(Comparator.comparing(path -> {
                String name = path.getFileName() == null ? "" : path.getFileName().toString();
                return (Files.isDirectory(path) ? "0" : "1") + name.toLowerCase();
            })).toList();
            String parent = normalized.endsWith("/") ? normalized.substring(0, normalized.length() - 1) : normalized;
            if (!parent.isEmpty() && !"/".equals(parent)) {
                int index = parent.lastIndexOf('/');
                String up = index <= 0 ? "/" : parent.substring(0, index) + "/";
                html.append("<li><a href=\"").append(up).append("\">../ 上级目录</a></li>");
            }
            for (Path child : children) {
                String name = child.getFileName().toString();
                String link = normalized.endsWith("/") ? normalized + name : normalized + "/" + name;
                if (Files.isDirectory(child)) {
                    link = link + "/";
                }
                html.append("<li><a href=\"").append(VariableReplacer.escape(link)).append("\">")
                        .append(VariableReplacer.escape(name)).append(Files.isDirectory(child) ? "/" : "")
                        .append("</a></li>");
            }
        } catch (IOException e) {
            html.append("<li>无法读取目录</li>");
        }
        html.append("</ul><p style=\"color:#8b98a5;font-size:13px\">Powered by KRGUIweb</p></body></html>");
        return html.toString();
    }

    private static boolean isTextType(String contentType) {
        return contentType.startsWith("text/") || contentType.contains("javascript")
                || contentType.contains("json") || contentType.contains("xml");
    }

    private static String contentType(String fileName) {
        String name = fileName.toLowerCase(java.util.Locale.ROOT);
        int dot = name.lastIndexOf('.');
        String ext = dot < 0 ? "" : name.substring(dot + 1);
        return switch (ext) {
            case "html", "htm" -> "text/html; charset=utf-8";
            case "css" -> "text/css; charset=utf-8";
            case "js", "mjs" -> "application/javascript; charset=utf-8";
            case "json" -> "application/json; charset=utf-8";
            case "txt" -> "text/plain; charset=utf-8";
            case "md" -> "text/markdown; charset=utf-8";
            case "xml" -> "application/xml; charset=utf-8";
            case "png" -> "image/png";
            case "jpg", "jpeg" -> "image/jpeg";
            case "gif" -> "image/gif";
            case "webp" -> "image/webp";
            case "svg" -> "image/svg+xml";
            case "ico" -> "image/x-icon";
            case "bmp" -> "image/bmp";
            case "woff" -> "font/woff";
            case "woff2" -> "font/woff2";
            case "ttf" -> "font/ttf";
            case "otf" -> "font/otf";
            case "mp3" -> "audio/mpeg";
            case "wav" -> "audio/wav";
            case "ogg" -> "audio/ogg";
            case "m4a" -> "audio/mp4";
            case "mp4" -> "video/mp4";
            case "webm" -> "video/webm";
            case "pdf" -> "application/pdf";
            case "zip" -> "application/zip";
            default -> "application/octet-stream";
        };
    }

    /** 单次请求的响应统计（ThreadLocal，避免并发串扰）。 */
    private static final class RequestLog {
        private int status;
        private long bytes;
    }

    /** 路径规范化工具（独立类名避免与 java.nio.file.Paths 混淆）。 */
    private static final class PathsNormalize {
        private PathsNormalize() {
        }

        static String normalize(String path) {
            if (path == null || path.isEmpty()) {
                return "/";
            }
            if (!path.startsWith("/")) {
                path = "/" + path;
            }
            String[] parts = path.split("/");
            java.util.ArrayDeque<String> stack = new java.util.ArrayDeque<>();
            for (String part : parts) {
                if (part.isEmpty() || ".".equals(part)) {
                    continue;
                }
                if ("..".equals(part)) {
                    if (stack.isEmpty()) {
                        return null;
                    }
                    stack.removeLast();
                } else {
                    stack.addLast(part);
                }
            }
            if (stack.isEmpty()) {
                return "/";
            }
            StringBuilder builder = new StringBuilder();
            for (String part : stack) {
                builder.append('/').append(part);
            }
            return builder.toString();
        }
    }
}
