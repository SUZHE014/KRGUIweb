package cn.kerong.krguiweb.config;

import cn.kerong.krguiweb.KRGUIwebPlugin;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 文本级修改 config.yml 的 share-main-port（保留注释）。 */
public final class ConfigTextUpdater {

    private static final Pattern SHARE = Pattern.compile("(?m)^share-main-port:\\s*.*$");

    private ConfigTextUpdater() {
    }

    public static void setShareMainPort(KRGUIwebPlugin plugin, boolean enabled) {
        Path file = plugin.getDataFolder().toPath().resolve("config.yml");
        if (!Files.isRegularFile(file)) {
            return;
        }
        try {
            String text = Files.readString(file, StandardCharsets.UTF_8);
            String value = "share-main-port: " + enabled;
            Matcher matcher = SHARE.matcher(text);
            if (matcher.find()) {
                text = matcher.replaceFirst(value);
            } else {
                text = text + (text.endsWith("\n") ? "" : "\n") + value + "\n";
            }
            Files.writeString(file, text, StandardCharsets.UTF_8);
        } catch (IOException e) {
            plugin.getLogger().warning("写入 share-main-port 失败: " + e.getMessage());
        }
    }
}
