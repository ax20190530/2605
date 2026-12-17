# 信号解调器演示系统 —— 后端服务（server）

Spring Boot 2.7.18 + MySQL 8/9 + JPA + 原生 WebSocket，JDK 8 兼容（兼容 Windows 7 运行环境），实现与前端 `src/` 交互设计对应的后台接口。
前端默认即为在线模式（直接调用本文档接口）；仅当 URL 带 `?live=0` 时退回本地模拟数据。

## 1. 目录结构

```
server/
├── pom.xml                       Maven 工程（JDK 8 编译目标，source/target=1.8）
├── sql/init.sql                  建库 + 建表 + 种子数据（幂等，可重复执行）
├── README.md
└── src/main/
    ├── java/com/demodulator/
    │   ├── DemodulatorApplication.java
    │   ├── common/               统一返回体 Result、分页 PageResult、业务异常、全局异常处理
    │   ├── config/               鉴权拦截器注册、CORS
    │   ├── auth/                 账号、令牌、登录/登出/会话
    │   ├── log/                  统一日志服务 + 日志审计（分页/导出）
    │   ├── ws/                   /ws/spectrum、/ws/signals、/ws/recon-log、/ws/parse、/ws/channel、/ws/packet、/ws/ops、/ws/links 推送（原生 WebSocketHandler）
    │   ├── realtime/             后台定时采集并经各独立 /ws/ 端点主动广播各模块实时数据
    │   ├── link/                 链路状态
    │   ├── command/              配置指令下发（对应前端 markCommand）
    │   ├── recon/                自动侦察结果、频谱概览、通道频段配置
    │   ├── scout/                侦察底数管理、红白名单、一键控守
    │   ├── channel/              24 路控守通道、实时通道数据、报文收/解析
    │   ├── acquisition/          采集配置、采集任务、采集日志
    │   ├── ops/                  设备监控、统一自检、存储/射频配置、状态日志
    │   └── help/                 帮助中心富文本
    └── resources/application.yml
```

## 2. 环境要求

| 组件 | 版本 |
| --- | --- |
| JDK | 8 及以上（工程编译目标为 1.8，可用 JDK 8 编译运行，也兼容更高版本 JDK 构建） |
| Maven | 3.8+ |
| MySQL | 8.x / 9.x |

## 3. 数据库初始化

```bash
# 1) 建库建表 + 种子数据（42 条侦察底数 / 24 路通道 / 43 条报文 / 6 条采集任务 / 30 条日志 …）
mysql -h127.0.0.1 -P3306 -uroot -p < server/sql/init.sql
```

脚本为幂等脚本（`CREATE TABLE IF NOT EXISTS` + `INSERT IGNORE`），可重复执行。
应用侧 `spring.jpa.hibernate.ddl-auto=update` 也会补齐缺失表结构，但**种子数据必须由 init.sql 写入**。

默认连接串：

```
jdbc:mysql://127.0.0.1:3306/demodulator?useUnicode=true&characterEncoding=utf8&serverTimezone=Asia/Shanghai&allowPublicKeyRetrieval=true&useSSL=false
```

## 4. 配置项（全部支持环境变量覆盖）

| 变量 | 默认值 | 说明 |
| --- | --- | --- |
| `DB_HOST` | `127.0.0.1` | MySQL 地址 |
| `DB_PORT` | `3306` | MySQL 端口 |
| `DB_NAME` | `demodulator` | 库名 |
| `DB_USER` | `root` | 用户名 |
| `DB_PASSWORD` | `123456` | 密码 |
| `SERVER_PORT` | `8080` | HTTP 端口（8080 被占用时改此变量） |

```bash
cd server
mvn -DskipTests package
java -jar target/demodulator-server.jar

# 或直接运行
DB_USER=root DB_PASSWORD=123456 mvn spring-boot:run
```

编译校验命令：`cd server && mvn -q -DskipTests package`

## 5. 通用约定

- 路径统一 `/api` 前缀；请求与响应字段均为 camelCase。
- 统一返回体：

```json
{ "code": 200, "message": "success", "data": {} }
```

- 分页返回：

```json
{ "code": 200, "message": "success",
  "data": { "list": [], "total": 42, "page": 1, "size": 10 } }
```

