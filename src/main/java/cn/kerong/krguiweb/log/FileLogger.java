package cn.kerong.krguiweb.log;

import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Stream;

/**
 * 文件日志：每天一个文件，单文件超过指定大小自动新建，过期日志自动清理。
 * 线程安全；写入失败时自动关闭，避免影响服务器主线程。
 */
public final class FileLogger {

    private static final DateTimeFormatter FILE_DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd");
    private static final DateTimeFormatter LINE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS");
    private static final String PREFIX = "krguiweb-";

    private final Path folder;
    private final long maxFileBytes;
    private final int keepDays;
    private final Object lock = new Object();
    private final AtomicBoolean enabled = new AtomicBoolean(false);
    private BufferedWriter writer;
    private LocalDate currentDate;
    private Path currentFile;
    private int fileIndex;

    public FileLogger(Path folder, int maxFileSizeKb, int keepDays) {
        this.folder = folder;
        this.maxFileBytes = Math.max(16, maxFileSizeKb) * 1024L;
        this.keepDays = Math.max(0, keepDays);
    }

    public void start() {
        synchronized (lock) {
            try {
                Files.createDirectories(folder);
                cleanOldLogs();
                openFile(LocalDate.now(), 0);
                enabled.set(true);
            } catch (IOException e) {
                enabled.set(false);
                closeQuietly();
            }
        }
    }

    public boolean isEnabled() {
        return enabled.get();
    }

    public Path getFolder() {
        return folder;
    }

    public void info(String message) {
        log("INFO", message);
    }

    public void warn(String message) {
        log("WARN", message);
    }

    public void error(String message) {
        log("ERROR", message);
    }

    public void debug(String message) {
        log("DEBUG", message);
    }

    private void log(String level, String message) {
        if (!enabled.get()) {
            return;
        }
        synchronized (lock) {
            if (!enabled.get()) {
                return;
            }
            try {
                ensureFile();
                if (writer == null) {
                    return;
                }
                writer.write(LINE_TIME.format(LocalDateTime.now()));
                writer.write(" [");
                writer.write(level);
                writer.write("] ");
                writer.write(message == null ? "" : message);
                writer.newLine();
                writer.flush();
            } catch (IOException e) {
                enabled.set(false);
                closeQuietly();
            }
        }
    }

    private void ensureFile() throws IOException {
        LocalDate today = LocalDate.now();
        if (currentDate == null || !currentDate.equals(today)) {
            currentDate = today;
            fileIndex = 0;
            openFile(today, 0);
            return;
        }
        if (currentFile != null && Files.size(currentFile) >= maxFileBytes) {
            fileIndex++;
            openFile(today, fileIndex);
        }
    }

    private void openFile(LocalDate date, int index) throws IOException {
        closeQuietly();
        Path file = fileName(date, index);
        while (Files.exists(file) && Files.size(file) >= maxFileBytes) {
            index++;
            file = fileName(date, index);
        }
        currentFile = file;
        writer = Files.newBufferedWriter(file, StandardCharsets.UTF_8,
                StandardOpenOption.CREATE, StandardOpenOption.APPEND);
    }

    private Path fileName(LocalDate date, int index) {
        String base = PREFIX + date.format(FILE_DATE);
        String name = index == 0 ? base + ".log" : base + "-" + index + ".log";
        return folder.resolve(name);
    }

    private void cleanOldLogs() {
        if (keepDays <= 0) {
            return;
        }
        LocalDate threshold = LocalDate.now().minusDays(keepDays);
        try (Stream<Path> stream = Files.list(folder)) {
            stream.filter(Files::isRegularFile)
                    .filter(path -> path.getFileName().toString().startsWith(PREFIX))
                    .forEach(path -> {
                        LocalDate date = parseDate(path.getFileName().toString());
                        if (date != null && date.isBefore(threshold)) {
                            try {
                                Files.deleteIfExists(path);
                            } catch (IOException ignored) {
                                // 删除失败不影响使用
                            }
                        }
                    });
        } catch (IOException ignored) {
            // 清理失败不影响使用
        }
    }

    private LocalDate parseDate(String name) {
        if (!name.startsWith(PREFIX)) {
            return null;
        }
        String value = name.substring(PREFIX.length());
        int suffix = value.indexOf('-', 10);
        if (suffix > 0) {
            value = value.substring(0, suffix);
        } else if (value.endsWith(".log")) {
            value = value.substring(0, value.length() - 4);
        }
        try {
            return LocalDate.parse(value);
        } catch (RuntimeException e) {
            return null;
        }
    }

    public void close() {
        synchronized (lock) {
            enabled.set(false);
            closeQuietly();
        }
    }

    private void closeQuietly() {
        if (writer != null) {
            try {
                writer.flush();
                writer.close();
            } catch (IOException ignored) {
                // 关闭失败忽略
            }
            writer = null;
        }
    }
}
