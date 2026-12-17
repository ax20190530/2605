# Linux 部署归档（PetaLinux aarch64）

> 归档日期：2026-12-17
> 适用系统：PetaLinux 2024.2（scarthgap，`aarch64`，glibc 2.39，精简 rootfs）
> 板卡地址：`192.168.10.203`，部署目录：`/home/petalinux/2605/`

---

## 1. 最终部署目录结构

```text
/home/petalinux/2605/
├── dist/                         # 前端构建产物（Vue/Vite build 输出）
├── demodulator-server.jar        # 后端 Spring Boot fat jar（内置全部 Java 依赖）
├── application.yml               # 后端外部运行配置（优先级高于 jar 内同名配置）
├── server.log / server.pid       # 后端日志与 PID（后台启动方式）
├── nginx/                        # 解压「nginx-aarch64.tar.gz」得到
│   ├── sbin/nginx                # aarch64 全静态 nginx 1.30.5
│   ├── conf/nginx.conf           # 静态站点 + /api、/ws 反向代理配置
│   ├── conf/mime.types
│   ├── logs/  temp/
│   ├── start-nginx.sh / stop-nginx.sh / reload-nginx.sh
└── mysql/                        # 解压「mysql-aarch64.tar.gz」得到
    ├── bin/mysqld                # MySQL 8.0.40（aarch64，裁剪调试符号后 58.8MB）
    ├── lib/                      # 自带缺失运行库（libaio/libnuma/libstdc++/libgcc）
    ├── lib/private/              # mysqld 私有库（libssl/libcrypto/libprotobuf-lite）
    ├── lib/plugin/               # 常用小插件
    ├── share/                    # 错误消息、字符集等
    ├── my.cnf                    # 仅监听 127.0.0.1:3306，低内存参数
    ├── init.sql                  # 建库建表 + 种子数据（来自 server/sql/init.sql）
    ├── init-mysql.sh             # 首次初始化：建数据目录 + 设置 root 密码 + 导入种子数据
    ├── start-mysql.sh / stop-mysql.sh
    ├── data/                     # MySQL 数据目录（首次初始化后生成）
    └── logs/error.log            # MySQL 错误日志
```

---

## 2. 相关资料包清单

| 文件 | 大小 | SHA-256 | 说明 |
|---|---|---|---|
| `deploy/nginx-aarch64.tar.gz` | 3.2 MB | `ebe4910765324a87b1fe82a53628619983adb036209279985cb203c8ef569388` | 解压出 `nginx/`，含静态 nginx 1.30.5（aarch64）+ 已写好的配置与启停脚本 |
| `deploy/mysql-aarch64.tar.gz` | 31 MB | `3e71d00b9cd5d8e7cdd690dde318efaa042db68614c8a1b211a4d53471d2850a` | 解压出 `mysql/`，含裁剪版 MySQL 8.0.40（aarch64）+ 自带运行库 + 初始化/启停脚本 + `init.sql` |

### 2.1 nginx 包来源与校验

- 来源：`jirutka/nginx-binaries` 官方发布的预编译二进制（`https://jirutka.github.io/nginx-binaries/nginx-1.30.5-aarch64-linux`）
- 属性：ELF64 · AArch64 · **全静态链接**（无 `PT_INTERP`、无任何动态库依赖），任意 aarch64 Linux 可直接运行
- 二进制 SHA-1：`8d3b3488afde3c999cd78da9e16dd3c75af89f57`（与发布索引一致）
- 默认监听 `8088`（非 root 用户无法绑定 80；需要 80 时改 `listen 8088;` 为 `listen 80;` 并用 root 启动）
- 已配置：静态根目录 `/home/petalinux/2605/dist`，`/api/` 与 `/ws/`（含 WebSocket Upgrade 头）反代到 `127.0.0.1:8080`

### 2.2 MySQL 包来源与校验

- 来源：MySQL 官方 Community 版通用二进制包 `mysql-8.0.40-linux-glibc2.28-aarch64.tar.xz`（要求 glibc ≥ 2.28，PetaLinux 2024.2 为 glibc 2.39）
- 原始包 MD5：`a79f41ce62784a1a0e081c76116008de`（与官方 `.md5` 一致）
- 裁剪说明：
  - 原 `mysqld` 465MB（含约 400MB 调试信息），按 ELF `PT_LOAD` 截断并清除节头表后为 58.8MB；
  - 仅保留运行所需文件（`mysqld`、`lib/private`、`share`、小插件），整包 86MB；
  - 板子精简 rootfs 可能缺少的运行库已随包附带：`libaio.so.1`、`libnuma.so.1`、`libstdc++.so.6`、`libgcc_s.so.1`（Debian bookworm arm64 官方包解出，运行时通过 `LD_LIBRARY_PATH=$BASE/lib` 加载）
- 默认配置：`127.0.0.1:3306`、库 `demodulator`、账号 `root / 123456`（与 `application.yml` 默认值一致），`innodb_buffer_pool_size=64M`、关闭 `mysqlx`/`performance_schema`/binlog 以适配板卡内存
- 未包含 `mysql` 命令行客户端（官方 tarball 客户端写死默认安装路径，精简系统易报找不到 `errmsg.sys`），初始化与导入由 `init-mysql.sh` 通过 `--init-file` 自动完成

