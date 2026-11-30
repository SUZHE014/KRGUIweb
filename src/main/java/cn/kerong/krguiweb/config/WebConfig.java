package cn.kerong.krguiweb.config;

import cn.kerong.krguiweb.KRGUIwebPlugin;
import cn.kerong.krguiweb.util.PortFinder;
import cn.kerong.krguiweb.util.ServerProperties;
import cn.kerong.krguiweb.util.ServerPropertiesEditor;
import org.bukkit.Bukkit;

import java.nio.file.Path;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * 读取 config.yml 的配置项（全部带默认值，缺键也不会报错）。
 * 0.0.0.3 起 port 统一表示“公共端口”（面板主端口），主端口共用不再依赖固定 25565。
 */
public final class WebConfig {

    public enum ShareMode { AUTO, TRUE, FALSE }

    private final boolean enabled;
    private final String ip;
    private final int port;
    private final String publicAddress;
    private final ShareMode shareMode;
    private final boolean shareMainPort;
    private final int internalHttpPort;
    private final int mcTargetPort;
    private final boolean autoFixServerPort;
    private final int sharedConnectTimeoutMs;
    private final int serverPort;
    private final boolean pendingRestart;
    private final String pendingRestartMessage;
    private final Path webuiFolder;
    private final String indexFile;
    private final String notFoundFile;
    private final boolean directoryListing;
    private final boolean variableReplacement;
    private final boolean apiEnabled;
    private final int snapshotIntervalSeconds;
    private final int playerListLimit;
    private final String playerListStyle;
    private final int totalPlayersRefreshSeconds;
    private final String serverName;
    private final String motd;
    private final String mcAddress;
    private final Map<String, String> customVariables;
    private final boolean logsEnabled;
    private final Path logsFolder;
    private final int logMaxSizeKb;
    private final int logKeepDays;
    private final boolean logRequests;
    private final boolean accessLog;