- 错误码：`200` 成功；`400` 参数/业务校验失败；`401` 未登录或账号密码错误；`500` 服务内部异常。
  业务校验失败的 `message` 为可直接展示的中文文案（如「无空闲通道可配置」）。
- 时间格式：`yyyy-MM-dd HH:mm:ss`；采集日志时间为 `HH:mm:ss`。
- CORS 允许任意来源（`allowedOriginPatterns("*")`，含 credentials），便于本机、局域网 IP 及其他端口访问。

## 6. 鉴权

登录成功后返回 `token`，后续 `/api/**` （除 `/api/auth/login`）都需要携带：

```
Authorization: Bearer <token>
```

同时兼容 `X-Token: <token>` 与 `token: <token>` 两种请求头。令牌为 UUID，落库 `sys_token`，有效期 8 小时，登出即失效。

演示账号（`sys_user`，密码以 SHA-256 摘要存储）：

| 账号 | 密码 | 角色 | roleLabel |
| --- | --- | --- | --- |
| operator | 123456 | operator | 操作员 |
| admin | 123456 | admin | 管理员 |

## 7. 接口清单（共 64 个）

### 7.1 登录（3）

| 方法 | 路径 | 主要参数 | 说明 |
| --- | --- | --- | --- |
| POST | `/api/auth/login` | `{username,password}` | 返回 token、role、roleLabel、loginAt |
| POST | `/api/auth/logout` | Header token | 注销令牌，写登录鉴权日志 |
| GET | `/api/auth/profile` | Header token | 当前账号信息 |

登录成功返回：

```json
{ "code": 200, "message": "success", "data": {
  "token": "beaff116fc684956bc8a869b44d8215b",
  "username": "operator", "role": "operator", "roleLabel": "操作员",
  "loginAt": 1797313916643, "tokenExpireAt": "2026-12-15 21:51:56" } }
```

账号或密码错误：`{"code":401,"message":"账号或密码不正确，请重新输入","data":null}`

### 7.2 自动侦察（6）

| 方法 | 路径 | 主要参数 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/recon/signals` | `rf`（可选） | 自动侦察结果列表（ZC 结果表） |
| GET | `/api/recon/signals/rf/{rf}` | 路径 rf | 按射频通道号查询 |
| GET | `/api/recon/spectrum` | `rf`（默认 1） | 频谱概览：中心频点、带宽、信号点 |
| GET | `/api/recon/logs` | `limit`（默认 60） | 自动侦察日志（倒序，含 api 标记） |
| GET | `/api/recon/bands` | — | 8 路通道频段配置 |
| PUT | `/api/recon/bands` | `[{id,enabled,start,end,mode,startUnit,endUnit}]` | 保存并下发，返回 bands/enabledCount/log/command |

`start` / `end` 单位为 MHz。保存校验：启用通道必须 `start >= 0 && end > start`，否则返回
`{"code":400,"message":"通道 1 频段无效：开始频点须小于结束频点"}`。

保存成功示例：

```json
{ "code": 200, "message": "success", "data": {
  "bands": [ { "id": 1, "enabled": true, "start": 955.5, "end": 965.5, "mode": "轮询",
               "startUnit": "kHz", "endUnit": "kHz" } ],
  "enabledCount": 1,
  "log": "频段配置已保存，启用 1 个通道",
  "command": { "state": "ok", "message": "通道频段配置 1 路 下发成功", "last": "13:52:51" } } }
```

### 7.3 侦察底数管理（11）

| 方法 | 路径 | 主要参数 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/scout/records` | `page,size,keyword,listType` | 分页查询（非实时）；`listType`=`red/white/none` 或空 |
| GET | `/api/scout/records/{id}` | — | 明细 |
| POST | `/api/scout/records` | `{freq,bw,sym,carrier,spec,frame,snr,level,rf,status,note}` | 新增 |
| PUT | `/api/scout/records/{id}` | 同上 | 编辑 |
| DELETE | `/api/scout/records/{id}` | — | 删除 |
| PUT | `/api/scout/records/{id}/list` | `{type:"red"\|"white"\|"none"}` | 红/白名单标记 |
| DELETE | `/api/scout/records/{id}/list` | — | 移出名单 |
| POST | `/api/scout/records/{id}/guard` | — | 一键控守（占用首个空闲通道） |
| GET | `/api/scout/lists` | — | `{red,white,redCount,whiteCount}` |
| GET | `/api/scout/lists/{type}` | `type=red\|white` | 单一名单列表 |
| GET | `/api/scout/stats` | — | `{total,red,white,none}` |

