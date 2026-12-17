<template><section id="pageChannel" class="hidden"><div class="channel-layout"><div class="channel-main">
    <div class="panel">
      <div class="panel-head">
        <span class="panel-title">控守通道列表</span>
        <div class="mode-switch">
          <span class="tool-label">高速：10MBd~30MBd　　低速：10MBd 以下</span>
        </div>
      </div>
      <div class="table-wrap">
        <table id="channelTable">
          <thead>
            <tr>
              <th>控守通道号</th><th>通道类型</th><th>中心频点(kHz)</th><th>符号速率(kbps)</th><th>码率</th><th>明密状态</th>
              <th>解调状态</th><th>译码状态</th>
              <th>载波类型</th><th>信道规格</th><th>帧类型</th><th>信噪比(dB)</th><th>频偏(Hz)</th>
              <th>误码率</th><th>帧计数</th><th>CRC通过率</th><th>电平(dBm)</th>
              <th>AD通道号</th><th>是否嵌入信道</th><th>是否Transec</th>
            </tr>
          </thead>
          <tbody></tbody>
        </table>
      </div>
    </div>
    <Packets/>
  </div><aside class="channel-side"><div class="panel live-log"><div class="panel-head"><strong>实时日志通知</strong><span class="live-state"><i class="live-dot"></i>实时</span></div>
      <ol class="live-list">
        <li v-for="entry in liveLogs" :key="entry.time+entry.content">
          <div class="live-meta"><time :title="entry.time">{{entry.time.slice(11)}}</time><b class="log-level" :class="'lv-'+entry.level.toLowerCase()">{{entry.level}}</b><span class="live-type">{{entry.type}}</span></div>
          <div class="live-text">{{entry.content}}</div>
        </li>
        <li v-if="!liveLogs.length" class="live-empty">暂无日志</li>
      </ol>
    </div></aside></div></section></template>

<script setup>import {computed} from 'vue';import Packets from './Packets.vue';import {systemLogs} from '../session';const liveLogs=computed(()=>systemLogs.filter(e=>e.api!==false).slice(0,60));</script>
<style scoped>
.channel-layout{flex:1;min-height:0;display:grid;grid-template-columns:minmax(0,1fr) clamp(220px,20%,320px);gap:10px}.channel-main,.channel-side{min-width:0;min-height:0;display:grid;gap:10px;align-content:stretch}.channel-main{grid-template-rows:minmax(0,1.45fr) minmax(0,1fr)}.channel-side{grid-template-rows:minmax(0,1fr)}.channel-main>.panel:last-child{min-height:0}#channelTable tbody tr{cursor:pointer}
.live-log{min-height:0}.live-state{display:inline-flex;align-items:center;gap:5px;margin-left:6px;color:var(--status-success);font-size:11px;font-weight:600;letter-spacing:.04em}.live-dot{width:6px;height:6px;border-radius:50%;background:var(--status-success);animation:livePulse 1.8s ease-out infinite}.live-list{flex:1;min-height:0;margin:0;padding:0;list-style:none;overflow:auto}.live-list li{padding:7px 10px;border-bottom:1px solid var(--border-soft);animation:liveIn .35s ease}.live-meta{display:flex;align-items:center;gap:6px;font-size:11px}.live-meta time{color:var(--text-muted);font-variant-numeric:tabular-nums}.live-meta .log-level{margin-right:0}.live-type{color:var(--text-sub)}.live-text{margin-top:2px;font-size:12px;line-height:1.55;color:var(--text-main);overflow-wrap:anywhere}.live-empty{padding:16px;text-align:center;color:var(--text-muted);font-size:12px}
@keyframes liveIn{from{opacity:0;transform:translateY(-4px)}to{opacity:1;transform:none}}@keyframes livePulse{0%{box-shadow:0 0 0 0 rgba(46,160,67,.45)}70%{box-shadow:0 0 0 6px rgba(46,160,67,0)}100%{box-shadow:0 0 0 0 rgba(46,160,67,0)}}@media(prefers-reduced-motion:reduce){.live-dot,.live-list li{animation:none}}
@media(max-width:800px){.channel-layout{grid-template-columns:1fr}}
</style>