package cn.kerong.krguiweb.config;

import cn.kerong.krguiweb.KRGUIwebPlugin;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;

/**
 * 0.0.0.4 配置重写器：把旧的冗长配置重写成精简版，
 * 保留用户已填的值，删除废弃键（shared-port），并把主端口共用移到顶部。
 */
public final class ConfigRewriter {

    private ConfigRewriter() {
    }

    public static boolean rewrite(KRGUIwebPlugin plugin) {
        plugin.reloadConfig();
        var config = plugin.getConfig();
        StringBuilder sb = new StringBuilder(4096);

        sb.append("# ============================================================\n");
        sb.append("#  KRGUIweb 配置文件\n");
        sb.append("#  版本: ").append(plugin.getDescription().getVersion()).append("\n");
        sb.append("#  修改后执行 /krgweb reload 生效\n");
        sb.append("#  官网: https://kerong.xin/mbuiwed\n");
        sb.append("# ============================================================\n\n");

        sb.append("# 配置版本（插件自动维护，勿改）\nconfig-version: 4\n\n");
        sb.append("# 网页服务开关\nenabled: ").append(config.getBoolean("enabled", true)).append("\n\n");
        sb.append("# 监听地址（非专业人士勿改，保持 0.0.0.0）\nip: ")
                .append(quote(config.getString("ip", "0.0.0.0"))).append("\n\n");
        sb.append("# 公共端口：浏览器访问 服务器IP:端口\n")
                .append("# 面板只有一个主端口时，这里填面板主端口（如 20294、25565）\n")
                .append("port: ").append(config.getInt("port", 8080)).append("\n\n");

        sb.append("# ------------------------ 主端口共用（正式功能） ------------------------\n");
        sb.append("# auto  = 自动判断（推荐）\n");
        sb.append("# true  = 强制开启\n");
        sb.append("# false = 关闭\n");
        sb.append("# 开启后网页和 MC 共用 port；MC 占用 port 时会自动改 server-port 并提示重启\n");
        sb.append("share-main-port: ").append(shareValue(config.get("share-main-port", "auto"))).append("\n\n");
        sb.append("# 内部 HTTP 端口（0 = 自动选择）\ninternal-http-port: ")
                .append(config.getInt("internal-http-port", 0)).append("\n\n");
        sb.append("# MC 服务端内部端口（0 = 自动读取 server-port）\nmc-target-port: ")
                .append(config.getInt("mc-target-port", 0)).append("\n\n");
        sb.append("# 公共端口被 MC 占用时，自动改 server-port（需重启服务器）\nauto-fix-server-port: ")
                .append(config.getBoolean("auto-fix-server-port", true)).append("\n\n");
        sb.append("# 面板强制 MC 占用 port 时，网页回退端口（0 = 自动，默认 port+1）\nfallback-web-port: ")
                .append(config.getInt("fallback-web-port", 0)).append("\n\n");
        sb.append("# 主端口共用连接超时（毫秒）\nshare-connect-timeout-ms: ")
                .append(config.getInt("share-connect-timeout-ms", 5000)).append("\n\n");
        sb.append("# 对外展示的网页地址（留空 = 自动）\npublic-address: ")
                .append(quote(config.getString("public-address", ""))).append("\n\n");

        sb.append("# ------------------------ 网页文件 ------------------------\n");
        sb.append("# 网页目录（相对插件文件夹）\nwebui-folder: ")
                .append(quote(config.getString("webui-folder", "webui"))).append("\n\n");
        sb.append("# 首页文件名\nindex-file: ")
                .append(quote(config.getString("index-file", "index.html"))).append("\n\n");
        sb.append("# 404 页面文件名（留空 = 内置页面）\n404-file: ")
                .append(quote(config.getString("404-file", "404.html"))).append("\n\n");
        sb.append("# 是否允许目录浏览（建议关闭）\ndirectory-listing: ")
                .append(config.getBoolean("directory-listing", false)).append("\n\n");

        sb.append("# ------------------------ 变量与 API ------------------------\n");
        sb.append("# 网页变量替换（{online_players} 等）\nvariable-replacement: ")
                .append(config.getBoolean("variable-replacement", true)).append("\n\n");
        sb.append("# JSON API（/api/status、/api/players）\napi-enabled: ")
                .append(config.getBoolean("api-enabled", true)).append("\n\n");
        sb.append("# 状态刷新间隔（秒）\nsnapshot-interval-seconds: ")
                .append(config.getInt("snapshot-interval-seconds", 2)).append("\n\n");
        sb.append("# 在线玩家列表最多人数（0 = 不限制）\nplayer-list-limit: ")
                .append(config.getInt("player-list-limit", 100)).append("\n\n");
        sb.append("# 玩家列表样式：list / comma / plain\nplayer-list-style: ")
                .append(quote(config.getString("player-list-style", "list"))).append("\n\n");
        sb.append("# 历史玩家总数刷新间隔（秒）\ntotal-players-refresh-seconds: ")
                .append(config.getInt("total-players-refresh-seconds", 60)).append("\n\n");

        sb.append("# ------------------------ 展示信息 ------------------------\n");
        sb.append("# 服务器名称（留空 = 服务端 server-name）\nserver-name: ")
                .append(quote(config.getString("server-name", ""))).append("\n\n");
        sb.append("# 服务器 MOTD（留空 = server.properties 的 motd）\nmotd: ")
                .append(quote(config.getString("motd", ""))).append("\n\n");
        sb.append("# MC 连接地址（显示在 {mc_address}）\nmc-address: ")
                .append(quote(config.getString("mc-address", ""))).append("\n\n");
        sb.append("# 自定义变量：网页写 {custom_名字}\ncustom-variables:\n");
        var section = config.getConfigurationSection("custom-variables");
        if (section == null || section.getKeys(false).isEmpty()) {
            sb.append("  welcome: \"欢迎来到我们的服务器！\"\n");
            sb.append("  qq-group: \"123456789\"\n");
        } else {
            for (String key : section.getKeys(false)) {
                sb.append("  ").append(key).append(": ")
                        .append(quote(section.getString(key, ""))).append("\n");
            }
        }
        sb.append("\n");

        sb.append("# ------------------------ 日志 ------------------------\n");
        sb.append("# logs 文件夹：每天一个文件，单文件超过 512KB 自动新建\nlogs-enabled: ")
                .append(config.getBoolean("logs-enabled", true)).append("\n");
        sb.append("logs-folder: ").append(quote(config.getString("logs-folder", "logs"))).append("\n");
        sb.append("log-max-size-kb: ").append(config.getInt("log-max-size-kb", 512)).append("\n\n");
        sb.append("# 日志保留天数（0 = 不清理）\nlog-keep-days: ")
                .append(config.getInt("log-keep-days", 30)).append("\n\n");
        sb.append("# 记录每个网页请求\nlog-requests: ")
                .append(config.getBoolean("log-requests", true)).append("\n\n");

        sb.append("# ------------------------ 其他 ------------------------\n");
        sb.append("# 控制台打印访问日志（建议关闭，详细日志在 logs）\naccess-log: ")
                .append(config.getBoolean("access-log", false)).append("\n");

        Path file = plugin.getDataFolder().toPath().resolve("config.yml");
        try {
            Files.writeString(file, sb.toString(), StandardCharsets.UTF_8);
            plugin.reloadConfig();
            return true;
        } catch (IOException e) {
            plugin.getLogger().warning("重写 config.yml 失败: " + e.getMessage());
            return false;
        }
    }

    private static String shareValue(Object value) {
        if (value instanceof Boolean bool) {
            return bool.toString();
        }
        return String.valueOf(value);
    }

    private static String quote(String value) {
        if (value == null) {
            return "\"\"";
        }
        return "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }
}
