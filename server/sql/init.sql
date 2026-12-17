-- =============================================================
-- 信号解调器演示系统 —— 数据库初始化脚本
-- 用法：mysql -uroot -p < server/sql/init.sql
-- 说明：脚本幂等（CREATE TABLE IF NOT EXISTS + INSERT IGNORE），可重复执行
--       JPA ddl-auto=update 也可自行建表，但种子数据需由本脚本写入
-- =============================================================

CREATE DATABASE IF NOT EXISTS `demodulator`
  DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;

USE `demodulator`;

SET NAMES utf8mb4;

-- -------------------------------------------------------------
-- 账号与令牌
-- -------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `sys_user` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `username` VARCHAR(64) NOT NULL COMMENT '登录账号',
  `password` VARCHAR(128) NOT NULL COMMENT 'SHA-256 摘要',
  `role` VARCHAR(32) NOT NULL COMMENT '角色：operator / admin',
  `role_label` VARCHAR(32) NOT NULL COMMENT '角色中文名',
  `enabled` BIT(1) NOT NULL DEFAULT b'1' COMMENT '是否启用',
  `created_at` DATETIME NULL COMMENT '创建时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_sys_user_username` (`username`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='演示账号';

CREATE TABLE IF NOT EXISTS `sys_token` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `token` VARCHAR(64) NOT NULL COMMENT '登录令牌',
  `username` VARCHAR(64) NOT NULL COMMENT '账号',
  `role` VARCHAR(32) NOT NULL COMMENT '角色',
  `role_label` VARCHAR(32) NOT NULL COMMENT '角色中文名',
  `login_at` DATETIME NOT NULL COMMENT '登录时间',
  `expire_at` DATETIME NOT NULL COMMENT '过期时间',
  `active` BIT(1) NOT NULL DEFAULT b'1' COMMENT '是否有效',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_sys_token_token` (`token`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='登录令牌';

-- -------------------------------------------------------------
-- 统一日志（自动侦察日志 / 通道实时日志 / 日志审计 / 操作日志）
-- -------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `sys_log` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `log_time` DATETIME NOT NULL COMMENT '日志时间',
  `level` VARCHAR(16) NOT NULL COMMENT 'INFO / WARN / ERROR',
  `type` VARCHAR(32) NOT NULL COMMENT '日志类型',
  `content` VARCHAR(1024) NOT NULL COMMENT '日志内容',
  `api` BIT(1) NOT NULL DEFAULT b'1' COMMENT '是否由接口调用产生',
  PRIMARY KEY (`id`),
  KEY `idx_sys_log_time` (`log_time`),
  KEY `idx_sys_log_api` (`api`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='统一日志';

-- -------------------------------------------------------------
-- 自动侦察：侦察结果、通道频段配置
-- -------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `recon_signal` (
  `id` BIGINT NOT NULL COMMENT '信号序号',
  `rf` INT NOT NULL COMMENT '射频通道号',
  `freq` BIGINT NOT NULL COMMENT '中心频点 kHz',
  `bw` BIGINT NOT NULL COMMENT '带宽 kHz',
  `sym` INT NOT NULL COMMENT '符号速率 kbps',
  `carrier` VARCHAR(32) NULL COMMENT '载波类型',
  `spec` VARCHAR(32) NULL COMMENT '信道规格',
  `frame_type` VARCHAR(32) NULL COMMENT '帧类型',
  `snr` DOUBLE NOT NULL COMMENT '信噪比 dB',
  `level_dbm` INT NOT NULL COMMENT '电平 dBm',
  `status` VARCHAR(16) NOT NULL COMMENT '识别状态',
  `signal_time` DATETIME NOT NULL COMMENT '侦察时间',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='自动侦察结果';

CREATE TABLE IF NOT EXISTS `recon_band` (
  `id` INT NOT NULL COMMENT '通道号',
  `enabled` BIT(1) NOT NULL DEFAULT b'1' COMMENT '是否启用',
  `start_freq` DOUBLE NOT NULL COMMENT '开始频点 MHz',
  `end_freq` DOUBLE NOT NULL COMMENT '结束频点 MHz',
  `mode` VARCHAR(16) NOT NULL COMMENT '侦察模式：单次 / 轮询',
  `start_unit` VARCHAR(8) NOT NULL DEFAULT 'kHz' COMMENT '开始频点单位',
  `end_unit` VARCHAR(8) NOT NULL DEFAULT 'kHz' COMMENT '结束频点单位',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='通道频段配置';

-- -------------------------------------------------------------
-- 侦察底数
-- -------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `scout_record` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '记录序号',
  `record_time` DATETIME NOT NULL COMMENT '记录时间',
  `freq` BIGINT NOT NULL COMMENT '中心频点 kHz',
  `bw` BIGINT NOT NULL COMMENT '带宽 kHz',
  `sym` INT NOT NULL COMMENT '符号速率 kbps',
  `carrier` VARCHAR(32) NULL COMMENT '载波类型',
  `spec` VARCHAR(32) NULL COMMENT '信道规格',
  `frame_type` VARCHAR(32) NULL COMMENT '帧类型',
  `snr` DOUBLE NOT NULL COMMENT '信噪比 dB',
  `level_dbm` INT NOT NULL COMMENT '电平 dBm',
  `rf` INT NOT NULL COMMENT '射频通道号',
  `status` VARCHAR(16) NOT NULL COMMENT '识别状态',
  `note` VARCHAR(255) NULL COMMENT '备注',
  `list_type` VARCHAR(16) NULL COMMENT '名单类型：red / white / NULL',
  PRIMARY KEY (`id`),
  KEY `idx_scout_time` (`record_time`),
  KEY `idx_scout_list` (`list_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='侦察底数记录';