`keyword` 支持频点/带宽/符号速率/射频通道号/载波/规格/帧类型/识别状态/备注模糊匹配。

一键控守成功：

```json
{ "code": 200, "message": "success", "data": {
  "record": { "id": 1001, "freq": 960500, "...": "..." },
  "channel": { "ch": 5, "freq": 960500, "sRate": 64000, "bitRate": 64000, "...": "..." },
  "message": "侦察底数记录 1001 一键控守到通道 5，频点 960500 kHz" } }
```

无空闲通道：`{"code":400,"message":"无空闲通道可配置","data":null}`（同时写 WARN 日志「侦察底数记录 x 一键控守失败：无空闲通道」）。

### 7.4 通道控守（6）

| 方法 | 路径 | 主要参数 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/channels` | — | 24 路通道列表 |
| GET | `/api/channels/{ch}` | — | 单通道 |
| PUT | `/api/channels/{ch}` | `{rf,freq,gain,sRate}` | 通道参数更新；`freq=null` 表示清空/释放 |
| POST | `/api/channels/{ch}/close` | — | 关闭通道并释放资源 |
| GET | `/api/channels/data` | — | 实时通道数据快照（每次调用刷新帧计数、频偏） |
| GET | `/api/channels/logs` | `limit`（默认 60） | 通道实时日志，仅返回 `api=true` 的接口调用记录 |

通道字段与前端表格一一对应：`ch,type,freq,sRate,bitRate,codeRate,ber,fer,gain,frames,crc,offset,rf,embed,transec,secState,reserved,demod,decode,ddc,path,filename,storeMode,sizeGB,timeMin`。
`secState` 取值 `明` / `密` / `-`；`offset` 为纯数字字符串（单位 Hz 已由表头表达）。

### 7.5 阅报查询（5）

| 方法 | 路径 | 主要参数 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/packets` | `mode=live\|history, keyword, startDate, endDate, proto=esp\|flat, anomaly, page, size` | 分页查询 |
| GET | `/api/packets/summary` | `mode` | `{total,espTotal}` |
| GET | `/api/packets/{id}` | — | 报文详情 |
| POST | `/api/packets/receive` | `{freq,name,modem}`（均可省略） | 第一阶段：TCP 收报入库，`parsing=true` |
| POST | `/api/packets/{id}/parse` | — | 第二阶段：解析回填并发 `/ws/parse` |

两阶段语义：`receive` 只落库（应用协议、端口为占位 `—`，`parsing=true`）；`parse` 回填 `app/termPort/trans/dstPort/srcPort`，
置 `parsing=false`，并向 `/ws/parse` 推送解析结果。ESP 加密报文调用 `parse` 返回
`{"code":400,"message":"ESP 加密报文载荷不可解析"}`。

### 7.6 采集配置（7）

| 方法 | 路径 | 主要参数 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/acquisition/config` | — | 采集通道配置（固定 1 路） |
| GET | `/api/acquisition/config/{uid}` | — | 单个采集通道 |
| PUT | `/api/acquisition/config/{uid}` | `{ad,ddc,demod,decode,source,center,bandwidth,gain,path,filename,channels:[1..24]}` | 保存配置（采样率 = 带宽 × 2.5；未开启 DDC/解调/译码时清空通道绑定） |
| POST | `/api/acquisition/config/{uid}/start` | — | 开始采集 |
| POST | `/api/acquisition/config/{uid}/stop` | — | 停止采集 |
| GET | `/api/acquisition/tasks` | — | 采集任务列表 |
| GET | `/api/acquisition/logs` | `limit`（默认 40） | 采集日志（仅开始/停止采集） |

采集任务返回 `{file,size,duration,path,freq,bw,fs}`，与前端表头（文件名/大小/采集时长/存储地址/中心频点/带宽/采样率）顺序一致。

开始采集未开启 DDC/AD：`{"code":400,"message":"未开启 DDC/AD 采集，无法开始采集"}`，同时写入
采集日志 `{ch:"通道1", op:"开始采集失败：未开启 DDC/AD 采集", res:"失败"}`。

启停成功返回：

```json
{ "code": 200, "message": "success", "data": {
  "config": { "uid": 1, "no": 1, "running": true, "channels": [1,2,3], "...": "..." },
  "message": "采集通道 1 开始采集",
  "command": { "state": "ok", "message": "采集通道 1 开始采集 下发成功", "last": "13:53:04" } } }
