<template>
<div class="panel spectrum-panel" :class="{fill,'is-full':full}" ref="panel">
  <div class="panel-head"><strong>频谱信息</strong>
    <label>射频通道 <select v-model.number="rf"><option v-for="ch in channels" :key="ch.id" :value="ch.id">通道 {{ch.id}}</option></select></label>
    <label>中心频点 <FrequencyField label="频谱中心频点" v-model="center"/></label>
    <label>带宽 <FrequencyField label="频谱带宽" v-model="width"/></label>
    <ElButton type="primary" @click="apply">应用</ElButton><span role="status">{{error}}</span>
    <ElButton :aria-expanded="viewer?.waterVisible" @click="viewer?.toggleWater()">{{ viewer?.waterVisible ? '隐藏瀑布图' : '显示瀑布图' }}</ElButton>
    <ElButton @click="fullscreen">{{ full ? '退出全屏' : '全屏' }}</ElButton>
  </div>
  <SpectrumViewer @viewport="syncViewport" external-water-control :initial-water-visible="false" ref="viewer" :options="options" :bands="zcBands" :active-band="selectedSignalId" :height="fill ? '100%' : 'max(380px, min(720px, calc(92vh - 160px)))'"/>
</div>
</template>
<script setup lang="ts">
import {computed, watch, ref,onMounted,onBeforeUnmount} from 'vue'
import {ElButton} from 'element-plus'
import SpectrumViewer from './SpectrumViewer.vue'
import FrequencyField from './FrequencyField.vue'
import {signalsFor,signalsAll,operationLog,selectedSignalId,spectrumRf,sessionReady} from './session'
const panel=ref<HTMLElement>(), viewer=ref<InstanceType<typeof SpectrumViewer>>()
const props=defineProps<{channels:{id:number,start:number,end:number}[];fill?:boolean}>()
const rf=ref(props.channels[0].id)
const channel=computed(()=>props.channels.find(ch=>ch.id===rf.value)||props.channels[0])
watch(()=>props.channels.map(ch=>ch.id),(ids)=>{if(ids.length&&!ids.includes(rf.value))rf.value=ids[0]})
const band=computed(()=>({center:(channel.value.start+channel.value.end)/2,span:channel.value.end-channel.value.start}))
const zcBands=computed(()=>{
 sessionReady.value
 return (signalsAll()||[]).filter(s=>s.rf===rf.value).map(s=>({id:s.id,start:s.freq-s.bw/2,end:s.freq+s.bw/2}))
})
/* 选中自动侦察结果时，频谱自动切换到该条数据的射频通道 */
watch(spectrumRf,id=>{if(id&&props.channels.some(ch=>ch.id===id))rf.value=id})
/* 选中结果后自动放大到该数据的带宽，便于观察波峰与带宽范围 */
watch(selectedSignalId,id=>{
 const s=(signalsAll()||[]).find(x=>x.id===id)
 if(!s)return
 const spanKHz=Math.min(Math.max(s.bw*5,2000),band.value.span*1000)
 center.value=s.freq/1000
 width.value=spanKHz/1000
 error.value=''
 viewer.value?.setWindow(s.freq-spanKHz/2,s.freq+spanKHz/2)
},{flush:'post'})
const center=ref<number|string>(0),width=ref<number|string>(0),error=ref('')
function syncViewport(start:number,end:number){
 center.value=(start+end)/2000;width.value=(end-start)/1000
}
watch(band,range=>{center.value=range.center;width.value=range.span;error.value=''}, {immediate:true})
function apply(){
 const start=Number(center.value)-Number(width.value)/2,end=Number(center.value)+Number(width.value)/2
 if(center.value===''||width.value===''||!(end>start)||start<channel.value.start||end>channel.value.end||
    !viewer.value?.setWindow(start*1000,end*1000)){
   error.value='请选择通道范围内且至少覆盖两个频点的视窗';operationLog('频谱缩放','WARN',error.value);return
 }
 error.value=''
 operationLog('频谱缩放','INFO',`通道 ${rf.value} 视窗中心 ${Number(center.value)*1000} kHz，带宽 ${Number(width.value)*1000} kHz`)
}
const options=computed(()=>({frequencyKHz:Array.from({length:1025},(_,i)=>(band.value.center+(i/1024-.5)*band.value.span)*1000),fps:10,source:String(rf.value),levelRange:[-105,0]}))
const full=ref(false)
let restoreWater=false
watch(full,on=>{
 if(on){
   restoreWater=!!viewer.value?.waterVisible
   if(!restoreWater)viewer.value?.toggleWater()
 }else if(viewer.value?.waterVisible!==restoreWater)viewer.value?.toggleWater()
})
function fullscreen(){full.value=!full.value}
function onKeydown(e:KeyboardEvent){if(e.key==='Escape'&&full.value)full.value=false}
onMounted(()=>document.addEventListener('keydown',onKeydown))
onBeforeUnmount(()=>document.removeEventListener('keydown',onKeydown))
let timer:number,sequence=0
/* 在主峰两侧叠加次峰，并在通道频段内模拟多处杂散波峰 */
const peaks=computed(()=>{
 const list=signalsFor(rf.value)
 const spurs=list.flatMap(s=>[-2.05,-1.3,1.35,2.1].map((k,j)=>({
   freq:s.freq+k*s.bw,
   bw:Math.max(s.bw*0.35,60),
   level:s.level-8-j*3
 })))
 const b=band.value,start=b.center-b.span/2
 const spurGrid=[[0.12,0.018,-72],[0.27,0.012,-78],[0.44,0.02,-74],[0.61,0.01,-82],[0.78,0.016,-76],[0.9,0.012,-80]]
   .map(([k,w,lv])=>({freq:(start+k*b.span)*1000,bw:b.span*1000*w,level:lv}))
 return list.concat(spurs,spurGrid)
})
onMounted(()=>{timer=window.setInterval(()=>{
 if(!panel.value?.getClientRects().length)return
 const signals=peaks.value
 const amplitudes=options.value.frequencyKHz.map(f=>signals.reduce((level,s)=>Math.max(level,s.level-8*((f-s.freq)/Math.max(s.bw,60))**2),-96+Math.random()*2))
 viewer.value?.pushFrame({sequence:++sequence,timestampMs:Date.now(),amplitudes})
},100)})
onBeforeUnmount(()=>clearInterval(timer))
</script>
<style scoped>
.spectrum-panel.fill{height:100%;min-height:0}
.spectrum-panel.is-full{position:fixed;inset:0;z-index:2000;margin:0;border:none;border-radius:0;box-shadow:none}
.spectrum-panel.fill>.panel-head{flex-wrap:wrap;padding-top:5px;padding-bottom:5px}
.spectrum-panel.fill :deep(.spectrum-viewer){flex:1 1 auto;min-height:0}
</style>
