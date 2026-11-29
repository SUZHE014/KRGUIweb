package cn.kerong.krguiweb.web;

import java.util.List;

/**
 * 服务器状态快照（不可变对象）。
 * <p>由主线程（或 Folia 全局区域线程）定时生成，网页线程只读，
 * 因此不需要加锁，也不会在多线程服务端上出现并发问题。</p>
 */
public final class StatusSnapshot {

    private final int online;
    private final int max;
    private final int total;
    private final List<String> players;
    private final double tps;
    private final long uptimeMillis;
    private final long memoryUsedMb;
    private final long memoryMaxMb;
    private final String serverName;
    private final String motd;
    private final String mcVersion;
    private final String pluginVersion;
    private final boolean whitelist;
    private final long timestamp;

    public StatusSnapshot(int online, int max, int total, List<String> players,
                          double tps, long uptimeMillis, long memoryUsedMb, long memoryMaxMb,
                          String serverName, String motd, String mcVersion, String pluginVersion,
                          boolean whitelist, long timestamp) {
        this.online = online;
        this.max = max;
        this.total = total;
        this.players = List.copyOf(players);
        this.tps = tps;
        this.uptimeMillis = uptimeMillis;
        this.memoryUsedMb = memoryUsedMb;
        this.memoryMaxMb = memoryMaxMb;
        this.serverName = serverName;
        this.motd = motd;
        this.mcVersion = mcVersion;
        this.pluginVersion = pluginVersion;
        this.whitelist = whitelist;
        this.timestamp = timestamp;
    }

    public int getOnline() {
        return online;
    }

    public int getMax() {
        return max;
    }

    public int getTotal() {
        return total;
    }

    public List<String> getPlayers() {
        return players;
    }

    public double getTps() {
        return tps;
    }

    public long getUptimeMillis() {
        return uptimeMillis;
    }

    public long getMemoryUsedMb() {
        return memoryUsedMb;
    }

    public long getMemoryMaxMb() {
        return memoryMaxMb;
    }

    public String getServerName() {
        return serverName;
    }

    public String getMotd() {
        return motd;
    }

    public String getMcVersion() {
        return mcVersion;
    }

    public String getPluginVersion() {
        return pluginVersion;
    }

    public boolean isWhitelist() {
        return whitelist;
    }

    public long getTimestamp() {
        return timestamp;
    }
}
