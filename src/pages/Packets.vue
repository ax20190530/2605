<template>
    <div class="panel">
      <div class="panel-head">
        <span class="panel-title">阅报查询</span>
        <div class="pkt-toolbar">
          <input type="text" id="pktKeyword" placeholder="关键字（名称 / IP / MAC / 协议 / 终端ID）...">
          <span class="pkt-sep">时间范围</span>
          <input type="date" id="pktStart" title="开始日期">
          <span class="pkt-sep">~</span>
          <input type="date" id="pktEnd" title="结束日期">
          <select id="pktProto" aria-label="协议类型筛选">
            <option value="">全部协议</option>
            <option value="flat">明文协议</option>
            <option value="esp">IPsec ESP</option>
          </select>
          <select id="pktAnomaly" aria-label="异常筛选">
            <option value="">全部状态</option>
            <option value="序号跳变">序号跳变</option>
            <option value="重放">重放</option>
          </select>
          <button class="btn small" id="pktQueryBtn">查询</button>
          <button class="btn small" id="pktResetBtn">重置</button>
          <button class="btn small" id="pktHistoryBtn">历史阅报</button>
        </div>
        <span class="hint auto" id="pktCount"></span>
      </div>
      <div class="table-wrap">
        <table id="packetTable">
          <thead>
            <tr>
              <th>时间</th><th>频点(kHz)</th><th>名称</th><th>应用协议</th><th>终端端口</th><th>目标MAC</th><th>目标IP地址</th><th>目标端口号</th>
              <th>传输层协议</th><th>源MAC</th><th>源IP地址</th><th>源端口号</th><th>调制解调器</th><th>终端ID</th>
              <th>SPI</th><th>序列号</th><th>异常</th>
            </tr>
          </thead>
          <tbody></tbody>
        </table>
      </div>
      <div v-if="pktPager.visible" id="pktPager" class="scout-pager">
        <el-pagination
          :current-page="pktPager.page"
          :page-size="pktPager.size"
          :total="pktPager.total"
          layout="prev, pager, next"
          @current-change="setPktPage"
        />
      </div>
    </div>
  </template>
<script setup>
import {ElPagination} from 'element-plus'
import {pktPager,setPktPage} from '../session'
</script>
<style scoped>
.panel{min-height:0}
.table-wrap{flex:1;min-height:0}
.scout-pager{
  flex:none;display:flex;justify-content:flex-end;align-items:center;
  padding:7px 14px;border-top:1px solid var(--border-soft);
}
</style>
