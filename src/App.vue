<template>

<Login v-if="!authed" :dark="dark" @toggle-theme="dark = !dark" @success="onLogin"/>

<!-- 会话恢复前用内联 style 隐藏：不依赖外部样式表是否已生效 -->
<div v-show="authed" class="app-shell" :style="shellReady?null:{visibility:'hidden'}">
<header>
  <div class="logo">
    <svg class="logo-icon" viewBox="0 0 20 20" aria-hidden="true">
      <path d="M3 14c0-4 3-7 7-7s7 3 7 7" fill="none" stroke="currentColor" stroke-width="1.4" stroke-linecap="round"/>
      <path d="M6 14c0-2.5 1.8-4.5 4-4.5s4 2 4 4.5" fill="none" stroke="currentColor" stroke-width="1.2" stroke-linecap="round" opacity="0.65"/>
      <circle cx="10" cy="14" r="1.6" fill="currentColor"/>
    </svg>
    <span>信号解调器</span>
  </div>
  <el-tabs class="main-tabs" :model-value="activePage" @tab-change="onTabChange">
    <el-tab-pane v-for="t in navTabs" :key="t.page" :label="t.label" :name="t.page" />
  </el-tabs>
  <div class="header-status">
    <button class="theme-toggle" type="button" :aria-pressed="dark" aria-label="深色模式" @click="dark = !dark">
      <svg class="hdr-ico" viewBox="0 0 16 16" aria-hidden="true">
        <rect x="1.6" y="2.6" width="12.8" height="8.4" rx="1.2"/>
        <path d="M5.6 13.4h4.8M8 11v2.4"/>
      </svg>
      <span>{{ dark ? '白昼模式' : '战术暗色' }}</span>
    </button>
    <span class="user-chip" title="当前登录账号">
      <svg class="hdr-ico" viewBox="0 0 16 16" aria-hidden="true">
        <circle cx="8" cy="5.2" r="2.6"/>
        <path d="M2.9 13.4c.5-2.5 2.6-4.1 5.1-4.1s4.6 1.6 5.1 4.1"/>
      </svg>
      <span>{{ auth.username }}</span>
    </span>
    <button class="logout-btn" type="button" @click="logout">退出登录</button>
  </div>
</header>

<div class="bj-bar">
  <span class="bj-note" :class="chip.cls" :title="chip.title"><span class="dot"></span>{{ chip.text }}</span>
  <span class="bj-label">北京时间：</span>
  <strong class="bj-value">{{ bjTime }}</strong>
</div>

<main>
  <Recon/>

  <Operations/>


  <!-- ================= 侦察底数管理 ================= -->
  <Records/>

  <Channels/>

  <Acquisition/>

  <Audit/>

  <Help/>
</main>


<div id="ctxMenu" class="ctx-menu"></div>

<div id="modalMask" class="modal-mask">
  <div class="modal">
    <div class="modal-head">通道参数配置<span class="modal-close" id="modalClose">✕</span></div>
    <div class="modal-body">
      <div class="form-row"><label>通道号</label><select id="mChannel"></select></div>
      <div class="form-row"><label>射频通道号</label><select id="mRf" disabled></select></div>
      <div class="form-row"><label>中心频点</label><input id="mFreq" type="number" step="any" disabled><select aria-label="中心频点单位" data-freq-unit="mFreq" disabled><option>Hz</option><option selected>kHz</option><option>MHz</option></select></div>
      <div class="form-row"><label>增益(dB)</label><input id="mGain" type="number" step="1" value="0" disabled></div>
      <div class="form-row"><label>符号速率(kbps)</label><input id="mSymRate" type="number" min="0" step="any" placeholder="请输入符号速率" disabled></div>
    </div>
    <div class="modal-foot">
      <button class="btn" id="modalCancel">取消</button>
      <button class="btn primary" id="modalOk">确定</button>
    </div>
  </div>
</div>

