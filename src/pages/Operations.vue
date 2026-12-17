<template><section id="page2" class="hidden"><div class="ops-layout"><div class="ops-main">
    <div class="ops-tabs">
      <button class="ops-tab" :class="{active:tab==='device'}" @click="tab='device'">设备监控</button>
      <button class="ops-tab" :class="{active:tab==='data'}" @click="tab='data'">数据管理配置</button>
    </div>
    <div id="opsDevice" class="ops-panel" v-show="tab==='device'">
      <div class="panel">
        <div class="panel-head">
          <span class="panel-title">硬件状态</span>
          <span class="hint auto">服务器硬件与信号处理设备运行状态实时监视</span>
          <span class="selfcheck-result" id="selfCheckResult">尚未执行统一自检</span>
          <button class="btn small primary" id="selfCheckBtn">统一自检</button>
        </div>
        <div class="hw-groups" id="hwGrid"></div>
      </div>
      <div class="panel">
        <div class="panel-head">
          <span class="panel-title">软件状态</span>
        </div>
        <div class="table-wrap">
          <table id="swTable">
            <thead>
              <tr>
                <th>软件名称</th><th>状态</th><th>启动时间</th><th>运行时长</th>
                <th>CPU占用</th><th>内存占用</th><th>操作</th>
              </tr>
            </thead>
            <tbody></tbody>
          </table>
        </div>
      </div>
    </div>
    <div id="opsData" class="ops-panel" v-show="tab==='data'">
      <div class="panel" id="storePanel">
        <div class="panel-head">
          <span class="panel-title">数据存储</span>
          <span class="hint auto">日志数据与系统数据的保留策略</span>
          <label class="switch store-switch" v-if="storageLoaded">
            <input type="checkbox" v-model="storeOn">
            <span class="track"></span><span class="switch-label">{{storeOn?'已开启':'已关闭'}}</span>
          </label>
        </div>
        <div class="storage-body" v-if="storageLoaded">
          <div class="storage-cards">
            <div class="storage-card" v-for="g in storageGroups" :key="g.title">
              <div class="storage-card-head">
                <span class="storage-card-title">{{g.title}}</span>
                <span class="storage-card-note">{{g.note}}</span>
              </div>
              <div class="storage-row" v-for="f in g.fields" :key="f.key">
                <span class="storage-label">{{f.label}}</span>
                <div class="stepper">
                  <button type="button" :aria-label="'减少'+f.label" @click="step(f.key,-1)" :disabled="!storeOn">−</button>
                  <input type="number" :aria-label="g.title+f.label" v-model.number="store[f.key]" :disabled="!storeOn">
                  <button type="button" :aria-label="'增加'+f.label" @click="step(f.key,1)" :disabled="!storeOn">+</button>
                </div>
                <span class="storage-unit">/ {{f.unit}}</span>
              </div>
            </div>
          </div>
          <div class="storage-actions">
            <span class="storage-tip">参数调整后需点击「应用」生效</span>
            <button class="btn" @click="resetStore">恢复为默认</button>
            <button class="btn primary" :disabled="!storeOn" @click="applyStore">应用</button>
          </div>
        </div>
      </div>
      <div class="panel" id="rfPanel">
        <div class="panel-head">
          <span class="panel-title">AD配置</span>
          <span class="hint auto">本振、频偏、增益、倒谱按通道独立配置，支持全选</span>
        </div>
        <LinkBar k="command" note="配置参数通过 TCP 指令通道下发至设备" />
        <div class="rf-body" v-if="rfLoaded">
          <div class="rf-table-wrap">
            <table id="rfTable">
              <thead>
                <tr>
                  <th class="rf-check"><label class="radio"><input type="checkbox" id="rfAll" v-model="rfAll"><span>全选</span></label></th>
                  <th>通道</th><th>本振(MHz)</th><th>频偏(Hz)</th><th>增益(dB)</th><th>倒谱</th>
                </tr>
              </thead>
              <tbody>
                <tr v-for="c in rfChannels" :key="c.ch">
                  <td class="rf-check"><input type="checkbox" :aria-label="'通道'+c.ch+'启用'" v-model="c.on"></td>
                  <td>通道 {{c.ch}}</td>
                  <td><input type="number" :aria-label="'通道'+c.ch+'本振'" v-model.number="c.lo" :disabled="!c.on" step="any"></td>
                  <td><input type="number" :aria-label="'通道'+c.ch+'频偏'" v-model.number="c.freqOffset" :disabled="!c.on" step="1"></td>
                  <td><input type="number" :aria-label="'通道'+c.ch+'增益'" v-model.number="c.gain" :disabled="!c.on" step="0.5"></td>
                  <td class="rf-cep">
                    <label class="switch">
                      <input type="checkbox" :aria-label="'通道'+c.ch+'倒谱'" v-model="c.cepstrum" :disabled="!c.on">
                      <span class="track"></span><span class="switch-label">{{c.cepstrum?'开':'关'}}</span>
                    </label>
                  </td>
                </tr>
              </tbody>
            </table>
          </div>
          <div class="rf-actions">
            <span class="hint">已启用 {{rfOnCount}} / {{rfChannels.length}} 路</span>
            <button class="btn" @click="resetRf">恢复为默认</button>
            <button class="btn primary" @click="applyRf">应用</button>
          </div>
        </div>
      </div>
    </div>
  </div><aside class="ops-side"><div class="panel">
      <div class="panel-head">
        <span class="panel-title">服务器状态日志</span>
      </div>
      <div class="table-wrap">
        <table id="stateLogTable">
          <thead>
            <tr><th>时间</th><th>对象</th><th>类型</th><th>参数</th><th>结果</th></tr>
          </thead>
          <tbody></tbody>
        </table>
      </div>
    </div></aside></div></section></template>