-- -------------------------------------------------------------
-- 通道控守
-- -------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `channel` (
  `ch` INT NOT NULL COMMENT '通道号',
  `channel_type` VARCHAR(16) NOT NULL COMMENT '通道类型：高速 / 低速',
  `freq` BIGINT NULL COMMENT '中心频点 kHz',
  `s_rate` BIGINT NULL COMMENT '符号速率 kbps',
  `bit_rate` BIGINT NULL COMMENT '码率 bps',
  `code_rate` VARCHAR(16) NULL COMMENT '码率标识，如 1/2',
  `ber` VARCHAR(16) NULL COMMENT '误码率',
  `fer` VARCHAR(16) NULL COMMENT '误帧率',
  `gain` INT NULL COMMENT '增益 dB',
  `frames` BIGINT NULL COMMENT '帧计数',
  `crc` VARCHAR(16) NULL COMMENT 'CRC 通过率',
  `freq_offset` VARCHAR(16) NULL COMMENT '频偏 Hz',
  `rf` VARCHAR(8) NULL COMMENT '射频通道号',
  `embed` VARCHAR(8) NULL COMMENT '是否嵌入信道',
  `transec` VARCHAR(8) NULL COMMENT '是否 Transec',
  `sec_state` VARCHAR(8) NULL COMMENT '明密状态：明 / 密 / -',
  `reserved_note` VARCHAR(16) NULL COMMENT '预留字段',
  `demod` BIT(1) NULL COMMENT '解调采集',
  `decode` BIT(1) NULL COMMENT '译码采集',
  `ddc` BIT(1) NULL COMMENT 'DDC 采集',
  `path` VARCHAR(255) NULL COMMENT '存储路径',
  `filename` VARCHAR(128) NULL COMMENT '文件名',
  `store_mode` VARCHAR(16) NULL COMMENT '存储模式：size / time',
  `size_gb` INT NULL COMMENT '按大小存储 GB',
  `time_min` INT NULL COMMENT '按时间存储 分钟',
  PRIMARY KEY (`ch`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='控守通道';

CREATE TABLE IF NOT EXISTS `packet` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `packet_time` DATETIME NOT NULL COMMENT '报文时间',
  `freq` BIGINT NULL COMMENT '频点 kHz',
  `name` VARCHAR(64) NULL COMMENT '终端名称',
  `app` VARCHAR(32) NULL COMMENT '应用协议',
  `term_port` VARCHAR(16) NULL COMMENT '终端端口',
  `dst_mac` VARCHAR(32) NULL COMMENT '目标 MAC',
  `dst_ip` VARCHAR(48) NULL COMMENT '目标 IP',
  `dst_port` VARCHAR(16) NULL COMMENT '目标端口',
  `trans` VARCHAR(16) NULL COMMENT '传输层协议',
  `src_mac` VARCHAR(32) NULL COMMENT '源 MAC',
  `src_ip` VARCHAR(48) NULL COMMENT '源 IP',
  `src_port` VARCHAR(16) NULL COMMENT '源端口',
  `modem` VARCHAR(32) NULL COMMENT '调制解调器',
  `term_id` VARCHAR(32) NULL COMMENT '终端 ID',
  `proto` VARCHAR(16) NULL COMMENT 'ESP 表示加密报文',
  `esp_mode` VARCHAR(16) NULL COMMENT 'ESP 封装模式',
  `spi` VARCHAR(32) NULL COMMENT 'SPI',
  `seq` BIGINT NULL COMMENT '序列号',
  `payload_len` INT NULL COMMENT '载荷长度',
  `ike` VARCHAR(32) NULL COMMENT 'IKE 关联',
  `anomaly` VARCHAR(32) NULL COMMENT '异常标记',
  `history` BIT(1) NOT NULL DEFAULT b'0' COMMENT '是否历史阅报',
  `parsing` BIT(1) NOT NULL DEFAULT b'0' COMMENT '是否解析中',
  PRIMARY KEY (`id`),
  KEY `idx_packet_time` (`packet_time`),
  KEY `idx_packet_history` (`history`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='报文';

-- -------------------------------------------------------------
-- 采集配置
-- -------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `acq_config` (
  `uid` INT NOT NULL COMMENT '采集通道标识',
  `no` INT NOT NULL COMMENT '采集通道号',
  `ad` BIT(1) NOT NULL DEFAULT b'0' COMMENT 'AD 采集',
  `ddc` BIT(1) NOT NULL DEFAULT b'0' COMMENT 'DDC 采集',
  `demod` BIT(1) NOT NULL DEFAULT b'0' COMMENT '解调采集',
  `decode` BIT(1) NOT NULL DEFAULT b'0' COMMENT '译码采集',
  `source` VARCHAR(32) NULL COMMENT 'AD 通道',
  `center` DOUBLE NULL COMMENT '中心频点 MHz',
  `bandwidth` DOUBLE NULL COMMENT '带宽 MHz',
  `sample_rate` DOUBLE NULL COMMENT '采样率 MHz',
  `gain` INT NULL COMMENT '幅度放大 倍',
  `path` VARCHAR(255) NULL COMMENT '存储路径',
  `filename` VARCHAR(128) NULL COMMENT '文件名',
  `bind_channels` VARCHAR(256) NULL COMMENT '绑定通道号，逗号分隔',
  `running` BIT(1) NOT NULL DEFAULT b'0' COMMENT '是否采集中',
  `updated_at` DATETIME NULL COMMENT '更新时间',
  PRIMARY KEY (`uid`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='采集通道配置';

CREATE TABLE IF NOT EXISTS `acq_task` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `file_name` VARCHAR(255) NOT NULL COMMENT '文件名',
  `file_size` VARCHAR(32) NOT NULL COMMENT '文件大小',
  `duration` VARCHAR(16) NOT NULL COMMENT '采集时长',
  `store_path` VARCHAR(128) NOT NULL COMMENT '存储地址',
  `center_freq` BIGINT NULL COMMENT '中心频点 kHz',
  `bandwidth` BIGINT NULL COMMENT '带宽 kHz',
  `sample_rate` BIGINT NULL COMMENT '采样率 kHz',
  `created_at` DATETIME NULL COMMENT '创建时间',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='采集任务';

CREATE TABLE IF NOT EXISTS `acq_log` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `log_time` DATETIME NOT NULL COMMENT '日志时间',
  `channel_name` VARCHAR(16) NOT NULL COMMENT '采集通道',
  `op` VARCHAR(64) NOT NULL COMMENT '操作',
  `result` VARCHAR(16) NOT NULL COMMENT '结果：成功 / 失败',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='采集日志';

-- -------------------------------------------------------------
-- 运维运控
-- -------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `device_hw` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `group_key` VARCHAR(32) NOT NULL COMMENT '分组标识',
  `group_title` VARCHAR(64) NOT NULL COMMENT '分组名称',
  `group_note` VARCHAR(255) NOT NULL COMMENT '分组说明',
  `name` VARCHAR(64) NOT NULL COMMENT '硬件名称',
  `icon` VARCHAR(16) NOT NULL COMMENT '图标',
  `status` VARCHAR(16) NOT NULL COMMENT '状态',
  `sub_text` VARCHAR(128) NOT NULL COMMENT '状态说明',
  `metric_label` VARCHAR(32) NOT NULL COMMENT '指标名称',
  `metric_value` VARCHAR(48) NOT NULL COMMENT '指标值',
  `bar` INT NULL COMMENT '占用条百分比',
  `sort_order` INT NOT NULL COMMENT '排序',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='硬件状态';

CREATE TABLE IF NOT EXISTS `device_sw` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `name` VARCHAR(64) NOT NULL COMMENT '软件名称',
  `status` VARCHAR(16) NOT NULL COMMENT '状态',
  `start_time` DATETIME NOT NULL COMMENT '启动时间',
  `uptime_seconds` BIGINT NOT NULL DEFAULT 0 COMMENT '累计运行秒数',
  `uptime_at` DATETIME NOT NULL COMMENT '统计时刻',
  `cpu` VARCHAR(16) NOT NULL COMMENT 'CPU 占用',
  `mem` VARCHAR(16) NOT NULL COMMENT '内存占用',
  `sort_order` INT NOT NULL COMMENT '排序',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='软件状态';

CREATE TABLE IF NOT EXISTS `storage_config` (
  `id` INT NOT NULL COMMENT '主键',
  `store_on` BIT(1) NOT NULL DEFAULT b'1' COMMENT '数据存储开关',
  `log_keep` INT NOT NULL COMMENT '日志保留天数',
  `log_check` INT NOT NULL COMMENT '日志检查周期（分）',
  `data_keep` INT NOT NULL COMMENT '系统数据保留天数',
  `data_check` INT NOT NULL COMMENT '系统数据检查周期（分）',
  `updated_at` DATETIME NULL COMMENT '更新时间',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='数据存储配置';

CREATE TABLE IF NOT EXISTS `rf_config` (
  `ch` INT NOT NULL COMMENT '通道号',
  `enabled` BIT(1) NOT NULL DEFAULT b'1' COMMENT '是否启用',
  `lo_freq` DOUBLE NOT NULL COMMENT '本振 MHz',
  `freq_offset` DOUBLE NOT NULL DEFAULT 0 COMMENT '频偏 Hz',
  `gain` DOUBLE NOT NULL COMMENT '增益 dB',
  `cepstrum` BIT(1) NOT NULL DEFAULT b'0' COMMENT '倒谱开关',
  PRIMARY KEY (`ch`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='射频配置';

CREATE TABLE IF NOT EXISTS `state_log` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `log_time` DATETIME NOT NULL COMMENT '时间',
  `obj` VARCHAR(32) NOT NULL COMMENT '对象',
  `type` VARCHAR(16) NOT NULL COMMENT '类型',
  `param` VARCHAR(128) NOT NULL COMMENT '参数',
  `result` VARCHAR(16) NOT NULL COMMENT '结果',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='服务器状态日志';

-- -------------------------------------------------------------
-- 帮助中心
-- -------------------------------------------------------------
CREATE TABLE IF NOT EXISTS `help_doc` (
  `id` BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
  `doc_key` VARCHAR(32) NOT NULL COMMENT 'product / manual',
  `title` VARCHAR(64) NOT NULL COMMENT '标题',
  `content` LONGTEXT NOT NULL COMMENT '富文本内容',
  `default_content` LONGTEXT NOT NULL COMMENT '默认内容',
  `updated_at` DATETIME NULL COMMENT '更新时间',
  `updated_by` VARCHAR(64) NULL COMMENT '更新人',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_help_doc_key` (`doc_key`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='帮助文档';

-- =============================================================
-- 种子数据
-- =============================================================

-- 演示账号：operator / 123456，admin / 123456（SHA-256 摘要）
INSERT IGNORE INTO `sys_user` (`id`, `username`, `password`, `role`, `role_label`, `enabled`, `created_at`) VALUES
  (1, 'operator', '8d969eef6ecad3c29a3a629280e686cf0c3f5d5a86aff3ca12020c923adc6c92', 'operator', '操作员', b'1', '2024-01-01 08:00:00'),
  (2, 'admin',    '8d969eef6ecad3c29a3a629280e686cf0c3f5d5a86aff3ca12020c923adc6c92', 'admin',    '管理员', b'1', '2024-01-01 08:00:00');

-- 自动侦察结果（8 条）
INSERT IGNORE INTO `recon_signal` (`id`, `rf`, `freq`, `bw`, `sym`, `carrier`, `spec`, `frame_type`, `snr`, `level_dbm`, `status`, `signal_time`) VALUES
  (1, 1, 960500,  20000, 64,  'BPSK',   'ABCD-I',  'ITA', 11.2, -52, '已识别', '2026-12-15 08:12:33'),
  (2, 2, 1101000, 40000, 128, 'QPSK',   'ABCD-I',  '未知', 14.8, -46, '已识别', '2026-12-15 08:31:07'),
  (3, 3, 1380750, 15000, 32,  '8PSK',   'ABCD-II', 'ITA',  9.5, -58, '已识别', '2026-12-15 08:52:41'),
  (4, 4, 1512000, 80000, 512, '16APSK', 'ABCD-II', 'AH',  16.3, -42, '已识别', '2026-12-15 09:10:18'),
  (5, 5, 1675250, 30000, 96,  'QPSK',   '未知',    'ITA', 12.1, -55, '已识别', '2026-12-15 09:26:55'),
  (6, 6, 1840000, 60000, 256, '8PSK',   '未知',    'AH',  13.4, -48, '识别中', '2026-12-15 09:41:12'),
  (7, 7, 1050300, 25000, 48,  'BPSK',   'ABCD-I',  '未知',  8.7, -60, '识别中', '2026-12-15 09:58:30'),
  (8, 8, 1180200, 12000, 24,  'QPSK',   '未知',    'ITA',   7.9, -63, '等待',   '2026-12-15 10:05:49');

-- 通道频段配置（8 路，默认启用、单次侦察）
INSERT IGNORE INTO `recon_band` (`id`, `enabled`, `start_freq`, `end_freq`, `mode`, `start_unit`, `end_unit`) VALUES
  (1, b'1', 950, 2150, '单次', 'kHz', 'kHz'),
  (2, b'1', 950, 2150, '单次', 'kHz', 'kHz'),
  (3, b'1', 950, 2150, '单次', 'kHz', 'kHz'),
  (4, b'1', 950, 2150, '单次', 'kHz', 'kHz'),
  (5, b'1', 950, 2150, '单次', 'kHz', 'kHz'),
  (6, b'1', 950, 2150, '单次', 'kHz', 'kHz'),
  (7, b'1', 950, 2150, '单次', 'kHz', 'kHz'),
  (8, b'1', 950, 2150, '单次', 'kHz', 'kHz');

-- 侦察底数记录（42 条）
INSERT IGNORE INTO `scout_record` (`id`, `record_time`, `freq`, `bw`, `sym`, `carrier`, `spec`, `frame_type`, `snr`, `level_dbm`, `rf`, `status`, `note`, `list_type`) VALUES
  (1001, '2024-01-05 08:11:03', 960500,  20000, 64,  'BPSK',   'ABCD-I',  'ITA', 11.2, -52, 1, '已识别', '常发信号', 'red'),
  (1002, '2024-01-05 09:32:45', 1380750, 15000, 32,  '8PSK',   'ABCD-II', 'ITA',  9.5, -58, 3, '已识别', '', 'white'),
  (1003, '2024-01-05 10:05:12', 1675250, 30000, 96,  'QPSK',   '未知',    'ITA', 12.1, -55, 5, '识别中', '待复核', NULL),
  (1004, '2024-01-05 10:48:30', 1180200, 12000, 24,  'QPSK',   '未知',    '未知', 7.9, -63, 8, '等待', '', NULL),
  (1005, '2024-01-05 11:22:18', 1101000, 40000, 128, 'QPSK',   'ABCD-I',  '未知', 14.8, -46, 2, '已识别', '轮询发现', NULL),
  (1006, '2024-01-05 12:04:51', 1512000, 80000, 512, '16APSK', 'ABCD-II', 'AH',  16.3, -42, 4, '已识别', '高速链路', 'red'),
  (1007, '2024-01-05 13:15:09', 1840000, 60000, 256, '8PSK',   '未知',    'AH',  13.4, -48, 6, '识别中', '', NULL),
  (1008, '2024-01-05 14:08:37', 1050300, 25000, 48,  'BPSK',   'ABCD-I',  '未知',  8.7, -60, 7, '等待', '低信噪比', NULL),
  (1009, '2024-01-05 15:41:26', 1120500, 20000, 64,  'BPSK',   'ABCD-I',  'ITA', 10.6, -53, 1, '已识别', '', 'white'),
  (1010, '2024-01-05 16:23:44', 1245000, 40000, 128, 'QPSK',   'ABCD-I',  'AH',  13.9, -47, 2, '已识别', '业务链路', NULL),
  (1011, '2024-01-05 17:02:11', 1305000, 32000, 96,  'QPSK',   'ABCD-II', 'ITA', 11.7, -54, 3, '已识别', '', NULL),
  (1012, '2024-01-05 18:36:58', 1455000, 48000, 192, '8PSK',   'ABCD-II', 'AH',  12.8, -50, 4, '识别中', '待观察', 'red'),
  (1013, '2024-01-05 19:12:30', 1580000, 24000, 48,  'QPSK',   '未知',    '未知',  9.2, -59, 5, '等待', '', NULL),
  (1014, '2024-01-05 20:47:05', 1725000, 16000, 32,  'BPSK',   'ABCD-I',  'ITA',  8.4, -61, 6, '等待', '', NULL),
  (1015, '2024-01-05 21:19:42', 1770000, 36000, 144, '16APSK', 'ABCD-II', 'AH',  15.1, -45, 7, '已识别', '高码率', NULL),
  (1016, '2024-01-06 08:05:33', 1900000, 20000, 64,  'QPSK',   'ABCD-I',  'ITA', 10.9, -54, 8, '已识别', '', NULL),
  (1017, '2024-01-06 09:11:07', 1960000, 28000, 80,  '8PSK',   '未知',    '未知',  9.8, -57, 1, '识别中', '', NULL),
  (1018, '2024-01-06 10:02:56', 1020000, 18000, 48,  'BPSK',   'ABCD-I',  'ITA',  7.6, -62, 2, '等待', '夜间偶发', NULL),
  (1019, '2024-01-06 11:34:20', 1340000, 22000, 64,  'QPSK',   'ABCD-II', 'AH',  11.4, -53, 3, '已识别', '', 'white'),
  (1020, '2024-01-06 12:48:39', 1210000, 30000, 96,  '8PSK',   'ABCD-II', 'ITA', 12.6, -51, 4, '已识别', '', NULL),
  (1021, '2024-01-06 13:26:14', 1430000, 26000, 72,  'QPSK',   '未知',    '未知',  9.3, -58, 5, '等待', '', NULL),
  (1022, '2024-01-06 14:55:02', 1555000, 34000, 112, '16APSK', 'ABCD-I',  'AH',  14.2, -46, 6, '已识别', '轮询发现', NULL),
  (1023, '2024-01-06 15:37:48', 1680000, 20000, 56,  'BPSK',   'ABCD-I',  'ITA',  8.9, -60, 7, '识别中', '', NULL),
  (1024, '2024-01-06 16:09:25', 1805000, 42000, 160, '8PSK',   'ABCD-II', 'AH',  13.1, -49, 8, '已识别', '', NULL),
  (1025, '2024-01-06 17:44:11', 1930000, 24000, 64,  'QPSK',   '未知',    'ITA', 10.2, -55, 1, '识别中', '待复核', NULL),
  (1026, '2024-01-07 08:18:36', 980000,  16000, 32,  'BPSK',   'ABCD-I',  '未知',  7.8, -61, 2, '等待', '', NULL),
  (1027, '2024-01-07 09:52:07', 1075000, 36000, 96,  'QPSK',   'ABCD-II', 'ITA', 12.4, -52, 3, '已识别', '常发信号', NULL),
  (1028, '2024-01-07 10:31:54', 1265000, 28000, 80,  '8PSK',   'ABCD-I',  'AH',  11.1, -54, 4, '已识别', '', NULL),
  (1029, '2024-01-07 11:18:22', 1400000, 20000, 48,  'QPSK',   '未知',    '未知',  9.6, -57, 5, '识别中', '', NULL),
  (1030, '2024-01-07 12:46:09', 1620000, 44000, 176, '16APSK', 'ABCD-II', 'AH',  15.6, -44, 6, '已识别', '高速链路', NULL),
  (1031, '2024-01-07 13:29:41', 1745000, 22000, 64,  'BPSK',   'ABCD-I',  'ITA',  8.6, -59, 7, '等待', '', NULL),
  (1032, '2024-01-07 14:05:17', 1870000, 32000, 128, '8PSK',   'ABCD-II', 'ITA', 12.9, -50, 8, '已识别', '', NULL),
  (1033, '2024-01-07 15:52:33', 1150000, 18000, 40,  'QPSK',   '未知',    '未知',  8.2, -60, 1, '等待', '弱信号', NULL),
  (1034, '2024-01-07 16:38:50', 1280000, 26000, 72,  'BPSK',   'ABCD-I',  'ITA',  9.1, -58, 2, '识别中', '', NULL),
  (1035, '2024-01-07 17:14:06', 1470000, 38000, 128, 'QPSK',   'ABCD-II', 'AH',  13.6, -48, 3, '已识别', '', NULL),
  (1036, '2024-01-07 18:41:29', 1655000, 24000, 64,  '8PSK',   'ABCD-I',  'ITA', 10.8, -54, 4, '已识别', '待复核', NULL),
  (1037, '2024-01-07 19:27:55', 1810000, 30000, 96,  'QPSK',   'ABCD-II', '未知', 11.3, -53, 5, '识别中', '', NULL),
  (1038, '2024-01-07 20:09:18', 1980000, 20000, 48,  'BPSK',   '未知',    'ITA',  7.4, -62, 6, '等待', '', NULL),
  (1039, '2024-01-08 08:33:44', 1035000, 16000, 32,  'QPSK',   'ABCD-I',  'ITA',  8.1, -60, 7, '等待', '', NULL),
  (1040, '2024-01-08 09:47:12', 1365000, 28000, 80,  '8PSK',   'ABCD-II', 'AH',  12.2, -52, 8, '已识别', '', NULL),
  (1041, '2024-01-08 10:25:31', 1495000, 36000, 112, '16APSK', 'ABCD-I',  'AH',  14.7, -45, 1, '已识别', '高码率', NULL),
  (1042, '2024-01-08 11:58:03', 1615000, 22000, 64,  'QPSK',   'ABCD-II', 'ITA', 10.4, -55, 2, '识别中', '', NULL);

-- 控守通道（24 路：2 路高速 + 22 路低速，前 4 路已配置）
INSERT IGNORE INTO `channel` (`ch`, `channel_type`, `freq`, `s_rate`, `bit_rate`, `code_rate`, `ber`, `fer`, `gain`, `frames`, `crc`, `freq_offset`, `rf`, `embed`, `transec`, `sec_state`, `reserved_note`, `demod`, `decode`, `ddc`, `path`, `filename`, `store_mode`, `size_gb`, `time_min`) VALUES
  (1,  '高速', 1120500, 100000, 200000, '1/2', '1.2e-7', '0.6e-6', 12, 45231, '99.42%', '-18', '1', '是', '否', '明', '-', b'1', b'1', b'1', '/data/channel/ch1', 'CH1_20261215', 'size', 10, 30),
  (2,  '高速', 1245000, 50000,  100000, '3/4', '2.4e-7', '1.1e-6', 15, 33842, '99.18%', '24',  '2', '是', '否', '密', '-', b'1', b'0', b'1', '/data/channel/ch2', 'CH2_20261215', 'size', 10, 30),
  (3,  '低速', 1380750, 10000,  30000,  '2/3', '0.9e-7', '0.4e-6', 10, 21876, '99.63%', '-7',  '3', '是', '否', '明', '-', b'0', b'0', b'1', '/data/channel/ch3', 'CH3_20261215', 'size', 10, 30),
  (4,  '低速', 1512000, 10000,  40000,  '1/3', '2.8e-7', '1.3e-6', 18, 17654, '98.96%', '11',  '4', '是', '否', '密', '-', b'0', b'0', b'1', '/data/channel/ch4', 'CH4_20261215', 'size', 10, 30),
  (5,  '低速', NULL, NULL, NULL, NULL, '-', '-', 0, 0, '-', '-', '-', '否', '否', '-', '-', b'0', b'0', b'0', '/data/channel/ch5', 'CH5_20261215', 'size', 10, 30),
  (6,  '低速', NULL, NULL, NULL, NULL, '-', '-', 0, 0, '-', '-', '-', '否', '否', '-', '-', b'0', b'0', b'0', '/data/channel/ch6', 'CH6_20261215', 'size', 10, 30),
  (7,  '低速', NULL, NULL, NULL, NULL, '-', '-', 0, 0, '-', '-', '-', '否', '否', '-', '-', b'0', b'0', b'0', '/data/channel/ch7', 'CH7_20261215', 'size', 10, 30),
  (8,  '低速', NULL, NULL, NULL, NULL, '-', '-', 0, 0, '-', '-', '-', '否', '否', '-', '-', b'0', b'0', b'0', '/data/channel/ch8', 'CH8_20261215', 'size', 10, 30),
  (9,  '低速', NULL, NULL, NULL, NULL, '-', '-', 0, 0, '-', '-', '-', '否', '否', '-', '-', b'0', b'0', b'0', '/data/channel/ch9', 'CH9_20261215', 'size', 10, 30),
  (10, '低速', NULL, NULL, NULL, NULL, '-', '-', 0, 0, '-', '-', '-', '否', '否', '-', '-', b'0', b'0', b'0', '/data/channel/ch10', 'CH10_20261215', 'size', 10, 30),
  (11, '低速', NULL, NULL, NULL, NULL, '-', '-', 0, 0, '-', '-', '-', '否', '否', '-', '-', b'0', b'0', b'0', '/data/channel/ch11', 'CH11_20261215', 'size', 10, 30),
  (12, '低速', NULL, NULL, NULL, NULL, '-', '-', 0, 0, '-', '-', '-', '否', '否', '-', '-', b'0', b'0', b'0', '/data/channel/ch12', 'CH12_20261215', 'size', 10, 30),
  (13, '低速', NULL, NULL, NULL, NULL, '-', '-', 0, 0, '-', '-', '-', '否', '否', '-', '-', b'0', b'0', b'0', '/data/channel/ch13', 'CH13_20261215', 'size', 10, 30),
  (14, '低速', NULL, NULL, NULL, NULL, '-', '-', 0, 0, '-', '-', '-', '否', '否', '-', '-', b'0', b'0', b'0', '/data/channel/ch14', 'CH14_20261215', 'size', 10, 30),
  (15, '低速', NULL, NULL, NULL, NULL, '-', '-', 0, 0, '-', '-', '-', '否', '否', '-', '-', b'0', b'0', b'0', '/data/channel/ch15', 'CH15_20261215', 'size', 10, 30),
  (16, '低速', NULL, NULL, NULL, NULL, '-', '-', 0, 0, '-', '-', '-', '否', '否', '-', '-', b'0', b'0', b'0', '/data/channel/ch16', 'CH16_20261215', 'size', 10, 30),
  (17, '低速', NULL, NULL, NULL, NULL, '-', '-', 0, 0, '-', '-', '-', '否', '否', '-', '-', b'0', b'0', b'0', '/data/channel/ch17', 'CH17_20261215', 'size', 10, 30),
  (18, '低速', NULL, NULL, NULL, NULL, '-', '-', 0, 0, '-', '-', '-', '否', '否', '-', '-', b'0', b'0', b'0', '/data/channel/ch18', 'CH18_20261215', 'size', 10, 30),
  (19, '低速', NULL, NULL, NULL, NULL, '-', '-', 0, 0, '-', '-', '-', '否', '否', '-', '-', b'0', b'0', b'0', '/data/channel/ch19', 'CH19_20261215', 'size', 10, 30),
  (20, '低速', NULL, NULL, NULL, NULL, '-', '-', 0, 0, '-', '-', '-', '否', '否', '-', '-', b'0', b'0', b'0', '/data/channel/ch20', 'CH20_20261215', 'size', 10, 30),
  (21, '低速', NULL, NULL, NULL, NULL, '-', '-', 0, 0, '-', '-', '-', '否', '否', '-', '-', b'0', b'0', b'0', '/data/channel/ch21', 'CH21_20261215', 'size', 10, 30),
  (22, '低速', NULL, NULL, NULL, NULL, '-', '-', 0, 0, '-', '-', '-', '否', '否', '-', '-', b'0', b'0', b'0', '/data/channel/ch22', 'CH22_20261215', 'size', 10, 30),
  (23, '低速', NULL, NULL, NULL, NULL, '-', '-', 0, 0, '-', '-', '-', '否', '否', '-', '-', b'0', b'0', b'0', '/data/channel/ch23', 'CH23_20261215', 'size', 10, 30),
  (24, '低速', NULL, NULL, NULL, NULL, '-', '-', 0, 0, '-', '-', '-', '否', '否', '-', '-', b'0', b'0', b'0', '/data/channel/ch24', 'CH24_20261215', 'size', 10, 30);

-- 实时阅报报文（15 条，含 4 条 IPsec ESP 加密报文）
INSERT IGNORE INTO `packet` (`id`, `packet_time`, `freq`, `name`, `app`, `term_port`, `dst_mac`, `dst_ip`, `dst_port`, `trans`, `src_mac`, `src_ip`, `src_port`, `modem`, `term_id`, `proto`, `esp_mode`, `spi`, `seq`, `payload_len`, `ike`, `anomaly`, `history`, `parsing`) VALUES
  (1,  '2024-01-01 08:12:33', 960500,  '遥测终端A', 'SNMP',   '161',  '00:1A:2B:3C:4D:5E', '192.168.10.11', '162',  'UDP', '00:1A:2B:3C:4D:01', '192.168.10.100', '50001', '调制解调器A', 'TID-0001', NULL, NULL, NULL, NULL, NULL, NULL, NULL, b'0', b'0'),
  (2,  '2024-01-01 08:15:02', 1101000, '遥测终端B', 'FTP',    '21',   '00:1A:2B:3C:4D:5F', '192.168.10.12', '21',   'TCP', '00:1A:2B:3C:4D:02', '192.168.10.101', '50012', '调制解调器A', 'TID-0002', NULL, NULL, NULL, NULL, NULL, NULL, NULL, b'0', b'0'),
  (3,  '2024-01-02 09:20:11', 1380750, '数据终端C', 'HTTP',   '80',   '00:1A:2B:3C:4D:60', '10.20.30.40',   '8080', 'TCP', '00:1A:2B:3C:4D:03', '10.20.30.101',   '50123', '调制解调器B', 'TID-0003', NULL, NULL, NULL, NULL, NULL, NULL, NULL, b'0', b'0'),
  (4,  '2024-01-02 10:05:47', 1512000, '数据终端D', 'DNS',    '53',   '00:1A:2B:3C:4D:61', '8.8.8.8',       '53',   'UDP', '00:1A:2B:3C:4D:04', '10.20.30.102',   '50234', '调制解调器B', 'TID-0004', NULL, NULL, NULL, NULL, NULL, NULL, NULL, b'0', b'0'),
  (5,  '2024-01-03 07:48:19', 1675250, '时钟终端E', 'NTP',    '123',  '00:1A:2B:3C:4D:62', '192.168.1.5',   '123',  'UDP', '00:1A:2B:3C:4D:05', '192.168.1.50',   '50345', '调制解调器C', 'TID-0005', NULL, NULL, NULL, NULL, NULL, NULL, NULL, b'0', b'0'),
  (6,  '2024-01-03 11:33:08', 1840000, '运维终端F', 'TELNET', '23',   '00:1A:2B:3C:4D:63', '172.16.0.8',    '23',   'TCP', '00:1A:2B:3C:4D:06', '172.16.0.18',    '50456', '调制解调器C', 'TID-0006', NULL, NULL, NULL, NULL, NULL, NULL, NULL, b'0', b'0'),
  (7,  '2024-01-04 13:22:41', 1050300, '物联终端G', 'MQTT',   '1883', '00:1A:2B:3C:4D:64', '10.10.0.21',    '1883', 'TCP', '00:1A:2B:3C:4D:07', '10.10.0.31',     '50567', '调制解调器D', 'TID-0007', NULL, NULL, NULL, NULL, NULL, NULL, NULL, b'0', b'0'),
  (8,  '2024-01-04 15:56:27', 1180200, '运维终端H', 'SSH',    '22',   '00:1A:2B:3C:4D:65', '192.168.20.2',  '22',   'TCP', '00:1A:2B:3C:4D:08', '192.168.20.9',   '50678', '调制解调器D', 'TID-0008', NULL, NULL, NULL, NULL, NULL, NULL, NULL, b'0', b'0'),
  (9,  '2024-01-05 08:30:55', 1245000, '专网终端I', '自定义协议', '9000', '00:1A:2B:3C:4D:66', '172.20.1.100', '9001', 'UDP', '00:1A:2B:3C:4D:09', '172.20.1.200', '50789', '调制解调器E', 'TID-0009', NULL, NULL, NULL, NULL, NULL, NULL, NULL, b'0', b'0'),
  (10, '2024-01-05 16:12:09', 1120500, '卫星终端J', 'AH',     '1024', '00:1A:2B:3C:4D:67', '192.168.30.66', '1025', 'UDP', '00:1A:2B:3C:4D:0A', '192.168.30.88',  '50890', '调制解调器E', 'TID-0010', NULL, NULL, NULL, NULL, NULL, NULL, NULL, b'0', b'0'),
  (11, '2024-01-06 09:41:36', 960500,  '遥测终端K', 'SNMP',   '161',  '00:1A:2B:3C:4D:68', '192.168.10.21', '162',  'UDP', '00:1A:2B:3C:4D:0B', '192.168.10.110', '50901', '调制解调器A', 'TID-0011', NULL, NULL, NULL, NULL, NULL, NULL, NULL, b'0', b'0'),
  (12, '2024-01-06 10:02:14', 1245000, '加密终端L', 'ESP(加密)', '—', '00:1A:2B:3C:4D:70', '172.20.1.100', '—', 'ESP', '00:1A:2B:3C:4D:0C', '172.20.1.10', '—', '调制解调器E', 'TID-0012', 'ESP', '隧道', '0x2A1C7E01', 10231, 1380, 'IKE-SA-01', NULL, b'0', b'0'),
  (13, '2024-01-06 10:02:39', 1245000, '加密终端L', 'ESP(加密)', '—', '00:1A:2B:3C:4D:70', '172.20.1.100', '—', 'ESP', '00:1A:2B:3C:4D:0C', '172.20.1.10', '—', '调制解调器E', 'TID-0013', 'ESP', '隧道', '0x2A1C7E01', 10260, 1420, 'IKE-SA-01', '序号跳变', b'0', b'0'),
  (14, '2024-01-06 10:03:05', 1120500, '加密终端M', 'ESP(加密)', '—', '00:1A:2B:3C:4D:71', '192.168.30.66', '—', 'ESP', '00:1A:2B:3C:4D:0D', '192.168.30.10', '—', '调制解调器E', 'TID-0014', 'ESP', '传输', '0x8B3D5502', 88213, 960, 'IKE-SA-02', NULL, b'0', b'0'),
  (15, '2024-01-06 10:03:41', 1120500, '加密终端M', 'ESP(加密)', '—', '00:1A:2B:3C:4D:71', '192.168.30.66', '—', 'ESP', '00:1A:2B:3C:4D:0D', '192.168.30.10', '—', '调制解调器E', 'TID-0015', 'ESP', '传输', '0x8B3D5502', 88213, 960, 'IKE-SA-02', '重放', b'0', b'0');

-- 历史阅报报文（28 条，按 137 分钟递推）
INSERT IGNORE INTO `packet` (`id`, `packet_time`, `freq`, `name`, `app`, `term_port`, `dst_mac`, `dst_ip`, `dst_port`, `trans`, `src_mac`, `src_ip`, `src_port`, `modem`, `term_id`, `proto`, `esp_mode`, `spi`, `seq`, `payload_len`, `ike`, `anomaly`, `history`, `parsing`) VALUES
  (101, DATE_ADD('2023-12-18 08:00:00', INTERVAL 0 MINUTE),   960500,  '遥测终端A', 'SNMP',   '161',  '00:1A:2B:3C:4D:5E', '192.168.10.11', '162',  'UDP', '00:1A:2B:3C:4D:01', '192.168.10.100', '50001', '调制解调器A', 'TID-2000', NULL, NULL, NULL, NULL, NULL, NULL, NULL, b'1', b'0'),
  (102, DATE_ADD('2023-12-18 08:00:00', INTERVAL 137 MINUTE), 1101000, '遥测终端B', 'FTP',    '21',   '00:1A:2B:3C:4D:5F', '192.168.10.12', '21',   'TCP', '00:1A:2B:3C:4D:02', '192.168.10.101', '50012', '调制解调器A', 'TID-2001', NULL, NULL, NULL, NULL, NULL, NULL, NULL, b'1', b'0'),
  (103, DATE_ADD('2023-12-18 08:00:00', INTERVAL 274 MINUTE), 1380750, '数据终端C', 'HTTP',   '80',   '00:1A:2B:3C:4D:60', '10.20.30.40',   '8080', 'TCP', '00:1A:2B:3C:4D:03', '10.20.30.101',   '50123', '调制解调器B', 'TID-2002', NULL, NULL, NULL, NULL, NULL, NULL, NULL, b'1', b'0'),
  (104, DATE_ADD('2023-12-18 08:00:00', INTERVAL 411 MINUTE), 1512000, '数据终端D', 'DNS',    '53',   '00:1A:2B:3C:4D:61', '8.8.8.8',       '53',   'UDP', '00:1A:2B:3C:4D:04', '10.20.30.102',   '50234', '调制解调器B', 'TID-2003', NULL, NULL, NULL, NULL, NULL, NULL, NULL, b'1', b'0'),
  (105, DATE_ADD('2023-12-18 08:00:00', INTERVAL 548 MINUTE), 1675250, '时钟终端E', 'NTP',    '123',  '00:1A:2B:3C:4D:62', '192.168.1.5',   '123',  'UDP', '00:1A:2B:3C:4D:05', '192.168.1.50',   '50345', '调制解调器C', 'TID-2004', NULL, NULL, NULL, NULL, NULL, NULL, NULL, b'1', b'0'),
  (106, DATE_ADD('2023-12-18 08:00:00', INTERVAL 685 MINUTE), 1840000, '运维终端F', 'TELNET', '23',   '00:1A:2B:3C:4D:63', '172.16.0.8',    '23',   'TCP', '00:1A:2B:3C:4D:06', '172.16.0.18',    '50456', '调制解调器C', 'TID-2005', NULL, NULL, NULL, NULL, NULL, NULL, NULL, b'1', b'0'),
  (107, DATE_ADD('2023-12-18 08:00:00', INTERVAL 822 MINUTE), 1050300, '物联终端G', 'MQTT',   '1883', '00:1A:2B:3C:4D:64', '10.10.0.21',    '1883', 'TCP', '00:1A:2B:3C:4D:07', '10.10.0.31',     '50567', '调制解调器D', 'TID-2006', NULL, NULL, NULL, NULL, NULL, NULL, NULL, b'1', b'0'),
  (108, DATE_ADD('2023-12-18 08:00:00', INTERVAL 959 MINUTE), 1180200, '运维终端H', 'SSH',    '22',   '00:1A:2B:3C:4D:65', '192.168.20.2',  '22',   'TCP', '00:1A:2B:3C:4D:08', '192.168.20.9',   '50678', '调制解调器D', 'TID-2007', NULL, NULL, NULL, NULL, NULL, NULL, NULL, b'1', b'0'),
  (109, DATE_ADD('2023-12-18 08:00:00', INTERVAL 1096 MINUTE), 1245000, '专网终端I', '自定义协议', '9000', '00:1A:2B:3C:4D:66', '172.20.1.100', '9001', 'UDP', '00:1A:2B:3C:4D:09', '172.20.1.200', '50789', '调制解调器E', 'TID-2008', NULL, NULL, NULL, NULL, NULL, NULL, NULL, b'1', b'0'),
  (110, DATE_ADD('2023-12-18 08:00:00', INTERVAL 1233 MINUTE), 1120500, '卫星终端J', 'AH',     '1024', '00:1A:2B:3C:4D:67', '192.168.30.66', '1025', 'UDP', '00:1A:2B:3C:4D:0A', '192.168.30.88',  '50890', '调制解调器E', 'TID-2009', NULL, NULL, NULL, NULL, NULL, NULL, NULL, b'1', b'0'),
  (111, DATE_ADD('2023-12-18 08:00:00', INTERVAL 1370 MINUTE), 960500,  '遥测终端K', 'SNMP',   '161',  '00:1A:2B:3C:4D:68', '192.168.10.21', '162',  'UDP', '00:1A:2B:3C:4D:0B', '192.168.10.110', '50901', '调制解调器A', 'TID-2010', NULL, NULL, NULL, NULL, NULL, NULL, NULL, b'1', b'0'),
  (112, DATE_ADD('2023-12-18 08:00:00', INTERVAL 1507 MINUTE), 1245000, '加密终端L', 'ESP(加密)', '—', '00:1A:2B:3C:4D:70', '172.20.1.100', '—', 'ESP', '00:1A:2B:3C:4D:0C', '172.20.1.10', '—', '调制解调器E', 'TID-2011', 'ESP', '隧道', '0x2A1C7E01', 10021, 1380, 'IKE-SA-01', NULL, b'1', b'0'),
  (113, DATE_ADD('2023-12-18 08:00:00', INTERVAL 1644 MINUTE), 1245000, '加密终端L', 'ESP(加密)', '—', '00:1A:2B:3C:4D:70', '172.20.1.100', '—', 'ESP', '00:1A:2B:3C:4D:0C', '172.20.1.10', '—', '调制解调器E', 'TID-2012', 'ESP', '隧道', '0x2A1C7E01', 10060, 1420, 'IKE-SA-01', '序号跳变', b'1', b'0'),
  (114, DATE_ADD('2023-12-18 08:00:00', INTERVAL 1781 MINUTE), 1120500, '加密终端M', 'ESP(加密)', '—', '00:1A:2B:3C:4D:71', '192.168.30.66', '—', 'ESP', '00:1A:2B:3C:4D:0D', '192.168.30.10', '—', '调制解调器E', 'TID-2013', 'ESP', '传输', '0x8B3D5502', 88013, 960, 'IKE-SA-02', NULL, b'1', b'0'),
  (115, DATE_ADD('2023-12-18 08:00:00', INTERVAL 1918 MINUTE), 1120500, '加密终端M', 'ESP(加密)', '—', '00:1A:2B:3C:4D:71', '192.168.30.66', '—', 'ESP', '00:1A:2B:3C:4D:0D', '192.168.30.10', '—', '调制解调器E', 'TID-2014', 'ESP', '传输', '0x8B3D5502', 88013, 960, 'IKE-SA-02', '重放', b'1', b'0'),
  (116, DATE_ADD('2023-12-18 08:00:00', INTERVAL 2055 MINUTE), 960500,  '遥测终端A', 'SNMP',   '161',  '00:1A:2B:3C:4D:5E', '192.168.10.11', '162',  'UDP', '00:1A:2B:3C:4D:01', '192.168.10.100', '50001', '调制解调器A', 'TID-2015', NULL, NULL, NULL, NULL, NULL, NULL, NULL, b'1', b'0'),
  (117, DATE_ADD('2023-12-18 08:00:00', INTERVAL 2192 MINUTE), 1101000, '遥测终端B', 'FTP',    '21',   '00:1A:2B:3C:4D:5F', '192.168.10.12', '21',   'TCP', '00:1A:2B:3C:4D:02', '192.168.10.101', '50012', '调制解调器A', 'TID-2016', NULL, NULL, NULL, NULL, NULL, NULL, NULL, b'1', b'0'),
  (118, DATE_ADD('2023-12-18 08:00:00', INTERVAL 2329 MINUTE), 1380750, '数据终端C', 'HTTP',   '80',   '00:1A:2B:3C:4D:60', '10.20.30.40',   '8080', 'TCP', '00:1A:2B:3C:4D:03', '10.20.30.101',   '50123', '调制解调器B', 'TID-2017', NULL, NULL, NULL, NULL, NULL, NULL, NULL, b'1', b'0'),
  (119, DATE_ADD('2023-12-18 08:00:00', INTERVAL 2466 MINUTE), 1512000, '数据终端D', 'DNS',    '53',   '00:1A:2B:3C:4D:61', '8.8.8.8',       '53',   'UDP', '00:1A:2B:3C:4D:04', '10.20.30.102',   '50234', '调制解调器B', 'TID-2018', NULL, NULL, NULL, NULL, NULL, NULL, NULL, b'1', b'0'),
  (120, DATE_ADD('2023-12-18 08:00:00', INTERVAL 2603 MINUTE), 1675250, '时钟终端E', 'NTP',    '123',  '00:1A:2B:3C:4D:62', '192.168.1.5',   '123',  'UDP', '00:1A:2B:3C:4D:05', '192.168.1.50',   '50345', '调制解调器C', 'TID-2019', NULL, NULL, NULL, NULL, NULL, NULL, NULL, b'1', b'0'),
  (121, DATE_ADD('2023-12-18 08:00:00', INTERVAL 2740 MINUTE), 1840000, '运维终端F', 'TELNET', '23',   '00:1A:2B:3C:4D:63', '172.16.0.8',    '23',   'TCP', '00:1A:2B:3C:4D:06', '172.16.0.18',    '50456', '调制解调器C', 'TID-2020', NULL, NULL, NULL, NULL, NULL, NULL, NULL, b'1', b'0'),
  (122, DATE_ADD('2023-12-18 08:00:00', INTERVAL 2877 MINUTE), 1050300, '物联终端G', 'MQTT',   '1883', '00:1A:2B:3C:4D:64', '10.10.0.21',    '1883', 'TCP', '00:1A:2B:3C:4D:07', '10.10.0.31',     '50567', '调制解调器D', 'TID-2021', NULL, NULL, NULL, NULL, NULL, NULL, NULL, b'1', b'0'),
  (123, DATE_ADD('2023-12-18 08:00:00', INTERVAL 3014 MINUTE), 1180200, '运维终端H', 'SSH',    '22',   '00:1A:2B:3C:4D:65', '192.168.20.2',  '22',   'TCP', '00:1A:2B:3C:4D:08', '192.168.20.9',   '50678', '调制解调器D', 'TID-2022', NULL, NULL, NULL, NULL, NULL, NULL, NULL, b'1', b'0'),
  (124, DATE_ADD('2023-12-18 08:00:00', INTERVAL 3151 MINUTE), 1245000, '专网终端I', '自定义协议', '9000', '00:1A:2B:3C:4D:66', '172.20.1.100', '9001', 'UDP', '00:1A:2B:3C:4D:09', '172.20.1.200', '50789', '调制解调器E', 'TID-2023', NULL, NULL, NULL, NULL, NULL, NULL, NULL, b'1', b'0'),
  (125, DATE_ADD('2023-12-18 08:00:00', INTERVAL 3288 MINUTE), 1120500, '卫星终端J', 'AH',     '1024', '00:1A:2B:3C:4D:67', '192.168.30.66', '1025', 'UDP', '00:1A:2B:3C:4D:0A', '192.168.30.88',  '50890', '调制解调器E', 'TID-2024', NULL, NULL, NULL, NULL, NULL, NULL, NULL, b'1', b'0'),
  (126, DATE_ADD('2023-12-18 08:00:00', INTERVAL 3425 MINUTE), 960500,  '遥测终端K', 'SNMP',   '161',  '00:1A:2B:3C:4D:68', '192.168.10.21', '162',  'UDP', '00:1A:2B:3C:4D:0B', '192.168.10.110', '50901', '调制解调器A', 'TID-2025', NULL, NULL, NULL, NULL, NULL, NULL, NULL, b'1', b'0'),
  (127, DATE_ADD('2023-12-18 08:00:00', INTERVAL 3562 MINUTE), 1245000, '加密终端L', 'ESP(加密)', '—', '00:1A:2B:3C:4D:70', '172.20.1.100', '—', 'ESP', '00:1A:2B:3C:4D:0C', '172.20.1.10', '—', '调制解调器E', 'TID-2026', 'ESP', '隧道', '0x2A1C7E01', 10431, 1380, 'IKE-SA-01', NULL, b'1', b'0'),
  (128, DATE_ADD('2023-12-18 08:00:00', INTERVAL 3699 MINUTE), 1120500, '加密终端M', 'ESP(加密)', '—', '00:1A:2B:3C:4D:71', '192.168.30.66', '—', 'ESP', '00:1A:2B:3C:4D:0D', '192.168.30.10', '—', '调制解调器E', 'TID-2027', 'ESP', '传输', '0x8B3D5502', 88413, 960, 'IKE-SA-02', NULL, b'1', b'0');

-- 采集通道配置（固定 1 路）
INSERT IGNORE INTO `acq_config` (`uid`, `no`, `ad`, `ddc`, `demod`, `decode`, `source`, `center`, `bandwidth`, `sample_rate`, `gain`, `path`, `filename`, `bind_channels`, `running`, `updated_at`) VALUES
  (1, 1, b'0', b'0', b'0', b'0', 'AD通道1', 600, 40, 100, 1, '/data/acq/ch1', 'CH1_20261215', '', b'0', '2026-12-15 08:00:00');

-- 采集任务（6 条）
INSERT IGNORE INTO `acq_task` (`id`, `file_name`, `file_size`, `duration`, `store_path`, `center_freq`, `bandwidth`, `sample_rate`, `created_at`) VALUES
  (1, 'ch1_AD_1120500kHz_20000kHz_50000k_20261215_104233.bin',    '1.24 GB', '00:12:34', '/data/acquisition/ch1',    1120500, 20000, 50000,  '2026-12-15 10:42:33'),
  (2, 'ch2_AD_1245000kHz_40000kHz_100000k_20261215_103811.bin',   '3.08 GB', '00:31:07', '/data/acquisition/ch2',    1245000, 40000, 100000, '2026-12-15 10:38:11'),
  (3, 'ch1_DDC_1120500kHz_10000kHz_25000k_20261215_095512.bin',   '512 MB',  '00:05:42', '/data/acquisition/ddc',    1120500, 10000, 25000,  '2026-12-15 09:55:12'),
  (4, 'ch3_DEMOD_1380750kHz_15000kHz_32000k_20261215_092201.dat', '268 MB',  '00:02:18', '/data/acquisition/demod',  1380750, 15000, 32000,  '2026-12-15 09:22:01'),
  (5, 'ch1_DECODE_1120500kHz_20000kHz_50000k_20261215_090045.dat','96 MB',   '00:00:51', '/data/acquisition/decode', 1120500, 20000, 50000,  '2026-12-15 09:00:45'),
  (6, 'ch8_AD_1180200kHz_12000kHz_30000k_20261214_231500.bin',    '2.41 GB', '00:24:36', '/data/acquisition/ch8',    1180200, 12000, 30000,  '2026-12-14 23:15:00');

-- 采集日志（只记录开始 / 停止采集）
INSERT IGNORE INTO `acq_log` (`id`, `log_time`, `channel_name`, `op`, `result`) VALUES
  (1, '2024-01-05 08:00:12', '通道1', '开始采集', '成功'),
  (2, '2024-01-05 08:12:34', '通道1', '停止采集', '成功'),
  (3, '2024-01-05 08:14:07', '通道2', '开始采集', '失败');

-- 硬件状态（服务器 7 项 + 信号处理设备 8 项）
INSERT IGNORE INTO `device_hw` (`id`, `group_key`, `group_title`, `group_note`, `name`, `icon`, `status`, `sub_text`, `metric_label`, `metric_value`, `bar`, `sort_order`) VALUES
  (1,  'server', '服务器硬件', '主控服务器 · 内存 / 温度 / 电源 / 散热 / 千兆电口 4 路 / 万兆光口 2 路 / 100G 光口 2 路', '电源模块',  '⬢', '正常', '双路冗余供电',              '电压',   '12.05 V',    NULL, 1),
  (2,  'server', '服务器硬件', '主控服务器 · 内存 / 温度 / 电源 / 散热 / 千兆电口 4 路 / 万兆光口 2 路 / 100G 光口 2 路', '散热单元',  '✦', '告警', '风扇转速偏高',              '转速',   '3200 RPM',   NULL, 2),
  (3,  'server', '服务器硬件', '主控服务器 · 内存 / 温度 / 电源 / 散热 / 千兆电口 4 路 / 万兆光口 2 路 / 100G 光口 2 路', '内存',      '▤', '正常', '服务器 DDR4 · 12.4 / 20 GB', '占用',   '62%',        62,   3),
  (4,  'server', '服务器硬件', '主控服务器 · 内存 / 温度 / 电源 / 散热 / 千兆电口 4 路 / 万兆光口 2 路 / 100G 光口 2 路', '温度',      '◉', '正常', '服务器主板温感',            '温度',   '46 ℃',      46,   4),
  (5,  'server', '服务器硬件', '主控服务器 · 内存 / 温度 / 电源 / 散热 / 千兆电口 4 路 / 万兆光口 2 路 / 100G 光口 2 路', '千兆电口',  '⬓', '正常', 'GE0/1 ~ GE0/4 · 链路 UP',    '速率',   '1000 Mbps',  NULL, 5),
  (6,  'server', '服务器硬件', '主控服务器 · 内存 / 温度 / 电源 / 散热 / 千兆电口 4 路 / 万兆光口 2 路 / 100G 光口 2 路', '万兆光口',  '◎', '正常', '10GE1 ~ 10GE2 · 光模块正常', '速率',   '10 Gbps',    NULL, 6),
  (7,  'server', '服务器硬件', '主控服务器 · 内存 / 温度 / 电源 / 散热 / 千兆电口 4 路 / 万兆光口 2 路 / 100G 光口 2 路', '100G 光口', '◎', '正常', '100GE1 ~ 100GE2 · 光模块正常', '速率', '100 Gbps',   NULL, 7),
  (8,  'board',  '信号处理设备', '信号处理设备 · CPU / 内存 / 磁盘 / AD 采集卡 / 射频前端 / 密码模块 / 网口 2 路',        'CPU',      '⬡', '正常', '信号处理设备 · 8 核 2.2 GHz', '占用', '34%',        34,   8),
  (9,  'board',  '信号处理设备', '信号处理设备 · CPU / 内存 / 磁盘 / AD 采集卡 / 射频前端 / 密码模块 / 网口 2 路',        '内存',      '▤', '正常', 'DDR4 · 3.2 / 8 GB',          '占用', '40%',        40,   9),
  (10, 'board',  '信号处理设备', '信号处理设备 · CPU / 内存 / 磁盘 / AD 采集卡 / 射频前端 / 密码模块 / 网口 2 路',        '磁盘',      '▥', '正常', 'SSD · 128 / 480 GB',         '占用', '27%',        27,   10),
  (11, 'board',  '信号处理设备', '信号处理设备 · CPU / 内存 / 磁盘 / AD 采集卡 / 射频前端 / 密码模块 / 网口 2 路',        'AD卡',      '▣', '正常', '采样时钟锁定',               '采样率', '1.2 GSPS',  NULL, 11),
  (12, 'board',  '信号处理设备', '信号处理设备 · CPU / 内存 / 磁盘 / AD 采集卡 / 射频前端 / 密码模块 / 网口 2 路',        '射频前端',  '◈', '正常', '射频通道 1~8',               '增益',   '+18 dB',    NULL, 12),
  (13, 'board',  '信号处理设备', '信号处理设备 · CPU / 内存 / 磁盘 / AD 采集卡 / 射频前端 / 密码模块 / 网口 2 路',        'ZUC芯片',   '◈', '正常', '密码算法协处理',             '负载',   '38%',        38,   13),
  (14, 'board',  '信号处理设备', '信号处理设备 · CPU / 内存 / 磁盘 / AD 采集卡 / 射频前端 / 密码模块 / 网口 2 路',        '网口1',     '⬓', '正常', 'ETH1 · 链路 UP',             '速率',   '1000 Mbps',  NULL, 14),
  (15, 'board',  '信号处理设备', '信号处理设备 · CPU / 内存 / 磁盘 / AD 采集卡 / 射频前端 / 密码模块 / 网口 2 路',        '网口2',     '⬓', '正常', 'ETH2 · 链路 UP',             '速率',   '1000 Mbps',  NULL, 15);

-- 软件状态（4 个）
INSERT IGNORE INTO `device_sw` (`id`, `name`, `status`, `start_time`, `uptime_seconds`, `uptime_at`, `cpu`, `mem`, `sort_order`) VALUES
  (1, '软件1 · 信号检测', '运行中', DATE_SUB(NOW(), INTERVAL 1036991 SECOND), 1036991, NOW(), '12%', '340 MB', 1),
  (2, '软件2 · 解调译码', '运行中', DATE_SUB(NOW(), INTERVAL 1036504 SECOND), 1036504, NOW(), '26%', '612 MB', 2),
  (3, '软件3 · 采集存储', '运行中', DATE_SUB(NOW(), INTERVAL 1035831 SECOND), 1035831, NOW(), '18%', '455 MB', 3),
  (4, '软件4 · 信息解析', '运行中', DATE_SUB(NOW(), INTERVAL 1036930 SECOND), 1036930, NOW(), '9%',  '268 MB', 4);

-- 数据存储配置
INSERT IGNORE INTO `storage_config` (`id`, `store_on`, `log_keep`, `log_check`, `data_keep`, `data_check`, `updated_at`) VALUES
  (1, b'1', 30, 1440, 3, 1440, '2026-12-15 08:00:00');

-- 射频配置（8 路）
INSERT IGNORE INTO `rf_config` (`ch`, `enabled`, `lo_freq`, `freq_offset`, `gain`, `cepstrum`) VALUES
  (1, b'1', 2450, 0, 0, b'0'),
  (2, b'1', 2450, 0, 0, b'0'),
  (3, b'1', 2450, 0, 0, b'0'),
  (4, b'1', 2450, 0, 0, b'0'),
  (5, b'1', 2450, 0, 0, b'0'),
  (6, b'1', 2450, 0, 0, b'0'),
  (7, b'1', 2450, 0, 0, b'0'),
  (8, b'1', 2450, 0, 0, b'0');

-- 服务器状态日志
INSERT IGNORE INTO `state_log` (`id`, `log_time`, `obj`, `type`, `param`, `result`) VALUES
  (1, '2024-01-01 08:01:03', '硬件3',    '硬件', '风扇转速 3200 RPM', '告警'),
  (2, '2024-01-01 08:03:11', 'AD卡',     '硬件', '采样率 1.2 GSPS',   '正常'),
  (3, '2024-01-01 08:05:10', '存储介质', '硬件', '剩余空间 9%',       '告警'),
  (4, '2024-01-01 08:08:11', '软件1',    '软件', '工作模式 高',       '正常'),
  (5, '2024-01-01 08:09:40', '软件2',    '软件', '运行状态 运行中',   '正常'),
  (6, '2024-01-01 08:12:30', '硬件2',    '硬件', '射频增益 +18 dB',   '正常'),
  (7, '2024-01-01 08:13:55', '软件3',    '软件', '采集线程数 8',      '正常'),
  (8, '2024-01-01 08:14:40', '温度',     '硬件', '主板温度 46 ℃',     '正常');

-- 统一日志（自动侦察日志 / 日志审计初始数据）
INSERT IGNORE INTO `sys_log` (`id`, `log_time`, `level`, `type`, `content`, `api`) VALUES
  (1,  '2024-01-01 08:15:44', 'INFO',  '软件状态', '软件 3 运行时长达到 24 小时', b'1'),
  (2,  '2024-01-01 08:14:02', 'INFO',  '通道配置', '通道 5 参数清空，释放信道资源', b'1'),
  (3,  '2024-01-01 08:13:18', 'INFO',  '频谱配置', '频谱数据来源切换为 通道3', b'1'),
  (4,  '2024-01-01 08:12:30', 'WARN',  '硬件状态', '硬件 2 射频前端增益由 20 dB 调整为 18 dB', b'1'),
  (5,  '2024-01-01 08:11:05', 'ERROR', '采集',     '射频采集通道 4 采样率设置异常，已回退默认值', b'1'),
  (6,  '2024-01-01 08:10:22', 'INFO',  '采集',     '射频采集通道 3 启动 AD 采集', b'1'),
  (7,  '2024-01-01 08:09:40', 'INFO',  '软件状态', '软件 2 周期自检通过，运行正常', b'1'),
  (8,  '2024-01-01 08:08:11', 'INFO',  '软件状态', '工作模式切换为「中」模式', b'1'),
  (9,  '2024-01-01 08:07:32', 'WARN',  '通道配置', '通道 2 误码率超过告警门限（2.0e-7）', b'1'),
  (10, '2024-01-01 08:06:00', 'INFO',  '存储',     '存储介质清理完成，恢复写入', b'1'),
  (11, '2024-01-01 08:05:10', 'ERROR', '存储',     '存储介质剩余空间不足 10%，停止写入', b'1'),
  (12, '2024-01-01 08:04:52', 'INFO',  '采集',     '射频采集通道 1 数据输出至存储介质', b'1'),
  (13, '2024-01-01 08:03:45', 'INFO',  '通道配置', '通道 2 配置成功：中心频点 380750 kHz，增益 10 dB', b'1'),
  (14, '2024-01-01 08:03:11', 'INFO',  '通道配置', '通道 0 配置成功：中心频点 120500 kHz，增益 12 dB', b'1'),
  (15, '2024-01-01 08:02:20', 'INFO',  '频谱配置', '频谱中心频点设置为 600 MHz，带宽 1200 MHz', b'1'),
  (16, '2024-01-01 08:01:03', 'WARN',  '硬件状态', '硬件 3 散热单元风扇转速由 3800 RPM 降至 3200 RPM', b'1'),
  (17, '2024-01-01 08:00:15', 'INFO',  '采集',     '射频采集通道 2 启动 DDC 采集', b'1'),
  (18, '2024-01-01 08:00:12', 'INFO',  '采集',     '射频采集通道 1 启动 DDC 采集', b'1'),
  (19, '2024-01-01 08:00:06', 'INFO',  '硬件状态', 'AD卡初始化完成，采样时钟锁定', b'1'),
  (20, '2024-01-01 08:00:01', 'INFO',  '软件状态', '系统上电自检完成，主控软件启动成功', b'1'),
  (21, '2024-01-05 08:11:03', 'INFO',  '侦察底数', '新增侦察底数记录 #1001，频点 960500 kHz', b'1'),
  (22, '2024-01-05 09:32:45', 'INFO',  '侦察底数', '新增侦察底数记录 #1002，频点 1380750 kHz', b'1'),
  (23, '2024-01-05 10:05:12', 'INFO',  '侦察底数', '编辑侦察底数记录 #1003', b'1'),
  (24, '2024-01-05 11:22:18', 'WARN',  '侦察底数', '删除侦察底数记录 #1043', b'1'),
  (25, '2024-01-05 12:04:51', 'INFO',  '通道配置', '信号 1006 加入红名单', b'1'),
  (26, '2024-01-05 12:30:09', 'INFO',  '通道配置', '侦察底数记录 1001 一键控守到通道 5，频点 960500 kHz', b'1'),
  (27, '2024-01-05 13:15:09', 'INFO',  '数据管理', '数据存储配置已应用：日志保留 30 天 / 检查周期 1440 分，系统数据保留 3 天 / 检查周期 1440 分', b'1'),
  (28, '2024-01-05 13:41:26', 'INFO',  '射频配置', '射频配置已应用：通道1 本振 2450 MHz / 增益 0 dB / 倒谱 关', b'1'),
  (29, '2024-01-05 14:08:37', 'INFO',  '系统自检', '统一自检完成：硬件 15/15 正常，软件 4/4 正常', b'1'),
  (30, '2024-01-05 14:23:44', 'INFO',  '信息解析', '报文 TID-0001 解析完成：应用协议 SNMP', b'1');

-- 帮助中心内容（产品说明 / 使用说明）
INSERT IGNORE INTO `help_doc` (`id`, `doc_key`, `title`, `content`, `default_content`, `updated_at`, `updated_by`) VALUES
  (1, 'product', '产品说明',
   '<div class="help-section"><h3>产品概述</h3><p>信号解调器 V2.2 面向多通道卫星/微波信号侦察与解调场景，提供自动侦察、侦察底数管理、通道配置、阅报查询、采集配置、运维运控、日志审计等能力，支持多制式解调与译码。</p></div><div class="help-section"><h3>主要能力</h3><div class="help-grid"><div class="help-card"><div class="h">自动侦察</div><div class="p">单频谱视图支持下拉选择通道，实时展示各射频通道频谱与自动侦察结果。</div></div><div class="help-card"><div class="h">侦察底数管理</div><div class="p">对自动侦察结果进行增删改查，支持一键控守与红白名单操作。</div></div><div class="help-card"><div class="h">通道配置</div><div class="p">24 路控守通道（2 路高速、22 路低速），支持参数配置、码率与电平查看、星座图与通道关闭。</div></div><div class="help-card"><div class="h">阅报查询</div><div class="p">按关键字与时间范围检索终端报文，展示协议、IP/MAC、终端 ID 等信息。</div></div><div class="help-card"><div class="h">采集配置</div><div class="p">独立射频采集通道管理，支持 AD/DDC 采集与按大小/时间存储。</div></div><div class="help-card"><div class="h">运维运控</div><div class="p">统一自检、硬件状态监视、软件启动/重启/终止及服务器状态日志。</div></div></div></div>',
   '<div class="help-section"><h3>产品概述</h3><p>信号解调器 V2.2 面向多通道卫星/微波信号侦察与解调场景，提供自动侦察、侦察底数管理、通道配置、阅报查询、采集配置、运维运控、日志审计等能力，支持多制式解调与译码。</p></div><div class="help-section"><h3>主要能力</h3><div class="help-grid"><div class="help-card"><div class="h">自动侦察</div><div class="p">单频谱视图支持下拉选择通道，实时展示各射频通道频谱与自动侦察结果。</div></div><div class="help-card"><div class="h">侦察底数管理</div><div class="p">对自动侦察结果进行增删改查，支持一键控守与红白名单操作。</div></div><div class="help-card"><div class="h">通道配置</div><div class="p">24 路控守通道（2 路高速、22 路低速），支持参数配置、码率与电平查看、星座图与通道关闭。</div></div><div class="help-card"><div class="h">阅报查询</div><div class="p">按关键字与时间范围检索终端报文，展示协议、IP/MAC、终端 ID 等信息。</div></div><div class="help-card"><div class="h">采集配置</div><div class="p">独立射频采集通道管理，支持 AD/DDC 采集与按大小/时间存储。</div></div><div class="help-card"><div class="h">运维运控</div><div class="p">统一自检、硬件状态监视、软件启动/重启/终止及服务器状态日志。</div></div></div></div>',
   '2024-01-01 08:00:00', 'system'),
  (2, 'manual', '使用说明',
   '<div class="help-section"><h3>自动侦察</h3><ul><li>顶部频谱默认显示通道 1，可通过下拉框选择任意射频通道。</li><li>可设置中心频点与带宽，使用频谱组件工具栏调整视图、保持曲线和瀑布图。</li><li>自动侦察结果展示识别状态（等待/识别中/已识别），行右键可配置通道、查看星座图、管理红白名单。</li></ul></div><div class="help-section"><h3>侦察底数管理</h3><ul><li>支持按关键字、名单状态查询自动侦察结果记录，列表支持分页浏览。</li><li>“新增记录”可手工录入；“编辑”可修改记录；“删除”移除记录。</li><li>“一键控守”自动将记录配置到空闲通道；红白名单按钮可加入或移出名单。</li></ul></div><div class="help-section"><h3>通道配置</h3><ul><li>速率说明：高速 10MBd~30MBd，低速 10MBd 以下。</li><li>控守列表展示载波类型、信道规格、帧类型、信噪比、电平等信息。</li><li>行右键可进行“通道配置”“星座图”“关闭通道”操作。</li><li>自动侦察结果面板的“通道配置”按钮可打开频段配置弹框，为每个通道设置单次/轮询侦察模式（默认单次）。</li></ul></div><div class="help-section"><h3>采集配置</h3><ul><li>卡片顶部开启 DDC采集 或 AD采集 开关后，输入源下拉才可选择天线。</li><li>可配置中心频点与带宽（成对设置）、幅度放大、输出类型与存储路径；采样率随带宽自动联动，不可手动修改。</li><li>底部勾选解调采集 / 译码采集后，可在通道下拉中绑定对应通道。</li><li>配置完成后点击卡片底部“开始采集”启动采集，点击“停止采集”结束采集。</li></ul></div>',
   '<div class="help-section"><h3>自动侦察</h3><ul><li>顶部频谱默认显示通道 1，可通过下拉框选择任意射频通道。</li><li>可设置中心频点与带宽，使用频谱组件工具栏调整视图、保持曲线和瀑布图。</li><li>自动侦察结果展示识别状态（等待/识别中/已识别），行右键可配置通道、查看星座图、管理红白名单。</li></ul></div><div class="help-section"><h3>侦察底数管理</h3><ul><li>支持按关键字、名单状态查询自动侦察结果记录，列表支持分页浏览。</li><li>“新增记录”可手工录入；“编辑”可修改记录；“删除”移除记录。</li><li>“一键控守”自动将记录配置到空闲通道；红白名单按钮可加入或移出名单。</li></ul></div><div class="help-section"><h3>通道配置</h3><ul><li>速率说明：高速 10MBd~30MBd，低速 10MBd 以下。</li><li>控守列表展示载波类型、信道规格、帧类型、信噪比、电平等信息。</li><li>行右键可进行“通道配置”“星座图”“关闭通道”操作。</li><li>自动侦察结果面板的“通道配置”按钮可打开频段配置弹框，为每个通道设置单次/轮询侦察模式（默认单次）。</li></ul></div><div class="help-section"><h3>采集配置</h3><ul><li>卡片顶部开启 DDC采集 或 AD采集 开关后，输入源下拉才可选择天线。</li><li>可配置中心频点与带宽（成对设置）、幅度放大、输出类型与存储路径；采样率随带宽自动联动，不可手动修改。</li><li>底部勾选解调采集 / 译码采集后，可在通道下拉中绑定对应通道。</li><li>配置完成后点击卡片底部“开始采集”启动采集，点击“停止采集”结束采集。</li></ul></div>',
   '2024-01-01 08:00:00', 'system');
