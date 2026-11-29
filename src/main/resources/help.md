# KRGUIweb 使用教程

> 版本：0.0.0.2
> 官网：https://kerong.xin/mbuiwed
> 本文件由插件首次启动时自动生成，包含全部变量教程与常见问题。
> 修改网页文件后无需重启服务器，刷新网页即可生效。

---

## 一、这是什么？

KRGUIweb 是一个 Minecraft 服务端插件，它会在你的服务器上直接运行一个小型网页服务器，
让你可以：

- 在云 MC 面板的服务器里部署自己的服务器官网；
- 网页里插入变量，实时显示在线人数、在线玩家、历史玩家、TPS 等数据；
- 通过 JSON API 让网页 JavaScript 实时刷新；
- 首次启动自动生成示例网页与配置文件，做到“放进去就能用”。

支持的服务端：Spigot、Paper、Purpur、Leaf、Folia（多线程）、Mohist / Arclight / CatServer（混合端）、
以及 BungeeCord / Velocity 群组服中的子服。Minecraft 版本 1.19 及以上。

---

## 二、快速开始（云面板 / 容器）

1. 把 `KRGUIweb-0.0.0.2.jar` 放进服务器的 `plugins` 文件夹。
2. 启动（或重启）服务器。
3. 插件会自动生成：
   - `plugins/KRGUIweb/config.yml`（配置文件）
   - `plugins/KRGUIweb/webui/index.html`（示例网页）
   - `plugins/KRGUIweb/webui/style.css`、`live.js`、`404.html`
   - `plugins/KRGUIweb/help.md`（本教程）
4. 打开 `config.yml`，按需修改 `ip` 与 `port`。
5. 执行 `/krgweb reload`，或重启服务器。
6. 浏览器访问 `http://服务器IP:端口`。

### 云面板必读

- **端口要在面板申请开放**：云面板通常默认只开放 Minecraft 端口（如 25565），
  网页端口（默认 8080）需要在面板的“端口管理 / 网络映射”里申请开放，
  再把开放的端口填写到 `config.yml` 的 `port`。
- **IP 填写**：默认 `0.0.0.0`，监听所有网卡，云面板容器可直接访问。
  ⚠ 非专业人士请勿改动，保持默认；如果只想让服务器本机访问，才改成 `127.0.0.1`。
- **部分云面板厂家需要手动登记白名单**：如果访问时提示“域名未过白”或类似信息，
  请联系云面板厂家客服，让他们把你的域名 / IP 加白名单。
- **端口被占用**：启动时控制台会提示无法监听，换一个端口再试（例如 8081、25566）。

---

## 三、配置文件说明（config.yml）

| 配置项 | 默认值 | 说明 |
|---|---|---|
| `config-version` | `2` | 配置版本号（插件自动维护，请勿手动修改） |
| `enabled` | `true` | 是否开启网页服务 |
| `ip` | `0.0.0.0` | 监听地址；⚠ 非专业人士请勿改动，保持默认 |
| `port` | `8080` | 网页端口，浏览器输入 `服务器IP:端口` |
| `public-address` | 空 | 对外展示的网页地址，影响 `{website_url}` 变量 |
| `share-main-port` | `false` | 实验性：与 MC 主端口共用（见“主端口共用”章节） |
| `shared-port` | `25565` | 主端口共用时对外的主端口 |
| `mc-target-port` | `25566` | 主端口共用时 MC 服务端内部端口 |
| `share-connect-timeout-ms` | `5000` | 主端口共用连接超时（毫秒） |
| `webui-folder` | `webui` | 网页文件目录（相对插件文件夹，可写绝对路径） |
| `index-file` | `index.html` | 首页文件名 |
| `404-file` | `404.html` | 404 页面文件名，留空使用内置页面 |
| `directory-listing` | `false` | 是否允许目录浏览（建议关闭） |
| `variable-replacement` | `true` | 是否开启变量替换 |
| `api-enabled` | `true` | 是否开启 `/api/status` 与 `/api/players` |
| `snapshot-interval-seconds` | `2` | 状态刷新间隔（秒） |
| `player-list-limit` | `100` | 在线玩家列表最多显示人数，0 = 不限制 |
| `player-list-style` | `list` | 在线玩家列表样式：`list` / `comma` / `plain` |
| `total-players-refresh-seconds` | `60` | 历史玩家总数刷新间隔（秒） |
| `server-name` | 空 | 服务器名称，留空使用服务端 `server-name` |
| `motd` | 空 | 服务器 MOTD，留空使用 `server.properties` 的 `motd` |
| `mc-address` | 空 | Minecraft 连接地址，显示在 `{mc_address}` |
| `custom-variables` | 示例 | 自定义变量，网页写 `{custom_名字}` |
| `logs-enabled` | `true` | 是否开启文件日志（`logs` 文件夹） |
| `logs-folder` | `logs` | 日志目录（相对插件文件夹） |
| `log-max-size-kb` | `512` | 单个日志文件最大 KB，超过自动新建 |
| `log-keep-days` | `30` | 日志保留天数，0 = 不清理 |
| `log-requests` | `true` | 是否记录每个网页请求（详细日志） |
| `access-log` | `false` | 是否在控制台打印网页访问日志 |

