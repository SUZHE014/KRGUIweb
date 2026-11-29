package cn.kerong.krguiweb.web;

import cn.kerong.krguiweb.KRGUIwebPlugin;
import cn.kerong.krguiweb.config.WebConfig;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;

import java.lang.management.ManagementFactory;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;

/**
 * 状态采集器：定时在主线程（Folia 为全局区域线程）采集服务器数据，
 * 生成不可变快照供网页线程读取。
 */
public final class StatusService implements Runnable {

    private final KRGUIwebPlugin plugin;
    private volatile StatusSnapshot snapshot;
    private volatile int cachedTotal = -1;
    private volatile long lastTotalFetchMillis = 0L;
    private volatile long lastTpssCalcMillis = 0L;
    private volatile double cachedTps = -1.0;

    public StatusService(KRGUIwebPlugin plugin) {
        this.plugin = plugin;
        this.snapshot = collect();
    }

    public StatusSnapshot getSnapshot() {
        return snapshot;
    }

    @Override
    public void run() {
        snapshot = collect();
    }

    /** 立即刷新一次（reload / 首次启动时使用）。 */
    public void refresh() {
        snapshot = collect();
    }

    private StatusSnapshot collect() {
        WebConfig config = plugin.getWebConfig();
        int online = 0;
        int max = Bukkit.getMaxPlayers();
        List<String> players = new ArrayList<>();
        try {
            for (Player player : Bukkit.getOnlinePlayers()) {
                online++;
                if (config.getPlayerListLimit() <= 0 || players.size() < config.getPlayerListLimit()) {
                    players.add(player.getName());
                }
            }
        } catch (Throwable t) {
            // 某些混合端在启动早期调用会抛异常，按空列表处理
            plugin.getLogger().warning("读取在线玩家失败: " + t.getMessage());
        }

        int total = readTotalPlayers(config);
        double tps = readTps();
        long uptime = ManagementFactory.getRuntimeMXBean().getUptime();
        Runtime runtime = Runtime.getRuntime();
        long usedMb = (runtime.totalMemory() - runtime.freeMemory()) / 1024L / 1024L;
        long maxMb = runtime.maxMemory() / 1024L / 1024L;

        String serverName = config.getServerName();
        if (serverName == null || serverName.isBlank()) {
            serverName = cn.kerong.krguiweb.util.ServerProperties.get("server-name");
        }
        if (serverName == null || serverName.isBlank()) {
            try {
                serverName = Bukkit.getServer().getName();
            } catch (Throwable ignored) {
                serverName = "Minecraft Server";
            }
            if (serverName == null || serverName.isBlank()
                    || serverName.toLowerCase().contains("craftbukkit")
                    || serverName.toLowerCase().contains("spigot")) {
                serverName = "Minecraft Server";
            }
        }

        String motd = config.getMotd();
        if (motd == null || motd.isBlank()) {
            try {
                motd = Bukkit.getMotd();
            } catch (Throwable ignored) {
                motd = "";
            }
        }

        String mcVersion = "未知";
        try {
            mcVersion = Bukkit.getBukkitVersion();
        } catch (Throwable ignored) {
            // 保留默认值
        }

        boolean whitelist = false;
        try {
            whitelist = Bukkit.hasWhitelist();
        } catch (Throwable ignored) {
            // 忽略
        }

        return new StatusSnapshot(online, max, total, players, tps, uptime, usedMb, maxMb,
                serverName, motd, mcVersion, plugin.getDescription().getVersion(), whitelist,
                System.currentTimeMillis());
    }

    private int readTotalPlayers(WebConfig config) {
        long now = System.currentTimeMillis();
        long interval = Math.max(5L, config.getTotalPlayersRefreshSeconds()) * 1000L;
        if (cachedTotal >= 0 && now - lastTotalFetchMillis < interval) {
            return cachedTotal;
        }
        try {
            int total = 0;
            for (OfflinePlayer ignored : Bukkit.getOfflinePlayers()) {
                total++;
            }
            cachedTotal = total;
            lastTotalFetchMillis = now;
        } catch (Throwable t) {
            plugin.getLogger().warning("读取历史玩家总数失败: " + t.getMessage());
        }
        return Math.max(0, cachedTotal);
    }

    /** Paper / Purpur 提供 getTPS()；Spigot 等没有时返回 -1。 */
    private double readTps() {
        long now = System.currentTimeMillis();
        if (now - lastTpssCalcMillis < 2000L && cachedTps > 0) {
            return cachedTps;
        }
        try {
            Method method = Bukkit.getServer().getClass().getMethod("getTPS");
            Object result = method.invoke(Bukkit.getServer());
            if (result instanceof double[] values && values.length > 0) {
                cachedTps = values[0];
                lastTpssCalcMillis = now;
                return cachedTps;
            }
        } catch (Throwable ignored) {
            // 非 Paper 系服务端
        }
        return -1.0;
    }
}
