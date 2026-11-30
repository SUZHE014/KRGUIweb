package cn.kerong.krguiweb;

import cn.kerong.krguiweb.command.KrguiwebCommand;
import cn.kerong.krguiweb.config.ConfigUpgrader;
import cn.kerong.krguiweb.config.WebConfig;
import cn.kerong.krguiweb.listener.PlayerListener;
import cn.kerong.krguiweb.log.FileLogger;
import cn.kerong.krguiweb.util.SchedulerAdapter;
import cn.kerong.krguiweb.web.StatusService;
import cn.kerong.krguiweb.web.WebServerManager;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.nio.file.Files;
import java.util.List;

/**
 * KRGUIweb 主类。
 * <p>首次启动全自动部署：生成 config.yml、webui 示例网页、help.md，
 * 然后启动内置网页服务器。适用于云面板容器，无需任何额外依赖。</p>
 */
public final class KRGUIwebPlugin extends JavaPlugin {

    private WebConfig webConfig;
    private StatusService statusService;
    private WebServerManager webServerManager;
    private SchedulerAdapter scheduler;
    private SchedulerAdapter.TaskHandle snapshotTask;
    private FileLogger fileLogger;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        ConfigUpgrader.UpgradeResult upgrade = ConfigUpgrader.upgrade(this);
        ensureFiles();
        this.webConfig = WebConfig.load(this);
        initLogger();
        logStartup(upgrade);
        if (webConfig.isPendingRestart()) {
            getLogger().warning(webConfig.getPendingRestartMessage());
            getLogger().warning("本次启动不会开启网页服务；请重启服务器后自动生效。");
        }
        if (webConfig.isFallbackActive()) {
            getLogger().warning(webConfig.getFallbackMessage());
        }

        this.statusService = new StatusService(this);
        this.scheduler = new SchedulerAdapter(this);

        long periodTicks = Math.max(20L, webConfig.getSnapshotIntervalSeconds() * 20L);
        this.snapshotTask = scheduler.scheduleRepeating(statusService, 20L, periodTicks);

        startWebServer();

        KrguiwebCommand executor = new KrguiwebCommand(this);
        for (String name : List.of("krgweb", "krguiweb")) {
            PluginCommand command = getCommand(name);
            if (command != null) {
                command.setExecutor(executor);
                command.setTabCompleter(executor);
            }
        }
        getServer().getPluginManager().registerEvents(new PlayerListener(this), this);

