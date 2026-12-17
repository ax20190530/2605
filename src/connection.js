/* ============================================================
 *  后端连接状态机（独立单例，不反向依赖 ./api，避免循环依赖）
 *
 *  phase:
 *    connecting 启动后的首轮同步阶段
 *    online     最近请求确认后端可达
 *    offline    请求失败 / 首轮同步完全失败（业务数据清空，恢复后自动重载）
 *
 *  boot:
 *    checking 首轮数据同步中
 *    ready    首轮至少一个接口成功
 *    blocked  首轮全部失败
 * ============================================================ */
import {reactive} from 'vue'

/* 前端所有数据均依赖后端，不存在离线演示模式 */
export const conn = reactive({
  live: true,
  phase: 'connecting',
  boot: 'checking',
  reachable: false,
  retrying: false,
  lastOkAt: 0,
  lastDataAt: 0,
  offlineSince: 0,
  toast: null, // {id, kind:'error'|'ok'|'info', text}
  /* 各独立 WebSocket 端点连接状态，键名与 openLiveSocket 从路径末段解析的名称一致 */
  ws: {
    parse: false,
    spectrum: false,
    signals: false,
    'recon-log': false,
    channel: false,
    packet: false,
    ops: false,
    links: false
  }
})

/* 请求失败即判定中断，立即清空页面上来自后端的数据，由恢复流程重新加载 */
const FAIL_THRESHOLD = 1

let failStreak = 0
let bootOk = 0
let bootFail = 0
let toastTimer = 0
let toastSeq = 0
let heartbeatTimer = 0

const recoverHooks = new Set()
const disconnectHooks = new Set()
let retryHandler = null

/* ----------------------------- 轻提示 ----------------------------- */

export function showToast(text, kind = 'info', duration = 3600) {
  const id = ++toastSeq
  conn.toast = {id, kind, text}
  clearTimeout(toastTimer)
  toastTimer = setTimeout(() => {
    if (conn.toast && conn.toast.id === id) conn.toast = null
  }, duration)
}

/* --------------------------- 引导批次控制 -------------------------- */

/** 开始一轮首屏/手动重连同步：门控进入 checking，并清零本批统计 */
export function beginBoot() {
  bootOk = 0
  bootFail = 0
  conn.retrying = true
  conn.boot = 'checking'
}

/** 一轮并行请求结束：至少一个合法响应即视为后端可达，否则 blocked */
export function finishBoot() {
  conn.retrying = false
  if (bootOk > 0) {
    conn.boot = 'ready'
    conn.phase = 'online'
    conn.offlineSince = 0
  } else {
    conn.boot = 'blocked'
    conn.phase = 'offline'
    if (!conn.offlineSince) conn.offlineSince = Date.now()
  }
}

/* --------------------------- 请求连通上报 -------------------------- */

/**
 * 任何拿到合法 Result JSON（含业务 code=401/500）的响应都算后端可达：
 * 服务在运行，只是该次调用未成功。
 */
export function noteHttpOk() {
  conn.reachable = true
  conn.lastOkAt = Date.now()
  failStreak = 0
  bootOk++
  if (conn.phase === 'connecting') {
    conn.phase = 'online'
    return
  }
  if (conn.phase === 'offline') {
    conn.phase = 'online'
    conn.offlineSince = 0
    showToast('后端连接已恢复，正在重新加载数据…', 'ok')
    recoverHooks.forEach(cb => { try { cb() } catch { /* 钩子异常不影响状态机 */ } })
  }
}

/**
 * 仅在 fetch 网络异常或响应不是合法 Result JSON 时上报
 *（例如 Vite 代理在后端宕机时返回的 500 HTML）。
 */
export function noteHttpFail() {
  conn.reachable = false
  failStreak++
  bootFail++
  if (conn.phase === 'online' && failStreak >= FAIL_THRESHOLD) {
    conn.phase = 'offline'
    conn.offlineSince = Date.now()
    showToast('与后端服务的连接已中断，数据已清空，正在自动重连…', 'error', 5000)
    disconnectHooks.forEach(cb => { try { cb() } catch { /* 忽略 */ } })
  }
}

/* ----------------------------- WS 状态 ----------------------------- */

export function setWs(name, open) {
  if (name in conn.ws) conn.ws[name] = !!open
}

/** 收到任意实时推送帧时刷新"最后数据时间" */
export function touchData() {
  conn.lastDataAt = Date.now()
}

/* --------------------------- 恢复/重连钩子 -------------------------- */

/** 离线 → 在线恢复后触发（session 注册：全量重新对账） */
export function onRecover(cb) {
  recoverHooks.add(cb)
  return () => recoverHooks.delete(cb)
}

export function onDisconnect(cb) {
  disconnectHooks.add(cb)
  return () => disconnectHooks.delete(cb)
}

/** 手动重新连接处理（保留供后续需要时调用）；未注册时兜底整页刷新 */
export function registerRetry(cb) {
  retryHandler = cb
}

export function retryConnect() {
  if (typeof retryHandler === 'function') {
    try {
      const r = retryHandler()
      if (r && typeof r.catch === 'function') r.catch(() => { /* 失败状态由 finishBoot 接管 */ })
    } catch { /* 同步异常时退回刷新 */ location.reload() }
  } else {
    location.reload()
  }
}

/* ------------------------------ 心跳 ------------------------------ */

/**
 * 在线模式下的轻量探测（默认 10s），用于发现"页面没有任何业务请求"时的静默断连。
 * probe 自身走 api.request，内部已经会 noteHttpOk/noteHttpFail，这里只负责调度。
 */
export function startHeartbeat(probe, interval = 10000) {
  if (heartbeatTimer) return
  heartbeatTimer = setInterval(() => {
    try {
      const r = probe()
      if (r && typeof r.catch === 'function') r.catch(() => { /* 连通性已在 request 内上报 */ })
    } catch { /* 同步抛错同样已由 request 上报或可忽略 */ }
  }, interval)
}
