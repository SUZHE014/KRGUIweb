package cn.kerong.krguiweb.config;

import cn.kerong.krguiweb.KRGUIwebPlugin;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 配置升级器（文本级合并，保留中文注释）：
 * <ul>
 *   <li>0.0.0.1 → 0.0.0.2：旧默认 ip 127.0.0.1 自动升级为 0.0.0.0（用户自改的 ip 不动）</li>
 *   <li>0.0.0.2 → 0.0.0.3：share-main-port false/缺失 → auto；shared-port 废弃；
 *       mc-target-port 旧默认 25566 → 0（自动）；补 internal-http-port / auto-fix-server-port</li>
 *   <li>自动补 logs / 主端口共用配置键</li>
 * </ul>
 */
public final class ConfigUpgrader {

    public static final int CURRENT_CONFIG_VERSION = 4;

    private static final Pattern VERSION_PATTERN = Pattern.compile("(?m)^config-version:\\s*(\\d+)\\s*$");
    private static final Pattern IP_PATTERN = Pattern.compile("(?m)^ip:\\s*(.*?)\\s*$");
    private static final Pattern SHARE_PATTERN = Pattern.compile("(?m)^share-main-port:\\s*(.*?)\\s*$");
    private static final Pattern SHARED_PORT_PATTERN = Pattern.compile("(?m)^shared-port:\\s*.*$");
    private static final Pattern MC_TARGET_PATTERN = Pattern.compile("(?m)^mc-target-port:\\s*(.*?)\\s*$");
    private static final String INSERT_BEFORE = "# 是否开启网页服务";

    private ConfigUpgrader() {
    }

    public static UpgradeResult upgrade(KRGUIwebPlugin plugin) {
        Path file = plugin.getDataFolder().toPath().resolve("config.yml");
        if (!Files.isRegularFile(file)) {
            return new UpgradeResult(false, CURRENT_CONFIG_VERSION, CURRENT_CONFIG_VERSION,
                    "", "", false, false);
        }

        String text;
        try {
            text = Files.readString(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            plugin.getLogger().warning("读取 config.yml 失败，跳过配置升级: " + e.getMessage());
            return new UpgradeResult(false, CURRENT_CONFIG_VERSION, CURRENT_CONFIG_VERSION,
                    "", "", false, false);
        }

        int oldVersion = parseVersion(text);
        String oldIp = parseIp(text);
        String newIp = oldIp == null ? "" : oldIp;
        boolean ipChanged = false;
        boolean keysAdded = false;
        boolean changed = false;
        boolean rewritten = false;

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
            changed = true;
        }

        if (oldVersion < 3) {
            if (!text.contains("share-main-port:")) {
                // 0.0.0.1 配置：整块追加主端口共用（正式功能）
                text = appendBlock(text, shareBlock());
                keysAdded = true;
            } else {
                // 0.0.0.2 配置：false/缺失 -> auto，true 保持
                Matcher shareMatcher = SHARE_PATTERN.matcher(text);
                if (shareMatcher.find()) {
                    String value = shareMatcher.group(1).trim().toLowerCase(java.util.Locale.ROOT);
                    boolean isTrue = "true".equals(value) || "yes".equals(value) || "on".equals(value);
                    if (!isTrue) {
                        text = shareMatcher.replaceFirst("share-main-port: auto");
                    }
                }
                // 旧 shared-port 废弃
                text = SHARED_PORT_PATTERN.matcher(text)
                        .replaceFirst("# shared-port 已废弃：公共端口统一使用 port");
                // 旧默认 mc-target-port 25566 -> 0（自动）
                Matcher mcMatcher = MC_TARGET_PATTERN.matcher(text);
                if (mcMatcher.find()) {
                    if ("25566".equals(mcMatcher.group(1).trim())) {
                        text = mcMatcher.replaceFirst("mc-target-port: 0");
                    }
                } else {
                    text = insertAfterKey(text, "share-main-port", "mc-target-port: 0");
                    keysAdded = true;
                }
                if (!text.contains("internal-http-port:")) {
                    text = insertAfterKey(text, "mc-target-port", "internal-http-port: 0");
                    keysAdded = true;
                }
                if (!text.contains("auto-fix-server-port:")) {
                    text = insertAfterKey(text, "internal-http-port", "auto-fix-server-port: true");
                    keysAdded = true;
                }
                if (!text.contains("share-connect-timeout-ms:")) {
                    text = insertAfterKey(text, "auto-fix-server-port", "share-connect-timeout-ms: 5000");
                    keysAdded = true;
                }
            }

            Matcher versionMatcher = VERSION_PATTERN.matcher(text);
            if (versionMatcher.find()) {
                text = versionMatcher.replaceFirst("config-version: " + CURRENT_CONFIG_VERSION);
            } else {
                text = insertBefore(text, "config-version: " + CURRENT_CONFIG_VERSION);
            }
            changed = true;
        }

        if (oldVersion < 4) {
            rewritten = ConfigRewriter.rewrite(plugin);
            changed = true;
        }

        if (!text.contains("logs-enabled:")) {
            text = appendBlock(text, logsBlock());
            keysAdded = true;
            changed = true;
        }

        if (changed && !rewritten) {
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

    private static String insertAfterKey(String text, String key, String lines) {
        Pattern pattern = Pattern.compile("(?m)^" + Pattern.quote(key) + ":.*$");
        Matcher matcher = pattern.matcher(text);
        if (!matcher.find()) {
            return text + "\n" + lines + "\n";
        }
        int end = matcher.end();
        return text.substring(0, end) + "\n" + lines + text.substring(end);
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

    private static String shareBlock() {
        return """
                # ---------------------------- 主端口共用（正式功能） ----------------------------
                # auto = 自动判断（推荐）；true = 强制开启；false = 关闭
                # 开启后网页和 MC 共用面板主端口，详见 help.md
                share-main-port: auto
                internal-http-port: 0
                mc-target-port: 0
                auto-fix-server-port: true
                share-connect-timeout-ms: 5000
                """;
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

    public record UpgradeResult(boolean changed, int oldVersion, int newVersion,
                                String oldIp, String newIp, boolean ipChanged, boolean keysAdded) {
    }
}