        getLogger().info("KRGUIweb v" + getDescription().getVersion() + " 已加载"
                + (scheduler.isFolia() ? "（Folia 多线程模式）" : "（标准 Bukkit 调度）"));
    }

    @Override
    public void onDisable() {
        if (snapshotTask != null) {
            snapshotTask.cancel();
            snapshotTask = null;
        }
        if (webServerManager != null) {
            webServerManager.stop();
            webServerManager = null;
        }
        if (fileLogger != null) {
            fileLogger.info("KRGUIweb 已关闭");
            fileLogger.close();
            fileLogger = null;
        }
        getLogger().info("KRGUIweb 已关闭");
    }

    /** 首次启动生成默认文件（已存在则不覆盖）。 */
    private void ensureFiles() {
        try {
            Files.createDirectories(getDataFolder().toPath());
        } catch (IOException e) {
            getLogger().warning("无法创建插件目录: " + e.getMessage());
        }
        saveResourceIfMissing("webui/index.html");
        saveResourceIfMissing("webui/style.css");
        saveResourceIfMissing("webui/live.js");
        saveResourceIfMissing("webui/404.html");
        saveResourceIfMissing("help.md");
    }

    private void saveResourceIfMissing(String resource) {
        try {
            if (!Files.exists(getDataFolder().toPath().resolve(resource))) {
                saveResource(resource, false);
            }
        } catch (Throwable t) {
            getLogger().warning("生成默认文件失败 " + resource + ": " + t.getMessage());
        }
    }

    /** 初始化文件日志（reload 时会重新创建，应用新的目录/大小/保留天数）。 */
    private void initLogger() {
        if (fileLogger != null) {
            fileLogger.close();
            fileLogger = null;
        }
        fileLogger = new FileLogger(webConfig.getLogsFolder(),
                webConfig.getLogMaxSizeKb(), webConfig.getLogKeepDays());
        if (!webConfig.isLogsEnabled()) {
            getLogger().info("文件日志已关闭 (logs-enabled: false)");
            return;
        }
        fileLogger.start();
        if (fileLogger.isEnabled()) {
            fileLogger.info("日志系统启动: " + webConfig.getLogsFolder()
                    + "（单文件上限 " + webConfig.getLogMaxSizeKb() + "KB，保留 "
                    + webConfig.getLogKeepDays() + " 天）");
        } else {
            getLogger().warning("无法创建日志目录: " + webConfig.getLogsFolder());
        }
    }

    private void logStartup(ConfigUpgrader.UpgradeResult upgrade) {
        fileLogger.info("KRGUIweb v" + getDescription().getVersion() + " 启用");
        fileLogger.info("配置: ip=" + webConfig.getIp()
                + ", port=" + webConfig.getPort()
                + ", share-main-port=" + webConfig.getShareMode()
                + " (effective=" + webConfig.isShareMainPort() + ")"
                + ", server-port=" + webConfig.getServerPort()
                + ", mc-target-port=" + webConfig.getMcTargetPort()
                + ", internal-http-port=" + webConfig.getInternalHttpPort()
                + ", webui=" + webConfig.getWebuiFolder()
                + ", logs=" + webConfig.getLogsFolder());
        if (upgrade.changed()) {
            fileLogger.info("配置升级: config-version " + upgrade.oldVersion()
                    + " -> " + upgrade.newVersion());
            if (upgrade.ipChanged()) {
                fileLogger.info("配置升级: ip " + upgrade.oldIp() + " -> " + upgrade.newIp()
                        + "（旧默认自动升级）");
            }
            if (upgrade.keysAdded()) {
                fileLogger.info("配置升级: 已补充新增配置键（logs / 主端口共用）");
            }
        }
        if (webConfig.getShareMode() == cn.kerong.krguiweb.config.WebConfig.ShareMode.AUTO
                && !webConfig.isShareMainPort()) {
            fileLogger.info("share-main-port=auto 判断为关闭（port=" + webConfig.getPort()
                    + " 与 server-port=" + webConfig.getServerPort() + " 不同）；"
                    + "如面板只有一个主端口，请把 share-main-port 设为 true。");
        }
        if (webConfig.isShareMainPort()) {
            if (webConfig.isPendingRestart()) {
                fileLogger.info("主端口共用: " + webConfig.getSharedIp() + ":" + webConfig.getSharedPort()
                        + "（等待重启后启用）");
            } else {
                fileLogger.info("主端口共用: " + webConfig.getSharedIp() + ":" + webConfig.getSharedPort()
                        + " -> HTTP 127.0.0.1:" + webConfig.getInternalHttpPort()
                        + " / MC 127.0.0.1:" + webConfig.getMcTargetPort());
            }
            if ("127.0.0.1".equals(webConfig.getIp())) {
                fileLogger.warn("主端口共用已开启，但 ip 是 127.0.0.1，面板无法访问；请保持默认 0.0.0.0");
            }
        }
        if (webConfig.isPendingRestart()) {
            fileLogger.warn(webConfig.getPendingRestartMessage());
        }
        if (webConfig.isFallbackActive()) {
            fileLogger.warn(webConfig.getFallbackMessage());
            fileLogger.info("网页回退端口: " + webConfig.getHttpPort());
        }
    }

    /** 启动网页服务（失败不会影响服务器运行，只记录原因）。 */
    public void startWebServer() {
        if (webConfig.isPendingRestart()) {
            getLogger().info("主端口共用等待重启，本次不启动网页服务。");
            fileLogger.info("主端口共用等待重启，本次不启动网页服务。");
            return;
        }
        if (!webConfig.isEnabled()) {
            if (webServerManager != null) {
                webServerManager.stop();
                webServerManager = null;
            }
            getLogger().info("网页服务已在配置中关闭 (enabled: false)");
            fileLogger.info("网页服务已在配置中关闭 (enabled: false)");
            return;
        }
        if (webServerManager != null) {
            webServerManager.stop();
        }
        webServerManager = new WebServerManager(this, webConfig, statusService, fileLogger);
        try {
            webServerManager.start();
        } catch (IOException | IllegalArgumentException e) {
            webServerManager = null;
            getLogger().warning("网页服务启动失败：" + e.getMessage());
            fileLogger.error("网页服务启动失败: " + e.getMessage());
            getLogger().warning("请检查 config.yml 中的 ip / port：");
            fileLogger.warn("请检查 config.yml 中的 ip / port：");
            getLogger().warning("  1) 端口是否被其他程序占用（换一个端口再试）");
            fileLogger.warn("  1) 端口是否被其他程序占用（换一个端口再试）");
            getLogger().warning("  2) 云面板是否已申请开放该端口");
            fileLogger.warn("  2) 云面板是否已申请开放该端口");
            getLogger().warning("  3) 主端口共用模式需把 server-port 改为 mc-target-port 并重启");
            fileLogger.warn("  3) 主端口共用模式需把 server-port 改为 mc-target-port 并重启");
            getLogger().warning("修改后执行 /krgweb reload 重新启动网页服务");
            fileLogger.warn("修改后执行 /krgweb reload 重新启动网页服务");
        }
    }

    /** 重载配置并重启网页服务。 */
    public void reloadPlugin() {
        reloadConfig();
        ConfigUpgrader.UpgradeResult upgrade = ConfigUpgrader.upgrade(this);
        this.webConfig = WebConfig.load(this);
        ensureFiles();
        initLogger();

        if (upgrade.changed()) {
            fileLogger.info("配置升级: config-version " + upgrade.oldVersion()
                    + " -> " + upgrade.newVersion());
            if (upgrade.ipChanged()) {
                fileLogger.info("配置升级: ip " + upgrade.oldIp() + " -> " + upgrade.newIp());
            }
        }

        statusService.refresh();
        if (snapshotTask != null) {
            snapshotTask.cancel();
            snapshotTask = null;
        }
        long periodTicks = Math.max(20L, webConfig.getSnapshotIntervalSeconds() * 20L);
        snapshotTask = scheduler.scheduleRepeating(statusService, 20L, periodTicks);

        startWebServer();
        fileLogger.info("配置已重载，网页服务已重启");
    }

    public WebConfig getWebConfig() {
        return webConfig;
    }

    public StatusService getStatusService() {
        return statusService;
    }

    public WebServerManager getWebServerManager() {
        return webServerManager;
    }

    public SchedulerAdapter getScheduler() {
        return scheduler;
    }

    public FileLogger getFileLogger() {
        return fileLogger;
    }
}
