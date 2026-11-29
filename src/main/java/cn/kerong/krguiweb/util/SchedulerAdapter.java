package cn.kerong.krguiweb.util;

import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;

import java.lang.reflect.Method;

/**
 * 跨服务端调度适配器。
 * <p>普通 Bukkit / Spigot / Paper / 混合端 使用 Bukkit.getScheduler()；
 * Folia 等多线程服务端通过反射调用其 GlobalRegionScheduler，
 * 从而在 Folia 上也能安全地定时采集服务器状态。</p>
 */
public final class SchedulerAdapter {

    private final Plugin plugin;
    private final boolean folia;
    private Object foliaScheduler;
    private Method runAtFixedRateMethod;

    public SchedulerAdapter(Plugin plugin) {
        this.plugin = plugin;
        this.folia = detectFolia();
        if (folia) {
            try {
                Class<?> bukkitClass = Class.forName("org.bukkit.Bukkit");
                Method getter = bukkitClass.getMethod("getGlobalRegionScheduler");
                this.foliaScheduler = getter.invoke(null);
                Class<?> schedulerClass = Class.forName(
                        "io.github.papermc.paper.threadedregions.scheduler.FoliaGlobalRegionScheduler");
                this.runAtFixedRateMethod = schedulerClass.getMethod(
                        "runAtFixedRate", Plugin.class, Runnable.class, long.class, long.class);
            } catch (Throwable t) {
                throw new IllegalStateException("Folia 调度器初始化失败: " + t.getMessage(), t);
            }
        }
    }

    public static boolean detectFolia() {
        try {
            Class.forName("io.github.papermc.paper.threadedregions.scheduler.FoliaGlobalRegionScheduler");
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public boolean isFolia() {
        return folia;
    }

    /** 启动周期任务，返回可用于取消的句柄。 */
    public TaskHandle scheduleRepeating(Runnable task, long delayTicks, long periodTicks) {
        if (folia) {
            try {
                Object scheduled = runAtFixedRateMethod.invoke(foliaScheduler, plugin, task, delayTicks, periodTicks);
                return () -> {
                    try {
                        Method cancel = scheduled.getClass().getMethod("cancel");
                        cancel.invoke(scheduled);
                    } catch (Throwable ignored) {
                        // 任务可能已取消
                    }
                };
            } catch (Throwable t) {
                throw new IllegalStateException("Folia 定时任务启动失败: " + t.getMessage(), t);
            }
        }
        BukkitTask bukkitTask = Bukkit.getScheduler().runTaskTimer(plugin, task, delayTicks, periodTicks);
        return bukkitTask::cancel;
    }

    @FunctionalInterface
    public interface TaskHandle {
        void cancel();
    }
}