<script setup>
import {ref,reactive,computed,onMounted,watch} from 'vue'
import LinkBar from '../LinkBar.vue'
import {operationLog,sessionReady} from '../session'
import {markCommand} from '../link'
import {LIVE,opsApi} from '../api'
import {conn} from '../connection'

const tab = ref('device')

/* 数据存储：保留时间与检查周期（天 / 分）——初始为空，只展示后端返回的配置 */
const DEFAULTS = { logKeep:30, logCheck:1440, dataKeep:3, dataCheck:1440 }
const storageLoaded = ref(false)
const storeOn = ref(false)
const store = reactive({ logKeep:null, logCheck:null, dataKeep:null, dataCheck:null })
const storageFields = [
  { key:'logKeep',   label:'日志保留时间', unit:'天' },
  { key:'logCheck',  label:'检查周期',     unit:'分' },
  { key:'dataKeep',  label:'系统数据保留时间', unit:'天' },
  { key:'dataCheck', label:'检查周期',     unit:'分' }
]
const storageGroups = [
  { title:'日志数据', note:'系统运行日志 / 操作日志', fields:[storageFields[0], storageFields[1]] },
  { title:'系统数据', note:'业务运行与解调数据',       fields:[storageFields[2], storageFields[3]] }
]

function step(key, delta) {
  const min = key.endsWith('Check') ? 1 : 1
  store[key] = Math.max(min, (Number(store[key]) || 0) + delta)
}
async function applyStore() {
  if (LIVE) {
    try {
      const result = await opsApi.applyStorage({
        storeOn: storeOn.value, logKeep: store.logKeep, logCheck: store.logCheck,
        dataKeep: store.dataKeep, dataCheck: store.dataCheck
      })
      if (result?.config) {
        storeOn.value = result.config.storeOn !== false
        store.logKeep = result.config.logKeep
        store.logCheck = result.config.logCheck
        store.dataKeep = result.config.dataKeep
        store.dataCheck = result.config.dataCheck
      }
      operationLog('数据管理','INFO', result?.message || '数据存储配置已应用')
    } catch (err) {
      operationLog('数据管理','WARN',`数据存储配置应用失败：${err?.message || '后端接口不可用'}`)
    }
    return
  }
  operationLog('数据管理','INFO',
    `数据存储配置已应用：日志保留 ${store.logKeep} 天 / 检查周期 ${store.logCheck} 分，系统数据保留 ${store.dataKeep} 天 / 检查周期 ${store.dataCheck} 分`)
}
async function resetStore() {
  if (LIVE) {
    try {
      const result = await opsApi.resetStorage()
      if (result?.config) {
        storeOn.value = result.config.storeOn !== false
        Object.assign(store, {
          logKeep: result.config.logKeep, logCheck: result.config.logCheck,
          dataKeep: result.config.dataKeep, dataCheck: result.config.dataCheck
        })
      }
      operationLog('数据管理','INFO', result?.message || '数据存储参数已恢复为默认值')
    } catch (err) {
      operationLog('数据管理','WARN',`恢复默认失败：${err?.message || '后端接口不可用'}`)
    }
    return
  }
  Object.assign(store, DEFAULTS)
  operationLog('数据管理','INFO','数据存储参数已恢复为默认值')
}

