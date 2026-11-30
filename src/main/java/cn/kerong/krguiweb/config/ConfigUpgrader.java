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
 *   <li>0.0.0.1：旧默认 ip 127.0.0.1 自动升级为 0.0.0.0（用户自改的 ip 不动）</li>
 *   <li>任何低于 5 的版本：重写为 0.0.0.5 精简版配置，
 *       删除主端口共用相关的全部配置键（share-main-port、internal-http-port、
 *       mc-target-port、auto-fix-server-port、fallback-web-port、share-connect-timeout-ms
 *       以及废弃的 shared-port），保留用户已填的值</li>
 * </ul>
 */
public final class ConfigUpgrader {

    public static final int CURRENT_CONFIG_VERSION = 5;

    private static final Pattern VERSION_PATTERN = Pattern.compile("(?m)^config-version:\\s*(\\d+)\\s*$");
    private static final Pattern IP_PATTERN = Pattern.compile("(?m)^ip:\\s*(.*?)\\s*$");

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
        boolean changed = false;
        boolean rewritten = false;

        // 0.0.0.1：旧默认 ip 127.0.0.1 -> 0.0.0.0（用户自改的 ip 不动）
        if (oldVersion < 2) {
            if (oldIp == null || oldIp.isBlank() || "127.0.0.1".equals(oldIp)) {
                newIp = "0.0.0.0";
                Matcher ipMatcher = IP_PATTERN.matcher(text);
                if (ipMatcher.find()) {
                    text = ipMatcher.replaceFirst("ip: 0.0.0.0");
                    text = replaceIpComment(text);
                } else {
                    text = "ip: 0.0.0.0\n" + text;
                }
                ipChanged = true;
            }
            changed = true;
        }

        // 低于 5 的版本：重写为 0.0.0.5 精简版（删除主端口共用配置，保留用户值）
        if (oldVersion < 5) {
            if (ipChanged) {
                try {
                    Files.writeString(file, text, StandardCharsets.UTF_8);
                } catch (IOException e) {
                    plugin.getLogger().warning("写入升级后的 config.yml 失败: " + e.getMessage());
                }
            }
            rewritten = ConfigRewriter.rewrite(plugin);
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
                oldIp == null ? "" : oldIp, newIp, ipChanged, oldVersion < 5);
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

    public record UpgradeResult(boolean changed, int oldVersion, int newVersion,
                                String oldIp, String newIp, boolean ipChanged, boolean keysRemoved) {
    }
}
