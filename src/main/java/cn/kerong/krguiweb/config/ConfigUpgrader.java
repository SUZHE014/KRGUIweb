package cn.kerong.krguiweb.config;

import cn.kerong.krguiweb.KRGUIwebPlugin;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 配置升级器：
 * <ul>
 *   <li>0.0.0.1 → 0.0.0.2：旧默认 ip 127.0.0.1 自动升级为 0.0.0.0（用户自改的 ip 不动）</li>
 *   <li>补充新增配置键（logs / 主端口共用），保留原有注释与顺序</li>
 * </ul>
 * 采用文本级合并，避免 Bukkit saveConfig() 把中文注释全部剥掉。
 */
public final class ConfigUpgrader {

    public static final int CURRENT_CONFIG_VERSION = 2;

    private static final Pattern VERSION_PATTERN = Pattern.compile("(?m)^config-version:\\s*(\\d+)\\s*$");
    private static final Pattern IP_PATTERN = Pattern.compile("(?m)^ip:\\s*(.*?)\\s*$");
    private static final String INSERT_BEFORE = "# 是否开启网页服务";

    private ConfigUpgrader() {
    }

    public static UpgradeResult upgrade(KRGUIwebPlugin plugin) {
        Path file = plugin.getDataFolder().toPath().resolve("config.yml");
        if (!Files.isRegularFile(file)) {
            return new UpgradeResult(false, CURRENT_CONFIG_VERSION, CURRENT_CONFIG_VERSION, "", "", false, false);
        }

        String text;
        try {
            text = Files.readString(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            plugin.getLogger().warning("读取 config.yml 失败，跳过配置升级: " + e.getMessage());
            return new UpgradeResult(false, CURRENT_CONFIG_VERSION, CURRENT_CONFIG_VERSION, "", "", false, false);
        }

        int oldVersion = parseVersion(text);
        String oldIp = parseIp(text);
        String newIp = oldIp == null ? "" : oldIp;
        boolean ipChanged = false;
        boolean keysAdded = false;
        boolean changed = false;

        if (oldVersion < 2) {
            if (oldIp == null || oldIp.isBlank() || "127.0.0.1".equals(oldIp)) {
                newIp = "0.0.0.0";
                Matcher ipMatcher = IP_PATTERN.matcher(text);
                if (ipMatcher.find()) {
                    text = ipMatcher.replaceFirst("ip: 0.0.0.0");
                    text = replaceIpComment(text);
                } else {
                    text = insertBefore(text, "ip: 0.0.0.0");
                }
                ipChanged = true;
            }

            Matcher versionMatcher = VERSION_PATTERN.matcher(text);
            if (versionMatcher.find()) {
                text = versionMatcher.replaceFirst("config-version: " + CURRENT_CONFIG_VERSION);
            } else {
                text = insertBefore(text, "config-version: " + CURRENT_CONFIG_VERSION);
            }
            changed = true;
        }

        if (!text.contains("logs-enabled:")) {
            text = appendBlock(text, logsBlock());
            keysAdded = true;
            changed = true;
        }
        if (!text.contains("share-main-port:")) {
            text = appendBlock(text, shareBlock());
            keysAdded = true;
            changed = true;
        }

        if (changed) {
            try {
                Files.writeString(file, text, StandardCharsets.UTF_8);
                plugin.reloadConfig();
            } catch (IOException e) {
                plugin.getLogger().warning("写入升级后的 config.yml 失败: " + e.getMessage());
            }
        }

        return new UpgradeResult(changed, oldVersion, CURRENT_CONFIG_VERSION,
                oldIp == null ? "" : oldIp, newIp, ipChanged, keysAdded);
    }

    private static int parseVersion(String text) {
        Matcher matcher = VERSION_PATTERN.matcher(text);
        if (!matcher.find()) {
            return 1;
        }
        try {
            return Integer.parseInt(matcher.group(1).trim());
        } catch (NumberFormatException e) {
            return 1;
        }
    }

    private static String parseIp(String text) {
        Matcher matcher = IP_PATTERN.matcher(text);
        if (!matcher.find()) {
            return null;
        }
        String value = matcher.group(1).trim();
        if (value.length() >= 2 && value.startsWith("\"") && value.endsWith("\"")) {
            value = value.substring(1, value.length() - 1);
        }
        if (value.length() >= 2 && value.startsWith("'") && value.endsWith("'")) {
            value = value.substring(1, value.length() - 1);
        }
        return value.trim();
    }

    private static String insertBefore(String text, String line) {
        int index = text.indexOf(INSERT_BEFORE);
        if (index >= 0) {
            return text.substring(0, index) + line + "\n\n" + text.substring(index);
        }
        return line + "\n" + text;
    }

    /** 旧配置的 ip 注释块同步为新默认说明（只替换注释，不动其他内容）。 */
    private static String replaceIpComment(String text) {
        int start = text.indexOf("# 网页监听的网卡地址：");
        if (start < 0) {
            return text;
        }
        int ipIndex = text.indexOf("\nip:", start);
        if (ipIndex < 0) {
            return text;
        }
        String comment = "# 网页监听的网卡地址：\n"
                + "#   0.0.0.0   = 监听所有网卡，允许外部访问（默认，云面板容器推荐）\n"
                + "#   127.0.0.1 = 只允许服务器本机访问\n"
                + "# ⚠ 非专业人士请勿改动，保持默认 0.0.0.0 即可\n";
        return text.substring(0, start) + comment + text.substring(ipIndex + 1);
    }

    private static String appendBlock(String text, String block) {
        String trimmed = text.endsWith("\n") ? text : text + "\n";
        return trimmed + "\n" + block;
    }

    private static String logsBlock() {
        return """
                # ---------------------------- 日志 ----------------------------
                # 插件目录下的 logs 文件夹：
                #   - 每天新建一个日志文件（krguiweb-YYYY-MM-dd.log）
                #   - 单个文件超过 max-file-size-kb 自动新建（-1、-2、-3…）
                #   - 超过 keep-days 的旧日志自动清理
                logs-enabled: true
                logs-folder: logs
                log-max-size-kb: 512
                log-keep-days: 30
                log-requests: true
                """;
    }

    private static String shareBlock() {
        return """
                # ---------------------------- 主端口共用（实验性） ----------------------------
                # 某些云面板只开放一个主端口时使用，详见 help.md
                # 使用前必须把 server.properties 的 server-port 改为 mc-target-port 并重启
                share-main-port: false
                shared-port: 25565
                mc-target-port: 25566
                share-connect-timeout-ms: 5000
                """;
    }

    public record UpgradeResult(boolean changed, int oldVersion, int newVersion,
                                String oldIp, String newIp, boolean ipChanged, boolean keysAdded) {
    }
}