/* AD配置：本振、频偏、增益、倒谱按 8 个通道独立配置——初始为空，只展示后端返回的配置 */
const RF_DEFAULT = { lo:2450, freqOffset:0, gain:0, cepstrum:false }
const rfLoaded = ref(false)
const rfChannels = reactive([])
const rfAll = computed({
  get: () => rfChannels.every(c => c.on),
  set: v => rfChannels.forEach(c => { c.on = v })
})
const rfOnCount = computed(() => rfChannels.filter(c => c.on).length)

async function applyRf() {
  const on = rfChannels.filter(c => c.on)
  if (LIVE) {
    try {
      const result = await opsApi.applyRf(rfChannels.map(c => ({
        ch: c.ch, enabled: c.on, lo: c.lo, freqOffset: c.freqOffset, gain: c.gain, cepstrum: c.cepstrum
      })))
      if (Array.isArray(result?.configs)) {
        result.configs.forEach(cfg => {
          const target = rfChannels.find(c => c.ch === cfg.ch)
          if (target) {
            target.on = cfg.enabled !== false
            target.lo = cfg.lo
            target.freqOffset = cfg.freqOffset ?? 0
            target.gain = cfg.gain
            target.cepstrum = !!cfg.cepstrum
          }
        })
      }
      if (result?.command) markCommand(result.command.state || 'ok', result.command.message || '射频配置下发成功')
      operationLog('射频配置','INFO', result?.message || '射频配置已应用')
    } catch (err) {
      operationLog('射频配置','WARN',`射频配置应用失败：${err?.message || '后端接口不可用'}`)
    }
    return
  }
  operationLog('射频配置','INFO', on.length
    ? `射频配置已应用：${on.map(c => `通道${c.ch} 本振 ${c.lo} MHz / 频偏 ${c.freqOffset ?? 0} Hz / 增益 ${c.gain} dB / 倒谱 ${c.cepstrum ? '开' : '关'}`).join('，')}`
    : '射频配置已应用：无启用通道')
  /* 经 TCP 指令通道下发至设备 */
  markCommand('sending', '射频配置下发中')
  setTimeout(() => markCommand('ok', `射频配置下发成功（${on.length} 路）`), 600)
}
async function resetRf() {
  try {
    const configs = await opsApi.resetRf()
    if (Array.isArray(configs)) {
      rfChannels.splice(0, rfChannels.length, ...configs.map(cfg => ({
        ch: cfg.ch, on: cfg.enabled !== false, lo: cfg.lo, freqOffset: cfg.freqOffset ?? 0, gain: cfg.gain, cepstrum: !!cfg.cepstrum
      })))
    }
  } catch (err) {
    console.warn(`[射频配置] 恢复默认失败：${err?.message || '后端接口不可用'}`)
  }
}

/* 读取后端数据管理配置（存储 / 射频）；后端不可用时对应区域保持为空 */
let liveLoaded = false
async function loadLiveConfig() {
  try {
    const cfg = await opsApi.storageConfig()
    if (cfg) {
      storeOn.value = cfg.storeOn !== false
      store.logKeep = cfg.logKeep ?? null
      store.logCheck = cfg.logCheck ?? null
      store.dataKeep = cfg.dataKeep ?? null
      store.dataCheck = cfg.dataCheck ?? null
      storageLoaded.value = true
    } else {
      storageLoaded.value = false
    }
  } catch (err) {
    storageLoaded.value = false
    console.warn(`[数据管理] 配置读取失败：${err?.message || '后端接口不可用'}`)
  }
  try {
    const configs = await opsApi.rfConfigs()
    if (Array.isArray(configs)) {
      rfChannels.splice(0, rfChannels.length, ...configs.map(cfg => ({
        ch: cfg.ch, on: cfg.enabled !== false, lo: cfg.lo, freqOffset: cfg.freqOffset ?? 0, gain: cfg.gain, cepstrum: !!cfg.cepstrum
      })))
      rfLoaded.value = true
    } else {
      rfChannels.splice(0, rfChannels.length)
      rfLoaded.value = false
    }
  } catch (err) {
    rfChannels.splice(0, rfChannels.length)
    rfLoaded.value = false
    console.warn(`[射频配置] 读取失败：${err?.message || '后端接口不可用'}`)
  }
}

function clearOpsData() {
  storageLoaded.value = false
  rfLoaded.value = false
  storeOn.value = false
  Object.assign(store, { logKeep:null, logCheck:null, dataKeep:null, dataCheck:null })
  rfChannels.splice(0, rfChannels.length)
}

onMounted(() => {
  const stop = watch(sessionReady, ready => {
    if (!ready || liveLoaded) return
    liveLoaded = true
    stop()
    loadLiveConfig()
  }, {immediate: true})
  watch(() => conn.phase, (phase, prev) => {
    if (phase === 'offline') clearOpsData()
    else if (phase === 'online' && prev === 'offline') loadLiveConfig()
  })
})
</script>

