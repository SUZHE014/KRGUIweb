package cn.kerong.krguiweb.util;

import org.bukkit.Bukkit;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * 读取 server.properties（Properties 格式会自动处理 Unicode 转义），
 * 用于在用户未配置 server-name 时回退到服务端名称。
 */
public final class ServerProperties {

    private static volatile Properties cache;
    private static volatile long loadedAtMillis;

    private ServerProperties() {
    }

    public static String get(String key) {
        Properties properties = load();
        String value = properties.getProperty(key, "");
        return value == null ? "" : value.trim();
    }

    /** 使缓存失效（修改 server.properties 后调用）。 */
    public static void invalidate() {
        cache = null;
        loadedAtMillis = 0L;
    }

    private static Properties load() {
        long now = System.currentTimeMillis();
        Properties current = cache;
        if (current != null && now - loadedAtMillis < 30_000L) {
            return current;
        }
        Properties properties = new Properties();
        Path file = resolveFile();
        if (file != null && Files.isRegularFile(file)) {
            try (InputStream input = Files.newInputStream(file)) {
                properties.load(input);
            } catch (IOException ignored) {
                // 读取失败时返回空属性，不影响插件运行
            }
        }
        cache = properties;
        loadedAtMillis = now;
        return properties;
    }

    private static Path resolveFile() {
        try {
            if (Bukkit.getWorldContainer() != null) {
                return Bukkit.getWorldContainer().toPath().resolve("server.properties");
            }
        } catch (Throwable ignored) {
            // 某些服务端在启动早期可能不可用
        }
        return Path.of("server.properties");
    }
}
