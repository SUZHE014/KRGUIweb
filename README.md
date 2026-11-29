# KRGUIweb

> 在 Minecraft 服务器上部署你的服务器官网 —— 支持网页变量、JSON API、云面板容器全自动部署。
> 当前版本：**0.0.0.1** · 官网：https://kerong.xin/mbuiwed

## 简介

KRGUIweb 是一个轻量级 Minecraft 服务端插件，内置网页服务器（基于 JDK 自带 HttpServer，零第三方依赖）。
把 JAR 丢进 `plugins` 文件夹，启动服务器即可自动生成配置、示例网页和变量教程，
浏览器访问 `服务器IP:端口` 就是你的服务器官网。

## 特性

- **全自动部署**：首次启动自动生成 `config.yml`、`webui/` 示例网页、`help.md`
- **网页变量**：`{online_players}`、`{player_list}`、`{total_players}`、`{tps}`、`{uptime}` 等 20+ 变量
- **JSON API**：`/api/status`、`/api/players`，支持网页 JavaScript 实时刷新与跨域
- **自定义变量**：`config.yml` 里配置 `custom-variables`，网页写 `{custom_名字}`
- **自定义 404 / 目录列表 / 访问日志**
- **跨服务端**：Spigot、Paper、Purpur、Leaf、Folia（多线程）、Mohist / Arclight / CatServer（混合端）、
  BungeeCord / Velocity 群组服子服
- **Minecraft 1.19+**，Java 17+
- **Folia 适配**：自动检测并使用 GlobalRegionScheduler，多线程环境安全采集状态
- **容器友好**：可配置监听 IP（`127.0.0.1` / `0.0.0.0`）与端口，适配云面板端口映射

## 快速开始

1. 下载 `KRGUIweb-0.0.0.1.jar`（[官网](https://kerong.xin/mbuiwed) 或 [Releases](https://github.com/SUZHE014/KRGUIweb/releases)）。
2. 放进服务器 `plugins` 文件夹，重启服务器。
3. 插件自动生成 `plugins/KRGUIweb/` 下的配置与网页文件。
4. 浏览器访问 `http://服务器IP:8080`。
5. 修改 `config.yml` 后执行 `/krguiweb reload` 生效。

## 命令

| 命令 | 说明 |
|---|---|
| `/krguiweb status` | 查看网页服务状态 |
| `/krguiweb reload` | 重载配置并重启网页服务 |
| `/krguiweb help` | 显示帮助 |

别名：`/krgweb`、`/kweb`。权限：`krguiweb.admin`（默认 OP）。

## 变量示例

```html
<h1>{server_name}</h1>
<p>{motd}</p>
<p>在线：<b>{online_players}</b> / {max_players}</p>
<p>历史玩家：{total_players}</p>
<p>TPS：{tps}</p>
<ul>{player_list}</ul>
```

完整变量列表见插件目录下的 `help.md`，或官网教程。

## 构建

```bash
# 需要 JDK 17+ 与 Maven 3.9+
mvn package
# 产物：target/KRGUIweb-0.0.0.1.jar
```

项目使用 `paper-api 1.19.4-R0.1-SNAPSHOT` 作为编译依赖（provided），
运行时不依赖 Paper，可在所有 Bukkit 系服务端运行。

## 目录结构

```
src/main/java/cn/kerong/krguiweb/
├── KRGUIwebPlugin.java       # 主类：自动部署、启动/关闭
├── command/KrguiwebCommand.java
├── config/WebConfig.java     # 配置读取
├── util/SchedulerAdapter.java # Bukkit / Folia 调度适配
└── web/
    ├── WebServerManager.java  # 内置网页服务器 + 静态文件 + JSON API
    ├── StatusService.java     # 主线程状态采集
    ├── StatusSnapshot.java    # 不可变快照
    └── VariableReplacer.java  # 变量替换
src/main/resources/
├── plugin.yml
├── config.yml                 # 带中文注释的默认配置
├── help.md                    # 完整变量教程
└── webui/                     # 默认示例网页
```

## 云面板注意事项

- 网页端口需要在面板申请开放，并填写到 `config.yml` 的 `port`。
- 容器内如需外网访问，`ip` 建议改为 `0.0.0.0`；默认 `127.0.0.1` 仅本机可访问。
- 部分云面板厂家要求域名 / IP 登记白名单，提示“域名未过白”时联系厂家客服。
- 绑定自己的域名：把域名 DNS A 记录指向服务器 IP，并在面板 / 反向代理中指向网页端口。

## 版本

- `0.0.0.1` — 首个版本：网页服务器、变量系统、JSON API、Folia 支持、自动部署。

## 许可

本项目由 KERONG 开发，官网 https://kerong.xin/mbuiwed 。
