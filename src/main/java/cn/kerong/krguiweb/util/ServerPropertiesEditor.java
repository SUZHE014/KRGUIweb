package cn.kerong.krguiweb.util;

import org.bukkit.Bukkit;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * server.properties 的 server-port 读写工具（文本级替换，保留原有注释与其他配置）。
 * 用于主端口共用时把 MC 服务端挪到内部端口。
 */
public final class ServerPropertiesEditor {

    private static final Pattern SERVER_PORT = Pattern.compile("(?m)^server-port\\s*=.*$");
    private static final DateTimeFormatter BACKUP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

    private ServerPropertiesEditor() {
    }

    public static int getServerPort() {
        try {
            return Integer.parseInt(ServerProperties.get("server-port"));
        } catch (RuntimeException e) {
            return -1;
        }
    }

    public static boolean setServerPort(int newPort) {
        Path file = resolveFile();
        if (file == null || !Files.isRegularFile(file)) {
            return false;
        }
        try {
            String text = Files.readString(file, StandardCharsets.ISO_8859_1);
            Matcher matcher = SERVER_PORT.matcher(text);
            String updated;
            if (matcher.find()) {
                updated = matcher.replaceFirst("server-port=" + newPort);
            } else {
                updated = text + (text.endsWith("\n") ? "" : "\n") + "server-port=" + newPort + "\n";
            }
            Path backup = file.resolveSibling(
                    "server.properties.bak-krguiweb-" + LocalDateTime.now().format(BACKUP));
            Files.copy(file, backup, StandardCopyOption.REPLACE_EXISTING);
            Files.writeString(file, updated, StandardCharsets.ISO_8859_1);
            ServerProperties.invalidate();
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    private static Path resolveFile() {
        try {
            if (Bukkit.getWorldContainer() != null) {
                return Bukkit.getWorldContainer().toPath().resolve("server.properties");
            }
        } catch (Throwable ignored) {
            // 启动早期可能不可用
        }
        return Path.of("server.properties");
    }
}
