import {reactive} from 'vue'
import {linkApi} from './api'

/* 数据链路状态：初始为空，只展示后端 /api/links 返回的数据；后端不可用时清空 */
const emptyLinks = () => ({
  scout:   { name:'底数查询', proto:'TCP',       endpoint:'—', state:'idle', count:0, last:'—' },
  channel: { name:'通道数据', proto:'TCP',       endpoint:'—', state:'idle', count:0, last:'—' },
  packet:  { name:'报文结果', proto:'TCP',       endpoint:'—', state:'idle', count:0, last:'—' },
  parse:   { name:'报文解析', proto:'WebSocket', endpoint:'—', state:'idle', count:0, last:'—' },
  audit:   { name:'自动侦察日志', proto:'WebSocket', endpoint:'—', state:'idle', count:0, last:'—' },
  command: { name:'配置下发', proto:'TCP',       endpoint:'—', state:'idle', message:'待下发', last:'—' }
})

export const links = reactive(emptyLinks())

const clock = () => {
  const d = new Date(), p = n => String(n).padStart(2, '0')
  return `${p(d.getHours())}:${p(d.getMinutes())}:${p(d.getSeconds())}`
}

/* 收到推送数据：累计条数并刷新时间戳 */
export function markRx(key, count = 1) {
  const l = links[key]
  if (!l) return
  l.count += count
  l.last = clock()
  l.state = 'connected'
}

/* 配置指令状态：idle | sending | ok | error */
export function markCommand(state, message) {
  Object.assign(links.command, { state, message, last: clock() })
}

/* 后端返回的链路状态合并到链路条（endpoint 使用后端注册地址） */
export function applyLinks(list) {
  if (!Array.isArray(list)) return
  list.forEach(item => {
    const l = links[item.key]
    if (!l) return
    l.name = item.name || l.name
    l.proto = item.proto || l.proto
    l.endpoint = item.endpoint || l.endpoint
    l.state = item.state || l.state
    l.count = item.count ?? l.count
    l.last = item.last || l.last
    if (item.key === 'command') l.message = item.message || l.message
  })
}

/* 清空链路数据，避免后端不可用时展示旧值或默认值 */
export function clearLinks() {
  Object.assign(links, emptyLinks())
}

/* 刷新链路状态；失败由连接状态机统一触发 clearLinks */
export async function syncLinks() {
  try { applyLinks(await linkApi.list()) } catch { /* 连接状态机负责清空 */ }
}
