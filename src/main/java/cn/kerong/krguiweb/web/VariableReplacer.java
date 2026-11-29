package cn.kerong.krguiweb.web;

import cn.kerong.krguiweb.config.WebConfig;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 网页变量替换器：把 {变量名} 替换成实时数据。
 * 变量名不区分大小写；未知的变量保持原样，方便在网页里排查拼写。
 */
public final class VariableReplacer {

    private static final Pattern PLACEHOLDER = Pattern.compile("\\{([a-zA-Z0-9_-]+)}");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");

    private VariableReplacer() {
    }

    public static String replace(String input, StatusSnapshot snapshot, WebConfig config) {
        if (input == null || input.isEmpty() || snapshot == null) {
            return input == null ? "" : input;
        }
        Map<String, String> values = new HashMap<>();
        values.put("online_players", String.valueOf(snapshot.getOnline()));
        values.put("online", String.valueOf(snapshot.getOnline()));
        values.put("player_count", String.valueOf(snapshot.getOnline()));
        values.put("max_players", String.valueOf(snapshot.getMax()));
        values.put("total_players", String.valueOf(snapshot.getTotal()));
        values.put("player_list", formatPlayerList(snapshot, config, true));
        values.put("player_names", formatPlayerNames(snapshot, config));
        values.put("server_name", escape(snapshot.getServerName()));
        values.put("motd", escape(stripColor(snapshot.getMotd())));
        values.put("mc_address", escape(config.getMcAddress()));
        values.put("mc_version", escape(snapshot.getMcVersion()));
        values.put("plugin_version", escape(snapshot.getPluginVersion()));
        values.put("tps", snapshot.getTps() >= 0 ? String.format(Locale.ROOT, "%.1f", snapshot.getTps()) : "N/A");
        values.put("uptime", formatUptime(snapshot.getUptimeMillis()));
        values.put("memory_used_mb", String.valueOf(snapshot.getMemoryUsedMb()));
        values.put("memory_max_mb", String.valueOf(snapshot.getMemoryMaxMb()));
        values.put("whitelist", snapshot.isWhitelist() ? "开启" : "关闭");
        values.put("date", LocalDateTime.now().format(DATE));
        values.put("time", LocalDateTime.now().format(TIME));
        values.put("website_url", escape(config.getPublicAddress()));
        values.put("server_ip", escape(config.getIp()));
        values.put("server_port", String.valueOf(config.getPort()));
        values.put("timestamp", String.valueOf(snapshot.getTimestamp()));

        for (Map.Entry<String, String> entry : config.getCustomVariables().entrySet()) {
            values.putIfAbsent("custom_" + entry.getKey(), escape(entry.getValue()));
        }

        Matcher matcher = PLACEHOLDER.matcher(input);
        StringBuilder result = new StringBuilder(input.length() + 64);
        while (matcher.find()) {
            String key = matcher.group(1).toLowerCase(Locale.ROOT);
            String value = values.get(key);
            if (value != null) {
                matcher.appendReplacement(result, Matcher.quoteReplacement(value));
            } else {
                matcher.appendReplacement(result, Matcher.quoteReplacement(matcher.group(0)));
            }
        }
        matcher.appendTail(result);
        return result.toString();
    }

    private static String formatPlayerList(StatusSnapshot snapshot, WebConfig config, boolean html) {
        String style = config.getPlayerListStyle();
        if ("comma".equals(style) || "plain".equals(style)) {
            String separator = "comma".equals(style) ? ", " : " ";
            return String.join(separator, snapshot.getPlayers().stream().map(VariableReplacer::escape).toList());
        }
        StringBuilder builder = new StringBuilder();
        for (String name : snapshot.getPlayers()) {
            builder.append("<li>").append(escape(name)).append("</li>\n");
        }
        return builder.toString();
    }

    private static String formatPlayerNames(StatusSnapshot snapshot, WebConfig config) {
        return String.join(", ", snapshot.getPlayers().stream().map(VariableReplacer::escape).toList());
    }

    public static String formatUptime(long millis) {
        long totalSeconds = Math.max(0, millis / 1000L);
        long days = totalSeconds / 86400L;
        long hours = (totalSeconds % 86400L) / 3600L;
        long minutes = (totalSeconds % 3600L) / 60L;
        long seconds = totalSeconds % 60L;
        if (days > 0) {
            return days + "天" + hours + "小时" + minutes + "分" + seconds + "秒";
        }
        if (hours > 0) {
            return hours + "小时" + minutes + "分" + seconds + "秒";
        }
        if (minutes > 0) {
            return minutes + "分" + seconds + "秒";
        }
        return seconds + "秒";
    }

    public static String escape(String text) {
        if (text == null) {
            return "";
        }
        return text.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;");
    }

    public static String stripColor(String text) {
        if (text == null) {
            return "";
        }
        return text.replaceAll("§[0-9a-fk-orA-FK-OR]", "");
    }
}