### 修改配置后怎么生效？

- 修改 `ip`、`port`、`webui-folder`、日志、主端口共用等：执行 `/krgweb reload`，网页服务会自动重启。
- 只改网页文件（`webui` 里的 HTML/CSS/JS）：不需要任何命令，刷新网页即可。
- 修改 `server-name`、`motd`、`custom-variables` 等展示信息：`/krgweb reload` 即时生效。
- 从 0.0.0.1 升级到 0.0.0.2：旧配置里的 `ip: 127.0.0.1` 会自动升级为 `0.0.0.0`，
  并写入 `config-version: 2`；用户自改的其他 IP 不会被改动。

---

## 四、全部变量教程

在网页文件（`webui` 文件夹里的 `.html`、`.js`、`.css`、`.txt`、`.md`、`.json`）
中写 `{变量名}`，访问时会被替换成实时数据。变量名**不区分大小写**，
未知的变量会保持原样，方便你检查拼写。

### 4.1 人数与玩家

| 变量 | 含义 | 示例输出 |
|---|---|---|
| `{online_players}` | 当前在线人数 | `12` |
| `{online}` | 同上（简写） | `12` |
| `{player_count}` | 同上（别名） | `12` |
| `{max_players}` | 服务器人数上限 | `20` |
| `{total_players}` | 历史玩家总数（进过服务器的玩家） | `386` |
| `{player_list}` | 在线玩家列表，按 `player-list-style` 输出 | `<li>Steve</li><li>Alex</li>` |
| `{player_names}` | 在线玩家名字，逗号分隔 | `Steve, Alex` |

`{player_list}` 默认是 HTML 列表项，通常这样使用：

```html
<ul class="player-list">
  {player_list}
</ul>
```

如果 `player-list-style: comma`，则输出 `Steve, Alex`；`plain` 则输出 `Steve Alex`。

### 4.2 服务器信息

| 变量 | 含义 | 示例输出 |
|---|---|---|
| `{server_name}` | 服务器名称 | `我的服务器` |
| `{motd}` | 服务器 MOTD | `欢迎来到我们的世界` |
| `{mc_version}` | 服务端版本 | `1.20.4-R0.1-SNAPSHOT` |
| `{mc_address}` | Minecraft 连接地址（配置里的 `mc-address`） | `play.example.com` |
| `{whitelist}` | 白名单状态 | `开启` / `关闭` |
| `{plugin_version}` | 插件版本 | `0.0.0.1` |
| `{website_url}` | 网页访问地址 | `http://127.0.0.1:8080` |
| `{server_ip}` | 网页监听 IP | `0.0.0.0` |
| `{server_port}` | 网页端口 | `8080` |

### 4.3 性能与时间

| 变量 | 含义 | 示例输出 |
|---|---|---|
| `{tps}` | 服务器 TPS（Paper/Purpur 提供；其他服务端显示 N/A） | `19.9` |
| `{uptime}` | 服务器运行时间 | `1天2小时3分4秒` |
| `{memory_used_mb}` | 已用内存（MB） | `1024` |
| `{memory_max_mb}` | 最大内存（MB） | `4096` |
| `{date}` | 当前日期 | `2026-11-29` |
| `{time}` | 当前时间 | `20:30:00` |
| `{timestamp}` | 当前时间戳（毫秒） | `1764424200000` |

