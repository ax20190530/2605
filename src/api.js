/* ============================================================
 *  后端接口封装
 *  所有数据均来自后端，不再提供离线演示模式
 *  接口基址优先级：URL 参数 api > VITE_API_BASE
 *    - 开发模式（vite dev）：空串，使用相对路径 /api，由 vite.config.ts 代理到 8080
 *    - 生产构建：默认直连当前访问主机的 8080 端口（dist 独立部署时）
 *  统一返回体 {code,message,data}，分页 {list,total,page,size}
 * ============================================================ */
import {noteHttpOk, noteHttpFail} from './connection'

const params = new URLSearchParams(location.search)

/* 始终以在线模式运行：前端不内置、不展示任何演示数据 */
export const LIVE = true

const ENV_BASE = (import.meta.env && import.meta.env.VITE_API_BASE) || ''

/* 生产环境按当前访问主机推导后端地址，保证局域网其他设备也能连到本机后端 */
function productionBase() {
  const host = location.hostname
  if (!host) return 'http://127.0.0.1:8080'
  return `${location.protocol === 'https:' ? 'https' : 'http'}://${host}:8080`
}

/* 开发模式走 Vite 同源代理（空基址）；生产构建直连后端 */
const DEFAULT_BASE = import.meta.env && import.meta.env.DEV ? '' : productionBase()

export const apiBase = (params.get('api') || ENV_BASE || DEFAULT_BASE).replace(/\/+$/, '')

const TOKEN_KEY = 'demodulator-api-token'

export function getToken() {
  try { return sessionStorage.getItem(TOKEN_KEY) || '' } catch { return '' }
}

export function setToken(token) {
  try {
    if (token) sessionStorage.setItem(TOKEN_KEY, token)
    else sessionStorage.removeItem(TOKEN_KEY)
  } catch { /* 隐私模式下忽略 */ }
}

export function clearToken() {
  setToken('')
}