<div id="bandMask" class="modal-mask">
  <div class="modal" style="width:880px">
    <div class="modal-head">通道配置<span class="modal-close" id="bandClose">✕</span></div>
    <div class="modal-body">
      <div class="modal-section-title">通道频段配置<span class="hint">统一设置侦察模式，勾选需启用的通道</span></div>
      <div class="band-global">
        <span class="band-global-label">侦察模式</span>
        <select id="bandModeAll">
          <option>单次</option>
          <option>轮询</option>
        </select>
        <span class="hint">作用于全部已启用通道</span>
      </div>
      <div class="modal-band-wrap">
        <table class="modal-bands">
          <thead>
            <tr>
              <th><label class="radio"><input type="checkbox" id="bandAll"><span>启用通道</span></label></th>
              <th>开始频点</th><th>结束频点</th>
            </tr>
          </thead>
          <tbody id="bandRows"></tbody>
        </table>
      </div>
      <div class="modal-band-error" id="bandError"></div>
    </div>
    <div class="modal-foot">
      <span class="cmd-state" id="bandCmdState">待下发</span>
      <button class="btn" id="bandReset">重置</button>
      <button class="btn primary" id="bandSave">保存并下发</button>
    </div>
  </div>
</div>

<div id="constMask" class="modal-mask">
  <div class="modal" style="width:450px">
    <div class="modal-head"><span id="constTitle">星座图</span><span class="modal-close" id="constClose">✕</span></div>
    <div class="modal-body" style="padding:16px 17px 14px;">
      <div class="const-info" id="constInfo"></div>
      <canvas id="constCanvas" style="margin:0 auto;display:block;border:1px solid var(--border-color);border-radius:var(--radius);"></canvas>
    </div>
  </div>
</div>

<div id="collectMask" class="modal-mask">
  <div class="modal" style="width:460px">
    <div class="modal-head">通道采集配置<span class="modal-close" id="collectClose">✕</span></div>
    <div class="modal-body">
      <div class="form-row"><label>通道号</label><input id="cChannel" disabled></div>
      <div class="form-row"><label>解调采集</label>
        <label class="switch"><input type="checkbox" id="cDemod"><span class="track"></span><span class="switch-label">开启解调采集</span></label>
      </div>
      <div class="form-row"><label>译码采集</label>
        <label class="switch"><input type="checkbox" id="cDecode"><span class="track"></span><span class="switch-label">开启译码采集</span></label>
      </div>
      <div class="form-row"><label>DDC采集</label>
        <label class="switch"><input type="checkbox" id="cDdc"><span class="track"></span><span class="switch-label">开启DDC采集</span></label>
      </div>
      <div class="form-row"><label>路径配置</label><input id="cPath" type="text" placeholder="/data/channel"></div>
      <div class="form-row"><label>文件名配置</label><input id="cFilename" type="text" placeholder="CH0_20240101"></div>
      <div class="form-row"><label>存储模式</label>
        <div class="inline">
          <label class="radio"><input type="radio" name="cStore" value="size" id="cStoreSize">按大小</label>
          <input id="cSizeGB" type="number" class="mini" value="10" min="1"><span class="unit">GB</span>
          <label class="radio"><input type="radio" name="cStore" value="time" id="cStoreTime">按时间</label>
          <input id="cTimeMin" type="number" class="mini" value="30" min="1"><span class="unit">分钟</span>
        </div>
      </div>
    </div>
    <div class="modal-foot">
      <button class="btn" id="collectCancel">取消</button>
      <button class="btn" id="collectKeep">保持</button>
      <button class="btn primary" id="collectStart">采集</button>
    </div>
  </div>
</div>

