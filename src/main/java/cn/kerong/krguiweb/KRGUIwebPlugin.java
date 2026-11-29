package cn.kerong.krguiweb;

import cn.kerong.krguiweb.command.KrguiwebCommand;
import cn.kerong.krguiweb.config.WebConfig;
import cn.kerong.krguiweb.util.SchedulerAdapter;
import cn.kerong.krguiweb.web.StatusService;
import cn.kerong.krguiweb.web.WebServerManager;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.java.JavaPlugin;

import java.io.IOException;
import java.nio.file.Files;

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

    @Override
    public void onEnable() {
        saveDefaultConfig();
        ensureFiles();
        this.webConfig = WebConfig.load(this);
        this.statusService = new StatusService(this);
        this.scheduler = new SchedulerAdapter(this);

        long periodTicks = Math.max(20L, webConfig.getSnapshotIntervalSeconds() * 20L);
        this.snapshotTask = scheduler.scheduleRepeating(statusService, 20L, periodTicks);

        startWebServer();

        PluginCommand command = getCommand("krguiweb");
        if (command != null) {
            KrguiwebCommand executor = new KrguiwebCommand(this);
            command.setExecutor(executor);
            command.setTabCompleter(executor);
        }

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

    /** 启动网页服务（失败不会影响服务器运行，只记录原因）。 */
    public void startWebServer() {
        if (!webConfig.isEnabled()) {
            if (webServerManager != null) {
                webServerManager.stop();
                webServerManager = null;
            }
            getLogger().info("网页服务已在配置中关闭 (enabled: false)");
            return;
        }
        if (webServerManager != null) {
            webServerManager.stop();
        }
        webServerManager = new WebServerManager(this, webConfig, statusService);
        try {
            webServerManager.start();
        } catch (IOException | IllegalArgumentException e) {
            webServerManager = null;
            getLogger().warning("网页服务启动失败：" + e.getMessage());
            getLogger().warning("请检查 config.yml 中的 ip / port：");
            getLogger().warning("  1) 端口是否被其他程序占用（换一个端口再试）");
            getLogger().warning("  2) 云面板是否已申请开放该端口");
            getLogger().warning("  3) 容器内需要外网访问时，ip 建议填 0.0.0.0");
            getLogger().warning("修改后执行 /krguiweb reload 重新启动网页服务");
        }
    }

    /** 重载配置并重启网页服务。 */
    public void reloadPlugin() {
        reloadConfig();
        this.webConfig = WebConfig.load(this);
        ensureFiles();
        statusService.refresh();

        if (snapshotTask != null) {
            snapshotTask.cancel();
            snapshotTask = null;
        }
        long periodTicks = Math.max(20L, webConfig.getSnapshotIntervalSeconds() * 20L);
        snapshotTask = scheduler.scheduleRepeating(statusService, 20L, periodTicks);

        startWebServer();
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
}
