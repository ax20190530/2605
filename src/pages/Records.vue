<template><section id="pageScout" class="hidden">
    <div class="panel">
      <div class="panel-head">
        <span class="panel-title">侦察底数管理</span>
        <div class="pkt-toolbar">
          <input type="text" id="scoutKeyword" placeholder="关键字（频点 / 载波 / 规格 / 帧类型 / 备注）...">
          <select id="scoutList">
            <option value="">全部名单</option>
            <option value="red">红名单</option>
            <option value="white">白名单</option>
            <option value="none">未加入</option>
          </select>
          <button class="btn small" id="scoutQueryBtn">查询</button>
          <button class="btn small" id="scoutResetBtn">重置</button>
          <button class="btn small primary" id="addScoutBtn">＋ 新增记录</button>
        </div>
        <span class="hint auto" id="scoutCount"></span>
      </div>
      <div class="table-wrap">
        <table id="scoutTable">
          <thead>
            <tr>
              <th>序号</th><th>记录时间</th><th>中心频点(kHz)</th><th>带宽(kHz)</th><th>符号速率(kbps)</th>
              <th>载波类型</th><th>信道规格</th><th>帧类型</th><th>信噪比(dB)</th><th>电平(dB)</th>
              <th>AD通道号</th><th>名单状态</th><th>备注</th><th>操作</th>
            </tr>
          </thead>
          <tbody></tbody>
        </table>
      </div>
      <div class="scout-pager" v-if="scoutPager.total > scoutPager.size">
        <el-pagination
          :current-page="scoutPager.page"
          :page-size="scoutPager.size"
          :total="scoutPager.total"
          layout="prev, pager, next"
          @current-change="setScoutPage"
        />
      </div>
    </div>
  </section></template>
<script setup>
import {ElPagination} from 'element-plus'
import {scoutPager,setScoutPage} from '../session'
</script>
<style scoped>
.scout-pager{
  flex:none;display:flex;justify-content:flex-end;align-items:center;
  padding:7px 14px;border-top:1px solid var(--border-soft);
}
</style>
