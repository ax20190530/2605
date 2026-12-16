<template>
  <div class="link-bar" :data-state="link.state">
    <span class="link-dot"></span>
    <b class="link-name">{{link.name}}</b>
    <span class="link-proto">{{link.proto}}</span>
    <span class="link-host mono">{{link.endpoint}}</span>
    <span class="link-meta">{{meta}}</span>
    <span class="link-note" v-if="note">{{note}}</span>
  </div>
</template>

<script setup>
import {computed} from 'vue'
import {links} from './link'

const props = defineProps({
  k:{type:String,required:true},
  note:{type:String,default:''}
})
const link = computed(() => links[props.k])
const meta = computed(() => {
  const l = link.value
  if (props.k === 'command') {
    const label = { idle:'待下发', sending:'下发中', ok:'下发成功', error:'下发失败' }[l.state] || l.state
    return l.last === '—' ? label : `${label} · ${l.last} · ${l.message}`
  }
  if (l.state === 'idle' || l.state === 'disconnected' || l.state === 'unknown') return '未连接'
  if (props.k === 'scout') return l.count ? `已查询 ${l.count} 次 · 最近 ${l.last}` : '等待查询'
  return l.count ? `已收 ${l.count} 条 · 最后 ${l.last}` : '已连接 · 等待数据'
})
</script>