<style scoped>
.ops-tabs{display:flex;align-items:center;gap:6px;min-width:0}
.ops-tab{
  padding:5px 16px;border:1px solid var(--border-color);border-radius:var(--radius-sm);
  background:var(--panel-bg);color:var(--text-sub);font-size:12.5px;font-family:inherit;
  cursor:pointer;transition:color .15s,background .15s,border-color .15s;
}
.ops-tab:hover{border-color:var(--brand-color);color:var(--brand-color)}
.ops-tab.active{border-color:var(--brand-color);background:var(--brand-soft);color:var(--brand-color);font-weight:600}
.store-switch{margin-left:auto}
.rf-body{display:flex;flex-direction:column;gap:7px;padding:8px 14px 10px;flex:1;min-height:0;overflow:hidden}
.rf-table-wrap{flex:1;min-height:0;border:1px solid var(--border-soft);border-radius:var(--radius-sm);overflow:auto}
#rfTable .rf-cep{width:110px}
#rfTable .rf-cep .switch{font-size:12px}
#rfTable .rf-cep .switch input:disabled ~ .track{opacity:.45}
#rfTable .rf-cep .switch input:disabled ~ .switch-label{color:var(--text-muted)}
#rfTable{width:100%;height:100%;border-collapse:collapse}
#rfTable th,#rfTable td{padding:3px 10px;text-align:left;font-size:12.5px}
#rfTable th{background:var(--panel2);color:var(--text-sub);font-weight:600;border-bottom:1px solid var(--border-soft)}
#rfTable td{border-bottom:1px solid var(--border-soft)}
#rfTable tbody tr:last-child td{border-bottom:0}
#rfTable .rf-check{width:88px;text-align:center}
#rfTable input[type=checkbox]{accent-color:var(--brand-color);width:13px;height:13px}
#rfTable input[type=number]{width:110px;height:24px;padding:0 8px;font-size:12.5px;font-variant-numeric:tabular-nums}
#rfTable input[type=number]:disabled{background:var(--table-stripe-bg);color:var(--text-muted)}
.rf-actions{display:flex;align-items:center;gap:10px;justify-content:flex-end;flex-wrap:wrap;flex:none}
.rf-actions .hint{margin-right:auto;color:var(--text-muted);font-size:11.5px}
.storage-body{display:flex;flex-direction:column;gap:8px;padding:8px 14px}
.storage-cards{display:grid;grid-template-columns:repeat(2,minmax(0,1fr));gap:12px}
.storage-card{
  display:flex;flex-direction:column;gap:6px;min-width:0;
  border:1px solid var(--border-soft);border-radius:var(--radius);padding:6px 12px 8px;
  background:var(--panel-bg);
}
.storage-card-head{display:flex;align-items:baseline;gap:9px;flex-wrap:wrap}
.storage-card-title{font-size:12.5px;font-weight:600;color:var(--text-main)}
.storage-card-title::before{content:'';display:inline-block;width:3px;height:10px;border-radius:2px;background:var(--brand-color);margin-right:7px;vertical-align:0}
.storage-card-note{color:var(--text-muted);font-size:11.5px}
.storage-row{display:flex;align-items:center;gap:12px;flex-wrap:wrap}
.storage-label{flex:1;min-width:96px;color:var(--text-sub);font-size:12.5px}
.storage-unit{flex:none;color:var(--text-muted);font-size:11.5px}
.stepper{display:inline-flex;align-items:center;border:1px solid var(--border-color);border-radius:var(--radius-sm);overflow:hidden;background:var(--input-bg)}
.stepper button{width:28px;height:28px;border:0;background:var(--panel-bg);color:var(--text-sub);font-size:15px;line-height:1;cursor:pointer;font-family:inherit}
.stepper button:hover:not(:disabled){background:var(--brand-soft);color:var(--brand-color)}
.stepper button:disabled{opacity:.4;cursor:not-allowed}
.stepper input{
  width:70px;height:28px;border:0;border-left:1px solid var(--border-color);border-right:1px solid var(--border-color);
  background:transparent;text-align:center;font-size:13px;color:var(--text-main);
  font-family:inherit;font-variant-numeric:tabular-nums;
}
.stepper input:disabled{color:var(--text-muted)}
.storage-actions{display:flex;align-items:center;gap:10px;justify-content:flex-end;flex-wrap:wrap}
.storage-tip{margin-right:auto;color:var(--text-muted);font-size:11.5px}
@media(max-width:1100px){.storage-cards{grid-template-columns:1fr}}
</style>