---

## 3. 遇到的问题与解决记录

### 3.1 内网 IDEA 编译报错：`java: 程序包javax.persistence不存在`

- **现象**：内网机器源码路径 `D:\项目地址\2605\2605-1\server`，打开 `AcqConfig.java` 后 `javax.persistence.*` 全部标红，Build 报 `javax.persistence` 不存在；已把本地 Maven 仓库 `newRep`（151MB）拷贝过去仍报错。
- **根因**：
  1. `javax.persistence` 来自 `spring-boot-starter-data-jpa` 传递依赖 `jakarta.persistence-api:2.2.3`，不是 JDK 自带；
  2. `.idea/workspace.xml` 固化了本机绝对路径：`localRepository=C:\maven3.6\newRep`、`userSettingsFile=C:\maven3.6\conf\settings.xml`、`mavenHome=$PROJECT_DIR$/../../../../../../maven3.6`；内网项目在 `D:\项目地址\2605\2605-1\server`，该相对路径越过 D 盘根目录失效，Maven 回退到空的默认仓库；内网无外网，无法从 aliyun 镜像下载依赖，导致整个 classpath 没有三方 jar；
  3. 仅拷贝 `newRep` 但未在 IDEA/settings.xml 中指向正确路径且未开启离线模式，也会再次尝试联网失败。
- **解决**：
  - 推荐：直接运行 fat jar，内网不需要在 IDEA 里首次解析依赖；
  - 若必须内网跑源码：Maven 与仓库同路径拷贝（如都放 `C:\maven3.6`），`settings.xml` 配 `<offline>true</offline>`，**不要拷贝本机 `.idea`**，IDEA 中配置 JDK 1.8、Maven home、User settings、勾选 Work offline，再执行 `Reload All Maven Projects`；
  - 验证：External Libraries 出现 `jakarta.persistence-api-2.2.3.jar`，或命令行 `mvn -o clean package -DskipTests` 成功。

### 3.2 板子没有 nginx，也无法联网安装

- **现象**：`/etc` 下无 nginx 目录，板子为精简 PetaLinux，无包管理器、无外网；`ps -ef | grep nginx` 报 `grep: command not found`。
- **解决**：在开发机下载 aarch64 全静态 nginx 二进制并配好 `nginx.conf` 与启停脚本，打包为 `nginx-aarch64.tar.gz`；上传解压即可运行，无需安装任何依赖。
- **端口说明**：登录用户非 root，默认监听 `8088`；若需 80 端口，改 `nginx.conf` 后使用 root 启动。
- **前后端联调说明**：当前 `dist` 生产构建默认直连 `http://<当前主机>:8080` 与 `ws://<当前主机>:8080/ws/*`（后端已放开 CORS `*` 与 WS Origin `*`），nginx 仅负责 8088 托管静态页；如需只暴露 8088 单端口，可访问 `http://192.168.10.203:8088/?api=.`（走 nginx 的 `/api`、`/ws` 反代），或构建前设置 `VITE_API_BASE=.` 重新打包。

### 3.3 板子没有 MySQL，后端启动数据库连接失败

- **现象**：后端启动报数据库连接失败（`Communications link failure` / 连接被拒绝），板子无 MySQL/MariaDB。
- **解决**：下载官方 MySQL 8.0.40 aarch64 通用二进制包，裁剪调试符号并附带缺失运行库，提供 `my.cnf` 与 `init-mysql.sh`；通过 `--initialize-insecure` 初始化数据目录，首次启动用 `--init-file=bootstrap.sql` 一次性设置 root 密码并执行 `init.sql`（幂等建库建表 + 种子数据）。

### 3.4 外部 `application.yml` 的作用

- Spring Boot 自动读取**启动时工作目录**下的 `application.yml`，优先级高于 jar 内默认配置；
- 控制后端端口（`server.port=8080`）、MySQL 连接（`spring.datasource.*`）、设备 TCP 下发地址（`device.tcp.*`）、JPA `ddl-auto: update`、日志级别等；
- 必须在 `/home/petalinux/2605` 目录下启动 jar 才会读到该文件；修改 yml 后重启后端生效，无需重新打包。

### 3.5 精简 rootfs 注意事项

- 没有 `grep`（`ps` 等可能可用），脚本与检查命令尽量不依赖 `grep`；
- 没有 `tar` 时可通过 Xshell SFTP 直接上传解压后的目录；
- 无 systemd/开机自启，板子重启后需手动按顺序拉起 MySQL → 后端 → nginx。

---

## 4. 首次部署步骤

前置检查（建议可用内存 ≥ 1GB，磁盘剩余 ≥ 300MB）：

```sh
cat /proc/meminfo | head -3
df -h /home/petalinux
```

上传 `nginx-aarch64.tar.gz`、`mysql-aarch64.tar.gz` 到 `/home/petalinux/2605/`，并确保 `dist/`、`demodulator-server.jar`、`application.yml` 已就位：