### 4.4 自定义变量

在 `config.yml` 的 `custom-variables` 下添加：

```yaml
custom-variables:
  welcome: "欢迎来到我们的服务器！"
  qq-group: "123456789"
```

网页里这样使用：

```html
<p>{custom_welcome}</p>
<p>QQ 群：{custom_qq-group}</p>
```

变量名会转成小写，建议只用英文、数字、下划线或短横线。

### 4.5 完整示例

```html
<!DOCTYPE html>
<html lang="zh-CN">
<head>
  <meta charset="UTF-8">
  <title>{server_name}</title>
</head>
<body>
  <h1>{server_name}</h1>
  <p>{motd}</p>
  <p>在线：<b>{online_players}</b> / {max_players}</p>
  <p>历史玩家：{total_players}</p>
  <p>TPS：{tps}</p>
  <p>运行时间：{uptime}</p>
  <ul>{player_list}</ul>
  <p>服务器地址：{mc_address}</p>
  <footer>Powered by KRGUIweb v{plugin_version}</footer>
</body>
</html>
```

---

## 五、JSON API（网页实时刷新）

开启 `api-enabled: true` 后，可以访问：

### `GET /api/status`

```json
{
  "online": 12,
  "max": 20,
  "totalPlayers": 386,
  "players": ["Steve", "Alex"],
  "tps": 19.9,
  "uptimeSeconds": 3600,
  "memoryUsedMb": 1024,
  "memoryMaxMb": 4096,
  "serverName": "我的服务器",
  "motd": "欢迎来到我们的世界",
  "mcVersion": "1.20.4-R0.1-SNAPSHOT",
  "pluginVersion": "0.0.0.2",
  "whitelist": false,
  "timestamp": 1764424200000
}
```

### `GET /api/players`

```json
{
  "count": 12,
  "players": ["Steve", "Alex"]
}
```

接口允许跨域（`Access-Control-Allow-Origin: *`），你可以用自己的前端项目直接调用。

JavaScript 示例：

```html
<script>
  fetch("/api/status")
    .then(function (res) { return res.json(); })
    .then(function (data) {
      document.getElementById("online").textContent = data.online;
      document.getElementById("max").textContent = data.max;
    });
</script>
```

---

## 六、命令

| 命令 | 权限 | 说明 |
|---|---|---|
| `/krgweb` | `krguiweb.admin` | 查看网页服务状态 |
| `/krgweb status` | `krguiweb.admin` | 查看状态（同上） |
| `/krgweb reload` | `krguiweb.admin` | 重载配置并重启网页服务 |
| `/krgweb help` | `krguiweb.admin` | 显示帮助 |

兼容旧命令：`/krguiweb`、`/kweb`。权限默认仅 OP 拥有。

---

## 七、网页文件与自定义

- 网页文件都在 `plugins/KRGUIweb/webui/` 目录下，直接替换成你自己的网页即可。
- 首页默认是 `index.html`，可以在 `config.yml` 的 `index-file` 修改。
- 支持常见静态资源：HTML、CSS、JS、图片、字体、音频、视频等。
- 变量替换只对文本类型文件生效（HTML/CSS/JS/TXT/MD/JSON/XML）。
- 修改网页文件不需要重启服务器，刷新网页即可看到效果。
- 如果网站要更换成自己的域名，请把域名的 DNS 解析改为服务器 IP（A 记录），
  并在云面板 / 反向代理中把域名指向网页端口；部分面板需要联系厂家登记域名白名单。

---

## 八、日志（logs 文件夹）

插件会在 `plugins/KRGUIweb/logs/` 下写入超详细日志：

- 每天新建一个文件：`krguiweb-YYYY-MM-dd.log`
- 单个文件超过 `log-max-size-kb`（默认 512KB）自动新建：`krguiweb-YYYY-MM-dd-1.log`、`-2.log`……
- 超过 `log-keep-days`（默认 30 天）的旧日志自动清理
- 日志内容：启动/关闭、配置升级、配置摘要、网页请求（方法/路径/状态/字节/耗时/来源 IP）、
  JSON API、玩家加入/退出、主端口共用连接、错误等

