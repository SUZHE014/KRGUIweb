package cn.kerong.krguiweb.config;

import cn.kerong.krguiweb.KRGUIwebPlugin;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** 记录“已自动修改过 server-port”的标记，用于识别面板是否把端口重置回去。 */
public final class PortFixMarker {

    private static final String FILE_NAME = ".krguiweb-port-fix";

    private PortFixMarker() {
    }

    public static void write(KRGUIwebPlugin plugin, int port) {
        try {
            Files.writeString(resolve(plugin), String.valueOf(port), StandardCharsets.UTF_8);
        } catch (IOException e) {
            plugin.getLogger().warning("写入端口修复标记失败: " + e.getMessage());
        }
    }

    public static int read(KRGUIwebPlugin plugin) {
        Path file = resolve(plugin);
        if (!Files.isRegularFile(file)) {
            return -1;
        }
        try {
            return Integer.parseInt(Files.readString(file, StandardCharsets.UTF_8).trim());
        } catch (RuntimeException | IOException e) {
            return -1;
        }
    }

    public static void delete(KRGUIwebPlugin plugin) {
        try {
            Files.deleteIfExists(resolve(plugin));
        } catch (IOException ignored) {
            // 删除失败忽略
        }
    }

    private static Path resolve(KRGUIwebPlugin plugin) {
        return plugin.getDataFolder().toPath().resolve(FILE_NAME);
    }
}
