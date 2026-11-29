package cn.kerong.krguiweb.listener;

import cn.kerong.krguiweb.KRGUIwebPlugin;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.event.player.PlayerQuitEvent;

/** 玩家加入/退出日志（写入 plugins/KRGUIweb/logs）。 */
public final class PlayerListener implements Listener {

    private final KRGUIwebPlugin plugin;

    public PlayerListener(KRGUIwebPlugin plugin) {
        this.plugin = plugin;
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onJoin(PlayerJoinEvent event) {
        plugin.getFileLogger().info("玩家加入: " + event.getPlayer().getName()
                + " (" + event.getPlayer().getUniqueId() + ") 当前在线="
                + plugin.getStatusService().getSnapshot().getOnline());
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onQuit(PlayerQuitEvent event) {
        plugin.getFileLogger().info("玩家退出: " + event.getPlayer().getName()
                + " (" + event.getPlayer().getUniqueId() + ")");
    }
}