    private WebConfig(KRGUIwebPlugin plugin) {
        var config = plugin.getConfig();
        this.enabled = config.getBoolean("enabled", true);
        this.ip = config.getString("ip", "0.0.0.0");
        this.port = validPort(plugin, config.getInt("port", 8080), 8080, "port");
        this.publicAddress = config.getString("public-address", "");

        this.shareMode = parseShareMode(config.get("share-main-port", "auto"));
        this.autoFixServerPort = config.getBoolean("auto-fix-server-port", true);
        this.sharedConnectTimeoutMs = Math.max(500, config.getInt("share-connect-timeout-ms", 5000));
        int configuredInternalHttp = config.getInt("internal-http-port", 0);
        int configuredMcTarget = config.getInt("mc-target-port", 0);
        this.serverPort = detectServerPort();

        boolean effectiveShare = switch (shareMode) {
            case TRUE -> true;
            case FALSE -> false;
            case AUTO -> port == serverPort;
        };
        this.shareMainPort = effectiveShare;

        int resolvedMcTarget = configuredMcTarget > 0 ? configuredMcTarget : serverPort;
        int resolvedInternalHttp = configuredInternalHttp;
        boolean restartPending = false;
        String restartMessage = "";

        if (effectiveShare) {
            if (port == resolvedMcTarget) {
                // MC 服务端正在使用公共端口，必须先把它挪到别的端口
                int configuredPort = ServerPropertiesEditor.getServerPort();
                if (configuredPort > 0 && configuredPort != port) {
                    // server.properties 已经改过，等待重启
                    resolvedMcTarget = configuredPort;
                    restartPending = true;
                    restartMessage = "主端口共用：server-port 已改为 " + configuredPort
                            + "，请重启服务器；重启后插件将接管公共端口 " + port
                            + "，网页和 MC 共用该端口。";
                    ConfigTextUpdater.setShareMainPort(plugin, true);
                } else if (autoFixServerPort) {
                    int newTarget = PortFinder.findFreePort(port, 20, port, serverPort);
                    if (newTarget > 0 && ServerPropertiesEditor.setServerPort(newTarget)) {
                        resolvedMcTarget = newTarget;
                        restartPending = true;
                        restartMessage = "主端口共用：检测到 MC 服务端正在使用公共端口 " + port
                                + "，已自动把 server-port 改为 " + newTarget
                                + "。请重启服务器；重启后插件将接管 " + port + "。";
                        ConfigTextUpdater.setShareMainPort(plugin, true);
                    } else {
                        resolvedMcTarget = serverPort;
                        restartPending = true;
                        restartMessage = "主端口共用：MC 服务端正在使用公共端口 " + port
                                + "，自动修改 server-port 失败。请手动把 server.properties 的 server-port 改为其他端口并重启。";
                        ConfigTextUpdater.setShareMainPort(plugin, true);
                    }
                } else {
                    resolvedMcTarget = serverPort;
                    restartPending = true;
                    restartMessage = "主端口共用：MC 服务端正在使用公共端口 " + port
                            + "。请手动把 server.properties 的 server-port 改为其他端口并重启，"
                            + "或设置 auto-fix-server-port: true。";
                    ConfigTextUpdater.setShareMainPort(plugin, true);
                }
                resolvedInternalHttp = 0;
            } else {
                resolvedInternalHttp = configuredInternalHttp > 0 ? configuredInternalHttp
                        : PortFinder.findFreePort(port + 20, 20, port, resolvedMcTarget, serverPort);
                if (resolvedInternalHttp <= 0) {
                    resolvedInternalHttp = port + 2;
                }
            }
        } else {
            resolvedInternalHttp = configuredInternalHttp;
        }

        this.mcTargetPort = resolvedMcTarget;
        this.internalHttpPort = resolvedInternalHttp;
        this.pendingRestart = restartPending;
        this.pendingRestartMessage = restartMessage;

        String folder = config.getString("webui-folder", "webui");
        this.webuiFolder = resolvePath(plugin, folder);
        this.indexFile = config.getString("index-file", "index.html");
        this.notFoundFile = config.getString("404-file", "404.html");
        this.directoryListing = config.getBoolean("directory-listing", false);
        this.variableReplacement = config.getBoolean("variable-replacement", true);
        this.apiEnabled = config.getBoolean("api-enabled", true);
        this.snapshotIntervalSeconds = Math.max(1, config.getInt("snapshot-interval-seconds", 2));
        this.playerListLimit = Math.max(0, config.getInt("player-list-limit", 100));
        this.playerListStyle = config.getString("player-list-style", "list");
        this.totalPlayersRefreshSeconds = Math.max(5, config.getInt("total-players-refresh-seconds", 60));
        this.serverName = config.getString("server-name", "");
        this.motd = config.getString("motd", "");
        this.mcAddress = config.getString("mc-address", "");

        Map<String, String> customs = new LinkedHashMap<>();
        var section = config.getConfigurationSection("custom-variables");
        if (section != null) {
            for (String key : section.getKeys(false)) {
                String value = section.getString(key);
                if (key != null && !key.isBlank() && value != null) {
                    customs.put(key.toLowerCase(), value);
                }
            }
        }
        this.customVariables = Collections.unmodifiableMap(customs);

        this.logsEnabled = config.getBoolean("logs-enabled", true);
        this.logsFolder = resolvePath(plugin, config.getString("logs-folder", "logs"));
        this.logMaxSizeKb = Math.max(16, config.getInt("log-max-size-kb", 512));
        this.logKeepDays = Math.max(0, config.getInt("log-keep-days", 30));
        this.logRequests = config.getBoolean("log-requests", true);
        this.accessLog = config.getBoolean("access-log", false);
    }

    private static ShareMode parseShareMode(Object value) {
        if (value instanceof Boolean bool) {
            return bool ? ShareMode.TRUE : ShareMode.FALSE;
        }
        String text = String.valueOf(value).trim().toLowerCase(Locale.ROOT);
        if ("true".equals(text) || "yes".equals(text) || "on".equals(text) || "1".equals(text)) {
            return ShareMode.TRUE;
        }
        if ("false".equals(text) || "no".equals(text) || "off".equals(text) || "0".equals(text)) {
            return ShareMode.FALSE;
        }
        return ShareMode.AUTO;
    }

    private static int detectServerPort() {
        try {
            int running = Bukkit.getPort();
            if (running > 0) {
                return running;
            }
        } catch (Throwable ignored) {
            // 启动早期可能不可用
        }
        try {
            return Integer.parseInt(ServerProperties.get("server-port"));
        } catch (RuntimeException e) {
            return 25565;
        }
    }

