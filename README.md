# KRGUIweb

> 在 Minecraft 服务器上部署你的服务器官网 —— 支持网页变量、JSON API、云面板容器全自动部署。
> 当前版本：**0.0.0.5** · 官网：https://kerong.xin/mbuiwed

## 简介

KRGUIweb 是一个轻量级 Minecraft 服务端插件，内置网页服务器（基于 JDK 自带 HttpServer，零第三方依赖）。
把 JAR 丢进 `plugins` 文件夹，启动服务器即可自动生成配置、示例网页和变量教程，
浏览器访问 `服务器IP:端口` 就是你的服务器官网。

## 特性

- **全自动部署**：首次启动自动生成 `config.yml`、`webui/` 示例网页、`help.md`
- **网页变量**：`{online_players}`、`{player_list}`、`{total_players}`、`{tps}`、`{uptime}` 等 20+ 变量
- **JSON API**：`/api/status`、`/api/players`，支持网页 JavaScript 实时刷新与跨域
- **自定义变量**：`config.yml` 里配置 `custom-variables`，网页写 `{custom_名字}`
- **超详细日志**：`plugins/KRGUIweb/logs/`，每天一个文件，单文件超过 512KB 自动新建，默认保留 30 天
- **开箱即用的示例网页**：首次启动生成“网站创建成功”提示页（含变量示例），改掉就能上线
- **自定义 404 / 目录列表 / 访问日志**
- **跨服务端**：Spigot、Paper、Purpur、Leaf、Folia（多线程）、Mohist / Arclight / CatServer（混合端）、
  BungeeCord / Velocity 群组服子服
- **Minecraft 1.19+**，Java 17+
- **Folia 适配**：自动检测并使用 GlobalRegionScheduler，多线程环境安全采集状态
- **容器友好**：默认监听 `0.0.0.0`，适配云面板端口映射；非专业人士无需改动

## 快速开始

1. 下载 `KRGUIweb-0.0.0.5.jar`（[官网](https://kerong.xin/mbuiwed) 或 [Releases](https://github.com/SUZHE014/KRGUIweb/releases)）。
2. 放进服务器 `plugins` 文件夹，重启服务器。
3. 插件自动生成 `plugins/KRGUIweb/` 下的配置、“网站创建成功”示例网页与 `logs/` 日志目录。
4. 浏览器访问 `http://服务器IP:8080`，会看到“你已成功创建并打开网站”提示页。
5. 修改 `config.yml` 后执行 `/krgweb reload` 生效。

## 命令

| 命令 | 说明 |
|---|---|
| `/krgweb status` | 查看网页服务状态 |
| `/krgweb reload` | 重载配置并重启网页服务 |
| `/krgweb help` | 显示帮助 |

兼容旧命令：`/krguiweb`、`/kweb`。权限：`krguiweb.admin`（默认 OP）。

## 配置升级（旧版本 → 0.0.0.5）

旧配置启动时自动重写为精简版（`config-version: 5`）：主端口共用相关配置
（`share-main-port`、`internal-http-port`、`mc-target-port`、`auto-fix-server-port`、
`fallback-web-port`、`share-connect-timeout-ms`、废弃的 `shared-port`）全部删除，
用户已填的其他值保持不变；0.0.0.1 旧默认 `ip: 127.0.0.1` 自动升级为 `0.0.0.0`，
用户自改的 IP 不动。升级过程保留用户值。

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
# 产物：target/KRGUIweb-0.0.0.5.jar
```

项目使用 `paper-api 1.19.4-R0.1-SNAPSHOT` 作为编译依赖（provided），
运行时不依赖 Paper，可在所有 Bukkit 系服务端运行。

## 目录结构

```
src/main/java/cn/kerong/krguiweb/
├── KRGUIwebPlugin.java        # 主类：自动部署、启动/关闭、配置升级
├── command/KrguiwebCommand.java
├── config/
│   ├── WebConfig.java         # 配置读取
│   └── ConfigUpgrader.java    # 配置升级（保留注释）
├── listener/PlayerListener.java
├── log/FileLogger.java        # 按天 + 512KB 轮转日志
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
- 默认 `ip: 0.0.0.0`，容器可直接访问；非专业人士请勿改动。
- 部分云面板厂家要求域名 / IP 登记白名单，提示“域名未过白”时联系厂家客服。
- 绑定自己的域名：把域名 DNS A 记录指向服务器 IP，并在面板 / 反向代理中指向网页端口。
- 网页端口需要独立于 MC 端口；面板只能开放一个端口时，请使用面板自带 / 反向代理的 HTTP 服务。

## 版本

- `0.0.0.5` — 删除主端口共用相关配置功能（配置重写为 v5 精简版，旧配置自动迁移）；初始网页改为“你已成功创建并打开网站”提示页（保留变量示例）。
- `0.0.0.4` — 修复面板强制占用主端口时网页永远打不开：自动回退到 `fallback-web-port`；配置重写精简、删除废弃键、主端口共用移到顶部。
- `0.0.0.3` — 主端口共用正式化：`share-main-port: auto`，`port` 即面板主端口（支持任意端口，不固定 25565），自动检测 server-port 冲突并自动修复 + 提示重启。
- `0.0.0.2` — 配置自动升级（ip 默认 0.0.0.0）、超详细日志、主端口共用、`/krgweb reload`。
- `0.0.0.1` — 首个版本：网页服务器、变量系统、JSON API、Folia 支持、自动部署。

## 许可

本项目由 KERONG 开发，官网 https://kerong.xin/mbuiwed 。