```

### 7.7 运维运控（15）

| 方法 | 路径 | 主要参数 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/ops/hardware` | — | 硬件状态，按 `server` / `board` 两组返回 |
| POST | `/api/ops/hardware/{groupKey}/power-off` | `groupKey=server\|board` | 设备断电 |
| POST | `/api/ops/hardware/{groupKey}/restart` | 同上 | 设备重启 |
| GET | `/api/ops/software` | — | 软件状态（含运行时长） |
| POST | `/api/ops/software/{id}/start` | — | 启动软件 |
| POST | `/api/ops/software/{id}/stop` | — | 终止软件 |
| POST | `/api/ops/software/{id}/restart` | — | 重启软件（运行时长重置） |
| POST | `/api/ops/self-check` | — | 统一自检 |
| GET | `/api/ops/state-logs` | `limit`（默认 50） | 服务器状态日志 |
| GET | `/api/ops/storage-config` | — | 数据存储配置 |
| PUT | `/api/ops/storage-config` | `{storeOn,logKeep,logCheck,dataKeep,dataCheck}` | 应用存储配置 |
| POST | `/api/ops/storage-config/reset` | — | 恢复默认（30/1440/3/1440） |
| GET | `/api/ops/rf-config` | — | 8 路射频配置 |
| PUT | `/api/ops/rf-config` | `[{ch,enabled,lo,gain,cepstrum}]` | 应用并下发（返回 configs/message/command） |
| POST | `/api/ops/rf-config/reset` | — | 恢复默认（本振 2450 MHz、增益 0 dB、倒谱关） |

硬件返回结构：

```json
{ "code": 200, "message": "success", "data": [
  { "key": "server", "title": "服务器硬件", "note": "主控服务器 · …",
    "items": [ { "name": "电源模块", "icon": "⬢", "status": "正常",
                 "sub": "双路冗余供电", "metric": { "label": "电压", "value": "12.05 V" },
                 "bar": null } ] } ] }
```

软件返回结构：

```json
{ "id": 1, "name": "软件1 · 信号检测", "status": "运行中",
  "startTime": "2026-12-03 13:49:02", "durationSeconds": 1037028,
  "duration": "12天 00:03:48", "cpu": "12%", "mem": "340 MB" }
```

自检返回：

```json
{ "code": 200, "message": "success", "data": {
  "ok": false, "hwOk": 14, "hwTotal": 15, "swOk": 4, "swTotal": 4,
  "time": "2026-12-15 13:53:04",
  "message": "2026-12-15 13:53:04 统一自检完成：硬件 14/15 正常，软件 4/4 正常" } }
```

射频配置应用成功：

```json
{ "code": 200, "message": "success", "data": {
  "configs": [ { "ch": 1, "enabled": true, "lo": 2500.0, "gain": 3.0, "cepstrum": true } ],
  "message": "射频配置已应用：通道1 本振 2500 MHz / 增益 3 dB / 倒谱 开",
  "command": { "state": "ok", "message": "射频配置（1 路） 下发成功", "last": "13:53:04" } } }
```

### 7.8 日志审计（3）