/** 推导 WebSocket 地址：绝对 http(s) 基址转 ws(s)；相对基址（Vite 代理）补全为当前站点主机 */
export function wsUrl(path) {
  if (/^https?:\/\//i.test(apiBase)) return apiBase.replace(/^http/i, 'ws') + path
  if (/^wss?:\/\//i.test(apiBase)) return apiBase + path
  const scheme = location.protocol === 'https:' ? 'wss' : 'ws'
  return `${scheme}://${location.host}${path}`
}

function buildQuery(query) {
  if (!query) return ''
  const search = new URLSearchParams()
  Object.entries(query).forEach(([key, value]) => {
    if (value === undefined || value === null || value === '') return
    search.append(key, String(value))
  })
  const text = search.toString()
  return text ? '?' + text : ''
}

function apiError(message, code) {
  const error = new Error(message)
  error.code = code
  return error
}

/**
 * 统一请求：自动拼基址、带 Authorization、解析 Result，非 200 抛错（err.code 为业务码）
 */
export async function request(path, {method = 'GET', body, query, raw = false} = {}) {
  const url = apiBase + path + buildQuery(query)
  const headers = {}
  if (body !== undefined) headers['Content-Type'] = 'application/json'
  const token = getToken()
  if (token) headers.Authorization = 'Bearer ' + token

  let res
  try {
    res = await fetch(url, {method, headers, body: body === undefined ? undefined : JSON.stringify(body)})
  } catch (cause) {
    /* fetch 网络层失败（后端未启动 / 代理无法转发）：上报连接状态机 */
    noteHttpFail()
    throw apiError(`无法连接后端服务 ${apiBase}`, -1)
  }

  if (raw) {
    if (!res.ok) {
      noteHttpFail()
      throw apiError(`接口 ${path} 返回异常（HTTP ${res.status}）`, -res.status)
    }
    noteHttpOk()
    return res
  }

  let payload = null
  try { payload = await res.json() } catch { payload = null }
  if (!payload || typeof payload.code === 'undefined') {
    /* 有 HTTP 响应但不是统一 Result（如 Vite 代理后端宕机时的 500 HTML）：后端不可达 */
    noteHttpFail()
    throw apiError(`接口 ${path} 返回异常（HTTP ${res.status}）`, -1)
  }
  /* 合法 Result 即说明后端进程可达，业务 code（401/500）不改变连通性判定 */
  noteHttpOk()
  if (payload.code !== 200) {
    if (payload.code === 401) clearToken()
    throw apiError(payload.message || `接口 ${path} 调用失败`, payload.code)
  }
  return payload.data
}

/* ---------------------------- 登录鉴权 ---------------------------- */
export const authApi = {
  login(username, password) {
    return request('/api/auth/login', {method: 'POST', body: {username, password}})
  },
  logout() {
    return request('/api/auth/logout', {method: 'POST'})
  },
  profile() {
    return request('/api/auth/profile')
  }
}

/* ---------------------------- 自动侦察 ---------------------------- */
export const reconApi = {
  /** 侦察结果列表，rfChannel 为空表示全部射频通道 */
  signals(rfChannel) {
    return request('/api/recon/signals', {query: {rf: rfChannel}})
  },
  signalsByRf(rfChannel) {
    return request(`/api/recon/signals/rf/${rfChannel}`)
  },
  spectrum(rfChannel = 1) {
    return request('/api/recon/spectrum', {query: {rf: rfChannel}})
  },
  /** 自动侦察日志（倒序） */
  logs(limit = 60) {
    return request('/api/recon/logs', {query: {limit}})
  },
  bands() {
    return request('/api/recon/bands')
  },
  /** 保存并下发通道频段配置 */
  saveBands(bands) {
    return request('/api/recon/bands', {method: 'PUT', body: bands})
  }
}

/* ------------------------- 侦察底数管理 --------------------------- */
export const scoutApi = {
  records({page = 1, size = 10, keyword, listType} = {}) {
    return request('/api/scout/records', {query: {page, size, keyword, listType}})
  },
  record(id) {
    return request(`/api/scout/records/${id}`)
  },
  createRecord(payload) {
    return request('/api/scout/records', {method: 'POST', body: payload})
  },
  updateRecord(id, payload) {
    return request(`/api/scout/records/${id}`, {method: 'PUT', body: payload})
  },
  deleteRecord(id) {
    return request(`/api/scout/records/${id}`, {method: 'DELETE'})
  },
  /** 名单标记：red / white / none */
  markList(id, type) {
    return request(`/api/scout/records/${id}/list`, {method: 'PUT', body: {type}})
  },
  clearList(id) {
    return request(`/api/scout/records/${id}/list`, {method: 'DELETE'})
  },
  /** 一键控守 */
  guard(id) {
    return request(`/api/scout/records/${id}/guard`, {method: 'POST'})
  },
  lists() {
    return request('/api/scout/lists')
  },
  listsByType(type) {
    return request(`/api/scout/lists/${type}`)
  },
  stats() {
    return request('/api/scout/stats')
  }
}

/* ---------------------------- 通道控守 ---------------------------- */
export const channelApi = {
  list() {
    return request('/api/channels')
  },
  detail(ch) {
    return request(`/api/channels/${ch}`)
  },
  /** 通道参数更新；中心频点为空表示释放通道 */
  updateChannel(ch, {rf, freq, gain, sRate}) {
    return request(`/api/channels/${ch}`, {method: 'PUT', body: {rf, freq, gain, sRate}})
  },
  closeChannel(ch) {
    return request(`/api/channels/${ch}/close`, {method: 'POST'})
  },
  /** 实时通道数据快照 */
  channelData() {
    return request('/api/channels/data')
  },
  logs(limit = 60) {
    return request('/api/channels/logs', {query: {limit}})
  }
}

/* ---------------------------- 阅报查询 ---------------------------- */
export const packetApi = {
  query({mode = 'live', keyword, startDate, endDate, proto, anomaly, page = 1, size = 10} = {}) {
    return request('/api/packets', {query: {mode, keyword, startDate, endDate, proto, anomaly, page, size}})
  },
  summary(mode = 'live') {
    return request('/api/packets/summary', {query: {mode}})
  },
  detail(id) {
    return request(`/api/packets/${id}`)
  },
  /** 第一阶段：TCP 收报入库（解析中） */
  receive({freq, name, modem} = {}) {
    return request('/api/packets/receive', {method: 'POST', body: {freq, name, modem}})
  },
  /** 第二阶段：解析回填 */
  parse(id) {
    return request(`/api/packets/${id}/parse`, {method: 'POST'})
  }
}

/* ---------------------------- 采集配置 ---------------------------- */
export const acquisitionApi = {
  configs() {
    return request('/api/acquisition/config')
  },
  config(uid) {
    return request(`/api/acquisition/config/${uid}`)
  },
  /** 保存采集配置（采样率由后端按带宽 × 2.5 计算） */
  updateConfig(uid, {ad, ddc, demod, decode, source, center, bandwidth, gain, path, filename, channels}) {
    return request(`/api/acquisition/config/${uid}`, {
      method: 'PUT',
      body: {ad, ddc, demod, decode, source, center, bandwidth, gain, path, filename, channels}
    })
  },
  startCollection(uid) {
    return request(`/api/acquisition/config/${uid}/start`, {method: 'POST'})
  },
  stopCollection(uid) {
    return request(`/api/acquisition/config/${uid}/stop`, {method: 'POST'})
  },
  tasks() {
    return request('/api/acquisition/tasks')
  },
  logs(limit = 40) {
    return request('/api/acquisition/logs', {query: {limit}})
  }
}

/* ---------------------------- 运维运控 ---------------------------- */
export const opsApi = {
  hardware() {
    return request('/api/ops/hardware')
  },
  powerOff(groupKey) {
    return request(`/api/ops/hardware/${groupKey}/power-off`, {method: 'POST'})
  },
  restartHardware(groupKey) {
    return request(`/api/ops/hardware/${groupKey}/restart`, {method: 'POST'})
  },
  software() {
    return request('/api/ops/software')
  },
  startSoftware(id) {
    return request(`/api/ops/software/${id}/start`, {method: 'POST'})
  },
  stopSoftware(id) {
    return request(`/api/ops/software/${id}/stop`, {method: 'POST'})
  },
  restartSoftware(id) {
    return request(`/api/ops/software/${id}/restart`, {method: 'POST'})
  },
  selfCheck() {
    return request('/api/ops/self-check', {method: 'POST'})
  },
  stateLogs(limit = 50) {
    return request('/api/ops/state-logs', {query: {limit}})
  },
  storageConfig() {
    return request('/api/ops/storage-config')
  },
  applyStorage({storeOn, logKeep, logCheck, dataKeep, dataCheck}) {
    return request('/api/ops/storage-config', {
      method: 'PUT',
      body: {storeOn, logKeep, logCheck, dataKeep, dataCheck}
    })
  },
  resetStorage() {
    return request('/api/ops/storage-config/reset', {method: 'POST'})
  },
  rfConfigs() {
    return request('/api/ops/rf-config')
  },
  applyRf(configs) {
    return request('/api/ops/rf-config', {method: 'PUT', body: configs})
  },
  resetRf() {
    return request('/api/ops/rf-config/reset', {method: 'POST'})
  }
}

/* ---------------------------- 日志审计 ---------------------------- */
export const auditApi = {
  logs({page = 1, size = 20, level, type, keyword, startDate, endDate} = {}) {
    return request('/api/audit/logs', {query: {page, size, level, type, keyword, startDate, endDate}})
  },
  types() {
    return request('/api/audit/types')
  }
}

/** 导出 CSV：走后端导出接口，取 blob 后触发浏览器下载 */
export async function exportAuditCsv({level, type, keyword, startDate, endDate} = {}) {
  const res = await request('/api/audit/logs/export', {
    query: {level, type, keyword, startDate, endDate},
    raw: true
  })
  const blob = await res.blob()
  const disposition = res.headers.get('Content-Disposition') || ''
  const matched = /filename="([^"]+)"/.exec(disposition)
  const filename = matched ? matched[1] : 'audit.csv'
  const url = URL.createObjectURL(blob)
  const link = document.createElement('a')
  link.href = url
  link.download = filename
  link.style.display = 'none'
  document.body.appendChild(link)
  link.click()
  link.remove()
  setTimeout(() => URL.revokeObjectURL(url), 1000)
  return filename
}

/* ---------------------------- 帮助中心 ---------------------------- */
export const helpApi = {
  docs() {
    return request('/api/help/docs')
  },
  doc(key) {
    return request(`/api/help/docs/${key}`)
  },
  saveDoc(key, content) {
    return request(`/api/help/docs/${key}`, {method: 'PUT', body: {content}})
  },
  resetDoc(key) {
    return request(`/api/help/docs/${key}/reset`, {method: 'POST'})
  },
  tabs() {
    return request('/api/help/tabs')
  }
}

/* ---------------------------- 链路状态 ---------------------------- */
export const linkApi = {
  list() {
    return request('/api/links')
  },
  one(key) {
    return request(`/api/links/${key}`)
  }
}

export const api = {
  auth: authApi,
  recon: reconApi,
  scout: scoutApi,
  channel: channelApi,
  packet: packetApi,
  acquisition: acquisitionApi,
  ops: opsApi,
  audit: auditApi,
  help: helpApi,
  link: linkApi
}
