<template><section id="pageAudit" class="hidden">
    <div class="panel">
      <div class="panel-head">
        <span class="panel-title">日志审计</span>
        <div class="log-toolbar">
          <input type="text" id="auditKeyword" placeholder="关键字（内容/类型）...">
          <select id="auditLevel">
            <option value="">全部级别</option>
            <option>INFO</option><option>WARN</option><option>ERROR</option>
          </select>
          <select id="auditType">
            <option value="">全部类型</option>
            <option>硬件状态</option><option>软件状态</option><option>存储</option>
            <option>通道配置</option><option>采集</option><option>频谱配置</option><option>侦察底数</option>
          </select>
          <button class="btn small" id="auditQueryBtn">查询</button>
          <button class="btn small" id="auditResetBtn">重置</button>
          <button v-if="live" class="btn small" id="auditExportBtn" @click="onExport">导出</button>
        </div>
      </div>
      <div class="table-wrap">
        <table id="auditTable">
          <thead>
            <tr><th style="width:170px">时间</th><th style="width:90px">级别</th><th style="width:110px">类型</th><th>内容</th></tr>
          </thead>
          <tbody></tbody>
        </table>
      </div>
      <div v-if="live" class="log-pager">
        <el-pagination
          :current-page="auditPager.page"
          :page-size="auditPager.size"
          :total="auditPager.total"
          layout="prev, pager, next"
          @current-change="setAuditPage"
        />
      </div>
    </div>
  </section></template>

<script setup>
import {ElPagination} from 'element-plus'
import {auditPager,setAuditPage,exportAuditLogs} from '../session'
import {LIVE} from '../api'
const live = LIVE
async function onExport(){
  try { await exportAuditLogs() } catch { /* 失败提示已写入日志 */ }
}
</script>

<style scoped>
.log-pager{
  flex:none;display:flex;justify-content:flex-end;align-items:center;
  padding:7px 14px;border-top:1px solid var(--border-soft);
}
</style>