<div id="listMask" class="modal-mask">
  <div class="modal" style="width:600px">
    <div class="modal-head">红白名单配置<span class="modal-close" id="listClose">✕</span></div>
    <div class="modal-body">
      <div class="list-section red">
        <div class="list-section-head">
          <span class="list-section-title">红名单</span>
          <span class="list-count" id="redCount">0 项</span>
        </div>
        <div class="list-table-wrap">
          <table id="redListTable">
            <thead><tr><th>序号</th><th>中心频点(kHz)</th><th>射频通道号</th><th>载波类型</th><th>操作</th></tr></thead>
            <tbody></tbody>
          </table>
        </div>
      </div>
      <div class="list-section white">
        <div class="list-section-head">
          <span class="list-section-title">白名单</span>
          <span class="list-count" id="whiteCount">0 项</span>
        </div>
        <div class="list-table-wrap">
          <table id="whiteListTable">
            <thead><tr><th>序号</th><th>中心频点(kHz)</th><th>射频通道号</th><th>载波类型</th><th>操作</th></tr></thead>
            <tbody></tbody>
          </table>
        </div>
      </div>
    </div>
    <div class="modal-foot">
      <button class="btn" id="listCloseBtn">关闭</button>
    </div>
  </div>
</div>

<!-- 侦察底数新增/编辑弹窗 -->
<div id="scoutMask" class="modal-mask">
  <div class="modal" style="width:560px">
    <div class="modal-head"><span id="scoutModalTitle">新增侦察底数</span><span class="modal-close" id="scoutClose">✕</span></div>
    <div class="modal-body">
      <div class="form-row"><label>中心频点</label><input id="sFreq" type="number" step="any"><select aria-label="中心频点单位" data-freq-unit="sFreq"><option>Hz</option><option selected>kHz</option><option>MHz</option></select></div>
      <div class="form-row"><label>带宽</label><input id="sBw" type="number" step="any"><select aria-label="带宽单位" data-freq-unit="sBw"><option>Hz</option><option selected>kHz</option><option>MHz</option></select></div>
      <div class="form-row"><label>符号速率(kbps)</label><input id="sSym" type="number" step="1"></div>
      <div class="form-row"><label>载波类型</label>
        <select id="sCarrier">
          <option>BPSK</option><option>QPSK</option><option>8PSK</option><option>16APSK</option><option>16QAM</option><option>未知</option>
        </select>
      </div>
      <div class="form-row"><label>信道规格</label><input id="sSpec" type="text" placeholder="如 ABCD-I"></div>
      <div class="form-row"><label>帧类型</label><input id="sFrame" type="text" placeholder="如 ITA / AH / 未知"></div>
      <div class="form-row"><label>信噪比(dB)</label><input id="sSnr" type="number" step="0.1"></div>
      <div class="form-row"><label>电平(dB)</label><input id="sLevel" type="number" step="1"></div>
      <div class="form-row"><label>射频通道号</label><select id="sRf"></select></div>
      <div class="form-row"><label>识别状态</label>
        <select id="sStatus"><option>等待</option><option>识别中</option><option>已识别</option></select>
      </div>
      <div class="form-row"><label>备注</label><input id="sNote" type="text" placeholder="备注信息"></div>
    </div>
    <div class="modal-foot">
      <button class="btn" id="scoutCancel">取消</button>
      <button class="btn primary" id="scoutOk">保存</button>
    </div>
  </div>
</div>

<div id="pktDrawerMask" class="drawer-mask">
  <aside class="drawer">
    <div class="drawer-head">阅报详情<span class="modal-close" id="pktDrawerClose">✕</span></div>
    <div class="drawer-body" id="pktDrawerBody"></div>
  </aside>
</div>
</div>

<!-- 连接状态轻提示：业务数据区在后端不可用时保持为空 -->
<Teleport to="body">
  <div v-if="conn.toast" id="connToast" :class="['conn-toast', conn.toast.kind]" role="status">{{ conn.toast.text }}</div>
</Teleport>

<!-- 全局加载遮罩：teleport 到 body，页签切换 / 首屏进入时显示 -->
<GlobalLoading/>
</template>
<script setup>
import Recon from "./pages/Recon.vue"
import Operations from "./pages/Operations.vue"
import Records from "./pages/Records.vue"
import Channels from "./pages/Channels.vue"
import Acquisition from "./pages/Acquisition.vue"
import Audit from "./pages/Audit.vue"
import Help from "./pages/Help.vue"
import Login from "./pages/Login.vue"
import GlobalLoading from "./GlobalLoading.vue"
import {computed, nextTick, onMounted, ref, watchEffect} from "vue"
import {ElMessageBox} from "element-plus"
import {ElTabs, ElTabPane} from "element-plus"
import {startSession, activePage, setActivePage} from "./session"
import {startLoading, stopLoading} from "./useGlobalLoading"
import {auth} from "./auth"
import {conn} from "./connection"