| 方法 | 路径 | 主要参数 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/audit/logs` | `page,size,level,type,keyword,startDate,endDate` | 分页 + 条件筛选 |
| GET | `/api/audit/logs/export` | 同上（不分页，最多 5000 条） | 导出 CSV（UTF-8 BOM，`Content-Disposition` 附件） |
| GET | `/api/audit/types` | — | 可选级别与类型枚举 |

日志项：`{time,level,type,content,api}`。类型枚举：`硬件状态/软件状态/存储/通道配置/采集/频谱配置/侦察底数/数据管理/射频配置/系统自检/配置下发/信息解析/登录鉴权/帮助中心`。

### 7.9 帮助中心（5）

| 方法 | 路径 | 主要参数 | 说明 |
| --- | --- | --- | --- |
| GET | `/api/help/docs` | — | `{product,manual,updatedAt,updatedBy}`，与前端 localStorage 结构一致 |
| GET | `/api/help/docs/{key}` | `key=product\|manual` | 单个文档 |
| PUT | `/api/help/docs/{key}` | `{content}` | 保存富文本（写「帮助中心已保存」日志） |
| POST | `/api/help/docs/{key}/reset` | — | 恢复默认内容（`default_content`） |
| GET | `/api/help/tabs` | — | 页签标识与标题 |

### 7.10 链路状态（2）

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| GET | `/api/links` | 6 条链路状态列表 |
| GET | `/api/links/{key}` | `scout/channel/packet/parse/audit/command` 单条 |

```json
{ "key": "scout", "name": "底数查询", "proto": "TCP", "endpoint": "10.10.20.31:9102",
  "state": "connected", "count": 3, "last": "13:52:51", "message": null }
```

`command` 链路的 `state` 会随指令下发变为 `ok`，`message` 为最近一次下发结果；`count` / `last` 表示累计接收条数与最近一次交互时间。

### 7.11 通用指令下发（1）

| 方法 | 路径 | 主要参数 | 说明 |
| --- | --- | --- | --- |
| POST | `/api/command/dispatch` | `{summary,level}` | 下发指令，返回 `{state:"ok",message,last}` 并写「配置下发」日志 |

## 8. WebSocket

| 地址 | 用途 | 触发时机 |
| --- | --- | --- |
| `ws://localhost:8080/ws/spectrum` | 主界面频谱图 | 后端 `RealtimeScheduler` 每 100ms 推送所有启用通道的频谱帧 |
| `ws://localhost:8080/ws/signals` | 主界面自动侦察结果 | 后端每 5s 演进识别状态，变化后推送全量列表 |
| `ws://localhost:8080/ws/recon-log` | 主界面自动侦察日志 | 任意接口或定时任务产生日志时推送单条日志 |
| `ws://localhost:8080/ws/parse` | 报文解析结果 | 调用 `POST /api/packets/{id}/parse`（含后台定时收报后的自动解析）后推送 |
| `ws://localhost:8080/ws/channel` | 通道控守实时数据 | 后端 `RealtimeScheduler` 每 5s 推送 24 路通道快照 |
| `ws://localhost:8080/ws/packet` | 阅报查询新报文通知 | 后端每 18s 接收一条新报文后推送 `{id,termId}`，解析结果另走 `/ws/parse` |
| `ws://localhost:8080/ws/ops` | 运维运控状态 | 后端每 20s 推送硬件分组与软件运行状态快照 |
| `ws://localhost:8080/ws/links` | 链路状态 | 后端每 10s 推送数据链路登记状态列表 |

说明：`setAllowedOriginPatterns("*")`，演示环境不做握手鉴权；上行消息仅回一条
`{"channel":"<name>","message":"received"}` 确认。

### 8.1 /ws/parse 消息

```json
{
  "channel": "parse",
  "id": 129,
  "time": "2026-12-15 13:52:52",
  "freq": 960500,
  "name": "遥测终端A",
  "termId": "TCP-0001",
  "app": "MQTT",
  "termPort": "1883",
  "dstPort": "1883",
  "srcPort": "50567",
  "trans": "TCP",
  "parsing": false
}
```

### 8.2 独立端点消息信封

各业务模块均使用独立的 `/ws/` 端点，信封统一为 `{ "channel":"<与端点同名>", "ts":1797..., "data":... }`，
不再使用 `/ws/realtime` + `topic` 的统一信封，便于按连接定位与抓包查看：

- `/ws/spectrum`（频谱图，100ms）：`{ "channel":"spectrum", "ts":1797..., "data":[{ "rf":1, "sequence":123, "timestampMs":1797..., "amplitudes":[...1025 点] }] }`
- `/ws/signals`（自动侦察结果，5s 状态变化时）：`{ "channel":"signals", "ts":1797..., "data":[ /* 侦察结果全量列表 */ ] }`
- `/ws/recon-log`（自动侦察日志，产生即推）：`{ "channel":"reconLog", "ts":1797..., "data":{ "time":"...", "level":"INFO", "type":"信号通知", "content":"...", "api":false } }`