    private static int validPort(KRGUIwebPlugin plugin, int value, int fallback, String key) {
        if (value < 1 || value > 65535) {
            plugin.getLogger().warning("config.yml 的 " + key + " 无效: " + value + "，已回退到 " + fallback);
            return fallback;
        }
        return value;
    }

    private static Path resolvePath(KRGUIwebPlugin plugin, String folder) {
        Path resolved = Path.of(folder == null || folder.isBlank() ? "webui" : folder);
        if (!resolved.isAbsolute()) {
            resolved = plugin.getDataFolder().toPath().resolve(resolved);
        }
        return resolved.toAbsolutePath().normalize();
    }

    public static WebConfig load(KRGUIwebPlugin plugin) {
        return new WebConfig(plugin);
    }

    public boolean isEnabled() {
        return enabled;
    }

    public String getIp() {
        return ip == null || ip.isBlank() ? "0.0.0.0" : ip.trim();
    }

    /** 公共端口（浏览器输入的端口；主端口共用模式下就是面板主端口）。 */
    public int getPort() {
        return port;
    }

    public String getHttpBindIp() {
        return shareMainPort ? "127.0.0.1" : getIp();
    }

    public int getHttpBindPort() {
        return shareMainPort ? internalHttpPort : port;
    }

    public boolean isShareMainPort() {
        return shareMainPort;
    }

    public ShareMode getShareMode() {
        return shareMode;
    }

    public String getSharedIp() {
        return getIp();
    }

    /** 主端口共用代理监听的公共端口（0.0.0.3 起统一等于 port）。 */
    public int getSharedPort() {
        return port;
    }

    public int getInternalHttpPort() {
        return internalHttpPort;
    }

    public int getMcTargetPort() {
        return mcTargetPort;
    }

    public boolean isAutoFixServerPort() {
        return autoFixServerPort;
    }

    public int getServerPort() {
        return serverPort;
    }

    public boolean isPendingRestart() {
        return pendingRestart;
    }

    public String getPendingRestartMessage() {
        return pendingRestartMessage;
    }

    public int getSharedConnectTimeoutMs() {
        return sharedConnectTimeoutMs;
    }

    public String getPublicAddress() {
        if (publicAddress != null && !publicAddress.isBlank()) {
            String address = publicAddress.trim();
            if (!address.startsWith("http://") && !address.startsWith("https://")) {
                address = "http://" + address;
            }
            return address;
        }
        String displayIp = getIp();
        if ("0.0.0.0".equals(displayIp) || "::".equals(displayIp) || "[::]".equals(displayIp)) {
            displayIp = "127.0.0.1";
        }
        return "http://" + displayIp + ":" + port;
    }

    public Path getWebuiFolder() {
        return webuiFolder;
    }

    public String getIndexFile() {
        return indexFile == null || indexFile.isBlank() ? "index.html" : indexFile;
    }

    public String getNotFoundFile() {
        return notFoundFile == null ? "" : notFoundFile.trim();
    }

    public boolean isDirectoryListing() {
        return directoryListing;
    }

    public boolean isVariableReplacement() {
        return variableReplacement;
    }

    public boolean isApiEnabled() {
        return apiEnabled;
    }

    public int getSnapshotIntervalSeconds() {
        return snapshotIntervalSeconds;
    }

    public int getPlayerListLimit() {
        return playerListLimit;
    }

    public String getPlayerListStyle() {
        return playerListStyle == null ? "list" : playerListStyle.toLowerCase();
    }

    public int getTotalPlayersRefreshSeconds() {
        return totalPlayersRefreshSeconds;
    }

    public String getServerName() {
        return serverName == null ? "" : serverName;
    }

    public String getMotd() {
        return motd == null ? "" : motd;
    }

    public String getMcAddress() {
        return mcAddress == null ? "" : mcAddress;
    }

    public Map<String, String> getCustomVariables() {
        return customVariables;
    }

    public boolean isLogsEnabled() {
        return logsEnabled;
    }

    public Path getLogsFolder() {
        return logsFolder;
    }

    public int getLogMaxSizeKb() {
        return logMaxSizeKb;
    }

    public int getLogKeepDays() {
        return logKeepDays;
    }

    public boolean isLogRequests() {
        return logRequests;
    }

    public boolean isAccessLog() {
        return accessLog;
    }
}