const pad2Chip = n => String(n).padStart(2, '0')
function formatConnTime(ts) {
  if (!ts) return ''
  const d = new Date(ts)
  return `${pad2Chip(d.getHours())}:${pad2Chip(d.getMinutes())}:${pad2Chip(d.getSeconds())}`
}
/* 顶栏连接芯片：真实反映后端连接状态，替代原写死的“设备在线” */
const chip = computed(() => {
  if (conn.boot === 'checking' || conn.phase === 'connecting') {
    return {cls: 'is-connecting', text: '正在连接后端…', title: '正在与后端服务同步首屏数据'}
  }
  if (conn.boot === 'blocked' || conn.phase === 'offline') {
    const since = formatConnTime(conn.offlineSince)
    return {
      cls: 'is-offline',
      text: since ? `连接中断 · 自动重连中（自 ${since}）` : '连接中断 · 自动重连中',
      title: '后端服务不可用，业务数据已清空；后端恢复后将自动重连并重新加载'
    }
  }
  const lastData = formatConnTime(conn.lastDataAt)
  return {
    cls: 'is-online',
    text: '设备在线',
    title: lastData ? `后端连接正常；最近实时数据到达 ${lastData}` : '后端连接正常，等待实时数据推送'
  }
})
/* 顶部页签：名称与后台模块一一对应 */
const navTabs = [
  {page: 'page1', label: '自动侦察'},
  {page: 'pageChannel', label: '通道控守'},
  {page: 'pageScout', label: '侦察底数管理'},
  {page: 'pageAcq', label: '采集配置'},
  {page: 'page2', label: '运维运控'},
  {page: 'pageAudit', label: '日志审计'},
  {page: 'pageHelp', label: '帮助'}
]
const authed = ref(auth.logged)
/* 会话恢复完成前先隐藏外壳，避免刷新时先闪出默认页签 */
const shellReady = ref(!auth.logged)
let booted = false
/* 页签切换：等价于路由切换，遮罩覆盖切换后的首帧渲染 */
function onTabChange(page){
  if(page === activePage.value) return
  setActivePage(page)
}
function bootSession(){
  if(booted)return
  booted = true
  startLoading('session', '正在载入工作台…')
  startSession()
  shellReady.value = true
  requestAnimationFrame(() => stopLoading('session'))
}
function onLogin(){
  /* 从登录页进入时外壳必须先隐藏，等 bootSession 恢复完页签再显示 */
  if(!booted){
    shellReady.value = false
    authed.value = true
    nextTick(bootSession)
    return
  }
  authed.value = true
}
async function logout(){
  try{
    await ElMessageBox.confirm('退出后需要重新进行身份核验，确定退出登录？','退出确认',{
      confirmButtonText:'退出',cancelButtonText:'取消',type:'warning'
    })
  }catch{return}
  auth.logout()
  authed.value = false
}
const dark = ref(localStorage.getItem('demodulator-theme') === 'dark')
/* 顶栏北京时间：固定 UTC+8，不随本机时区变化 */
const bjTime = ref('')
const pad2 = n => String(n).padStart(2, '0')
function tickBeijing(){
  const d = new Date(Date.now() + (new Date().getTimezoneOffset() + 480) * 60000)
  bjTime.value = `${d.getFullYear()}-${pad2(d.getMonth() + 1)}-${pad2(d.getDate())} ${pad2(d.getHours())}:${pad2(d.getMinutes())}:${pad2(d.getSeconds())}`
}
tickBeijing()
setInterval(tickBeijing, 1000)
watchEffect(() => {
  document.documentElement.classList.toggle('dark-theme', dark.value)
  document.documentElement.classList.toggle('dark', dark.value)
  localStorage.setItem('demodulator-theme', dark.value ? 'dark' : 'light')
})
onMounted(() => { if (authed.value) bootSession() })
</script>