相关配置：

```yaml
logs-enabled: true
logs-folder: logs
log-max-size-kb: 512
log-keep-days: 30
log-requests: true
```

查看日志：直接用面板文件管理器打开 `plugins/KRGUIweb/logs/`，或执行 `/krgweb status` 查看日志目录。

---

## 九、主端口共用（实验性）

某些云面板只开放一个主端口（例如 25565），网页端口无法单独开放。
开启 `share-main-port` 后，插件会监听这个主端口，自动识别流量：

- 浏览器 HTTP 请求 → 转发到内部网页端口（`port`，默认 8080）
- Minecraft 客户端连接 → 转发到 `mc-target-port`（默认 25566）

### 使用步骤

1. 打开 `server.properties`，把 `server-port` 改为 `25566`（与 `mc-target-port` 一致）；
2. 打开 `config.yml`，设置：

   ```yaml
   share-main-port: true
   shared-port: 25565
   mc-target-port: 25566
   ```

3. 重启服务器；
4. 面板只开放 `25565`（`shared-port`），网页和 MC 都走这个端口。

### 注意

- 如果 `server-port` 仍然是 25565，插件无法绑定主端口，日志会提示；
- 主端口共用是实验性功能，会增加一层转发；能用独立端口时优先用独立端口；
- MC 客户端连接地址仍然是 `服务器IP:25565`（主端口），网页也是 `http://服务器IP:25565`；
- 部分面板可能会对主端口做协议限制，若无法连接请关闭此功能并改用独立端口。

---

## 十、常见问题（FAQ）

**Q1：浏览器打不开网页？**
1. 确认服务器已启动，控制台有“网页服务已启动”的日志；
2. 确认 `config.yml` 的 `port` 与浏览器输入的端口一致；
3. 云面板需要在面板里申请开放该端口；
4. 确认 `ip` 是 `0.0.0.0`（默认；若曾被改成 127.0.0.1 请改回来）；
5. 检查服务器防火墙 / 安全组是否放行该端口。

**Q2：提示“域名未过白”怎么办？**
部分云面板厂家要求手动登记域名或 IP 白名单，请联系厂家客服处理。

**Q3：端口被占用怎么办？**
换一个未被占用的端口（例如 8081、25566），修改 `port` 后 `/krgweb reload`。

**Q4：网页变量没有替换？**
- 检查 `variable-replacement` 是否为 `true`；
- 确认变量名拼写正确（见本文第四节）；
- 只有文本类型文件才会替换，图片等二进制文件不会处理。

**Q5：TPS 显示 N/A？**
TPS 由 Paper / Purpur 提供，Spigot 等服务端没有该接口，属于正常现象。

**Q6：Folia / 多线程服务端能用吗？**
可以。插件会自动检测 Folia，并使用其全局区域调度器采集数据。

**Q7：如何查看插件版本？**
游戏内执行 `/krgweb status`，或查看控制台启动日志。

**Q8：升级 0.0.0.2 后 ip 会变吗？**
如果旧配置的 `ip` 是 0.0.0.1 的默认值 `127.0.0.1`，插件会自动升级为 `0.0.0.0` 并写入 `config-version: 2`；
如果你自己改成了其他 IP（例如 192.168.1.10），不会被改动。

**Q9：日志文件在哪里？**
`plugins/KRGUIweb/logs/`，每天一个文件，单个文件超过 512KB 自动新建，默认保留 30 天。

**Q10：主端口共用怎么用？**
把 `server-port` 改为 `mc-target-port`（默认 25566），开启 `share-main-port`，
面板只开放 `shared-port`（默认 25565），详见“主端口共用”章节。

---

## 十一、目录结构

```
plugins/KRGUIweb/
├── config.yml          # 配置文件
├── help.md             # 本教程
├── logs/               # 超详细日志（按天 + 512KB 轮转）
│   └── krguiweb-2026-11-29.log
└── webui/              # 网页文件目录
    ├── index.html      # 首页（示例网页，含变量）
    ├── style.css       # 示例样式
    ├── live.js         # 实时刷新脚本
    └── 404.html        # 404 页面
```

---

如有更多问题，请访问官网：https://kerong.xin/mbuiwed
