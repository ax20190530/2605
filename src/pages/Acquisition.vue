<template><section id="pageAcq" class="hidden">
    <div class="acq-layout">
      <div class="acq-main">
        <div class="panel">
          <div class="panel-head">
            <span class="panel-title">采集通道设置</span>
          </div>
          <div class="acq-list" id="acqList"></div>
        </div>
        <div class="panel">
          <div class="panel-head">
            <span class="panel-title">采集任务列表</span>
          </div>
          <div class="table-wrap">
            <table id="acqTaskTable">
              <thead>
                <tr>
                  <th>文件名</th><th>大小</th><th>采集时长</th><th>存储地址</th>
                  <th>中心频点(kHz)</th><th>带宽(kHz)</th><th>采样率(kHz)</th>
                </tr>
              </thead>
              <tbody></tbody>
            </table>
          </div>
        </div>
      </div>
      <aside class="acq-side">
        <div class="panel live-log">
          <div class="panel-head">
            <strong>采集日志</strong>
            <span class="live-state"><i class="live-dot"></i>实时</span>
          </div>
          <ol class="live-list">
            <li v-for="(l,i) in acqLogs" :key="l.time+l.ch+l.op+i">
              <div class="live-meta">
                <time>{{l.time}}</time>
                <b class="acq-res" :class="l.res==='成功'?'ok':'fail'">{{l.res}}</b>
                <span class="live-type">{{l.ch}}</span>
              </div>
              <div class="live-text">{{l.op}}</div>
            </li>
            <li v-if="!acqLogs.length" class="live-empty">暂无采集日志</li>
          </ol>
        </div>
      </aside>
    </div>
  </section></template>

<script setup>
import {acqLogs} from '../session'
</script>

<style scoped>
.acq-layout{flex:1;min-height:0;display:grid;grid-template-columns:minmax(0,1fr) clamp(220px,20%,320px);gap:10px}
.acq-main,.acq-side{min-width:0;min-height:0;display:grid;gap:10px}
.acq-main{grid-template-rows:max-content minmax(0,1fr);overflow:auto}
.acq-main>.panel{min-height:0}
.acq-main>.panel>.table-wrap{flex:1;min-height:0}
#acqTaskTable{min-width:1080px}
#acqTaskTable tbody tr{cursor:default}
#acqTaskTable td:first-child{font-family:var(--font-mono);font-size:11.5px}
.acq-side{grid-template-rows:minmax(0,1fr)}
.live-log{min-height:0}
.live-state{display:inline-flex;align-items:center;gap:5px;margin-left:6px;color:var(--status-success);font-size:11px;font-weight:600;letter-spacing:.04em}
.live-dot{width:6px;height:6px;border-radius:50%;background:var(--status-success);animation:livePulse 1.8s ease-out infinite}
.live-list{flex:1;min-height:0;margin:0;padding:0;list-style:none;overflow:auto}
.live-list li{padding:7px 10px;border-bottom:1px solid var(--border-soft);animation:liveIn .35s ease}
.live-meta{display:flex;align-items:center;gap:6px;font-size:11px}
.live-meta time{color:var(--text-muted);font-variant-numeric:tabular-nums}
.live-type{color:var(--text-sub)}
.live-text{margin-top:2px;font-size:12px;line-height:1.55;color:var(--text-main);overflow-wrap:anywhere}
.live-empty{padding:16px;text-align:center;color:var(--text-muted);font-size:12px}
.acq-res{padding:1px 6px;border-radius:var(--radius-sm);font-size:10.5px;font-weight:600;font-family:var(--font-mono)}
.acq-res.ok{background:var(--status-success-soft);color:var(--status-success)}
.acq-res.fail{background:var(--status-danger-soft);color:var(--status-danger)}
@keyframes liveIn{from{opacity:0;transform:translateY(-4px)}to{opacity:1;transform:none}}
@keyframes livePulse{0%{box-shadow:0 0 0 0 rgba(46,160,67,.45)}70%{box-shadow:0 0 0 6px rgba(46,160,67,0)}100%{box-shadow:0 0 0 0 rgba(46,160,67,0)}}
@media(prefers-reduced-motion:reduce){.live-dot,.live-list li{animation:none}}
@media(max-width:900px){.acq-layout{grid-template-columns:1fr}}
</style>
