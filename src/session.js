import {convert} from './frequency'
export let operationLog
import {ref,shallowReactive} from 'vue'
import {ElMessageBox} from 'element-plus'
import {links,markRx,markCommand,syncLinks,applyLinks,clearLinks} from './link'
import {LIVE,api,wsUrl,exportAuditCsv} from './api'
import {conn,beginBoot,finishBoot,setWs as setConnWs,touchData,onRecover,onDisconnect,registerRetry,startHeartbeat} from './connection'
export const systemLogs=shallowReactive([])
export const selectedSignalId=ref(0)
export const spectrumRf=ref(0)
export const sessionReady=ref(0)
/* 频谱帧订阅：由 /ws/spectrum 推送，频谱组件挂载时注册、卸载时取消 */
const spectrumListeners=new Set()
export function onSpectrumFrame(listener){spectrumListeners.add(listener);return()=>spectrumListeners.delete(listener)}
/* 顶部页签：与 App.vue 的 el-tabs 双向联动 */
const NAV_KEY='demodulator-active-page'
const PAGE_LABELS={
  page1:'自动侦察',pageChannel:'通道控守',pageScout:'侦察底数管理',
  pageAcq:'采集配置',page2:'运维运控',pageAudit:'日志审计',pageHelp:'帮助'
}
/* 模块加载即恢复上次页签：保证首帧渲染就是正确页签，不依赖 startSession 时机 */
const initialPage=(()=>{
  let saved=null
  try{saved=localStorage.getItem(NAV_KEY)}catch{}
  return saved&&PAGE_LABELS[saved]?saved:'page1'
})()
export const activePage=ref(initialPage)
/* 页签切换：登录前也可调用，界面先切页签，数据初始化后再补充渲染 */
let fitScoutHook=()=>{}
export function setActivePage(pageId){
  if(!PAGE_LABELS[pageId])return false
  activePage.value=pageId
  document.querySelectorAll('#app > .app-shell > main > section').forEach(s=>s.classList.add('hidden'))
  const target=document.getElementById(pageId)
  if(target)target.classList.remove('hidden')
  try{localStorage.setItem(NAV_KEY,pageId)}catch{}
  fitScoutHook()
  return true
}
/* 侦察底数列表分页状态（与 Records.vue 的 el-pagination 双向联动） */
export const scoutPager=shallowReactive({page:1,size:10,total:0})
let renderScoutPage=()=>{}
export function setScoutPage(page){
  scoutPager.page=page
  renderScoutPage()
}
/* 日志审计分页状态（在线模式走后端分页接口） */
export const auditPager=shallowReactive({page:1,size:20,total:0})
let renderAuditPage=()=>{}
export function setAuditPage(page){
  auditPager.page=page
  renderAuditPage()
}
/* 阅报查询历史阅报分页状态（与 Packets.vue 的 el-pagination 双向联动） */
export const pktPager=shallowReactive({page:1,size:10,total:0,visible:false})
let renderPktPage=()=>{}
export function setPktPage(page){
  pktPager.page=page
  renderPktPage()
}
/* 日志导出：在线模式走后端 CSV 导出接口 */
export async function exportAuditLogs(){
  const query={
    keyword:(document.querySelector('#auditKeyword')?.value||'').trim(),
    level:document.querySelector('#auditLevel')?.value||'',
    type:document.querySelector('#auditType')?.value||''
  }
  try{
    const name=await exportAuditCsv(query)
    operationLog?.('日志审计','INFO',`日志已导出：${name}`)
    return name
  }catch(err){
    operationLog?.('日志审计','WARN',`日志导出失败：${err?.message||'后端接口不可用'}`)
    throw err
  }
}
/* 采集日志（采集配置页右侧实时日志展示） */
/* 采集日志：只记录每次开始采集 / 停止采集的结果 */
export const acqLogs=shallowReactive([])
export let logBandSave
export const defaultBands=()=>Array.from({length:8},(_,i)=>({id:i+1,enabled:true,start:950,end:2150,mode:'单次',startUnit:'kHz',endUnit:'kHz'}))
export const bandConfig=shallowReactive([])
export function startSession(){

/* ============================================================
 *  工具
 * ============================================================ */
const $  = s => document.querySelector(s);
const $$ = s => Array.from(document.querySelectorAll(s));
const clamp = (v, a, b) => Math.max(a, Math.min(b, v));
const pad2 = n => String(n).padStart(2, '0');
const nowTime = () => { const d = new Date(); return `${pad2(d.getHours())}:${pad2(d.getMinutes())}:${pad2(d.getSeconds())}`; };
const nowFull = () => {
  const d = new Date();
  return `${d.getFullYear()}-${pad2(d.getMonth() + 1)}-${pad2(d.getDate())} ${pad2(d.getHours())}:${pad2(d.getMinutes())}:${pad2(d.getSeconds())}`;
};

/* 导航切换（最先执行：确保首帧就是上次浏览的模块） */
fitScoutHook=()=>{ if(activePage.value==='pageScout') requestAnimationFrame(()=>fitScoutPageSize()) }
let savedPage = null;
try { savedPage = localStorage.getItem(NAV_KEY); } catch {}
if (!savedPage || !setActivePage(savedPage)) setActivePage('page1');

/* 统一的组件化二次确认弹框（Element Plus MessageBox） */
const confirmBox = (message, title = '操作确认') =>
  ElMessageBox.confirm(message, title, {
    confirmButtonText: '确定',
    cancelButtonText: '取消',
    type: 'warning',
    closeOnClickModal: false
  }).then(() => true).catch(() => false);

/* ============================================================
 *  数据源：全部来自后端接口
 *  接口失败时不回退任何本地数据；断连数据清空由连接状态机统一触发
 * ============================================================ */
const liveWarned = new Set()
let liveScoutRows = []
let liveLists = { red: [], white: [] }
let auditRenderTimer = 0

function degrade(scope, err) {
  if (liveWarned.has(scope)) return;
  liveWarned.add(scope);
  const detail = err && err.message ? err.message : String(err);
  console.warn(`[后端接口不可用] ${scope}：${detail}`);
}

/* 业务异常（400/401）直接展示后端中文文案，网络/服务异常仅记录控制台 */
function apiFail(scope, err) {
  if (err && (err.code === 400 || err.code === 401)) {
    pushLog(scope, 'WARN', err.message);
    return;
  }
  degrade(scope, err);
}

const normChannel = c => ({
  ch: c.ch, type: c.type || '低速',
  freq: c.freq ?? null, sRate: c.sRate ?? null, bitRate: c.bitRate ?? null,
  codeRate: c.codeRate ?? null, ber: c.ber ?? '-', fer: c.fer ?? '-', gain: c.gain ?? 0,
  frames: c.frames ?? 0, crc: c.crc ?? '-', offset: c.offset ?? '-', rf: c.rf ?? '-',
  embed: c.embed ?? '否', transec: c.transec ?? '否', secState: c.secState ?? '-',
  reserved: c.reserved ?? '-', demod: !!c.demod, decode: !!c.decode, ddc: !!c.ddc,
  carrier: c.carrier ?? null, spec: c.spec ?? null, frame: c.frame ?? null,
  snr: c.snr ?? null, level: c.level ?? null,
  path: c.path ?? '', filename: c.filename ?? '', storeMode: c.storeMode ?? 'size',
  sizeGB: c.sizeGB ?? 10, timeMin: c.timeMin ?? 30
});

/* 码率（编码率，1/2 分数格式）：优先使用后端字段；后端尚未返回时按 AD 通道号给演示兜底值，
 * 取值与 channel 表种子码率（1/2、3/4、2/3、1/3）保持同一口径 */
const SIGNAL_CODE_RATES = { 1: '1/2', 2: '3/4', 3: '2/3', 4: '1/3', 5: '2/3', 6: '3/4', 7: '1/2', 8: '5/6' };
const signalCodeRate = s => (s.codeRate ?? SIGNAL_CODE_RATES[s.rf] ?? '1/2');

const normSignal = s => ({
  id: s.id, rf: s.rf, freq: s.freq, bw: s.bw, sym: s.sym, carrier: s.carrier,
  spec: s.spec, frame: s.frame, snr: s.snr, level: s.level, status: s.status,
  codeRate: signalCodeRate(s),
  date: s.date || nowFull()
});

const normPacket = p => ({
  ...p,
  app: p.app ?? '', termPort: p.termPort ?? '—', dstPort: p.dstPort ?? '—',
  srcPort: p.srcPort ?? '—', trans: p.trans ?? '—', parsing: !!p.parsing
});

function replaceChannels(list) {
  const mapped = (list || []).map(normChannel);
  if (!mapped.length) channelData.splice(0, channelData.length);
  else if (mapped.length === channelData.length) mapped.forEach((c, i) => Object.assign(channelData[i], c));
  else channelData.splice(0, channelData.length, ...mapped);
  syncChannelViews();
}

async function loadLiveChannels() {
  try { replaceChannels(await api.channel.list()); markRx('channel'); }
  catch (err) { degrade('通道控制列表', err); }
}

async function loadLiveChannelData() {
  try { replaceChannels(await api.channel.channelData()); markRx('channel'); }
  catch (err) { degrade('实时通道数据', err); }
}

function replaceSignals(list) {
  signalList.splice(0, signalList.length, ...(list || []).map(normSignal));
  Object.keys(sigByRf).forEach(key => delete sigByRf[key]);
  signalList.forEach(s => { (sigByRf[s.rf] = sigByRf[s.rf] || []).push(s); });
  renderSignalTable();
  renderChannelTable();
  sessionReady.value++;
}

async function loadLiveSignals() {
  try { replaceSignals(await api.recon.signals()); }
  catch (err) { degrade('自动侦察结果', err); }
}

async function loadLiveReconLogs() {
  try {
    const list = await api.recon.logs(60) || [];
    LOGS.splice(0, LOGS.length, ...list.map(l => ({
      time: l.time, level: l.level, type: l.type, content: l.content, api: l.api !== false
    })));
    links.audit.count = LOGS.length;
    scheduleAuditRender();
  } catch (err) { degrade('自动侦察日志', err); }
}

async function loadLiveBands() {
  try {
    const list = await api.recon.bands() || [];
    bandConfig.splice(0, bandConfig.length, ...list.map(b => ({
      id: b.id, enabled: b.enabled !== false, start: b.start, end: b.end,
      mode: b.mode || '单次', startUnit: b.startUnit || 'kHz', endUnit: b.endUnit || 'kHz'
    })));
  } catch (err) { degrade('通道频段配置', err); }
}

async function loadLiveScoutPage() {
  try {
    const data = await api.scout.records({
      page: scoutPager.page, size: scoutPager.size,
      keyword: ($('#scoutKeyword')?.value || '').trim(),
      listType: $('#scoutList')?.value || ''
    });
    liveScoutRows = data.list || [];
    scoutPager.total = data.total || 0;
    if (data.page) scoutPager.page = data.page;
    markRx('scout');
    renderScoutRows(liveScoutRows, '本页暂无数据');
    const count = $('#scoutCount');
    if (count) count.textContent = `共 ${liveScoutRows.length} 条 / 总 ${scoutPager.total} 条`;
  } catch (err) {
    liveScoutRows = [];
    scoutPager.total = 0;
    renderScoutRows([], '暂无侦察底数记录');
    const count = $('#scoutCount');
    if (count) count.textContent = '共 0 条 / 总 0 条';
    degrade('侦察底数管理', err);
  }
}

async function loadLiveLists() {
  try {
    const data = await api.scout.lists();
    liveLists = { red: data.red || [], white: data.white || [] };
    updateListBadge();
    if (listMask.classList.contains('show')) renderLists();
  } catch (err) { degrade('红白名单', err); }
}

async function loadLiveAcqConfig() {
  try {
    const list = await api.acquisition.configs() || [];
    acqChannels.splice(0, acqChannels.length, ...list.map(c => ({
      uid: c.uid, no: c.no, ad: !!c.ad, ddc: !!c.ddc, demod: !!c.demod, decode: !!c.decode,
      source: c.source || 'AD通道1', center: c.center ?? 0, bandwidth: c.bandwidth ?? 0,
      sampleRate: c.sampleRate ?? 0, gain: c.gain ?? 1, path: c.path || '',
      filename: c.filename || '', channels: c.channels || [], running: !!c.running
    })));
    renderAcq();
  } catch (err) { degrade('采集配置', err); }
}

async function loadLiveAcqTasks() {
  try {
    acqTasks.splice(0, acqTasks.length, ...(await api.acquisition.tasks() || []));
    renderAcqTasks();
  } catch (err) { degrade('采集任务列表', err); }
}

async function loadLiveAcqLogs() {
  try {
    const list = await api.acquisition.logs(40) || [];
    acqLogs.splice(0, acqLogs.length, ...list.map(l => ({ time: l.time, ch: l.ch, op: l.op, res: l.res })));
  } catch (err) { degrade('采集日志', err); }
}

async function loadLiveHardware() {
  try {
    HW_GROUPS.splice(0, HW_GROUPS.length, ...(await api.ops.hardware() || []));
    renderHw();
  } catch (err) { degrade('硬件状态', err); }
}

async function loadLiveSoftware() {
  try {
    const list = await api.ops.software() || [];
    SW.splice(0, SW.length, ...list.map(s => ({
      id: s.id, name: s.name, status: s.status, start: s.startTime || '—',
      sec: s.durationSeconds ?? 0, cpu: s.cpu || '-', mem: s.mem || '-'
    })));
    renderSw();
  } catch (err) { degrade('软件状态', err); }
}

async function loadLiveStateLogs() {
  try {
    const list = await api.ops.stateLogs(50) || [];
    STATE_LOGS.splice(0, STATE_LOGS.length, ...list.map(l => ({
      time: l.fullTime || l.time, obj: l.obj, type: l.type, param: l.param, result: l.result
    })));
    renderStateLogs();
  } catch (err) { degrade('服务器状态日志', err); }
}

async function loadLiveAudit() {
  try {
    const data = await api.audit.logs({
      page: auditPager.page, size: auditPager.size,
      keyword: ($('#auditKeyword')?.value || '').trim(),
      level: $('#auditLevel')?.value || '', type: $('#auditType')?.value || ''
    });
    auditPager.total = data.total || 0;
    if (data.page) auditPager.page = data.page;
    renderAuditRows(data.list || []);
  } catch (err) {
    auditPager.total = 0;
    renderAuditRows([]);
    degrade('日志审计', err);
  }
}

function scheduleAuditRender() {
  if (!LIVE) { renderAuditLogs(); return; }
  clearTimeout(auditRenderTimer);
  auditRenderTimer = setTimeout(() => renderAuditLogs(), 300);
}

/* 采集配置变更落库（在线模式，400ms 内多次修改合并一次请求） */
const acqSaveTimers = new Map();
function queueAcqSave(ch) {
  if (!LIVE || !ch) return;
  clearTimeout(acqSaveTimers.get(ch.uid));
  acqSaveTimers.set(ch.uid, setTimeout(() => saveAcqConfig(ch), 400));
}
async function saveAcqConfig(ch) {
  try {
    const view = await api.acquisition.updateConfig(ch.uid, {
      ad: !!ch.ad, ddc: !!ch.ddc, demod: !!ch.demod, decode: !!ch.decode,
      source: ch.source, center: ch.center, bandwidth: ch.bandwidth, gain: ch.gain,
      path: ch.path, filename: ch.filename, channels: ch.channels || []
    });
    ch.sampleRate = view.sampleRate ?? ch.sampleRate;
  } catch (err) { apiFail('采集', err); }
}

/* ============================================================
 *  WebSocket（每个业务模块独立端点、独立信封，channel 与端点同名）：
 *   /ws/spectrum（频谱帧）、/ws/signals（自动侦察结果）、/ws/recon-log（自动侦察日志）、
 *   /ws/parse（解析回填）、/ws/channel（通道控守）、/ws/packet（阅报查询）、
 *   /ws/ops（运维运控）、/ws/links（链路状态）
 *  断线无限指数退避重连（上限 10s + 抖动），后端恢复后自动续上；页面卸载时关闭
 *  注意：Vite 代理在后端宕机时也可能先 open 再 close，onopen 仅用于状态灯，
 *  后端真实存活以 HTTP 连通状态机（connection.js）为准。
 * ============================================================ */
let liveSockets = [];
let liveClosed = false;

function openLiveSocket(path, onMessage, attempt = 0) {
  if (!LIVE || liveClosed) return;
  const channel = path.split('/').pop();
  function scheduleReconnect() {
    if (liveClosed) return;
    const delay = Math.min(10000, 800 * Math.pow(2, Math.min(attempt, 4))) + Math.random() * 300;
    setTimeout(() => openLiveSocket(path, onMessage, attempt + 1), delay);
  }
  let socket;
  try { socket = new WebSocket(wsUrl(path)); } catch { scheduleReconnect(); return; }
  liveSockets.push(socket);
  socket.onopen = () => setConnWs(channel, true);
  socket.onmessage = event => {
    try { onMessage(JSON.parse(event.data)); } catch { /* 忽略非 JSON 消息 */ }
  };
  socket.onclose = () => {
    setConnWs(channel, false);
    liveSockets = liveSockets.filter(item => item !== socket);
    scheduleReconnect();
  };
  socket.onerror = () => { /* 由 onclose 统一处理重连 */ };
}

function closeLiveSockets() {
  liveClosed = true;
  liveSockets.forEach(socket => { try { socket.close(); } catch { /* 忽略 */ } });
  liveSockets = [];
  ['parse', 'spectrum', 'signals', 'recon-log', 'channel', 'packet', 'ops', 'links']
    .forEach(name => setConnWs(name, false));
}

/* 追加一条自动侦察日志（/ws/recon-log 的 data 部分），按类型+内容去重避免重复展示 */
function onReconLogData(message) {
  if (!message || !message.content || conn.phase === 'offline') return;
  touchData();
  const duplicated = LOGS.slice(0, 6).some(item => item.type === message.type && item.content === message.content);
  if (duplicated) return;
  markRx('audit');
  LOGS.unshift({
    time: message.time || nowFull(), level: message.level || 'INFO',
    type: message.type || '信息解析', content: message.content, api: message.api !== false
  });
  if (LOGS.length > 300) LOGS.pop();
  scheduleAuditRender();
}

function onParsePush(message) {
  if (!message || conn.phase === 'offline') return;
  touchData();
  markRx('parse');
  if (message.id && Array.isArray(pktRows)) {
    const row = pktRows.find(item => String(item.id) === String(message.id));
    if (row) Object.assign(row, {
      app: message.app ?? row.app, termPort: message.termPort ?? row.termPort,
      trans: message.trans ?? row.trans, dstPort: message.dstPort ?? row.dstPort,
      srcPort: message.srcPort ?? row.srcPort, parsing: false, fresh: true
    });
  }
  if ($('#packetTable')) renderPacketTable();
}

/* /ws/spectrum 主动推送：频谱帧（按射频通道区分），过滤后交给已挂载的频谱组件
 * 信封：{channel:"spectrum", ts, data:[{rf,sequence,timestampMs,amplitudes}]} */
function onSpectrumPush(message) {
  if (!message || message.channel !== 'spectrum' || conn.phase === 'offline') return;
  touchData();
  const data = message.data;
  if (Array.isArray(data)) spectrumListeners.forEach(fn => { try { fn(data) } catch { /* 忽略单个订阅者异常 */ } });
}

/* /ws/signals 主动推送：自动侦察结果状态演进后的全量列表
 * 信封：{channel:"signals", ts, data:[...侦察结果]} */
function onSignalsPush(message) {
  if (!message || message.channel !== 'signals' || conn.phase === 'offline') return;
  touchData();
  replaceSignals(message.data);
  markRx('scout');
}

/* /ws/recon-log 主动推送：自动侦察日志
 * 信封：{channel:"reconLog", ts, data:{time,level,type,content,api}} */
function onReconLogPush(message) {
  if (!message || message.channel !== 'reconLog' || conn.phase === 'offline') return;
  onReconLogData(message.data);
}

/* /ws/channel 主动推送：24 路通道实时快照（帧计数 / 频偏）
 * 信封：{channel:"channel", ts, data:[...通道]} */
function onChannelPush(message) {
  if (!message || message.channel !== 'channel' || conn.phase === 'offline') return;
  touchData();
  replaceChannels(message.data);
  markRx('channel');
}

/* /ws/packet 主动推送：后台已接收一条新报文，实时阅报模式回到第一页刷新
 * 信封：{channel:"packet", ts, data:{id,termId}}；解析结果另由 /ws/parse 回填 */
function onPacketPush(message) {
  if (!message || message.channel !== 'packet' || conn.phase === 'offline') return;
  touchData();
  markRx('packet');
  if (pktMode === 'live') { pktPage = 1; renderPacketTable(); }
}

/* /ws/ops 主动推送：硬件分组 + 软件运行状态快照
 * 信封：{channel:"ops", ts, data:{hardware,software}} */
function onOpsPush(message) {
  if (!message || message.channel !== 'ops' || conn.phase === 'offline') return;
  touchData();
  const data = message.data || {};
  if (Array.isArray(data.hardware)) {
    HW_GROUPS.splice(0, HW_GROUPS.length, ...data.hardware);
    renderHw();
  }
  if (Array.isArray(data.software)) {
    SW.splice(0, SW.length, ...data.software.map(s => ({
      id: s.id, name: s.name, status: s.status, start: s.startTime || '—',
      sec: s.durationSeconds ?? 0, cpu: s.cpu || '-', mem: s.mem || '-'
    })));
    renderSw();
  }
}

/* /ws/links 主动推送：数据链路登记状态列表
 * 信封：{channel:"links", ts, data:[...链路]} */
function onLinksPush(message) {
  if (!message || message.channel !== 'links' || conn.phase === 'offline') return;
  touchData();
  applyLinks(message.data);
}

function connectLiveSockets() {
  openLiveSocket('/ws/parse', onParsePush);
  openLiveSocket('/ws/spectrum', onSpectrumPush);
  openLiveSocket('/ws/signals', onSignalsPush);
  openLiveSocket('/ws/recon-log', onReconLogPush);
  openLiveSocket('/ws/channel', onChannelPush);
  openLiveSocket('/ws/packet', onPacketPush);
  openLiveSocket('/ws/ops', onOpsPush);
  openLiveSocket('/ws/links', onLinksPush);
  window.addEventListener('pagehide', closeLiveSockets);
  window.addEventListener('beforeunload', closeLiveSockets);
}

/* 在线模式初始化：首屏并行拉取各模块数据，单项失败不影响其它模块；
 * 后续实时更新全部由各模块独立 WebSocket 端点（spectrum/signals/recon-log/parse/channel/packet/ops/links）推送驱动，不再前端轮询。
 * 连接治理：
 *  - 所有业务数据仅来自后端；后端不可用或断连时清空数据区并显示为空；
 *  - onRecover：断连恢复后全量重新加载；
 *  - onDisconnect：断连时清空全部数据；
 *  - startHeartbeat：无业务请求期间的静默断连探测。 */
function clearOnlineData() {
  signalList.splice(0, signalList.length);
  Object.keys(sigByRf).forEach(key => delete sigByRf[key]);
  selectedSignalId.value = 0;
  spectrumRf.value = 0;
  renderSignalTable();

  scoutingRecords.splice(0, scoutingRecords.length);
  liveScoutRows = [];
  scoutPager.page = 1;
  scoutPager.total = 0;
  renderScoutRows([], '暂无侦察底数记录');
  const scoutCount = $('#scoutCount');
  if (scoutCount) scoutCount.textContent = '共 0 条 / 总 0 条';

  channelData.splice(0, channelData.length);
  selectedChannel = 1;
  syncChannelViews();

  packetList.splice(0, packetList.length);
  historyPackets.splice(0, historyPackets.length);
  pktRows = [];
  pktPage = 1;
  selectedPacketIdx = -1;
  pktPager.page = 1;
  pktPager.total = 0;
  renderPacketRows([], 0, '暂无数据');
  updatePacketPager([], 0, 1);

  HW_GROUPS.splice(0, HW_GROUPS.length);
  renderHw();
  SW.splice(0, SW.length);
  renderSw();
  STATE_LOGS.splice(0, STATE_LOGS.length);
  renderStateLogs();

  acqChannels.splice(0, acqChannels.length);
  renderAcq();
  acqTasks.splice(0, acqTasks.length);
  renderAcqTasks();
  acqLogs.splice(0, acqLogs.length);

  bandConfig.splice(0, bandConfig.length);
  liveLists = {red: [], white: []};
  updateListBadge();
  if (listMask.classList.contains('show')) renderLists();

  LOGS.splice(0, LOGS.length);
  auditPager.page = 1;
  auditPager.total = 0;
  renderAuditRows([]);

  clearLinks();
  liveWarned.clear();
}

let liveLoading = null;
function loadAllLiveData() {
  if (liveLoading) return liveLoading;
  liveLoading = Promise.allSettled([
    loadLiveSignals(), loadLiveBands(), loadLiveChannels(), loadLiveScoutPage(), loadLiveLists(),
    loadLiveReconLogs(), loadLiveAcqConfig(), loadLiveAcqTasks(), loadLiveAcqLogs(),
    loadLiveHardware(), loadLiveSoftware(), loadLiveStateLogs(), syncLinks()
  ]).then(() => {
    renderPacketTable();
    renderAuditLogs();
    liveLoading = null;
  }, () => { liveLoading = null; });
  return liveLoading;
}

function finishLiveBoot() {
  finishBoot();
  if (conn.phase === 'offline') clearOnlineData();
}

function initLiveData() {
  connectLiveSockets();
  beginBoot();
  loadAllLiveData().then(finishLiveBoot);

  onDisconnect(() => {
    clearOnlineData();
  });

  onRecover(() => {
    if (conn.boot === 'blocked') beginBoot();
    loadAllLiveData().then(finishLiveBoot);
  });

  registerRetry(() => {
    if (conn.boot === 'checking' || conn.retrying) return;
    beginBoot();
    loadAllLiveData().then(finishLiveBoot);
  });

  startHeartbeat(() => api.auth.profile());
}

/* ============================================================
 *  模拟数据
 * ============================================================ */
const signalList = [
  { id:1, rf:1, freq:960500,  bw:20000,  sym:64,   carrier:'BPSK',  spec:'ABCD-I',   frame:'ITA',   snr:11.2, level:-52, status:'已识别' },
  { id:2, rf:2, freq:1101000,  bw:40000,  sym:128,  carrier:'QPSK',  spec:'ABCD-I',  frame:'未知', snr:14.8, level:-46, status:'已识别' },
  { id:3, rf:3, freq:1380750,  bw:15000,  sym:32,   carrier:'8PSK',  spec:'ABCD-II',   frame:'ITA',   snr:9.5,  level:-58, status:'已识别' },
  { id:4, rf:4, freq:1512000,  bw:80000, sym:512,  carrier:'16APSK', spec:'ABCD-II', frame:'AH',  snr:16.3, level:-42, status:'已识别' },
  { id:5, rf:5, freq:1675250,  bw:30000,  sym:96,   carrier:'QPSK',  spec:'未知',  frame:'ITA',   snr:12.1, level:-55, status:'已识别' },
  { id:6, rf:6, freq:1840000,  bw:60000,  sym:256,  carrier:'8PSK',  spec:'未知', frame:'AH',  snr:13.4, level:-48, status:'识别中' },
  { id:7, rf:7, freq:1050300, bw:25000,  sym:48,   carrier:'BPSK',  spec:'ABCD-I',   frame:'未知', snr:8.7,  level:-60, status:'识别中' },
  { id:8, rf:8, freq:1180200, bw:12000,  sym:24,   carrier:'QPSK',  spec:'未知',   frame:'ITA',   snr:7.9,  level:-63, status:'等待' }
].map(signal=>({...signal,date:nowFull()}));
const sigByRf = {};
signalList.forEach(s => { (sigByRf[s.rf] = sigByRf[s.rf] || []).push(s); });

/* 侦察底数记录 */
const scoutingRecords = [
  { id:1001, time:'2024-01-05 08:11:03', rf:1, freq:960500,  bw:20000,  sym:64,  carrier:'BPSK',  spec:'ABCD-I',  frame:'ITA',  snr:11.2, level:-52, status:'已识别', note:'常发信号' },
  { id:1002, time:'2024-01-05 09:32:45', rf:3, freq:1380750, bw:15000,  sym:32,  carrier:'8PSK',  spec:'ABCD-II', frame:'ITA',  snr:9.5,  level:-58, status:'已识别', note:'' },
  { id:1003, time:'2024-01-05 10:05:12', rf:5, freq:1675250, bw:30000,  sym:96,  carrier:'QPSK',  spec:'未知',    frame:'ITA',  snr:12.1, level:-55, status:'识别中', note:'待复核' },
  { id:1004, time:'2024-01-05 10:48:30', rf:8, freq:1180200, bw:12000,  sym:24,  carrier:'QPSK',  spec:'未知',    frame:'未知', snr:7.9,  level:-63, status:'等待',   note:'' }
];
let scoutUid = 1004;

function allSignals() { return signalList.concat(scoutingRecords); }

const channelData = [];
for (let i = 0; i < 24; i++) {
  const used = i < 4;
  channelData.push({
    ch: i+1,
    type:     i < 2 ? '高速' : '低速',
    freq:     used ? [1120500, 1245000, 1380750, 1512000][i] :  null,
    sRate:    used ? [100000, 50000, 10000, 10000][i] : null,
    bitRate:  used ? [100000, 100000, 30000, 40000][i] : null,
    codeRate: used ? ['1/2', '3/4', '2/3', '1/3'][i] : null,
    ber:      used ? (Math.random() * 3 + 0.4).toFixed(1) + 'e-7' : '-',
    fer:      used ? (Math.random() * 2 + 0.2).toFixed(1) + 'e-6' : '-',
    gain:     used ? [12, 15, 10, 18][i] : 0,
    frames:   used ? Math.floor(Math.random() * 90000 + 10000) : 0,
    crc:      used ? (99 + Math.random()).toFixed(2) + '%' : '-',
    offset:   used ? (Math.random() * 400 - 200).toFixed(0) : '-',
    rf:       used ? String(i + 1) : '-',
    embed:    used ? '是' : '否',
    transec:  '否',
    secState: used ? (i % 2 ? '密' : '明') : '-',
    reserved: '-',
    demod: used && i < 2,
    decode: used && i < 1,
    ddc: used,
    path: `/data/channel/ch${i}`,
    filename: `CH${i}_${new Date().toISOString().slice(0,10).replace(/-/g,'')}`,
    storeMode: 'size',
    sizeGB: 10,
    timeMin: 30
  });
}

const packetList = [
  { time:'2024-01-01 08:12:33', freq:960500,  name:'遥测终端A', app:'SNMP',      termPort:'161',   dstMac:'00:1A:2B:3C:4D:5E', dstIp:'192.168.10.11', dstPort:'162',   trans:'UDP', srcMac:'00:1A:2B:3C:4D:01', srcIp:'192.168.10.100', srcPort:'50001', modem:'调制解调器A', termId:'TID-0001' },
  { time:'2024-01-01 08:15:02', freq:1101000, name:'遥测终端B', app:'FTP',       termPort:'21',    dstMac:'00:1A:2B:3C:4D:5F', dstIp:'192.168.10.12', dstPort:'21',    trans:'TCP', srcMac:'00:1A:2B:3C:4D:02', srcIp:'192.168.10.101', srcPort:'50012', modem:'调制解调器A', termId:'TID-0002' },
  { time:'2024-01-02 09:20:11', freq:1380750, name:'数据终端C', app:'HTTP',      termPort:'80',    dstMac:'00:1A:2B:3C:4D:60', dstIp:'10.20.30.40',   dstPort:'8080',  trans:'TCP', srcMac:'00:1A:2B:3C:4D:03', srcIp:'10.20.30.101',   srcPort:'50123', modem:'调制解调器B', termId:'TID-0003' },
  { time:'2024-01-02 10:05:47', freq:1512000, name:'数据终端D', app:'DNS',       termPort:'53',    dstMac:'00:1A:2B:3C:4D:61', dstIp:'8.8.8.8',       dstPort:'53',    trans:'UDP', srcMac:'00:1A:2B:3C:4D:04', srcIp:'10.20.30.102',   srcPort:'50234', modem:'调制解调器B', termId:'TID-0004' },
  { time:'2024-01-03 07:48:19', freq:1675250, name:'时钟终端E', app:'NTP',       termPort:'123',   dstMac:'00:1A:2B:3C:4D:62', dstIp:'192.168.1.5',   dstPort:'123',   trans:'UDP', srcMac:'00:1A:2B:3C:4D:05', srcIp:'192.168.1.50',   srcPort:'50345', modem:'调制解调器C', termId:'TID-0005' },
  { time:'2024-01-03 11:33:08', freq:1840000, name:'运维终端F', app:'TELNET',    termPort:'23',    dstMac:'00:1A:2B:3C:4D:63', dstIp:'172.16.0.8',    dstPort:'23',    trans:'TCP', srcMac:'00:1A:2B:3C:4D:06', srcIp:'172.16.0.18',    srcPort:'50456', modem:'调制解调器C', termId:'TID-0006' },
  { time:'2024-01-04 13:22:41', freq:1050300, name:'物联终端G', app:'MQTT',      termPort:'1883',  dstMac:'00:1A:2B:3C:4D:64', dstIp:'10.10.0.21',    dstPort:'1883',  trans:'TCP', srcMac:'00:1A:2B:3C:4D:07', srcIp:'10.10.0.31',     srcPort:'50567', modem:'调制解调器D', termId:'TID-0007' },
  { time:'2024-01-04 15:56:27', freq:1180200, name:'运维终端H', app:'SSH',       termPort:'22',    dstMac:'00:1A:2B:3C:4D:65', dstIp:'192.168.20.2',  dstPort:'22',    trans:'TCP', srcMac:'00:1A:2B:3C:4D:08', srcIp:'192.168.20.9',   srcPort:'50678', modem:'调制解调器D', termId:'TID-0008' },
  { time:'2024-01-05 08:30:55', freq:1245000, name:'专网终端I', app:'自定义协议', termPort:'9000',  dstMac:'00:1A:2B:3C:4D:66', dstIp:'172.20.1.100',  dstPort:'9001',  trans:'UDP', srcMac:'00:1A:2B:3C:4D:09', srcIp:'172.20.1.200',   srcPort:'50789', modem:'调制解调器E', termId:'TID-0009' },
  { time:'2024-01-05 16:12:09', freq:1120500, name:'卫星终端J', app:'AH',     termPort:'1024',  dstMac:'00:1A:2B:3C:4D:67', dstIp:'192.168.30.66', dstPort:'1025',  trans:'UDP', srcMac:'00:1A:2B:3C:4D:0A', srcIp:'192.168.30.88',  srcPort:'50890', modem:'调制解调器E', termId:'TID-0010' },
  { time:'2024-01-06 09:41:36', freq:960500,  name:'遥测终端K', app:'SNMP',      termPort:'161',   dstMac:'00:1A:2B:3C:4D:68', dstIp:'192.168.10.21', dstPort:'162',   trans:'UDP', srcMac:'00:1A:2B:3C:4D:0B', srcIp:'192.168.10.110', srcPort:'50901', modem:'调制解调器A', termId:'TID-0011' },
  /* IPsec ESP 加密报文：应用层与端口不可见，仅保留 ESP 头元数据 */
  { time:'2024-01-06 10:02:14', freq:1245000, name:'加密终端L', app:'ESP(加密)', termPort:'—', dstMac:'00:1A:2B:3C:4D:70', dstIp:'172.20.1.100', dstPort:'—', trans:'ESP', srcMac:'00:1A:2B:3C:4D:0C', srcIp:'172.20.1.10', srcPort:'—', modem:'调制解调器E', termId:'TID-0012', proto:'ESP', mode:'隧道', spi:'0x2A1C7E01', seq:10231, payloadLen:1380, ike:'IKE-SA-01', anomaly:'' },
  { time:'2024-01-06 10:02:39', freq:1245000, name:'加密终端L', app:'ESP(加密)', termPort:'—', dstMac:'00:1A:2B:3C:4D:70', dstIp:'172.20.1.100', dstPort:'—', trans:'ESP', srcMac:'00:1A:2B:3C:4D:0C', srcIp:'172.20.1.10', srcPort:'—', modem:'调制解调器E', termId:'TID-0013', proto:'ESP', mode:'隧道', spi:'0x2A1C7E01', seq:10260, payloadLen:1420, ike:'IKE-SA-01', anomaly:'序号跳变' },
  { time:'2024-01-06 10:03:05', freq:1120500, name:'加密终端M', app:'ESP(加密)', termPort:'—', dstMac:'00:1A:2B:3C:4D:71', dstIp:'192.168.30.66', dstPort:'—', trans:'ESP', srcMac:'00:1A:2B:3C:4D:0D', srcIp:'192.168.30.10', srcPort:'—', modem:'调制解调器E', termId:'TID-0014', proto:'ESP', mode:'传输', spi:'0x8B3D5502', seq:88213, payloadLen:960,  ike:'IKE-SA-02', anomaly:'' },
  { time:'2024-01-06 10:03:41', freq:1120500, name:'加密终端M', app:'ESP(加密)', termPort:'—', dstMac:'00:1A:2B:3C:4D:71', dstIp:'192.168.30.66', dstPort:'—', trans:'ESP', srcMac:'00:1A:2B:3C:4D:0D', srcIp:'192.168.30.10', srcPort:'—', modem:'调制解调器E', termId:'TID-0015', proto:'ESP', mode:'传输', spi:'0x8B3D5502', seq:88213, payloadLen:960,  ike:'IKE-SA-02', anomaly:'重放' }
];

/* 历史阅报数据（历史查询与分页演示） */
const historyPackets = Array.from({ length: 28 }, (_, i) => {
  const base = packetList[i % packetList.length];
  const d = new Date(2023, 11, 18, 8, 0, 0);
  d.setMinutes(d.getMinutes() + i * 137);
  const time = `${d.getFullYear()}-${pad2(d.getMonth() + 1)}-${pad2(d.getDate())} ${pad2(d.getHours())}:${pad2(d.getMinutes())}:${pad2(d.getSeconds())}`;
  return { ...base, time, termId: `TID-${2000 + i}` };
});

/* ============================================================
 *  频谱（单通道 + 下拉选取）
 * ============================================================ */
readSignals = rf => sigByRf[rf] || [];
readAllSignals = () => signalList;
function readFrequency(id){
  const unit=document.querySelector('[data-freq-unit="'+id+'"]').value
  return convert(document.getElementById(id).value,unit,'kHz')
}
function writeFrequency(id,value){
  const unit=document.querySelector('[data-freq-unit="'+id+'"]').value
  document.getElementById(id).value=convert(value,'kHz',unit)
}
document.querySelectorAll('[data-freq-unit]').forEach(select=>{
  let previous=select.value
  select.onchange=()=>{
    const input=document.getElementById(select.dataset.freqUnit)
    input.value=convert(input.value,previous,select.value)
    previous=select.value
  }
})
function pushNotice(text) {
  pushLog('信号通知', 'INFO', text, false);
}

/* 出联信号通知的前端模拟定时器仅用于离线模式；在线模式由后端 RealtimeScheduler 产生并经 /ws/recon-log 推送 */
if (!LIVE) setInterval(() => {
  if (!signalList.length) return;
  const s = signalList[Math.floor(Math.random() * signalList.length)];
  pushNotice(`通道${s.rf}，在 ${s.freq} kHz 频点出现出联`);
}, 12000);

/* ============================================================
 *  右键菜单
 * ============================================================ */
const ctxMenu = $('#ctxMenu');
function showMenu(x, y, items) {
  ctxMenu.innerHTML = '';
  items.forEach(it => {
    const d = document.createElement('div');
    d.className = 'ctx-item';
    d.textContent = it.label;
    d.onclick = () => { hideMenu(); it.action(); };
    ctxMenu.appendChild(d);
  });
  ctxMenu.style.display = 'block';
  const mw = ctxMenu.offsetWidth, mh = ctxMenu.offsetHeight;
  ctxMenu.style.left = Math.min(x, window.innerWidth - mw - 8) + 'px';
  ctxMenu.style.top  = Math.min(y, window.innerHeight - mh - 8) + 'px';
}
function hideMenu() { ctxMenu.style.display = 'none'; }
document.addEventListener('click', hideMenu);
document.addEventListener('contextmenu', e => { if (!e.target.closest('tbody tr')) hideMenu(); });
window.addEventListener('blur', hideMenu);

/* ============================================================
 *  红白名单（同时支持 ZC 结果与侦察底数记录）
 * ============================================================ */
const redSet = new Set();
const whiteSet = new Set();

function updateListBadge() {
  const badge = $('#listBadge');
  if (!badge) return;
  const red = LIVE ? liveLists.red.length : redSet.size;
  const white = LIVE ? liveLists.white.length : whiteSet.size;
  badge.textContent = `(红${red} / 白${white})`;
}

function renderLiveLists() {
  const redArr = liveLists.red, whiteArr = liveLists.white;
  $('#redCount').textContent = `${redArr.length} 项`;
  $('#whiteCount').textContent = `${whiteArr.length} 项`;
  const rowsOf = (arr, empty, attr) => arr.length
    ? arr.map(s => `<tr>
        <td>${s.id}</td>
        <td class="mono">${s.freq}</td>
        <td>${s.rf}</td>
        <td>${s.carrier}</td>
        <td><button class="btn small" data-${attr}="${s.id}">移出</button></td>
      </tr>`).join('')
    : `<tr><td colspan="5" class="list-empty">${empty}</td></tr>`;
  $('#redListTable tbody').innerHTML = rowsOf(redArr, '暂无红名单信号', 'remove-red');
  $('#whiteListTable tbody').innerHTML = rowsOf(whiteArr, '暂无白名单信号', 'remove-white');
  updateListBadge();
  if (document.getElementById('scoutTable')) renderScoutTable();
}

function renderLists() {
  if (LIVE) { renderLiveLists(); return; }
  const all = allSignals();
  const redArr = all.filter(s => redSet.has(s.id));
  const whiteArr = all.filter(s => whiteSet.has(s.id));

  $('#redCount').textContent = `${redArr.length} 项`;
  $('#whiteCount').textContent = `${whiteArr.length} 项`;

  const redBody = $('#redListTable tbody');
  redBody.innerHTML = redArr.length
    ? redArr.map(s => `<tr>
        <td>${s.id}</td>
        <td class="mono">${s.freq}</td>
        <td>${s.rf}</td>
        <td>${s.carrier}</td>
        <td><button class="btn small" data-remove-red="${s.id}">移出</button></td>
      </tr>`).join('')
    : '<tr><td colspan="5" class="list-empty">暂无红名单信号</td></tr>';

  const whiteBody = $('#whiteListTable tbody');
  whiteBody.innerHTML = whiteArr.length
    ? whiteArr.map(s => `<tr>
        <td>${s.id}</td>
        <td class="mono">${s.freq}</td>
        <td>${s.rf}</td>
        <td>${s.carrier}</td>
        <td><button class="btn small" data-remove-white="${s.id}">移出</button></td>
      </tr>`).join('')
    : '<tr><td colspan="5" class="list-empty">暂无白名单信号</td></tr>';

  updateListBadge();
  if (document.getElementById('scoutTable')) renderScoutTable();
}

function addToRed(sig) {
  redSet.add(sig.id);
  whiteSet.delete(sig.id);
  const empty = channelData.find(c => c.freq == null);
  if (empty) {
    empty.freq = sig.freq;
    empty.rf = String(sig.rf);
    empty.sRate = (sig.sym || 10) * 1000;
    empty.bitRate = empty.sRate * ({BPSK:1, QPSK:2, '8PSK':3, '16APSK':4}[sig.carrier] || 2);
    empty.gain = 10;
    empty.embed = '是';
    empty.transec = '否';
    empty.ber = (Math.random() * 3 + 0.4).toFixed(1) + 'e-7';
    empty.fer = (Math.random() * 2 + 0.2).toFixed(1) + 'e-6';
    empty.frames = Math.floor(Math.random() * 90000 + 10000);
    empty.crc = (99 + Math.random()).toFixed(2) + '%';
    empty.offset = (Math.random() * 400 - 200).toFixed(0) + ' Hz';
    empty.ddc = true;
    empty.demod = false;
    empty.decode = false;
    syncChannelViews();

    pushLog('通道配置', 'INFO', `红名单信号 ${sig.id} 自动配置到通道 ${empty.ch}，频点 ${sig.freq} kHz`);
  } else {

    pushLog('通道配置', 'WARN', `红名单信号 ${sig.id} 频点 ${sig.freq} kHz 无空闲通道可配置`);
  }
  renderLists();
}
function addToWhite(sig) {
  whiteSet.add(sig.id);
  redSet.delete(sig.id);
  pushLog('通道配置', 'INFO', `信号 ${sig.id} 加入白名单`);
  renderLists();
}
function removeFromRed(id) {
  if (LIVE) {
    api.scout.clearList(id).then(() => loadLiveLists())
      .catch(err => apiFail('通道配置', err));
    return;
  }
  redSet.delete(id);
  pushLog('通道配置', 'INFO', `信号 ${id} 移出红名单`);
  renderLists();
}
function removeFromWhite(id) {
  if (LIVE) {
    api.scout.clearList(id).then(() => loadLiveLists())
      .catch(err => apiFail('通道配置', err));
    return;
  }
  whiteSet.delete(id);
  pushLog('通道配置', 'INFO', `信号 ${id} 移出白名单`);
  renderLists();
}

const listMask = $('#listMask');
$('#showListsBtn').onclick = () => {
  renderLists();
  listMask.classList.add('show');
};
$('#listClose').onclick = () => listMask.classList.remove('show');
$('#listCloseBtn').onclick = () => listMask.classList.remove('show');
listMask.addEventListener('click', e => { if (e.target === listMask) listMask.classList.remove('show'); });

$('#redListTable').addEventListener('click', e => {
  const btn = e.target.closest('[data-remove-red]');
  if (btn) removeFromRed(+btn.dataset.removeRed);
});
$('#whiteListTable').addEventListener('click', e => {
  const btn = e.target.closest('[data-remove-white]');
  if (btn) removeFromWhite(+btn.dataset.removeWhite);
});

/* ============================================================
 *  ZC结果列表（原信号识别列表）
 * ============================================================ */
function statusBadgeForRecog(st) {
  if (st === '已识别') return '<span class="status-badge ok">已识别</span>';
  if (st === '识别中') return '<span class="status-badge info">识别中</span>';
  return '<span class="status-badge gray">等待</span>';
}

function renderSignalTable() {
  const tb = $('#signalTable tbody');
  tb.innerHTML = signalList.map(s => `
    <tr data-id="${s.id}">
      <td>${s.id}</td><td>${s.date}</td>
      <td>${s.freq}</td>
      <td>${s.bw}</td>
      <td>${statusBadgeForRecog(s.status)}</td>
      <td>${s.rf}</td>
      <td>${s.sym}</td>
      <td>${s.codeRate}</td>
      <td>${s.carrier}</td>
      <td>${s.spec}</td>
      <td>${s.frame}</td>
      <td>${s.snr}</td>
      <td>${s.level}</td>
    </tr>`).join('');

  const rows = tb.querySelectorAll('tr');
  const select = tr => {
    rows.forEach(r => r.classList.remove('selected'));
    tr.classList.add('selected');
    selectedSignalId.value = +tr.dataset.id;
    const sig = allSignals().find(x => x.id === +tr.dataset.id);
    if (sig) spectrumRf.value = sig.rf;
  };
  rows.forEach(tr => {
    tr.addEventListener('click', () => select(tr));
    tr.addEventListener('contextmenu', e => {
      e.preventDefault();
      const sig = signalList.find(s => s.id === +tr.dataset.id);
      select(tr);
      const items = [
        {
          label: '通道参数下发',
          action: async () => {
            const empty = channelData.find(c => c.freq == null);
            if (!empty) {
              pushLog('通道配置', 'WARN', `信号 ${sig.id} 配置失败：无空闲通道可配置`);
              return;
            }
            const freq = sig.freq;
            const sRate = (sig.sym || 10) * 1000;
            const targetType = sRate > 10000 ? '高速' : '低速';
            const ok = await confirmBox(
              `确定将信号 ${sig.id}（载波频率 ${freq} kHz，AD通道 ${sig.rf}，符号速率 ${sig.sym} kbps，${targetType}通道）配置到控守通道 ${empty.ch} 并下发吗？`,
              '通道参数下发'
            );
            if (!ok) return;
            if (LIVE) {
              try {
                Object.assign(empty, normChannel(await api.channel.updateChannel(empty.ch, {
                  rf: sig.rf,
                  freq,
                  gain: empty.gain ?? 0,
                  sRate,
                  type: targetType
                })));
                syncChannelViews();
                pushLog('通道配置', 'INFO', `信号 ${sig.id} 已配置到控守通道 ${empty.ch}（频点 ${freq} kHz，${targetType}），已触发 TCP 下发`);
              } catch (err) { apiFail('通道配置', err); }
              return;
            }
            empty.type = targetType;
            empty.rf = String(sig.rf);
            empty.freq = freq;
            empty.sRate = sRate;
            empty.bitRate = sRate * ({BPSK:1, QPSK:2, '8PSK':3, '16APSK':4}[sig.carrier] || 2);
            empty.ddc = true;
            empty.demod = false;
            empty.decode = false;
            syncChannelViews();
            pushLog('通道配置', 'INFO', `信号 ${sig.id} 已配置到控守通道 ${empty.ch}（频点 ${freq} kHz）`);
          }
        },
        { label: '查看星座图', action: () => openConstellation(sig) }
      ];
      if (redSet.has(sig.id)) {
        items.push({ label: '移出红名单', action: () => removeFromRed(sig.id) });
      } else {
        items.push({ label: '加入红名单', action: () => addToRed(sig) });
      }
      if (whiteSet.has(sig.id)) {
        items.push({ label: '移出白名单', action: () => removeFromWhite(sig.id) });
      } else {
        items.push({ label: '加入白名单', action: () => addToWhite(sig) });
      }
      showMenu(e.clientX, e.clientY, items);
    });
  });
  const saved = tb.querySelector('tr[data-id="' + selectedSignalId.value + '"]');
  if (saved) saved.classList.add('selected');
  else selectedSignalId.value = 0;
}

/* 识别状态演进：等待→识别中→已识别 */
function tickRecognitionStatus() {
  const waiting = signalList.filter(s => s.status === '等待');
  if (waiting.length) {
    const s = waiting[Math.floor(Math.random() * waiting.length)];
    s.status = '识别中';
  }
  const processing = signalList.filter(s => s.status === '识别中');
  if (processing.length) {
    const s = processing[Math.floor(Math.random() * processing.length)];
    s.status = '已识别';
  }
  renderSignalTable();
}
/* 识别状态演进的前端模拟仅用于离线模式；在线模式由后端定时演进并经 /ws/signals 推送 */
if (!LIVE) setInterval(tickRecognitionStatus, 5000);

/* ============================================================
 *  侦察底数管理
 * ============================================================ */
function inRed(r) { return LIVE ? r.listType === 'red' : redSet.has(r.id); }
function inWhite(r) { return LIVE ? r.listType === 'white' : whiteSet.has(r.id); }

function scoutListTag(r) {
  if (inRed(r)) return '<span class="status-badge err">红名单</span>';
  if (inWhite(r)) return '<span class="status-badge ok">白名单</span>';
  return '<span class="status-badge gray">未加入</span>';
}

function scoutRowHtml(r) {
  return `
      <tr data-sid="${r.id}">
        <td>${r.id}</td>
        <td class="mono">${r.time}</td>
        <td>${r.freq}</td>
        <td>${r.bw}</td>
        <td>${r.sym}</td>
        <td>${r.carrier}</td>
        <td>${r.spec || '-'}</td>
        <td>${r.frame || '-'}</td>
        <td>${r.snr}</td>
        <td>${r.level}</td>
        <td>${r.rf}</td>
        <td>${scoutListTag(r)}</td>
        <td>${r.note || '-'}</td>
        <td>
          <div class="scout-ops">
            <button class="btn small" data-scout-act="guard" data-id="${r.id}">一键控守</button>
            <button class="btn small" data-scout-act="red" data-id="${r.id}">${inRed(r) ? '移出红' : '红名单'}</button>
            <button class="btn small" data-scout-act="white" data-id="${r.id}">${inWhite(r) ? '移出白' : '白名单'}</button>
            <button class="btn small" data-scout-act="edit" data-id="${r.id}">编辑</button>
            <button class="btn small danger" data-scout-act="del" data-id="${r.id}">删除</button>
          </div>
        </td>
      </tr>`;
}

function renderScoutRows(rows, emptyText) {
  const tb = $('#scoutTable tbody');
  tb.innerHTML = rows.length
    ? rows.map(scoutRowHtml).join('')
    : `<tr><td colspan="14" class="empty">${emptyText}</td></tr>`;
}

function findScoutRecord(id) {
  return (LIVE ? liveScoutRows : scoutingRecords).find(r => r.id === id);
}

/* 侦察底数每页行数随表格可视高度自适应：数据铺不满一页时不分页 */
const PAGER_RESERVE = 38;
function fitScoutPageSize() {
  const panel = $('#pageScout .panel');
  const table = $('#scoutTable');
  if (!panel || !table) return;
  const headH = panel.querySelector('.panel-head')?.offsetHeight || 0;
  const thH = table.querySelector('thead')?.offsetHeight || 32;
  const rowH = table.querySelector('tbody tr')?.offsetHeight || 33;
  const avail = panel.clientHeight - headH - PAGER_RESERVE - thH;
  if (avail <= 0 || rowH <= 0) return;
  const size = Math.max(5, Math.floor(avail / rowH));
  if (size === scoutPager.size) return;
  scoutPager.size = size;
  renderScoutTable();
}

function renderScoutTable() {
  if (LIVE) { loadLiveScoutPage(); return; }
  markRx('scout');   /* 侦察底数走分页查询接口，每次渲染对应一次查询请求 */
  const kw = ($('#scoutKeyword')?.value || '').trim().toLowerCase();
  const listFilter = $('#scoutList')?.value || '';

  const rows = scoutingRecords.filter(r => {
    if (listFilter === 'red' && !redSet.has(r.id)) return false;
    if (listFilter === 'white' && !whiteSet.has(r.id)) return false;
    if (listFilter === 'none' && (redSet.has(r.id) || whiteSet.has(r.id))) return false;
    if (!kw) return true;
    return [r.freq, r.bw, r.sym, r.carrier, r.spec, r.frame, r.status, r.note, r.rf, r.time]
      .join(' ').toLowerCase().includes(kw);
  });

  const size = scoutPager.size;
  const pages = Math.max(1, Math.ceil(rows.length / size));
  if (scoutPager.page > pages) scoutPager.page = pages;
  if (scoutPager.page < 1) scoutPager.page = 1;
  const start = (scoutPager.page - 1) * size;
  const pageRows = rows.slice(start, start + size);
  scoutPager.total = rows.length;

  renderScoutRows(pageRows, rows.length ? '本页暂无数据' : '暂无侦察底数记录');

  $('#scoutCount').textContent = `共 ${rows.length} 条 / 总 ${scoutingRecords.length} 条`;
}
renderScoutPage = renderScoutTable;

/* 一键控守：把记录配置到空闲通道 */
function guardRecord(rec) {
  const empty = channelData.find(c => c.freq == null);
  if (!empty) {

    pushLog('通道配置', 'WARN', `侦察底数记录 ${rec.id} 一键控守失败：无空闲通道`);
    return;
  }
  empty.freq = rec.freq;
  empty.rf = String(rec.rf);
  empty.sRate = (rec.sym || 10) * 1000;
  empty.bitRate = empty.sRate * ({BPSK:1, QPSK:2, '8PSK':3, '16APSK':4}[rec.carrier] || 2);
  empty.gain = 10;
  empty.embed = '是';
  empty.transec = '否';
  empty.ber = (Math.random() * 3 + 0.4).toFixed(1) + 'e-7';
  empty.fer = (Math.random() * 2 + 0.2).toFixed(1) + 'e-6';
  empty.frames = Math.floor(Math.random() * 90000 + 10000);
  empty.crc = (99 + Math.random()).toFixed(2) + '%';
  empty.offset = (Math.random() * 400 - 200).toFixed(0) + ' Hz';
  empty.ddc = true;
  empty.demod = false;
  empty.decode = false;
  syncChannelViews();

  pushLog('通道配置', 'INFO', `侦察底数记录 ${rec.id} 一键控守到通道 ${empty.ch}，频点 ${rec.freq} kHz`);
}

/* 在线模式：一键控守 / 红白名单 / 删除走后端接口 */
async function handleScoutActionLive(act, rec) {
  const id = rec.id;
  try {
    if (act === 'guard') {
      const data = await api.scout.guard(id);
      pushLog('通道配置', 'INFO', data?.message || `侦察底数记录 ${id} 一键控守成功`);
      await loadLiveChannels();
    } else if (act === 'red') {
      if (rec.listType === 'red') await api.scout.clearList(id);
      else await api.scout.markList(id, 'red');
      await Promise.all([loadLiveLists(), loadLiveScoutPage()]);
    } else if (act === 'white') {
      if (rec.listType === 'white') await api.scout.clearList(id);
      else await api.scout.markList(id, 'white');
      await Promise.all([loadLiveLists(), loadLiveScoutPage()]);
    } else if (act === 'edit') {
      openScoutModal(rec);
    } else if (act === 'del') {
      if (!await confirmBox(`确定删除侦察底数记录 #${id} 吗？`, '删除记录')) return;
      await api.scout.deleteRecord(id);
      pushLog('侦察底数', 'WARN', `删除侦察底数记录 #${id}`);
      await loadLiveScoutPage();
    }
  } catch (err) { apiFail('侦察底数', err); }
}

/* 侦察底数弹窗 */
const scoutMask = $('#scoutMask');let scoutEditId = null;

function fillScoutRfSelect(sel, val) {
  sel.innerHTML = Array.from({ length: 8 }, (_, i) =>
    `<option value="${i + 1}" ${i + 1 === val ? 'selected' : ''}>AD通道 ${i + 1}</option>`).join('');
}

function openScoutModal(rec) {
  scoutEditId = rec ? rec.id : null;
  $('#scoutModalTitle').textContent = rec ? `编辑侦察底数 #${rec.id}` : '新增侦察底数';

  writeFrequency('sFreq', rec ? rec.freq : '');
  writeFrequency('sBw', rec ? rec.bw : 200);
  $('#sSym').value     = rec ? rec.sym : 64;
  $('#sCarrier').value = rec ? rec.carrier : 'BPSK';
  $('#sSpec').value    = rec ? rec.spec : '';
  $('#sFrame').value   = rec ? rec.frame : '';
  $('#sSnr').value     = rec ? rec.snr : 10;
  $('#sLevel').value   = rec ? rec.level : -55;
  fillScoutRfSelect($('#sRf'), rec ? rec.rf : 1);
  $('#sStatus').value  = rec ? rec.status : '等待';
  $('#sNote').value    = rec ? (rec.note || '') : '';

  scoutMask.classList.add('show');
}
function closeScoutModal() { scoutMask.classList.remove('show'); }

$('#scoutClose').onclick = closeScoutModal;
$('#scoutCancel').onclick = closeScoutModal;
scoutMask.addEventListener('click', e => { if (e.target === scoutMask) closeScoutModal(); });

$('#scoutOk').onclick = async () => {
  const freqRaw = readFrequency('sFreq');
  if (freqRaw === '' || isNaN(+freqRaw)) {
    pushLog('侦察底数','WARN','请填写有效的中心频点');
    return;
  }
  const payload = {
    freq: +freqRaw,
    bw: +readFrequency('sBw') || 0,
    sym: +$('#sSym').value || 0,
    carrier: $('#sCarrier').value,
    spec: $('#sSpec').value.trim(),
    frame: $('#sFrame').value.trim(),
    snr: +$('#sSnr').value || 0,
    level: +$('#sLevel').value || 0,
    rf: +$('#sRf').value || 1,
    status: $('#sStatus').value,
    note: $('#sNote').value.trim()
  };

  if (LIVE) {
    try {
      if (scoutEditId != null) {
        await api.scout.updateRecord(scoutEditId, payload);
        pushLog('侦察底数', 'INFO', `编辑侦察底数记录 #${scoutEditId}`);
      } else {
        const created = await api.scout.createRecord(payload);
        pushLog('侦察底数', 'INFO', `新增侦察底数记录 #${created.id}，频点 ${payload.freq} kHz`);
      }
      closeScoutModal();
      scoutPager.page = 1;
      renderScoutTable();
    } catch (err) { apiFail('侦察底数', err); }
    return;
  }

  if (scoutEditId != null) {
    const rec = scoutingRecords.find(r => r.id === scoutEditId);
    if (rec) Object.assign(rec, payload);
    pushLog('侦察底数', 'INFO', `编辑侦察底数记录 #${scoutEditId}`);
  } else {
    scoutUid++;
    scoutingRecords.unshift(Object.assign({ id: scoutUid, time: nowFull() }, payload));
    pushLog('侦察底数', 'INFO', `新增侦察底数记录 #${scoutUid}，频点 ${payload.freq} kHz`);
  }
  closeScoutModal();
  scoutPager.page = 1;
  renderScoutTable();
};

$('#scoutTable').addEventListener('click', async e => {
  const btn = e.target.closest('[data-scout-act]');
  if (!btn) return;
  const id = +btn.dataset.id;
  const rec = findScoutRecord(id);
  if (!rec) return;
  const act = btn.dataset.scoutAct;

  if (LIVE) { await handleScoutActionLive(act, rec); return; }

  if (act === 'guard') {
    guardRecord(rec);
  } else if (act === 'red') {
    if (redSet.has(id)) removeFromRed(id); else addToRed(rec);
  } else if (act === 'white') {
    if (whiteSet.has(id)) removeFromWhite(id); else addToWhite(rec);
  } else if (act === 'edit') {
    openScoutModal(rec);
  } else if (act === 'del') {
    if (!await confirmBox(`确定删除侦察底数记录 #${id} 吗？`, '删除记录')) return;
    const idx = scoutingRecords.findIndex(r => r.id === id);
    if (idx >= 0) {
      scoutingRecords.splice(idx, 1);
      redSet.delete(id);
      whiteSet.delete(id);
      pushLog('侦察底数', 'WARN', `删除侦察底数记录 #${id}`);
      renderScoutTable();
      updateListBadge();
    }
  }
});

$('#addScoutBtn').onclick = () => openScoutModal(null);
const queryScout = () => { scoutPager.page = 1; renderScoutTable(); };
$('#scoutQueryBtn').onclick = queryScout;
$('#scoutResetBtn').onclick = () => {
  $('#scoutKeyword').value = '';
  $('#scoutList').value = '';
  queryScout();
};
$('#scoutKeyword').addEventListener('keydown', e => { if (e.key === 'Enter') queryScout(); });
$('#scoutList').addEventListener('change', queryScout);

/* ============================================================
 *  通道配置列表
 * ============================================================ */
let selectedChannel = 1;

function channelSignal(c) {
  const rfNum = c.rf === '-' ? null : +c.rf;
  const fallback = rfNum ? (sigByRf[rfNum] || [])[0] : null;
  const hasOwn = ['carrier', 'spec', 'frame', 'snr', 'level']
    .some(k => c[k] !== undefined && c[k] !== null && c[k] !== '');
  if (!fallback && !hasOwn) return null;
  const pick = k => (c[k] !== undefined && c[k] !== null && c[k] !== '')
    ? c[k] : (fallback ? fallback[k] : null);
  return {
    carrier: pick('carrier'), spec: pick('spec'), frame: pick('frame'),
    snr: pick('snr'), level: pick('level')
  };
}

function renderChannelConstellation() {
  const canvas = document.getElementById('channel-plot');
  if (!canvas) return;
  const placeholder = document.getElementById('channel-empty');
  const title = document.getElementById('channel-plot-title');
  const c = channelData[selectedChannel - 1];
  const noFreq = !c || c.freq == null;
  const sig = c ? channelSignal(c) : null;
  title.textContent = '通道 ' + (c ? c.ch : selectedChannel) + (sig ? ' · ' + sig.carrier : '');
  canvas.hidden = noFreq || !sig;
  placeholder.hidden = !canvas.hidden;
  placeholder.textContent = noFreq ? '空闲' : '暂无信号';
  if (!canvas.hidden) drawConstellation(canvas, sig.carrier, sig.snr);
}

function renderChannelTable() {
  const tb = $('#channelTable tbody');
  tb.innerHTML = channelData.map(c => {
    const noFreq = c.freq == null;
    const sig = channelSignal(c);
    const cell = v => (v === undefined || v === null || v === '') ? '-' : v;
    return `
    <tr data-ch="${c.ch}">
      <td>${c.ch}</td>
      <td>${c.type}</td>
      <td>${noFreq ? '-' : c.freq}</td>
      <td>${noFreq? '-' : c.sRate}</td>
      <td>${noFreq || !c.codeRate ? '-' : c.codeRate}</td>
      <td><span class="sec-tag${c.secState === '密' ? ' is-mi' : c.secState === '明' ? ' is-ming' : ''}">${c.secState}</span></td>
      <td><span class="sec-tag${c.demod ? ' is-ming' : ''}">${c.demod ? '锁定' : '失锁'}</span></td>
      <td><span class="sec-tag${c.decode ? ' is-ming' : ''}">${c.decode ? '锁定' : '失锁'}</span></td>
      <td>${sig ? cell(sig.carrier) : '-'}</td>
      <td>${sig ? cell(sig.spec) : '-'}</td>
      <td>${sig ? cell(sig.frame) : '-'}</td>
      <td>${sig ? cell(sig.snr) : '-'}</td>
      <td>${c.offset}</td>
      <td>${c.ber}</td>
      <td>${c.frames}</td>
      <td>${c.crc}</td>
      <td>${sig ? cell(sig.level) : '-'}</td>
      <td>${c.rf}</td>
      <td>${c.embed}</td>
      <td>${c.transec}</td>
    </tr>`;
  }).join('');

  tb.querySelectorAll('tr').forEach(tr => {
    if (Number(tr.dataset.ch) === selectedChannel) tr.classList.add('selected');
    tr.addEventListener('contextmenu', e => {
      e.preventDefault();
      const c = channelData[Number(tr.dataset.ch)-1];
      tb.querySelectorAll('tr').forEach(r => r.classList.remove('selected'));
      tr.classList.add('selected');
      selectedChannel = c.ch;
      renderChannelConstellation();
      showMenu(e.clientX, e.clientY, [
        {
          label: '通道配置',
          action: () => openChannelModal({
            ch: c.ch,
            rf: c.rf === '-' ? 1 : +c.rf,
            freq: c.freq,
            gain: c.gain,
            sRate: c.sRate
          })
        },
        { label: '星座图', action: () => showChannelConstellation(c) },
        { label: '关闭通道', action: () => closeChannel(c) }
      ]);
    });
  });
  renderChannelConstellation();
}

function showChannelConstellation(c) {
  selectedChannel = c.ch;
  $$('#channelTable tbody tr').forEach(r => r.classList.toggle('selected', Number(r.dataset.ch) === c.ch));
  renderChannelConstellation();
  const sig = channelSignal(c);
  if (sig) openConstellation(sig);
  else pushLog('通道配置', 'WARN', `通道 ${c.ch} 当前无信号，无法显示星座图`);
}

async function closeChannel(c) {
  if (c.freq == null) {
    pushLog('通道配置', 'WARN', `通道 ${c.ch} 已处于空闲状态`);
    return;
  }
  if (!await confirmBox(`确定关闭通道 ${c.ch}（频点 ${c.freq} kHz）吗？`, '关闭通道')) return;
  if (LIVE) {
    try {
      Object.assign(c, normChannel(await api.channel.closeChannel(c.ch)));
      syncChannelViews();
      return;
    } catch (err) { apiFail('通道配置', err); return; }
  }
  Object.assign(c, {
    freq: null, sRate: null, bitRate: null, gain: 0,
    ber: '-', fer: '-', frames: 0, crc: '-', offset: '-',
    rf: '-', embed: '否', transec: '否', reserved: '-',
    demod: false, decode: false, ddc: false
  });
  syncChannelViews();
  pushLog('通道配置', 'INFO', `通道 ${c.ch} 已关闭，释放相关资源`);
}

$('#channelTable').addEventListener('click', e => {
  const tr = e.target.closest('tr[data-ch]');
  if (!tr) return;
  selectedChannel = Number(tr.dataset.ch);
  $$('#channelTable tbody tr').forEach(r => r.classList.toggle('selected', r === tr));
  renderChannelConstellation();
});

/* ============================================================
 *  通道参数弹窗
 * ============================================================ */
const modalMask = $('#modalMask');

/* 控守通道号在弹框中固定不可切换，AD通道号/中心频点/符号速率可编辑；切换通道时按所选通道回显 */
function fillChannelFields(ch) {
  const c = channelData[ch - 1] || {};
  $('#mRf').value        = String(c.rf && c.rf !== '-' ? c.rf : 1);
  writeFrequency('mFreq', c.freq ?? '');
  $('#mSymRate').value   = c.sRate ?? '';
}
$('#mChannel').addEventListener('change', () => fillChannelFields(+$('#mChannel').value));

function openChannelModal(opts) {
  const sel = $('#mChannel');
  sel.innerHTML = channelData.map(c =>
    `<option value="${c.ch}">控守通道 ${c.ch}${c.freq != null ? '（已配置 ' + c.freq + ' kHz）' : ''}</option>`).join('');
  sel.value = String(opts.ch ?? 0);

  const rsel = $('#mRf');
  rsel.innerHTML = Array.from({ length: 8 }, (_, i) =>
    `<option value="${i + 1}">AD通道 ${i + 1}</option>`).join('');
  rsel.value = String(opts.rf ?? 1);

  writeFrequency('mFreq', opts.freq ?? '');
  $('#mSymRate').value   = opts.sRate ?? '';
  modalMask.classList.add('show');
}

/* 弹框内的通道频段配置（含侦察模式） */
/* 通道频段配置弹窗（含侦察模式） */
const BAND_UNITS = ['Hz', 'kHz', 'MHz'];
const bandUnitOpts = u => BAND_UNITS.map(x => `<option ${x === u ? 'selected' : ''}>${x}</option>`).join('');

function renderBandModal(list = bandConfig) {
  const wrap = $('#bandRows');
  if (!wrap) return;
  const modeSel = $('#bandModeAll');
  if (modeSel) modeSel.value = list[0]?.mode || '单次';
  wrap.innerHTML = list.map(b => {
    const su = b.startUnit || 'kHz';
    const eu = b.endUnit || 'kHz';
    const dis = b.enabled ? '' : 'disabled';
    return `<tr data-band="${b.id}">
      <td><label><input type="checkbox" data-band-enabled ${b.enabled ? 'checked' : ''}> 通道 ${b.id}</label></td>
      <td><input type="number" step="any" data-band-start value="${convert(b.start, 'MHz', su)}" ${dis}>
        <select data-band-unit="start" data-prev-unit="${su}" ${dis}>${bandUnitOpts(su)}</select></td>
      <td><input type="number" step="any" data-band-end value="${convert(b.end, 'MHz', eu)}" ${dis}>
        <select data-band-unit="end" data-prev-unit="${eu}" ${dis}>${bandUnitOpts(eu)}</select></td>
    </tr>`;
  }).join('');
  syncBandAll();
  const err = $('#bandError');
  if (err) err.textContent = '';
}

/* 表头全选框：全选 / 半选状态跟随行内勾选 */
let bandBulk = false;
function syncBandAll() {
  const all = $('#bandAll');
  const boxes = $$('#bandRows [data-band-enabled]');
  if (!all) return;
  const on = boxes.filter(b => b.checked).length;
  all.checked = boxes.length > 0 && on === boxes.length;
  all.indeterminate = on > 0 && on < boxes.length;
}

$('#bandAll').addEventListener('change', e => {
  bandBulk = true;
  $$('#bandRows [data-band-enabled]').forEach(cb => {
    cb.checked = e.target.checked;
    cb.dispatchEvent(new Event('change', { bubbles: true }));
  });
  bandBulk = false;
  syncBandAll();
});

$('#bandRows').addEventListener('change', e => {
  const tr = e.target.closest('tr');
  if (!tr) return;
  if (e.target.matches('[data-band-enabled]')) {
    tr.querySelectorAll('[data-band-start],[data-band-end],[data-band-unit]')
      .forEach(el => { el.disabled = !e.target.checked; });
    if (!bandBulk) syncBandAll();
  } else if (e.target.matches('[data-band-unit]')) {
    const key = e.target.dataset.bandUnit;
    const input = tr.querySelector(`[data-band-${key}]`);
    const prev = e.target.dataset.prevUnit || 'kHz';
    input.value = convert(+input.value, prev, e.target.value);
    e.target.dataset.prevUnit = e.target.value;
  }
});

const bandMask = $('#bandMask');
function openBandModal() { renderBandModal(); bandMask.classList.add('show'); }
function closeBandModal() { bandMask.classList.remove('show'); }
$('#bandCfgBtn').onclick = openBandModal;
$('#bandClose').onclick = closeBandModal;
$('#bandReset').onclick = () => renderBandModal(defaultBands());
bandMask.addEventListener('click', e => { if (e.target === bandMask) closeBandModal(); });

function saveBands() {
  const rows = $$('#bandRows tr');
  if (!rows.length) return true;
  const mode = $('#bandModeAll').value;
  const next = rows.map(tr => {
    const su = tr.querySelector('[data-band-unit="start"]').value;
    const eu = tr.querySelector('[data-band-unit="end"]').value;
    return {
      id: +tr.dataset.band,
      enabled: tr.querySelector('[data-band-enabled]').checked,
      start: convert(+tr.querySelector('[data-band-start]').value || 0, su, 'MHz'),
      end: convert(+tr.querySelector('[data-band-end]').value || 0, eu, 'MHz'),
      mode,
      startUnit: su,
      endUnit: eu
    };
  });
  const bad = next.find(b => b.enabled && (!(b.start >= 0) || !(b.end > b.start)));
  if (bad) {
    $('#bandError').textContent = `通道 ${bad.id} 频段无效：开始频点须小于结束频点`;
    pushLog('频段配置', 'WARN', `保存失败：通道 ${bad.id} 频段无效`);
    return false;
  }
  bandConfig.splice(0, bandConfig.length, ...next);
  if (LIVE) { saveBandsLive(next); return true; }
  logBandSave(bandConfig.filter(b => b.enabled).length);
  return true;
}

/* 在线模式：保存并下发通道频段配置到后端 */
async function saveBandsLive(next) {
  try {
    const result = await api.recon.saveBands(next);
    if (Array.isArray(result?.bands) && result.bands.length) {
      bandConfig.splice(0, bandConfig.length, ...result.bands.map(b => ({
        id: b.id, enabled: b.enabled !== false, start: b.start, end: b.end,
        mode: b.mode || '单次', startUnit: b.startUnit || 'kHz', endUnit: b.endUnit || 'kHz'
      })));
    }
    pushLog('频谱配置', 'INFO', result?.log || `频段配置已保存，启用 ${next.filter(b => b.enabled).length} 个通道`);
    if (result?.command) {
      markCommand(result.command.state || 'ok', result.command.message || '通道频段配置下发成功');
      const node = $('#bandCmdState');
      if (node) node.textContent = `最近下发 ${links.command.last} · ${links.command.message}`;
    }
  } catch (err) {
    apiFail('频谱配置', err);
    const node = $('#bandError');
    if (node) node.textContent = err?.message || '频段配置保存失败';
  }
}

$('#bandSave').onclick = () => { if (saveBands()) closeBandModal(); };

function closeChannelModal() { modalMask.classList.remove('show'); }

$('#modalClose').onclick  = closeChannelModal;
$('#modalCancel').onclick = closeChannelModal;
modalMask.addEventListener('click', e => { if (e.target === modalMask) closeChannelModal(); });

$('#modalOk').onclick = async () => {
  const ch = +$('#mChannel').value;
  const rf = +$('#mRf').value;
  const freqRaw = readFrequency('mFreq');
  const freq = freqRaw === '' ? null : +freqRaw;
  const sRateRaw = $('#mSymRate').value;
  const sRate = sRateRaw === '' ? null : +sRateRaw;

  const c = channelData[ch-1];
  if (freq == null && c.freq != null && !await confirmBox(`清空通道 ${ch} 的频点将释放该通道，确定继续吗？`, '清空频点')) return;

  if (LIVE) {
    try {
      /* 增益项已从弹窗移除：保存时回传当前通道已有增益，避免旧版后端把缺省 gain 重置为 0 */
      Object.assign(c, normChannel(await api.channel.updateChannel(ch, {rf, freq, gain: c.gain ?? 0, sRate})));
      syncChannelViews();
      closeChannelModal();
      return;
    } catch (err) { apiFail('通道配置', err); return; }
  }

  c.freq    = freq;
  c.rf      = String(rf);
  c.sRate   = sRate;
  if (freq != null) {
    const sig = channelSignal(c);
    const bits = {BPSK:1, QPSK:2, '8PSK':3, '16APSK':4}[sig?.carrier] || 2;
    c.bitRate = sRate == null ? null : sRate * bits;
    c.ber    = (Math.random() * 3 + 0.4).toFixed(1) + 'e-7';
    c.fer    = (Math.random() * 2 + 0.2).toFixed(1) + 'e-6';
    c.frames = Math.floor(Math.random() * 90000 + 10000);
    c.crc    = (99 + Math.random()).toFixed(2) + '%';
    c.offset = (Math.random() * 400 - 200).toFixed(0) + ' Hz';
  } else {
    c.ber = '-'; c.fer = '-'; c.frames = 0; c.crc = '-'; c.offset = '-'; c.rf = '-';
    c.bitRate = null;
    c.demod = false; c.decode = false; c.ddc = false;
  }
  syncChannelViews();
  closeChannelModal();
  pushLog('通道配置', 'INFO', `通道 ${ch} 参数已更新：频点 ${freq == null ? '空' : freq + ' kHz'}`);
};

/* ============================================================
 *  通道采集配置弹窗
 * ============================================================ */
const collectMask = $('#collectMask');
let collectCh = 0;

function openCollectModal(ch) {
  collectCh = ch;
  const c = channelData[ch-1];
  $('#cChannel').value = `通道 ${ch}` + (c.freq != null ? `（中心频点 ${c.freq} kHz）` : '（未配置频点）');
  $('#cDemod').checked  = !!c.demod;
  $('#cDecode').checked = !!c.decode;
  $('#cDdc').checked    = !!c.ddc;
  $('#cPath').value     = c.path || '';
  $('#cFilename').value = c.filename || '';
  $('#cStoreSize').checked = c.storeMode !== 'time';
  $('#cStoreTime').checked = c.storeMode === 'time';
  $('#cSizeGB').value   = c.sizeGB || 10;
  $('#cTimeMin').value  = c.timeMin || 30;
  $('#cSizeGB').disabled  = c.storeMode === 'time';
  $('#cTimeMin').disabled = c.storeMode !== 'time';
  collectMask.classList.add('show');
}
function closeCollectModal() { collectMask.classList.remove('show'); }

$('#cStoreSize').onchange = () => { $('#cSizeGB').disabled = false; $('#cTimeMin').disabled = true; };
$('#cStoreTime').onchange = () => { $('#cSizeGB').disabled = true; $('#cTimeMin').disabled = false; };

function saveCollectCfg() {
  const c = channelData[collectCh-1];
  c.demod     = $('#cDemod').checked;
  c.decode    = $('#cDecode').checked;
  c.ddc       = $('#cDdc').checked;
  c.path      = $('#cPath').value;
  c.filename  = $('#cFilename').value;
  c.storeMode = $('#cStoreTime').checked ? 'time' : 'size';
  c.sizeGB    = +$('#cSizeGB').value || 10;
  c.timeMin   = +$('#cTimeMin').value || 30;
}

$('#collectClose').onclick  = closeCollectModal;
$('#collectCancel').onclick = closeCollectModal;
collectMask.addEventListener('click', e => { if (e.target === collectMask) closeCollectModal(); });

$('#collectKeep').onclick = () => {
  saveCollectCfg();
  syncChannelViews();
  closeCollectModal();
  pushLog('采集', 'INFO', `通道 ${collectCh} 采集配置已保存（未启动采集）`);
  pushAcqLog(collectCh, '保存采集配置', '成功');
};

$('#collectStart').onclick = () => {
  saveCollectCfg();
  syncChannelViews();
  closeCollectModal();
  const c = channelData[collectCh-1];
  const parts = [];
  if (c.demod) parts.push('解调采集');
  if (c.decode) parts.push('译码采集');
  if (c.ddc) parts.push('DDC采集');
  pushLog('采集', 'INFO', `通道 ${collectCh} 启动采集${parts.length ? '（' + parts.join('、') + '）' : ''}`);
  pushAcqLog(collectCh, '启动采集' + (parts.length ? '：' + parts.join('、') : ''), '成功');
};

/* ============================================================
 *  星座图弹窗
 * ============================================================ */
const constMask = $('#constMask');

function idealPoints(carrier) {
  switch (carrier) {
    case 'BPSK': return [[-1, 0], [1, 0]];
    case 'QPSK': return [[1, 1], [1, -1], [-1, 1], [-1, -1]].map(([x, y]) => [x / Math.SQRT2, y / Math.SQRT2]);
    case '8PSK': return Array.from({ length: 8 }, (_, i) => {
      const a = Math.PI * 2 * i / 8 + Math.PI / 8;
      return [Math.cos(a), Math.sin(a)];
    });
    case '16QAM': {
      const p = [];
      for (let i = 0; i < 4; i++) for (let j = 0; j < 4; j++) p.push([(i - 1.5) / 1.6, (j - 1.5) / 1.6]);
      return p;
    }
    default: return [[-1, 0], [1, 0]];
  }
}
function gauss() {
  let u = 0, v = 0;
  while (!u) u = Math.random();
  while (!v) v = Math.random();
  return Math.sqrt(-2 * Math.log(u)) * Math.cos(2 * Math.PI * v);
}

function drawConstellation(canvas, carrier, snr) {
  const dpr = window.devicePixelRatio || 1;
  const S = 380;
  canvas.width = S * dpr; canvas.height = S * dpr;
  canvas.style.width = S + 'px'; canvas.style.height = S + 'px';
  const ctx = canvas.getContext('2d');
  ctx.setTransform(dpr, 0, 0, dpr, 0, 0);

  ctx.fillStyle = '#0a1120';
  ctx.fillRect(0, 0, S, S);

  const cx = S / 2, cy = S / 2, R = S / 2 - 34;
  const mapX = v => cx + v / 1.7 * R;
  const mapY = v => cy - v / 1.7 * R;

  ctx.strokeStyle = '#16233c';
  ctx.lineWidth = 1;
  for (let v = -1.5; v <= 1.5; v += 0.5) {
    ctx.beginPath(); ctx.moveTo(mapX(v), 20); ctx.lineTo(mapX(v), S - 20); ctx.stroke();
    ctx.beginPath(); ctx.moveTo(20, mapY(v)); ctx.lineTo(S - 20, mapY(v)); ctx.stroke();
  }
  ctx.strokeStyle = '#2b3c5e';
  ctx.beginPath(); ctx.moveTo(20, cy); ctx.lineTo(S - 20, cy); ctx.stroke();
  ctx.beginPath(); ctx.moveTo(cx, 20); ctx.lineTo(cx, S - 20); ctx.stroke();

  const pts = idealPoints(carrier);
  const sigma = clamp(0.18 - (snr - 7) * 0.013, 0.03, 0.2);
  ctx.fillStyle = 'rgba(37,194,255,.72)';
  pts.forEach(([x, y]) => {
    for (let k = 0; k < 90; k++) {
      const sx = x + gauss() * sigma;
      const sy = y + gauss() * sigma;
      ctx.beginPath();
      ctx.arc(mapX(sx), mapY(sy), 1.5, 0, Math.PI * 2);
      ctx.fill();
    }
  });

  ctx.fillStyle = 'rgba(255,176,32,.9)';
  pts.forEach(([x, y]) => {
    ctx.beginPath();
    ctx.arc(mapX(x), mapY(y), 3, 0, Math.PI * 2);
    ctx.fill();
  });

  ctx.fillStyle = '#5f7194';
  ctx.font = '11px Consolas,Menlo,monospace';
  ctx.textAlign = 'center';
  ctx.textBaseline = 'top';
  ctx.fillText('I', S - 22, cy + 8);
  ctx.textAlign = 'left';
  ctx.fillText('Q', cx + 8, 12);
}

function openConstellation(sig) {
  $('#constTitle').textContent = `星座图 · 信号 #${sig.id}`;
  $('#constInfo').innerHTML = `
    <div>AD通道号：<b>${sig.rf}</b></div>
    <div>中心频点：<b>${sig.freq} kHz</b></div>
    <div>载波类型：<b>${sig.carrier}</b></div>
    <div>符号速率：<b>${sig.sym} kbps</b></div>
    <div>信噪比：<b>${sig.snr} dB</b></div>
    <div>电平：<b>${sig.level} dBm</b></div>`;
  drawConstellation($('#constCanvas'), sig.carrier, sig.snr);
  constMask.classList.add('show');
}
function closeConstellation() { constMask.classList.remove('show'); }
$('#constClose').onclick = closeConstellation;
constMask.addEventListener('click', e => { if (e.target === constMask) closeConstellation(); });

/* ============================================================
 *  统一日志
 * ============================================================ */
const LOGS = systemLogs
LOGS.push(...[
  { time:'2024-01-01 08:00:01', level:'INFO',  type:'软件状态', content:'系统上电自检完成，主控软件启动成功' },
  { time:'2024-01-01 08:00:06', level:'INFO',  type:'硬件状态', content:'AD卡初始化完成，采样时钟锁定' },
  { time:'2024-01-01 08:00:12', level:'INFO',  type:'采集',     content:'射频采集通道 1 启动 DDC 采集' },
  { time:'2024-01-01 08:00:15', level:'INFO',  type:'采集',     content:'射频采集通道 2 启动 DDC 采集' },
  { time:'2024-01-01 08:01:03', level:'WARN',  type:'硬件状态', content:'硬件 3 散热单元风扇转速由 3800 RPM 降至 3200 RPM' },
  { time:'2024-01-01 08:02:20', level:'INFO',  type:'频谱配置', content:'频谱中心频点设置为 600 MHz，带宽 1200 MHz' },
  { time:'2024-01-01 08:03:11', level:'INFO',  type:'通道配置', content:'通道 0 配置成功：中心频点 120500 kHz，增益 12 dB' },
  { time:'2024-01-01 08:03:45', level:'INFO',  type:'通道配置', content:'通道 2 配置成功：中心频点 380750 kHz，增益 10 dB' },
  { time:'2024-01-01 08:04:52', level:'INFO',  type:'采集',     content:'射频采集通道 1 数据输出至存储介质' },
  { time:'2024-01-01 08:05:10', level:'ERROR', type:'存储',     content:'存储介质剩余空间不足 10%，停止写入' },
  { time:'2024-01-01 08:06:00', level:'INFO',  type:'存储',     content:'存储介质清理完成，恢复写入' },
  { time:'2024-01-01 08:07:32', level:'WARN',  type:'通道配置', content:'通道 2 误码率超过告警门限（2.0e-7）' },
  { time:'2024-01-01 08:08:11', level:'INFO',  type:'软件状态', content:'工作模式切换为「中」模式' },
  { time:'2024-01-01 08:09:40', level:'INFO',  type:'软件状态', content:'软件 2 周期自检通过，运行正常' },
  { time:'2024-01-01 08:10:22', level:'INFO',  type:'采集',     content:'射频采集通道 3 启动 AD 采集' },
  { time:'2024-01-01 08:11:05', level:'ERROR', type:'采集',     content:'射频采集通道 4 采样率设置异常，已回退默认值' },
  { time:'2024-01-01 08:12:30', level:'WARN',  type:'硬件状态', content:'硬件 2 射频前端增益由 20 dB 调整为 18 dB' },
  { time:'2024-01-01 08:13:18', level:'INFO',  type:'频谱配置', content:'频谱数据来源切换为 通道3' },
  { time:'2024-01-01 08:14:02', level:'INFO',  type:'通道配置', content:'通道 5 参数清空，释放信道资源' },
  { time:'2024-01-01 08:15:44', level:'INFO',  type:'软件状态', content:'软件 3 运行时长达到 24 小时' }
].reverse())
// Capture completed UI gestures. Business handlers that log a result take precedence.
for(const kind of ['click','change','contextmenu','submit']){
 document.addEventListener(kind,event=>{
   const el=event.target.closest('button,select,input,textarea,.modal-close,.ctx-item,canvas,[role=button]')
   if(!el || (kind==='click' && el.matches('input,select,textarea')))return
   const before=LOGS[0]
   const label=el.getAttribute('aria-label')||el.title||el.labels?.[0]?.textContent.trim()||el.closest('.form-row,.acq-field')?.querySelector('label')?.textContent||el.textContent.trim()||el.id||el.dataset.k||'频谱图'
   const value=kind==='change'?(el.type==='checkbox'?(el.checked?'开启':'关闭'):el.value):''
   const page=PAGE_LABELS[activePage.value]||'工作台'
   setTimeout(()=>{if(LOGS[0]===before)pushLog(page,'INFO',label+(value?' · '+value:''))},0)
 },true)
}
operationLog = pushLog
logBandSave = count => {
  pushLog("频谱配置","INFO", `频段配置已保存，启用 ${count} 个通道`);
  dispatchCommand(`通道频段配置 ${count} 路`);
};

/* api=true 表示该条日志由接口调用产生，通道控守的实时日志只展示这类结果 */
function pushLog(type, level, content, api = true) {
  /* 后端不可用时不产生/展示本地日志，保持页面数据全部来自后端 */
  if (conn.phase === 'offline') return;
  LOGS.unshift({ time: nowFull(), level, type, content, api });
  if (LOGS.length > 300) LOGS.pop();
  markRx('audit');          /* 每次接口调用经 WebSocket 记录一条 */
  if (LIVE) scheduleAuditRender(); else renderAuditLogs();
}

/* ============================================================
 *  状态监视 —— 硬件
 * ============================================================ */
const HW_GROUPS = [
  {
    key: 'server',
    title: '服务器硬件',
    note: '主控服务器 · 内存 / 温度 / 电源 / 散热 / 千兆电口 4 路 / 万兆光口 2 路 / 100G 光口 2 路',
    items: [
      { name:'电源模块',   icon:'⬢', status:'正常', sub:'双路冗余供电',                 metric:{ label:'电压', value:'12.05 V' } },
      { name:'散热单元',   icon:'✦', status:'告警', sub:'风扇转速偏高',                 metric:{ label:'转速', value:'3200 RPM' } },
      { name:'内存',       icon:'▤', status:'正常', sub:'服务器 DDR4 · 12.4 / 20 GB',   metric:{ label:'占用', value:'62%' }, bar:62 },
      { name:'温度',       icon:'◉', status:'正常', sub:'服务器主板温感',               metric:{ label:'温度', value:'46 ℃' }, bar:46 },
      { name:'千兆电口',   icon:'⬓', status:'正常', sub:'GE0/1 ~ GE0/4 · 链路 UP',      metric:{ label:'速率', value:'1000 Mbps' } },
      { name:'万兆光口',   icon:'◎', status:'正常', sub:'10GE1 ~ 10GE2 · 光模块正常',   metric:{ label:'速率', value:'10 Gbps' } },
      { name:'100G 光口',  icon:'◎', status:'正常', sub:'100GE1 ~ 100GE2 · 光模块正常', metric:{ label:'速率', value:'100 Gbps' } }
    ]
  },
  {
    key: 'board',
    title: '信号处理设备',
    note: '信号处理设备 · CPU / 内存 / 磁盘 / AD 采集卡 / 射频前端 / 密码模块 / 网口 2 路',
    items: [
      { name:'CPU',      icon:'⬡', status:'正常', sub:'信号处理设备 · 8 核 2.2 GHz', metric:{ label:'占用', value:'34%' }, bar:34 },
      { name:'内存',     icon:'▤', status:'正常', sub:'DDR4 · 3.2 / 8 GB',           metric:{ label:'占用', value:'40%' }, bar:40 },
      { name:'磁盘',     icon:'▥', status:'正常', sub:'SSD · 128 / 480 GB',          metric:{ label:'占用', value:'27%' }, bar:27 },
      { name:'AD卡',     icon:'▣', status:'正常', sub:'采样时钟锁定',                metric:{ label:'采样率', value:'1.2 GSPS' } },
      { name:'射频前端', icon:'◈', status:'正常', sub:'射频通道 1~8',                metric:{ label:'增益', value:'+18 dB' } },
      { name:'ZUC芯片',  icon:'◈', status:'正常', sub:'密码算法协处理',              metric:{ label:'负载', value:'38%' }, bar:38 },
      { name:'网口1',    icon:'⬓', status:'正常', sub:'ETH1 · 链路 UP',              metric:{ label:'速率', value:'1000 Mbps' } },
      { name:'网口2',    icon:'⬓', status:'正常', sub:'ETH2 · 链路 UP',              metric:{ label:'速率', value:'1000 Mbps' } }
    ]
  }
];
/* 硬件条目汇总（在线模式下分组内容会被接口数据替换，需按需展开） */
const allHw = () => HW_GROUPS.flatMap(g => g.items);

function statusBadgeCls(st) {
  if (st === '正常' || st === '运行中') return 'ok';
  if (st === '告警' || st === '异常' || st === '重启中') return 'warn';
  if (st === '故障') return 'err';
  if (st === '已停止') return 'gray';
  return 'info';
}

function hwCard(h) {
  const cls = h.status === '告警' ? 'warn'
    : h.status === '故障' ? 'err'
    : h.status === '已断电' ? 'off' : '';
  return `
    <div class="hw-card ${cls}">
      <div class="hw-icon">${h.icon}</div>
      <div class="hw-main">
        <div class="hw-row">
          <span class="hw-name">${h.name}</span>
          <span class="status-badge ${statusBadgeCls(h.status)}">${h.status}</span>
        </div>
        <div class="hw-sub">${h.sub} · ${h.metric.label} ${h.metric.value}</div>
        ${h.bar != null ? `<div class="bar"><i style="width:${h.bar}%"></i></div>` : ''}
      </div>
    </div>`;
}

/* 列数优先取能整除卡片数的值，避免最后一行出现孤卡 */
function hwCols(n) {
  for (const c of [4, 3, 2]) if (n % c === 0) return c;
  return 4;
}

function renderHw() {
  $('#hwGrid').innerHTML = HW_GROUPS.map(g => `
    <div class="hw-group" data-hw-group="${g.key}">
      <div class="hw-group-head">
        <span class="hw-group-title">${g.title}</span>
        <div class="hw-acts">
          <button class="btn small hw-power danger" data-hw-off="${g.key}">断电</button>
          <button class="btn small hw-power" data-hw-restart="${g.key}">重启</button>
        </div>
      </div>
      <div class="hw-grid" style="--hw-cols:${hwCols(g.items.length)}">${g.items.map(hwCard).join('')}</div>
    </div>`).join('');
}

/* 设备级断电 / 重启：独立两个操作，均需二次确认 */
$('#hwGrid').addEventListener('click', async e => {
  const offBtn = e.target.closest('[data-hw-off]');
  const restartBtn = e.target.closest('[data-hw-restart]');
  const btn = offBtn || restartBtn;
  if (!btn) return;
  const g = HW_GROUPS.find(x => x.key === (offBtn ? offBtn.dataset.hwOff : btn.dataset.hwRestart));
  if (!g) return;

  if (offBtn) {
    const ok = await confirmBox(`确认对「${g.title}」执行断电？断电后设备停止工作。`, '断电操作');
    if (!ok) return;
    if (LIVE) {
      try {
        HW_GROUPS.splice(0, HW_GROUPS.length, ...(await api.ops.powerOff(g.key) || []));
        renderHw();
        await loadLiveStateLogs();
      } catch (err) { apiFail('硬件状态', err); }
      return;
    }
    g.items.forEach(h => { h.status = '已断电' });
    renderHw();
    pushStateLog(g.title, '硬件', '断电操作', '正常');
    pushLog('硬件状态', 'WARN', `${g.title} 已断电，设备停止工作`);
    return;
  }

  const ok = await confirmBox(`确认对「${g.title}」执行重启？设备业务会短暂中断。`, '重启操作');
  if (!ok) return;
  g.items.forEach(h => { h.status = '重启中' });
  renderHw();
  if (LIVE) {
    try {
      HW_GROUPS.splice(0, HW_GROUPS.length, ...(await api.ops.restartHardware(g.key) || []));
      renderHw();
      await loadLiveStateLogs();
    } catch (err) {
      g.items.forEach(h => { h.status = '正常' });
      renderHw();
      apiFail('硬件状态', err);
    }
    return;
  }
  pushStateLog(g.title, '硬件', '重启操作', '正常');
  pushLog('硬件状态', 'WARN', `${g.title} 执行重启，业务短暂中断`);
  setTimeout(() => {
    g.items.forEach(h => { h.status = '正常' });
    renderHw();
    pushLog('硬件状态', 'INFO', `${g.title} 重启完成，设备运行正常`);
  }, 1600);
});

/* 硬件仅做状态监视，不提供操作入口 */

/* ============================================================
 *  状态监视 —— 软件
 * ============================================================ */
const SW = [
  { name:'软件1 · 信号检测', status:'运行中', start:'2024-01-01 08:00:01', sec: 12 * 86400 + 4 * 3600 + 23 * 60 + 11, cpu:'12%', mem:'340 MB' },
  { name:'软件2 · 解调译码', status:'运行中', start:'2024-01-01 08:00:08', sec: 12 * 86400 + 4 * 3600 + 15 * 60 + 4,  cpu:'26%', mem:'612 MB' },
  { name:'软件3 · 采集存储', status:'运行中', start:'2024-01-01 08:00:20', sec: 12 * 86400 + 4 * 3600 + 3 * 60 + 51,  cpu:'18%', mem:'455 MB' },
  { name:'软件4 · 信息解析', status:'运行中', start:'2024-01-01 08:01:02', sec: 12 * 86400 + 4 * 3600 + 22 * 60 + 10, cpu:'9%',  mem:'268 MB' }
];

function formatDuration(sec) {
  const d = Math.floor(sec / 86400);
  const h = Math.floor(sec % 86400 / 3600);
  const m = Math.floor(sec % 3600 / 60);
  const s = sec % 60;
  return `${d}天 ${pad2(h)}:${pad2(m)}:${pad2(s)}`;
}

function renderSw() {
  $('#swTable tbody').innerHTML = SW.map((s, i) => `
    <tr>
      <td>${s.name}</td>
      <td><span class="status-badge ${statusBadgeCls(s.status)}">${s.status}</span></td>
      <td class="mono">${s.start}</td>
      <td class="mono" data-uptime="${i}">${formatDuration(s.sec)}</td>
      <td class="mono">${s.cpu}</td>
      <td class="mono">${s.mem}</td>
      <td>
        <div class="sw-ops">
          <button class="btn" data-sw-act="start" data-sw-idx="${i}" ${s.status !== '已停止' ? 'disabled' : ''}>启动</button>
          <button class="btn" data-sw-act="restart" data-sw-idx="${i}" ${s.status !== '运行中' ? 'disabled' : ''}>重启</button>
          <button class="btn" data-sw-act="stop" data-sw-idx="${i}" ${s.status === '已停止' ? 'disabled' : ''}>终止</button>
        </div>
      </td>
    </tr>`).join('');
}

$('#swTable').addEventListener('click', async e => {
  const btn = e.target.closest('[data-sw-act]');
  if (!btn) return;
  const idx = +btn.dataset.swIdx;
  const s = SW[idx];
  if (!s) return;
  const act = btn.dataset.swAct;
  const name = s.name.split(' ')[0];

  if (LIVE) {
    try {
      const id = s.id ?? idx + 1;
      const view = act === 'start' ? await api.ops.startSoftware(id)
        : act === 'stop' ? await api.ops.stopSoftware(id)
        : await api.ops.restartSoftware(id);
      Object.assign(s, {
        id: view.id, name: view.name, status: view.status, start: view.startTime || '—',
        sec: view.durationSeconds ?? 0, cpu: view.cpu || '-', mem: view.mem || '-'
      });
      renderSw();
      await loadLiveStateLogs();
    } catch (err) { apiFail('软件状态', err); }
    return;
  }

  if (act === 'start') {
    if (s.status !== '已停止') return;
    s.status = '运行中';
    s.start = nowFull();
    s.sec = 0;
    renderSw();
    pushStateLog(name, '软件', '启动操作', '正常');
    pushLog('软件状态', 'INFO', `${s.name} 启动完成，运行中`);
  } else if (act === 'stop') {
    if (s.status === '已停止') return;
    s.status = '已停止';
    renderSw();
    pushStateLog(name, '软件', '终止操作', '正常');
    pushLog('软件状态', 'WARN', `${s.name} 已终止运行`);
  } else if (act === 'restart') {
    if (s.status === '已停止') return;
    s.status = '重启中';
    renderSw();
    pushStateLog(name, '软件', '重启操作', '正常');
    pushLog('软件状态', 'WARN', `${s.name} 执行重启操作`);
    setTimeout(() => {
      s.start = nowFull();
      s.sec = 0;
      s.status = '运行中';
      renderSw();
      pushLog('软件状态', 'INFO', `${s.name} 重启完成，运行时长已重置`);
    }, 1200);
  }
});

setInterval(() => {
  /* 在线模式与后端断开时冻结运行时长，避免本地定时器制造"软件仍在运行"的假象；
     ?live=0 离线演示模式（phase=demo）不受影响，照常走秒。 */
  const freeze = LIVE && conn.phase === 'offline';
  SW.forEach((s, i) => {
    if (s.status === '运行中' && !freeze) s.sec++;
    const el = document.querySelector(`[data-uptime="${i}"]`);
    if (el) el.textContent = formatDuration(s.sec);
  });
}, 1000);

/* 统一自检：一次性检测全部硬件与软件 */
$('#selfCheckBtn').addEventListener('click', () => {
  const btn = $('#selfCheckBtn');
  const out = $('#selfCheckResult');
  btn.disabled = true;
  btn.textContent = '自检中…';
  out.className = 'selfcheck-result';
  out.textContent = '正在执行统一自检…';

  if (LIVE) {
    (async () => {
      try {
        const result = await api.ops.selfCheck();
        await Promise.all([loadLiveHardware(), loadLiveSoftware(), loadLiveStateLogs()]);
        out.className = 'selfcheck-result ' + (result.ok ? 'ok' : 'warn');
        out.textContent = result.message;
        pushLog('系统自检', result.ok ? 'INFO' : 'WARN', result.message);
      } catch (err) {
        out.className = 'selfcheck-result warn';
        out.textContent = '统一自检失败：' + (err?.message || '后端接口不可用');
        apiFail('系统自检', err);
      } finally {
        btn.disabled = false;
        btn.textContent = '统一自检';
      }
    })();
    return;
  }

  setTimeout(() => {
    let hwOk = 0;
    allHw().forEach(h => {
      h.status = Math.random() > 0.12 ? '正常' : '告警';
      if (h.status === '正常') hwOk++;
    });
    const running = SW.filter(s => s.status !== '已停止');
    const hwTotal = allHw().length;
    let swOk = 0;
    running.forEach(s => {
      s.status = Math.random() > 0.08 ? '运行中' : '异常';
      if (s.status === '运行中') swOk++;
    });
    renderHw();
    renderSw();
    const ok = hwOk === hwTotal && swOk === running.length;
    out.className = 'selfcheck-result ' + (ok ? 'ok' : 'warn');
    out.textContent = `${nowFull()} 统一自检完成：硬件 ${hwOk}/${hwTotal} 正常，软件 ${swOk}/${running.length} 正常`;
    pushStateLog('全系统', '系统', '统一自检', ok ? '正常' : '告警');
    pushLog('系统自检', ok ? 'INFO' : 'WARN', `统一自检完成：硬件 ${hwOk}/${hwTotal} 正常，软件 ${swOk}/${running.length} 正常`);
    btn.disabled = false;
    btn.textContent = '开始统一自检';
  }, 900);
});

/* ============================================================
 *  服务器状态日志
 * ============================================================ */
const STATE_LOGS = [
  { time:'2024-01-01 08:01:03', obj:'硬件3', type:'硬件', param:'风扇转速 3200 RPM', result:'告警' },
  { time:'2024-01-01 08:03:11', obj:'AD卡',  type:'硬件', param:'采样率 1.2 GSPS',   result:'正常' },
  { time:'2024-01-01 08:05:10', obj:'存储介质', type:'硬件', param:'剩余空间 9%',   result:'告警' },
  { time:'2024-01-01 08:08:11', obj:'软件1', type:'软件', param:'工作模式 高',      result:'正常' },
  { time:'2024-01-01 08:09:40', obj:'软件2', type:'软件', param:'运行状态 运行中',  result:'正常' },
  { time:'2024-01-01 08:12:30', obj:'硬件2', type:'硬件', param:'射频增益 +18 dB',  result:'正常' },
  { time:'2024-01-01 08:13:55', obj:'软件3', type:'软件', param:'采集线程数 8',     result:'正常' },
  { time:'2024-01-01 08:14:40', obj:'温度',  type:'硬件', param:'主板温度 46 ℃',   result:'正常' }
];

function renderStateLogs() {
  $('#stateLogTable tbody').innerHTML = STATE_LOGS.map(l => {
    const cls = l.result === '正常' ? 'ok' : (l.result === '告警' ? 'warn' : 'err');
    return `<tr>
      <td class="mono" title="${l.time}">${l.time.slice(11)}</td><td>${l.obj}</td><td>${l.type}</td><td>${l.param}</td>
      <td><span class="status-badge ${cls}">${l.result}</span></td>
    </tr>`;
  }).join('');
}

function pushStateLog(obj, type, param, result) {
  STATE_LOGS.unshift({ time: nowFull(), obj, type, param, result });
  if (STATE_LOGS.length > 100) STATE_LOGS.pop();
  renderStateLogs();
}

/* ============================================================
 *  采集配置
 * ============================================================ */
let acqUid = 0;
const acqChannels = [];

function createAcqChannel() {
  acqUid++;
  return {
    uid: acqUid,
    no: acqUid,
    ddc: false,
    ad: false,
    source: 'AD通道1',
    center: 600,
    bandwidth: 40,
    sampleRate: 100,
    gain: 1,
    path: `/data/acq/ch${acqUid}`,
    filename: `CH${acqUid}_${new Date().toISOString().slice(0, 10).replace(/-/g, '')}`,
    demod: false,
    decode: false,
    channels: [],
    running: false
  };
}

/* 固定 1 路采集通道，不再支持手动新增 */
acqChannels.push(createAcqChannel());

/* 采集任务列表：后台落盘时按采集方式 / 通道 / 频点 / 带宽 / 采样率拼接文件名区分 */
const acqTasks = [
  { file:'ch1_AD_1120500kHz_20000kHz_50000k_20261215_104233.bin',  size:'1.24 GB', duration:'00:12:34', path:'/data/acquisition/ch1',    freq:1120500, bw:20000, fs:50000 },
  { file:'ch2_AD_1245000kHz_40000kHz_100000k_20261215_103811.bin', size:'3.08 GB', duration:'00:31:07', path:'/data/acquisition/ch2',    freq:1245000, bw:40000, fs:100000 },
  { file:'ch1_DDC_1120500kHz_10000kHz_25000k_20261215_095512.bin', size:'512 MB',  duration:'00:05:42', path:'/data/acquisition/ddc',    freq:1120500, bw:10000, fs:25000 },
  { file:'ch3_DEMOD_1380750kHz_15000kHz_32000k_20261215_092201.dat', size:'268 MB', duration:'00:02:18', path:'/data/acquisition/demod',  freq:1380750, bw:15000, fs:32000 },
  { file:'ch1_DECODE_1120500kHz_20000kHz_50000k_20261215_090045.dat', size:'96 MB', duration:'00:00:51', path:'/data/acquisition/decode', freq:1120500, bw:20000, fs:50000 },
  { file:'ch8_AD_1180200kHz_12000kHz_30000k_20261214_231500.bin',  size:'2.41 GB', duration:'00:24:36', path:'/data/acquisition/ch8',    freq:1180200, bw:12000, fs:30000 }
];

function renderAcqTasks() {
  const tb = $('#acqTaskTable tbody');
  if (!tb) return;
  tb.innerHTML = acqTasks.map(t => `<tr>
    <td>${t.file}</td>
    <td>${t.size}</td>
    <td class="mono">${t.duration}</td>
    <td>${t.path}</td>
    <td class="mono">${t.freq}</td>
    <td class="mono">${t.bw}</td>
    <td class="mono">${t.fs}</td>
  </tr>`).join('');
}

/* 底部通道多选：24 路可选，支持全选 */
const ACQ_CHANNEL_TOTAL = 24;

function acqChannelChips(ch, locked) {
  return Array.from({ length: ACQ_CHANNEL_TOTAL }, (_, i) => {
    const n = i + 1;
    const on = ch.channels.includes(n);
    return `<label class="ch-chip"><input type="checkbox" data-ch="${n}" ${on ? 'checked' : ''} ${locked ? 'disabled' : ''}><span>${n}</span></label>`;
  }).join('');
}

/* 采样率与带宽联动：采样率 = 带宽 × 2.5，只读展示 */
function syncAcqSampleRate(ch, card) {
  ch.sampleRate = ch.bandwidth * 2.5;
  const input = card && card.querySelector('[data-k=sampleRate]');
  if (input) input.value = convert(ch.sampleRate, 'MHz', ch.sampleRateUnit || 'kHz');
}

/* 多选状态回写：勾选态、锁定态、全选半选、已选计数（DDC/解调/译码任一开启即可选） */
function syncAcqChannels(ch, card) {
  if (!card) return;
  const locked = !(ch.ddc || ch.demod || ch.decode);
  card.querySelectorAll('[data-ch]').forEach(el => {
    el.checked = ch.channels.includes(+el.dataset.ch);
    el.disabled = locked;
  });
  const all = card.querySelector('[data-k=allCh]');
  if (all) {
    all.checked = ch.channels.length === ACQ_CHANNEL_TOTAL;
    all.indeterminate = ch.channels.length > 0 && ch.channels.length < ACQ_CHANNEL_TOTAL;
    all.disabled = locked;
  }
  const count = card.querySelector('[data-k=chCount]');
  if (count) count.textContent = `已选 ${ch.channels.length} / ${ACQ_CHANNEL_TOTAL}`;
}

/* 采集方式全部关闭时清空已绑定的通道 */
function resetAcqChannels(ch, card) {
  if (!(ch.ddc || ch.demod || ch.decode) && ch.channels.length) {
    ch.channels = [];
    pushAcqLog(ch.no, '取消通道绑定', '成功');
  }
  syncAcqChannels(ch, card);
}

function renderAcq() {
  const wrap = $('#acqList');
  if (!acqChannels.length) {
    wrap.innerHTML = `<div class="acq-empty">暂无采集通道配置</div>`;
    return;
  }
  wrap.innerHTML = acqChannels.map(ch => {
    const locked = !(ch.ddc || ch.demod || ch.decode);
    return `
    <div class="acq-card" data-uid="${ch.uid}">
      <div class="acq-group">
        <div class="acq-group-head">
          <label class="switch"><input type="checkbox" data-k="ad" ${ch.ad ? 'checked' : ''}>
            <span class="track"></span><span class="switch-label">AD采集</span></label>
          <span class="acq-group-note">AD 通道与采样参数</span>
        </div>
        <div class="acq-grid">
          <div class="field">
            <label>AD通道</label>
            <select data-k="source" ${ch.ddc || ch.ad ? '' : 'disabled'}>
              ${Array.from({length:8},(_,i)=>`AD通道${i+1}`).map(o =>
                `<option ${ch.source === o ? 'selected' : ''}>${o}</option>`).join('')}
            </select>
          </div>
          <div class="field">
            <label>中心频点</label>
            <input aria-label="中心频点" type="number" data-k="center" value="${convert(ch.center,'MHz',ch.centerUnit||'kHz')}" step="any"><select aria-label="中心频点单位" data-unit-key="center">${['Hz','kHz','MHz'].map(u=>'<option '+(u===(ch.centerUnit||'kHz')?'selected':'')+'>'+u+'</option>').join('')}</select>
          </div>
          <div class="field">
            <label>带宽</label>
            <input aria-label="带宽" type="number" data-k="bandwidth" value="${convert(ch.bandwidth,'MHz',ch.bandwidthUnit||'kHz')}" step="any"><select aria-label="带宽单位" data-unit-key="bandwidth">${['Hz','kHz','MHz'].map(u=>'<option '+(u===(ch.bandwidthUnit||'kHz')?'selected':'')+'>'+u+'</option>').join('')}</select>
          </div>
          <div class="field">
            <label>采样率</label>
            <input aria-label="采样率" aria-readonly="true" type="number" data-k="sampleRate" value="${convert(ch.sampleRate,'MHz',ch.sampleRateUnit||'kHz')}" readonly><select aria-label="采样率单位" data-unit-key="sampleRate">${['Hz','kHz','MHz'].map(u=>'<option '+(u===(ch.sampleRateUnit||'kHz')?'selected':'')+'>'+u+'</option>').join('')}</select>
          </div>
          <div class="field">
            <label>幅度放大</label>
            <input type="number" data-k="gain" value="${ch.gain}" step="1"><span class="unit">倍</span>
          </div>
        </div>
      </div>
      <div class="acq-group">
        <div class="acq-group-head">
          <label class="switch"><input type="checkbox" data-k="ddc" ${ch.ddc ? 'checked' : ''}>
            <span class="track"></span><span class="switch-label">DDC采集</span></label>
          <label class="switch"><input type="checkbox" data-k="demod" ${ch.demod ? 'checked' : ''}>
            <span class="track"></span><span class="switch-label">解调采集</span></label>
          <label class="switch"><input type="checkbox" data-k="decode" ${ch.decode ? 'checked' : ''}>
            <span class="track"></span><span class="switch-label">译码采集</span></label>
          <span class="acq-group-note">通道绑定</span>
        </div>
        <div class="acq-collect">
          <div class="acq-collect-head">
            <span class="acq-col-label">通道</span>
            <label class="radio"><input type="checkbox" data-k="allCh" ${ch.channels.length === ACQ_CHANNEL_TOTAL ? 'checked' : ''} ${locked ? 'disabled' : ''}><span>全选</span></label>
            <span class="acq-count" data-k="chCount">已选 ${ch.channels.length} / ${ACQ_CHANNEL_TOTAL}</span>
            <span class="hint auto">共 ${ACQ_CHANNEL_TOTAL} 路，可多选</span>
          </div>
          <div class="ch-picker" data-k="chPicker">${acqChannelChips(ch, locked)}</div>
        </div>
      </div>
      <div class="acq-group">
        <div class="acq-group-head">
          <span class="acq-group-title">存储配置</span>
          <span class="acq-group-note">AD / DDC / 解调 / 译码采集数据统一存入该路径与文件</span>
        </div>
        <div class="acq-grid">
          <div class="field full">
            <label>路径配置</label>
            <input type="text" data-k="path" value="${ch.path}">
            <button class="btn small" data-act="browse">浏览</button>
          </div>
          <div class="field full">
            <label>文件名</label>
            <input type="text" data-k="filename" value="${ch.filename}">
          </div>
        </div>
      </div>
      <div class="acq-actions">
        <button class="btn primary" data-act="start" ${ch.running ? 'disabled' : ''}>开始采集</button>
        <button class="btn" data-act="stop" ${ch.running ? '' : 'disabled'}>停止采集</button>
      </div>
    </div>`;
  }).join('');
}

/* 采集日志只保留开始采集 / 停止采集的结果，其余操作进系统日志 */
function pushAcqLog(chNo, op, res) {
  if (!/^(开始采集|停止采集)/.test(op)) return;
  acqLogs.unshift({ time: nowTime(), ch: '通道' + chNo, op, res });
  if (acqLogs.length > 80) acqLogs.pop();
}

$('#acqList').addEventListener('change', e => {
  const card = e.target.closest('.acq-card');
  if (!card) return;
  const ch = acqChannels.find(c => c.uid === +card.dataset.uid);
  const key = e.target.dataset.k;
  const field = e.target.dataset.unitKey;
  if (field && ch) {
    ch[field + 'Unit'] = e.target.value;
    card.querySelector('[data-k="' + field + '"]').value = convert(ch[field], 'MHz', e.target.value);
    if (field === 'bandwidth') syncAcqSampleRate(ch, card);
    return;
  }
  if (!key && !e.target.dataset.ch) return;
  if (!ch) return;

  /* 底部通道多选：单路勾选 */
  if (e.target.dataset.ch) {
    const n = +e.target.dataset.ch;
    const on = e.target.checked;
    ch.channels = on ? ch.channels.concat(n).sort((a, b) => a - b) : ch.channels.filter(v => v !== n);
    syncAcqChannels(ch, card);
    pushAcqLog(ch.no, on ? `绑定通道 ${n}` : `解绑通道 ${n}`, '成功');
    pushLog('采集', 'INFO', `采集通道 ${ch.no} ${on ? '绑定通道 ' + n : '解绑通道 ' + n}`);
    return;
  }

  if (e.target.type === 'checkbox') {
    if (key === 'allCh') {
      ch.channels = e.target.checked
        ? Array.from({ length: ACQ_CHANNEL_TOTAL }, (_, i) => i + 1)
        : [];
      syncAcqChannels(ch, card);
      pushAcqLog(ch.no, e.target.checked ? '全选通道' : '清空通道选择', '成功');
      pushLog('采集', 'INFO', `采集通道 ${ch.no} ${e.target.checked ? '全选 24 路通道' : '清空通道选择'}`);
      return;
    }
    ch[key] = e.target.checked;
    if (key === 'ddc' || key === 'ad') {
      const src = card.querySelector('[data-k=source]');
      if (src) src.disabled = !(ch.ddc || ch.ad);
      if (key === 'ddc') resetAcqChannels(ch, card);
      const nameMap = { ddc: 'DDC采集', ad: 'AD采集' };
      pushAcqLog(ch.no, `${e.target.checked ? '启动' : '停止'} ${nameMap[key]}`, '成功');
      pushLog('采集', 'INFO', `采集通道 ${ch.no} ${e.target.checked ? '启动' : '停止'}${nameMap[key]}`);
    } else if (key === 'demod' || key === 'decode') {
      resetAcqChannels(ch, card);
      const nameMap = { demod: '解调采集', decode: '译码采集' };
      pushAcqLog(ch.no, `${e.target.checked ? '启动' : '停止'} ${nameMap[key]}`, '成功');
      pushLog('采集', 'INFO', `采集通道 ${ch.no} ${e.target.checked ? '启动' : '停止'}${nameMap[key]}`);
    }
  } else if (e.target.type === 'number') {
    ch[key] = convert(e.target.value, ch[key + 'Unit'] || (['center', 'bandwidth', 'sampleRate'].includes(key) ? 'kHz' : 'MHz'), 'MHz');
    if (key === 'bandwidth') syncAcqSampleRate(ch, card);
  } else {
    ch[key] = e.target.value;
    if (key === 'source') {
      pushAcqLog(ch.no, `AD通道切换为 ${ch.source}`, '成功');
      pushLog('采集', 'INFO', `采集通道 ${ch.no} AD通道切换为 ${ch.source}`);
    }
  }
});

/* 在线模式：采集配置任一项修改后落库（400ms 合并） */
if (LIVE) {
  $('#acqList').addEventListener('change', e => {
    const card = e.target.closest('.acq-card');
    const ch = card && acqChannels.find(c => c.uid === +card.dataset.uid);
    if (ch) queueAcqSave(ch);
  });
}

$('#acqList').addEventListener('click', e => {
  const card = e.target.closest('.acq-card');
  if (!card) return;
  const ch = acqChannels.find(c => c.uid === +card.dataset.uid);
  if (!ch) return;
  const act = e.target.dataset.act;

  if (act === 'browse') {
    const input = card.querySelector('[data-k=path]');
    input.value = input.value.replace(/\/+$/, '') + '/sub';
    ch.path = input.value;
    queueAcqSave(ch);
    return;
  }

  if (LIVE && (act === 'start' || act === 'stop')) {
    acqActionLive(ch, act, card);
    return;
  }

  if (act === 'start') {
    if (!ch.ddc && !ch.ad) {
      pushAcqLog(ch.no, '开始采集失败：未开启 DDC/AD 采集', '失败');
      pushLog('采集', 'WARN', `采集通道 ${ch.no} 开始采集失败：未开启 DDC/AD 采集`);
      return;
    }
    ch.running = true;
    card.querySelector('[data-act=start]').disabled = true;
    card.querySelector('[data-act=stop]').disabled = false;
    pushAcqLog(ch.no, '开始采集', '成功');
    pushLog('采集', 'INFO', `采集通道 ${ch.no} 开始采集`);
    return;
  }

  if (act === 'stop') {
    ch.running = false;
    card.querySelector('[data-act=start]').disabled = false;
    card.querySelector('[data-act=stop]').disabled = true;
    pushAcqLog(ch.no, '停止采集', '成功');
    pushLog('采集', 'INFO', `采集通道 ${ch.no} 停止采集`);
  }
});

/* 在线模式：开始 / 停止采集走后端接口，成功后刷新采集任务与采集日志 */
async function acqActionLive(ch, act, card) {
  const startBtn = card.querySelector('[data-act=start]');
  const stopBtn = card.querySelector('[data-act=stop]');
  if (startBtn) startBtn.disabled = true;
  if (stopBtn) stopBtn.disabled = true;
  try {
    const result = act === 'start'
      ? await api.acquisition.startCollection(ch.uid)
      : await api.acquisition.stopCollection(ch.uid);
    ch.running = !!result?.config?.running;
    ch.sampleRate = result?.config?.sampleRate ?? ch.sampleRate;
    if (result?.command) markCommand(result.command.state || 'ok', result.command.message || '');
    pushLog('采集', 'INFO', result?.message || `采集通道 ${ch.no} ${act === 'start' ? '开始' : '停止'}采集`);
    await Promise.all([loadLiveAcqTasks(), loadLiveAcqLogs()]);
    syncLinks();
  } catch (err) {
    apiFail('采集', err);
    await loadLiveAcqLogs();
  } finally {
    if (startBtn) startBtn.disabled = ch.running;
    if (stopBtn) stopBtn.disabled = !ch.running;
  }
}

/* ============================================================
 *  通道视图刷新
 * ============================================================ */
function syncChannelViews() {
  renderChannelTable();
}

/* ============================================================
 *  日志审计
 * ============================================================ */
function auditRowHtml(l) {
  return `<tr>
        <td>${l.time}</td>
        <td><span class="badge ${l.level}">${l.level}</span></td>
        <td><span class="badge type">${l.type}</span></td>
        <td>${String(l.content ?? '').replaceAll('&','&amp;').replaceAll('<','&lt;').replaceAll('>','&gt;')}</td>
      </tr>`;
}

function renderAuditRows(rows) {
  $('#auditTable tbody').innerHTML = rows.length
    ? rows.map(auditRowHtml).join('')
    : '<tr><td colspan="4" class="empty">无匹配日志</td></tr>';
}

function renderAuditLogs() {
  if (LIVE) { loadLiveAudit(); return; }
  const kw  = $('#auditKeyword').value.trim().toLowerCase();
  const lvl = $('#auditLevel').value;
  const typ = $('#auditType').value;

  const rows = LOGS.filter(l =>
    (!lvl || l.level === lvl) &&
    (!typ || l.type === typ) &&
    (!kw  || (l.content + l.type + l.level).toLowerCase().includes(kw))
  );

  renderAuditRows(rows);
}
renderAuditPage = renderAuditLogs;

renderPktPage = () => { pktPage = pktPager.page; renderPacketTable(); };

$('#auditQueryBtn').onclick = renderAuditLogs;
$('#auditResetBtn').onclick = () => {
  $('#auditKeyword').value = '';
  $('#auditLevel').value = '';
  $('#auditType').value = '';
  renderAuditLogs();
};
$('#auditKeyword').addEventListener('keydown', e => { if (e.key === 'Enter') renderAuditLogs(); });

/* ============================================================
 *  查询列表（实时阅报 / 历史阅报）
 * ============================================================ */
let pktMode = 'live', pktPage = 1, pktRows = [];
const PKT_PAGE_SIZE = 10;

/* ESP 报文明文头（8 字节）与密文示意 */
function espHexBlock(p) {
  const spi = String(p.spi).replace(/^0x/i, '').padStart(8, '0').toUpperCase();
  const seqHex = p.seq.toString(16).padStart(8, '0').toUpperCase();
  const group = s => s.match(/.{2}/g).join(' ');
  return `<div class="drawer-esp">
    <div class="drawer-esp-title">ESP 报文头（明文 8 字节）</div>
    <pre class="drawer-hex">SPI      <b>${group(spi)}</b>   ${p.spi}
序列号    <b>${group(seqHex)}</b>   ${p.seq}
────────────────────────────
密文载荷  ${p.payloadLen} 字节（IV + 密文 + 填充，不可解析）</pre>
    <div class="drawer-esp-note">ESP 载荷由 IPsec 加密，应用层协议、端口与报文内容不可见；算法与密钥需通过 ${p.ike || 'IKE'} 协商记录反查。</div>
  </div>`;
}

function packetDetail(p) {
  const item = (k, v, mono) =>
    `<div class="drawer-item"><span>${k}</span><b class="${mono ? 'mono' : ''}">${v}</b></div>`;
  if (p.proto === 'ESP') {
    return `<div class="drawer-grid">
      ${item('报文时间', p.time, true)}
      ${item('频点(kHz)', p.freq, true)}
      ${item('终端名称', p.name)}
      ${item('应用协议', p.app)}
      ${item('IP协议号', '50（ESP）', true)}
      ${item('封装模式', p.mode)}
      ${item('SPI', p.spi, true)}
      ${item('序列号', p.seq, true)}
      ${item('载荷长度', p.payloadLen + ' 字节', true)}
      ${item('IKE 关联', p.ike || '—')}
      ${item('异常标记', p.anomaly || '无')}
      ${item('调制解调器', p.modem)}
      ${item('终端ID', p.termId, true)}
      ${item('源MAC', p.srcMac, true)}
      ${item('源IP地址', p.srcIp, true)}
      ${item('源端口号', '加密不可见', true)}
      ${item('目标MAC', p.dstMac, true)}
      ${item('目标IP地址', p.dstIp, true)}
      ${item('目标端口号', '加密不可见', true)}
    </div>${espHexBlock(p)}`;
  }
  return `<div class="drawer-grid">
    ${item('报文时间', p.time, true)}
    ${item('频点(kHz)', p.freq, true)}
    ${item('终端名称', p.name)}
    ${item('应用协议', p.app)}
    ${item('终端端口', p.termPort, true)}
    ${item('传输层协议', p.trans)}
    ${item('调制解调器', p.modem)}
    ${item('终端ID', p.termId, true)}
    ${item('源MAC', p.srcMac, true)}
    ${item('源IP地址', p.srcIp, true)}
    ${item('源端口号', p.srcPort, true)}
    ${item('目标MAC', p.dstMac, true)}
    ${item('目标IP地址', p.dstIp, true)}
    ${item('目标端口号', p.dstPort, true)}
  </div>`;
}
function openPacketDrawer(p) {
  if (!p) return;
  $('#pktDrawerBody').innerHTML = packetDetail(p);
  $('#pktDrawerMask').classList.add('show');
}
function closePacketDrawer() { $('#pktDrawerMask').classList.remove('show'); }

function packetRowHtml(p, idx, offset) {
  const esp = p.proto === 'ESP';
  const dash = v => (v === undefined || v === null || v === '' ? '—' : v);
  const cls = ['row', esp ? 'is-esp' : '', p.parsing ? 'is-parsing' : '', p.fresh ? 'is-fresh' : ''].filter(Boolean).join(' ');
  return `<tr data-idx="${offset + idx}" class="${cls}">
        <td class="mono">${p.time}</td>
        <td class="mono">${p.freq}</td>
        <td>${p.name}</td>
        <td>${p.parsing ? '<span class="parse-tag">解析中…</span>' : esp ? `<span class="esp-tag">${p.app}</span>` : p.app}</td>
        <td>${dash(p.termPort)}</td>
        <td class="mono">${p.dstMac}</td>
        <td class="mono">${p.dstIp}</td>
        <td>${dash(p.dstPort)}</td>
        <td>${p.trans}</td>
        <td class="mono">${p.srcMac}</td>
        <td class="mono">${p.srcIp}</td>
        <td>${dash(p.srcPort)}</td>
        <td>${p.modem}</td>
        <td class="mono">${p.termId}</td>
        <td class="mono">${esp ? p.spi : '—'}</td>
        <td class="mono">${esp ? p.seq : '—'}</td>
        <td>${p.anomaly ? `<span class="status-badge warn">${p.anomaly}</span>` : '—'}</td>
      </tr>`;
}

function renderPacketRows(view, offset, emptyText) {
  $('#packetTable tbody').innerHTML = view.length
    ? view.map((p, i) => packetRowHtml(p, i, offset)).join('')
    : `<tr><td colspan="17" class="empty">${emptyText}</td></tr>`;
}

async function renderPacketTable() {
  const kw = $('#pktKeyword').value.trim();
  const start = $('#pktStart').value;
  const end = $('#pktEnd').value;
  const proto = $('#pktProto').value;
  const anomaly = $('#pktAnomaly').value;

  if (LIVE) {
    try {
      const data = await api.packet.query({
        mode: pktMode, keyword: kw, startDate: start, endDate: end, proto, anomaly,
        page: pktMode === 'history' ? pktPage : 1,
        size: pktMode === 'history' ? PKT_PAGE_SIZE : 50
      });
      const rows = (data.list || []).map(normPacket);
      const total = data.total || 0;
      pktRows = rows;
      markRx('packet');
      const pages = pktMode === 'history' ? Math.max(1, Math.ceil(total / PKT_PAGE_SIZE)) : 1;
      if (pktMode === 'history') pktPage = clamp(pktPage, 1, pages);
      renderPacketRows(rows, 0, pktMode === 'history' ? '本页暂无历史阅报' : '无匹配数据');
      updatePacketPager(rows, total, pages);
      return;
    } catch (err) {
      pktRows = [];
      renderPacketRows([], 0, '暂无数据');
      updatePacketPager([], 0, 1);
      degrade('阅报查询', err);
      return;
    }
  }

  const source = pktMode === 'history' ? historyPackets : packetList;

  const rows = source.filter(p => {
    const date = p.time.slice(0, 10);
    if (start && date < start) return false;
    if (end && date > end) return false;
    if (proto === 'esp' && p.proto !== 'ESP') return false;
    if (proto === 'flat' && p.proto === 'ESP') return false;
    if (anomaly && p.anomaly !== anomaly) return false;
    if (!kw) return true;
    return [
      p.name, p.app, p.termPort, p.dstMac, p.dstIp, p.dstPort, p.trans,
      p.srcMac, p.srcIp, p.srcPort, p.modem, p.termId, p.time, p.freq,
      p.spi, p.seq, p.anomaly
    ].join(' ').toLowerCase().includes(kw.toLowerCase());
  });
  pktRows = rows;

  let view = rows, pages = 1, offset = 0;
  if (pktMode === 'history') {
    pages = Math.max(1, Math.ceil(rows.length / PKT_PAGE_SIZE));
    pktPage = clamp(pktPage, 1, pages);
    offset = (pktPage - 1) * PKT_PAGE_SIZE;
    view = rows.slice(offset, offset + PKT_PAGE_SIZE);
  }

  renderPacketRows(view, offset, pktMode === 'history' ? '本页暂无历史阅报' : '无匹配数据');
  updatePacketPager(rows, rows.length, pages);
  restorePacketSelection();
}

/* 阅报详情侧边栏打开时，表格对应行标记为 selected，查询 / 翻页后尽量保留 */
let selectedPacketIdx = -1;
function restorePacketSelection(){
  if(selectedPacketIdx < 0) return;
  const tr = document.querySelector(`#packetTable tbody tr[data-idx="${selectedPacketIdx}"]`);
  if(tr){
    tr.classList.add('selected');
  }else{
    selectedPacketIdx = -1;
  }
}

function updatePacketPager(rows, total, pages) {
  $('#pktHistoryBtn').textContent = pktMode === 'history' ? '返回实时阅报' : '历史阅报';
  pktPager.visible = pktMode === 'history';
  pktPager.page = pktPage;
  pktPager.total = total;
  const espCount = rows.filter(p => p.proto === 'ESP').length;
  const summary = `共 ${total} 条 · ESP ${espCount} 条`;
  $('#pktCount').textContent = pktMode === 'history' ? `历史阅报 · ${summary}` : summary;
}

$('#pktQueryBtn').onclick = () => { pktPage = 1; renderPacketTable(); };
$('#pktResetBtn').onclick = () => {
  $('#pktKeyword').value = '';
  $('#pktStart').value = '';
  $('#pktEnd').value = '';
  $('#pktProto').value = '';
  $('#pktAnomaly').value = '';
  pktPage = 1;
  renderPacketTable();
};
$('#pktProto').onchange = () => { pktPage = 1; renderPacketTable(); };
$('#pktAnomaly').onchange = () => { pktPage = 1; renderPacketTable(); };
$('#pktKeyword').addEventListener('keydown', e => {
  if (e.key === 'Enter') { pktPage = 1; renderPacketTable(); }
});
$('#pktHistoryBtn').onclick = () => {
  pktMode = pktMode === 'history' ? 'live' : 'history';
  pktPage = 1;
  pktPager.page = 1;
  renderPacketTable();
};
$('#packetTable tbody').addEventListener('click', e => {
  const tr = e.target.closest('tr[data-idx]');
  if (tr) {
    document.querySelectorAll('#packetTable tbody tr.selected').forEach(r => r.classList.remove('selected'));
    tr.classList.add('selected');
    selectedPacketIdx = +tr.dataset.idx;
    openPacketDrawer(pktRows[selectedPacketIdx]);
  }
});
$('#pktDrawerClose').onclick = closePacketDrawer;
$('#pktDrawerMask').addEventListener('click', e => {
  if (e.target === e.currentTarget) closePacketDrawer();
});

/* ============================================================
 *  数据链路演示：侦察结果 / 通道数据 / 报文结果走 TCP 接收，
 *  报文解析走 WebSocket，通道配置走 TCP 指令下发。
 *  接入后端后替换本段模拟逻辑即可；?sim=0 关闭模拟（自动化回归用）
 * ============================================================ */
const SIM = new URLSearchParams(location.search).get('sim') !== '0';

function tickChannelData() {
  let changed = 0;
  channelData.forEach(c => {
    if (c.freq == null) return;
    c.frames += Math.floor(Math.random() * 320 + 60);
    c.offset = (Number(c.offset) + (Math.random() * 6 - 3)).toFixed(0);
    const sig = channelSignal(c);
    if (sig) {
      sig.snr = +(sig.snr + (Math.random() - 0.5) * 0.6).toFixed(1);
      changed++;
    }
  });
  markRx('channel', changed);
  if ($('#channelTable')) renderChannelTable();
}

let simPktId = 0;
const PARSE_POOL = packetList.filter(p => p.proto !== 'ESP');
function pushPacketResult() {
  const t = PARSE_POOL[Math.floor(Math.random() * PARSE_POOL.length)];
  const p = {
    time: nowFull(), freq: t.freq, name: t.name, app: '', termPort: '—',
    dstMac: t.dstMac, dstIp: t.dstIp, dstPort: '—', trans: '—',
    srcMac: t.srcMac, srcIp: t.srcIp, srcPort: '—', modem: t.modem,
    termId: `TCP-${String(++simPktId).padStart(4, '0')}`, parsing: true
  };
  packetList.unshift(p);
  markRx('packet');
  pktPage = 1;
  renderPacketTable();
  setTimeout(() => {
    Object.assign(p, {
      app: t.app, termPort: t.termPort, dstPort: t.dstPort,
      srcPort: t.srcPort, trans: t.trans, parsing: false, fresh: true
    });
    markRx('parse');
    if ($('#packetTable')) renderPacketTable();
    setTimeout(() => { p.fresh = false; if ($('#packetTable')) renderPacketTable(); }, 4000);
  }, 900);
}

/* 配置指令下发：经 TCP 指令通道发送并等待应答 */
function dispatchCommand(summary) {
  markCommand('sending', summary);
  const el = $('#bandCmdState');
  if (el) el.textContent = `${summary} · 下发中…`;
  setTimeout(() => {
    markCommand('ok', `${summary} 下发成功`);
    const node = $('#bandCmdState');
    if (node) node.textContent = `最近下发 ${links.command.last} · ${summary} 成功`;
  }, 600);
}

if (SIM && !LIVE) {
  setInterval(tickChannelData, 6000);
  setInterval(pushPacketResult, 18000);
}

/* ============================================================
 *  时钟
 * ============================================================ */
function tickClock() {
  const el = $('#clock');
  if (!el) return;
  const d = new Date();
  el.textContent =
    `${d.getFullYear()}-${pad2(d.getMonth()+1)}-${pad2(d.getDate())} ${pad2(d.getHours())}:${pad2(d.getMinutes())}:${pad2(d.getSeconds())}`;
}
setInterval(tickClock, 1000);
tickClock();

/* ============================================================
 *  初始化
 * ============================================================ */


if (LIVE) {
  /* 后端驱动的界面：首屏先渲染空态，数据全部等待后端接口返回 */
  clearOnlineData();
  fitScoutPageSize();
} else {
  renderSignalTable();
  fitScoutPageSize();
  renderScoutTable();
  fitScoutPageSize();
  renderChannelTable();
  renderAcq();
  renderAcqTasks();
  renderHw();
  renderSw();
  renderStateLogs();
  renderAuditLogs();
  renderPacketTable();
}

const cmdStateEl = $('#bandCmdState');
if (cmdStateEl) {
  cmdStateEl.textContent = links.command.last === '—'
    ? '待下发'
    : `最近下发 ${links.command.last} · ${links.command.message}`;
}
/* 自动侦察日志：已记录的接口调用条数（含启动前已有记录） */
links.audit.count = LOGS.length;

/* 窗口尺寸变化后重新计算侦察底数每页行数 */
let scoutFitTimer = 0;
window.addEventListener('resize', () => {
  clearTimeout(scoutFitTimer);
  scoutFitTimer = setTimeout(fitScoutPageSize, 150);
});

sessionReady.value++;

/* 在线模式：数据源切换为后端接口并建立 WebSocket 推送 */
if (LIVE) initLiveData();
}
export function signalsFor(rf){return readSignals(rf)}
export function signalsAll(){return readAllSignals()}
let readSignals = () => []
let readAllSignals = () => []