<template><section id="page1">
    <div class="recon-layout"><div class="recon-main">
    <SpectrumPanel v-if="enabledBands.length" fill :channels="enabledBands"/>
    <div v-else class="panel spectrum-empty">请启用至少一个通道，频段配置在通道配置弹框中保存后将在此显示频谱。</div>

    <div class="panel zc-panel">
      <div class="panel-head">
        <span class="panel-title">自动侦察结果</span>
        <button class="btn small" id="bandCfgBtn" style="margin-left:auto;">通道配置</button>
        <button class="btn small" id="showListsBtn" style="margin-left:6px;">红白名单 <span id="listBadge">(红0 / 白0)</span></button>
      </div>
      <div class="table-wrap">
        <table id="signalTable">
          <thead>
            <tr>
              <th>序号</th><th>时间</th><th>载波频率</th><th>带宽(kHz)</th><th>识别状态</th><th>AD通道号</th>
              <th>符号速率(kbps)</th><th>码率</th><th>载波类型</th><th>信道规格</th><th>帧类型</th>
              <th>信噪比(dB)</th><th>电平(dBm)</th>
            </tr>
          </thead>
          <tbody></tbody>
        </table>
      </div>
    </div>
  </div><aside class="panel system-log"><div class="panel-head"><strong>自动侦察日志</strong></div>
      <ol><li v-for="entry in systemLogs" :key="entry"><time>{{entry.time}}</time> <b class="log-level" :class="'lv-'+entry.level.toLowerCase()">{{entry.level}}</b><div>{{entry.content}}</div></li></ol>
    </aside></div>
  </section></template>
<script setup>
import {computed} from 'vue'
import SpectrumPanel from '../SpectrumPanel.vue'
import {systemLogs,bandConfig} from '../session'
import {links} from '../link'
const enabledBands=computed(()=>bandConfig.filter(row=>row.enabled))
const auditLink=computed(()=>links.audit)
</script>
<style scoped>
.recon-layout{flex:1;min-height:0;display:grid;grid-template-columns:minmax(0,1fr) clamp(235px,21vw,340px);gap:10px;align-items:stretch}
.recon-main{display:grid;grid-template-rows:minmax(270px,.95fr) minmax(0,1.05fr);gap:10px;min-width:0;min-height:0}
.zc-panel{min-height:0}.zc-panel .table-wrap{flex:1;min-height:0}
.spectrum-empty{justify-content:center;align-items:center;color:var(--text-muted);font-size:13px}
.system-log{height:100%;min-height:0}.system-log ol{padding:0;margin:0;overflow:auto;flex:1;min-height:0;list-style:none}
.system-log li{padding:8px 10px;border-bottom:1px solid var(--border-soft);line-height:1.5;animation:logIn .3s ease}
.system-log time{color:var(--text-sub)}
.ws-chip{margin-left:auto;display:inline-flex;align-items:center;gap:5px;font-size:10.5px;color:var(--text-muted);white-space:nowrap;font-variant-numeric:tabular-nums}
.ws-chip i{width:5px;height:5px;border-radius:50%;background:var(--status-success);box-shadow:0 0 0 3px rgba(46,160,67,.16)}
.ws-chip[data-state=connecting] i{background:var(--status-warning)}
@keyframes logIn{from{opacity:0;transform:translateY(-3px)}to{opacity:1;transform:none}}
@media(prefers-reduced-motion:reduce){.system-log li{animation:none}}
@media(max-width:1180px){.recon-layout{overflow:auto}.recon-main{grid-template-rows:300px auto}.zc-panel{height:340px}}
@media(max-width:800px){.recon-layout{grid-template-columns:1fr;overflow:auto}.recon-main{grid-template-rows:auto minmax(280px,1fr)}.system-log{height:auto;max-height:240px}}
</style>