前端首屏仍走 HTTP，之后由上述端点增量刷新；自动侦察日志统一经 `/ws/recon-log` 推送。

### 8.3 通道控守 / 阅报查询 / 运维运控 / 链路状态端点

四个模块各自独立端点，信封中的 `channel` 与端点同名，不再有 `topic` 字段：

| 端点 / channel | 节奏 | data |
| --- | --- | --- |
| `/ws/channel` | 5s | 24 路通道实时快照（`ChannelService.tick()` 演进帧计数/频偏） |
| `/ws/packet` | 18s | 后台新接收报文的 `{id,termId}`，解析结果另由 `/ws/parse` 推送 |
| `/ws/ops` | 20s | `{hardware, software}` 硬件分组与软件运行状态 |
| `/ws/links` | 10s | 数据链路登记状态列表 |

消息示例（其余端点结构相同，仅 `channel` 与 `data` 不同）：

```json
{
  "channel": "channel",
  "ts": 1797000000000,
  "data": [ /* 24 路通道实时快照 */ ]
}
```

此外每 12s 产生一条「信号通知」日志，经 `/ws/recon-log` 推送。节奏集中在 `com.demodulator.realtime.RealtimeScheduler` 的 `@Scheduled` 注解中，接入真实设备时只需替换各 Service 的数据生产逻辑。

## 9. 业务语义与实现假设

1. **日志单一来源**：自动侦察日志、通道实时日志、日志审计、操作日志统一落在 `sys_log`，用 `type` 区分模块、`api` 区分「接口调用产生」。
   通道实时日志接口只返回 `api=true`，即只有真实接口调用才会出现在该面板（对应前端 `pushLog(..., api)` 语义）。
2. **指令下发**：采集启停、射频配置、存储配置、频段保存等「下发类」接口都会返回 `command:{state:"ok",…}` 并写入「配置下发」日志，
   同时更新链路状态中 `command` 链路的 `state/message/last`（对应前端 `markCommand`）。
3. **一键控守**：占用序号最小的空闲通道（`freq IS NULL`），按符号速率换算 `sRate=sym*1000`、`bitRate=sRate*bitsPerSymbol`，
   载波类型优先按射频通道号从 `recon_signal` 匹配，匹配不到按 QPSK（2 bit）计算。
4. **误码率/误帧率/CRC/频偏/帧计数**：演示环境由服务端随机生成（与原前端模拟一致）；`GET /api/channels/data` 每次调用递增帧计数并抖动频偏。
5. **报文解析协议画像**：`receive` 阶段选定协议画像（SNMP/FTP/HTTP/DNS/NTP/TELNET/MQTT/SSH），保存在服务内存中，`parse` 阶段回填；
   服务重启后未解析报文会重新随机分配画像（演示语义，如接入真实解析设备可替换该实现）。
6. **历史阅报**：与实时阅报同表，`history=1` 标记；历史模式默认每页 10 条。
7. **软件重启/设备重启**：接口同步置为「运行中 / 正常」并写日志；前端如需展示「重启中」过渡态，可在调用前自行置状态。
8. **帮助中心**：后端持久化替代前端 localStorage，`reset` 回滚到 `help_doc.default_content`（即 init.sql 写入的默认文案）。
9. **自检**：统一自检会随机把少量硬件置为「告警」、软件置为「异常」，返回统计与中文提示，并写状态日志与系统日志。
10. **鉴权**：`/ws/**` 与 `/api/auth/login` 放行，其余 `/api/**` 均需 token；演示环境未做角色级权限控制（operator/admin 能力一致）。

## 10. 常见问题

- **8080 被占用**：`SERVER_PORT=18080 java -jar target/demodulator-server.jar`，同时把前端链路地址中的 8080 一并调整。
- **启动报 `Communications link failure`**：确认 MySQL 已启动、`DB_HOST/DB_PORT` 正确。
- **页面无日志推送**：确认已连接 `/ws/recon-log`，并至少调用过一次产生日志的接口（如保存频段配置、一键控守）。
- **初始数据缺失**：重新执行 `mysql ... < server/sql/init.sql`（幂等，不会覆盖已修改的业务数据）。
