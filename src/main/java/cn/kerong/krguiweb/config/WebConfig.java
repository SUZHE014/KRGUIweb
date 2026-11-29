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
    private final boolean accessLog;

    private WebConfig(KRGUIwebPlugin plugin) {
        var config = plugin.getConfig();
        this.enabled = config.getBoolean("enabled", true);
        this.ip = config.getString("ip", "127.0.0.1");
        int configuredPort = config.getInt("port", 8080);
        if (configuredPort < 1 || configuredPort > 65535) {
            plugin.getLogger().warning("config.yml 的 port 无效: " + configuredPort + "，已回退到 8080");
            configuredPort = 8080;
        }
        this.port = configuredPort;
        this.publicAddress = config.getString("public-address", "");
        String folder = config.getString("webui-folder", "webui");
        Path dataFolder = plugin.getDataFolder().toPath();
        Path resolved = Path.of(folder);
        if (!resolved.isAbsolute()) {
            resolved = dataFolder.resolve(folder);
        }
        this.webuiFolder = resolved.toAbsolutePath().normalize();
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
        this.accessLog = config.getBoolean("access-log", false);
    }

    public static WebConfig load(KRGUIwebPlugin plugin) {
        return new WebConfig(plugin);
    }

    public boolean isEnabled() {
        return enabled;
    }

    public String getIp() {
        return ip == null || ip.isBlank() ? "127.0.0.1" : ip.trim();
    }

    public int getPort() {
        return port;
    }

    public String getPublicAddress() {
        if (publicAddress == null || publicAddress.isBlank()) {
            String displayIp = getIp();
            if ("0.0.0.0".equals(displayIp) || "::".equals(displayIp) || "[::]".equals(displayIp)) {
                displayIp = "127.0.0.1";
            }
            return "http://" + displayIp + ":" + port;
        }
        String address = publicAddress.trim();
        if (!address.startsWith("http://") && !address.startsWith("https://")) {
            address = "http://" + address;
        }
        return address;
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

    public boolean isAccessLog() {
        return accessLog;
    }
}