```sh
cd /home/petalinux/2605
tar -xzf nginx-aarch64.tar.gz
tar -xzf mysql-aarch64.tar.gz
chmod +x nginx/sbin/nginx nginx/*.sh mysql/bin/mysqld mysql/*.sh

# 1) 初始化并启动 MySQL（root/123456 + 导入 init.sql）
./mysql/init-mysql.sh

# 2) 启动后端（后台，记录 PID）
nohup java -jar demodulator-server.jar > server.log 2>&1 &
echo $! > server.pid

# 3) 启动 nginx
./start-nginx.sh
```

访问：`http://192.168.10.203:8088/`。
若 `application.yml` 中数据库密码不是 `123456`，首次执行前同步修改 `mysql/init-mysql.sh` 中的 3 处密码（或把 yml 改回默认值）。

---

## 5. 后续更新流程（前端 / 后端 / 数据库）

### 5.1 开发机重新打包

```bat
:: 前端
cd /d C:\Users\19331\Desktop\12-16\2605
npm run build

:: 后端
cd /d C:\Users\19331\Desktop\12-16\2605\server
mvn clean package -DskipTests
```

产物：`2605\dist\`、`2605\server\target\demodulator-server.jar`。内网无需 Maven/源码，只替换产物。

### 5.2 板子上更新

```sh
cd /home/petalinux/2605
# 停后端
kill "$(cat server.pid)"

# —— 数据库改动（按情况选择）——
# A. 仅实体类新增字段/表：无需操作，后端重启时 ddl-auto=update 自动生效
# B. 需要执行增量 SQL：停 MySQL 后用 --init-file 执行（SQL 需幂等）
./mysql/stop-mysql.sh
LD_LIBRARY_PATH=$PWD/mysql/lib ./mysql/bin/mysqld \
  --defaults-file=$PWD/mysql/my.cnf --init-file=$PWD/update.sql --daemonize
# C. 整体重建数据库（会清空数据）：
# ./mysql/stop-mysql.sh && mv mysql/data mysql/data_bak_old && ./mysql/init-mysql.sh

# 替换 dist（上传覆盖）与 demodulator-server.jar（上传覆盖）

# 启动后端
nohup java -jar demodulator-server.jar > server.log 2>&1 &
echo $! > server.pid

# nginx：只替换 dist 无需重启；改过 nginx.conf 才需要
./reload-nginx.sh
```

### 5.3 启停速查

| 操作 | 命令 |
|---|---|
| 启动 MySQL | `./mysql/start-mysql.sh` |
| 停止 MySQL | `./mysql/stop-mysql.sh` |
| 初始化 MySQL（首次/重建） | `./mysql/init-mysql.sh` |
| 启动后端（后台） | `cd /home/petalinux/2605 && nohup java -jar demodulator-server.jar > server.log 2>&1 & echo $! > server.pid` |
| 停止后端 | `kill "$(cat /home/petalinux/2605/server.pid)"` |
| 启动/停止/重载 nginx | `./start-nginx.sh` / `./stop-nginx.sh` / `./reload-nginx.sh` |

板子重启后启动顺序：`./mysql/start-mysql.sh` → 后端 jar → `./start-nginx.sh`。

---

## 6. 验证清单

1. `ls mysql/data/demodulator` 存在（种子数据导入成功），`mysql/logs/error.log` 无 ERROR；
2. `tail -n 50 server.log` 出现 `Started DemodulatorApplication`，无 `Communications link failure`；
3. `cat nginx/logs/nginx.pid` 有值，`nginx/logs/error.log` 无 `bind() failed` / `Permission denied`；
4. 浏览器访问 `http://192.168.10.203:8088/` 登录成功，WebSocket 实时数据正常（通道、频谱、自动侦察等）；
5. 页面更新后若仍是旧版，`Ctrl+F5` 强刷（仅缓存 `index.html`，`assets/` 为 hash 文件名）。

## 7. 常见故障速查

| 现象 | 排查方向 |
|---|---|
| 后端报数据库连接失败 | 先确认 MySQL 已启动：`cat mysql/mysql.pid`、`kill -0 $(cat mysql/mysql.pid)`；再核对 `application.yml` 账号密码/端口 |
| 手动启动 mysqld 报缺 `libaio.so.1` 等 | 必须设置 `LD_LIBRARY_PATH=/home/petalinux/2605/mysql/lib`（脚本已内置） |
| `mysqld` 无法执行/找不到解释器 | 确认板子为 aarch64 且存在 `/lib/ld-linux-aarch64.so.1`（PetaLinux glibc 默认有） |
| MySQL 内存占用过高 | 调小 `my.cnf` 的 `innodb_buffer_pool_size`（如 32M），重启 MySQL |
| nginx 启动报 bind 失败/权限不足 | 8088 被占用或改成了 80 非 root 启动；改回 `listen 8088;` 或 root 启动 |
| 8088 页面打开但接口失败 | 确认后端 8080 在监听；或改用 `http://<ip>:8088/?api=.` 走 nginx 反代 |
| 初始化 SQL 报错 | 查看 `mysql/logs/error.log`；确认 `init.sql` 为最新版本且是幂等写法 |
