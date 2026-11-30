package cn.kerong.krguiweb.command;

import cn.kerong.krguiweb.KRGUIwebPlugin;
import org.bukkit.ChatColor;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** KRGUIweb 管理命令：/krgweb status|reload|help（兼容 /krguiweb）。 */
public final class KrguiwebCommand implements CommandExecutor, TabCompleter {

    private final KRGUIwebPlugin plugin;

    public KrguiwebCommand(KRGUIwebPlugin plugin) {
        this.plugin = plugin;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (!sender.hasPermission("krguiweb.admin")) {
            sender.sendMessage(ChatColor.RED + "你没有权限使用 KRGUIweb 管理命令。");
            return true;
        }
        String sub = args.length == 0 ? "status" : args[0].toLowerCase(java.util.Locale.ROOT);
        switch (sub) {
            case "reload", "重载" -> {
                plugin.reloadPlugin();
                sender.sendMessage(ChatColor.GREEN + "KRGUIweb 配置已重载，网页服务已重启。");
                sendStatus(sender);
            }
            case "status", "状态" -> sendStatus(sender);
            case "help", "帮助", "?" -> sendHelp(sender);
            default -> {
                sender.sendMessage(ChatColor.RED + "未知子命令: " + sub);
                sendHelp(sender);
            }
        }
        return true;
    }

    private void sendStatus(CommandSender sender) {
        var config = plugin.getWebConfig();
        var manager = plugin.getWebServerManager();
        boolean running = manager != null && manager.isRunning();
        sender.sendMessage(ChatColor.GOLD + "===== KRGUIweb v"
                + plugin.getDescription().getVersion() + " =====");
        sender.sendMessage(ChatColor.GRAY + "网页服务: "
                + (config.isPendingRestart()
                        ? ChatColor.YELLOW + "等待重启（主端口共用需重启服务器）"
                        : running ? ChatColor.GREEN + "运行中" : ChatColor.RED + "未运行"));
        if (config.isPendingRestart()) {
            sender.sendMessage(ChatColor.YELLOW + config.getPendingRestartMessage());
        }
        if (config.isFallbackActive()) {
            sender.sendMessage(ChatColor.GRAY + "主端口共用: " + ChatColor.YELLOW + "已回退到端口 "
                    + config.getHttpPort());
            sender.sendMessage(ChatColor.YELLOW + config.getFallbackMessage());
        }
        sender.sendMessage(ChatColor.GRAY + "访问地址: " + ChatColor.WHITE
                + (running ? manager.getAddress() : config.getPublicAddress()));
        if (config.isShareMainPort()) {
            sender.sendMessage(ChatColor.GRAY + "主端口共用: " + ChatColor.GREEN + "开启"
                    + ChatColor.GRAY + " (公共端口 " + config.getSharedPort()
                    + " -> HTTP 127.0.0.1:" + config.getInternalHttpPort()
                    + " / MC 127.0.0.1:" + config.getMcTargetPort() + ")");
        } else if (config.getShareMode() == cn.kerong.krguiweb.config.WebConfig.ShareMode.AUTO) {
            sender.sendMessage(ChatColor.GRAY + "主端口共用: " + ChatColor.YELLOW + "auto"
                    + ChatColor.GRAY + "（port 与 server-port 相同才开启）");
        } else {
            sender.sendMessage(ChatColor.GRAY + "主端口共用: " + ChatColor.RED + "关闭");
        }
        sender.sendMessage(ChatColor.GRAY + "网页目录: " + ChatColor.WHITE
                + config.getWebuiFolder());
        sender.sendMessage(ChatColor.GRAY + "日志目录: " + ChatColor.WHITE
                + config.getLogsFolder()
                + (config.isLogsEnabled() ? "" : ChatColor.RED + "（已关闭）"));
        sender.sendMessage(ChatColor.GRAY + "在线人数: " + ChatColor.WHITE
                + plugin.getStatusService().getSnapshot().getOnline()
                + ChatColor.GRAY + " / " + ChatColor.WHITE
                + plugin.getStatusService().getSnapshot().getMax());
        sender.sendMessage(ChatColor.GRAY + "变量替换: "
                + (config.isVariableReplacement() ? ChatColor.GREEN + "开启" : ChatColor.RED + "关闭")
                + ChatColor.GRAY + " | JSON API: "
                + (config.isApiEnabled() ? ChatColor.GREEN + "开启" : ChatColor.RED + "关闭"));
        sender.sendMessage(ChatColor.GRAY + "帮助: " + ChatColor.WHITE + "/krgweb help");
    }

    private void sendHelp(CommandSender sender) {
        sender.sendMessage(ChatColor.GOLD + "===== KRGUIweb 帮助 =====");
        sender.sendMessage(ChatColor.YELLOW + "/krgweb status " + ChatColor.GRAY + "- 查看网页服务状态");
        sender.sendMessage(ChatColor.YELLOW + "/krgweb reload " + ChatColor.GRAY + "- 重载配置并重启网页服务");
        sender.sendMessage(ChatColor.YELLOW + "/krgweb help " + ChatColor.GRAY + "- 显示本帮助");
        sender.sendMessage(ChatColor.GRAY + "兼容命令: /krguiweb、/kweb");
        sender.sendMessage(ChatColor.GRAY + "变量教程: 插件目录下的 help.md");
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            List<String> result = new ArrayList<>();
            for (String candidate : List.of("status", "reload", "help")) {
                if (candidate.startsWith(args[0].toLowerCase(java.util.Locale.ROOT))) {
                    result.add(candidate);
                }
            }
            return result;
        }
        return Collections.emptyList();
    }
}
