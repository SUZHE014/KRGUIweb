package cn.kerong.krguiweb.config;

import cn.kerong.krguiweb.KRGUIwebPlugin;

import java.nio.file.Path;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

/** 读取 config.yml 的配置项（全部带默认值，缺键也不会报错）。 */
public final class WebConfig {

    private final boolean enabled;
    private final String ip;
    private final int port;
    private final String publicAddress;
    private final boolean shareMainPort;
    private final int sharedPort;
    private final int mcTargetPort;
    private final int sharedConnectTimeoutMs;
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

        this.shareMainPort = config.getBoolean("share-main-port", false);
        this.sharedPort = validPort(plugin, config.getInt("shared-port", 25565), 25565, "shared-port");
        this.mcTargetPort = validPort(plugin, config.getInt("mc-target-port", 25566), 25566, "mc-target-port");
        this.sharedConnectTimeoutMs = Math.max(500, config.getInt("share-connect-timeout-ms", 5000));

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

    public int getPort() {
        return port;
    }

    /** 内置 HTTP 服务实际监听的地址：主端口共用模式下只监听本机。 */
    public String getHttpBindIp() {
        return shareMainPort ? "127.0.0.1" : getIp();
    }

    public int getHttpBindPort() {
        return port;
    }

    public boolean isShareMainPort() {
        return shareMainPort;
    }

    public String getSharedIp() {
        return getIp();
    }

    public int getSharedPort() {
        return sharedPort;
    }

    public int getMcTargetPort() {
        return mcTargetPort;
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
        int displayPort = shareMainPort ? sharedPort : port;
        return "http://" + displayIp + ":" + displayPort;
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
