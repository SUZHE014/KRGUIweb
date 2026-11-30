# KRGUIweb

> 在 Minecraft 服务器上部署你的服务器官网 —— 支持网页变量、JSON API、云面板容器全自动部署。
> 当前版本：**0.0.0.4** · 官网：https://kerong.xin/mbuiwed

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
- **主端口共用（正式）**：面板只有一个主端口时，自动识别 HTTP / Minecraft 流量并转发；`auto` 模式自动判断，支持任意主端口（如 20294），不再固定 25565
- **端口冲突自动回退**：面板强制 MC 占用主端口时，自动回退到 `fallback-web-port` 并启动网页，不再无限等待重启
- **自定义 404 / 目录列表 / 访问日志**
- **跨服务端**：Spigot、Paper、Purpur、Leaf、Folia（多线程）、Mohist / Arclight / CatServer（混合端）、
  BungeeCord / Velocity 群组服子服
- **Minecraft 1.19+**，Java 17+
- **Folia 适配**：自动检测并使用 GlobalRegionScheduler，多线程环境安全采集状态
- **容器友好**：默认监听 `0.0.0.0`，适配云面板端口映射；非专业人士无需改动

## 快速开始

1. 下载 `KRGUIweb-0.0.0.4.jar`（[官网](https://kerong.xin/mbuiwed) 或 [Releases](https://github.com/SUZHE014/KRGUIweb/releases)）。
2. 放进服务器 `plugins` 文件夹，重启服务器。
3. 插件自动生成 `plugins/KRGUIweb/` 下的配置、网页文件与 `logs/` 日志目录。
4. 浏览器访问 `http://服务器IP:8080`。
5. 修改 `config.yml` 后执行 `/krgweb reload` 生效。

## 命令

| 命令 | 说明 |
|---|---|
| `/krgweb status` | 查看网页服务状态 |
| `/krgweb reload` | 重载配置并重启网页服务 |
| `/krgweb help` | 显示帮助 |

兼容旧命令：`/krguiweb`、`/kweb`。权限：`krguiweb.admin`（默认 OP）。

## 配置升级（0.0.0.1 → 0.0.0.2）

旧配置里的 `ip: 127.0.0.1` 会自动升级为 `0.0.0.0`，并写入 `config-version: 2`；
用户自己改过的其他 IP（例如 `192.168.1.10`）不会被改动。升级过程保留原有中文注释。

## 主端口共用（正式功能）

某些云面板只开放一个主端口（可能是 20294、25565 或其他任意端口），网页端口无法单独开放。
0.0.0.3 起 `port` 统一表示公共端口（面板主端口），`share-main-port` 支持自动模式：

```yaml
port: 20294            # 填面板实际开放的主端口，不一定是 25565
share-main-port: auto  # port 与 server-port 相同则自动开启
```

- 如果 MC 服务端正在使用公共端口，插件会自动把 `server-port` 改为空闲端口，并提示重启；
- 重启后插件接管公共端口，网页和 MC 共用该端口；
- 如果面板每次启动都把 `server-port` 重置回公共端口，插件无法接管，会自动回退到
  `fallback-web-port`（默认 `port+1`，例如 20295）并启动网页服务，日志提示“网页已回退”；
- 插件修改 `server.properties` 前会自动备份。

也可以强制开启：`share-main-port: true`，并用 `mc-target-port` / `internal-http-port`
指定内部端口（0 = 自动）。详见插件目录 `help.md`。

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
# 产物：target/KRGUIweb-0.0.0.4.jar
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
    ├── SharedPortProxy.java   # 主端口共用（HTTP/MC 协议识别）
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
- 只有一个主端口时，使用“主端口共用”功能。

## 版本

- `0.0.0.4` — 修复面板强制占用主端口时网页永远打不开：自动回退到 `fallback-web-port`；配置重写精简、删除废弃键、主端口共用移到顶部。
- `0.0.0.3` — 主端口共用正式化：`share-main-port: auto`，`port` 即面板主端口（支持任意端口，不固定 25565），自动检测 server-port 冲突并自动修复 + 提示重启。
- `0.0.0.2` — 配置自动升级（ip 默认 0.0.0.0）、超详细日志、主端口共用、`/krgweb reload`。
- `0.0.0.1` — 首个版本：网页服务器、变量系统、JSON API、Folia 支持、自动部署。

## 许可

本项目由 KERONG 开发，官网 https://kerong.xin/mbuiwed 。
