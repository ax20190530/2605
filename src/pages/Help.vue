<template><section id="pageHelp" class="hidden">
    <div class="panel">
      <div class="panel-head">
        <span class="panel-title">帮助中心</span>
        <div class="help-actions">
          <button class="btn small" type="button" :disabled="editing" @click="startEdit">编辑</button>
          <button class="btn small primary" type="button" :disabled="!editing" @click="saveDoc">保存</button>
          <button class="btn small" type="button" @click="restoreDoc">恢复</button>
        </div>
      </div>
      <div class="help-tabs">
        <button v-for="tab in tabs" :key="tab.key" class="help-tab" :class="{active:active===tab.key}" type="button" @click="switchTab(tab.key)">{{tab.label}}</button>
      </div>
      <div class="help-workbench">
        <div class="help-toolbar" :class="{locked:!editing}" role="toolbar" aria-label="富文本工具栏">
          <div class="tb-group">
            <button class="tb-btn" type="button" title="撤销 (Ctrl/Cmd+Z)" @mousedown.prevent @click="run('undo')">↶</button>
            <button class="tb-btn" type="button" title="重做 (Ctrl/Cmd+Shift+Z)" @mousedown.prevent @click="run('redo')">↷</button>
          </div>
          <span class="tb-sep"></span>
          <select class="tb-select" title="段落样式" :disabled="!editing" @mousedown="remember" @change="setBlock">
            <option value="p">正文</option>
            <option value="h2">标题 1</option>
            <option value="h3">标题 2</option>
            <option value="blockquote">引用</option>
          </select>
          <span class="tb-sep"></span>
          <div class="tb-group">
            <button class="tb-btn" type="button" title="加粗" @mousedown.prevent @click="run('bold')"><b>B</b></button>
            <button class="tb-btn" type="button" title="斜体" @mousedown.prevent @click="run('italic')"><i>I</i></button>
            <button class="tb-btn" type="button" title="下划线" @mousedown.prevent @click="run('underline')"><u>U</u></button>
            <button class="tb-btn" type="button" title="删除线" @mousedown.prevent @click="run('strikeThrough')"><s>S</s></button>
          </div>
          <span class="tb-sep"></span>
          <div class="tb-group">
            <label class="tb-color" title="文字颜色" @mousedown="remember">
              <span class="ico-a" :style="{borderBottomColor:textColor}">A</span>
              <input type="color" v-model="textColor" @change="run('foreColor',textColor)">
            </label>
            <label class="tb-color" title="高亮颜色" @mousedown="remember">
              <span class="ico-hl" :style="{backgroundColor:hlColor}">A</span>
              <input type="color" v-model="hlColor" @change="run('hiliteColor',hlColor)">
            </label>
          </div>
          <span class="tb-sep"></span>
          <div class="tb-group">
            <button class="tb-btn" type="button" title="无序列表" @mousedown.prevent @click="run('insertUnorderedList')">• 列表</button>
            <button class="tb-btn" type="button" title="有序列表" @mousedown.prevent @click="run('insertOrderedList')">1. 列表</button>
          </div>
          <span class="tb-sep"></span>
          <div class="tb-group">
            <button class="tb-btn" type="button" title="左对齐" @mousedown.prevent @click="run('justifyLeft')">左</button>
            <button class="tb-btn" type="button" title="居中" @mousedown.prevent @click="run('justifyCenter')">中</button>
            <button class="tb-btn" type="button" title="右对齐" @mousedown.prevent @click="run('justifyRight')">右</button>
          </div>
          <span class="tb-sep"></span>
          <div class="tb-group">
            <button class="tb-btn" type="button" title="插入链接" @mousedown.prevent @click="addLink">链接</button>
            <button class="tb-btn" type="button" title="插入分割线" @mousedown.prevent @click="run('insertHorizontalRule')">—</button>
            <button class="tb-btn" type="button" title="清除格式" @mousedown.prevent @click="run('removeFormat')">清除格式</button>
          </div>
        </div>
        <div id="helpEditor" ref="editor" :contenteditable="editing" :class="{editing}" spellcheck="false" @input="onInput" @keyup="syncBlock" @mouseup="syncBlock"></div>
        <div class="help-foot">
          <span>共 {{chars}} 字</span>
          <span>{{status}}</span>
          <span class="sp">支持 Ctrl / Cmd + B、I、U 快捷键</span>
        </div>
      </div>
    </div>
  </section></template>
<script setup>
import {nextTick,onMounted,reactive,ref,watch} from 'vue'
import {ElMessageBox} from 'element-plus'
import {sessionReady} from '../session'
import {LIVE,helpApi} from '../api'
import {conn} from '../connection'
const DEFAULTS={
product:`
    <div class="help-section">
      <h3>产品概述</h3>
      <p>信号解调器 V2.2 面向多通道卫星/微波信号侦察与解调场景，提供自动侦察、侦察底数管理、通道配置、阅报查询、采集配置、运维运控、日志审计等能力，支持多制式解调与译码。</p>
    </div>
    <div class="help-section">
      <h3>主要能力</h3>
      <div class="help-grid">
        <div class="help-card"><div class="h">自动侦察</div><div class="p">单频谱视图支持下拉选择通道，实时展示各射频通道频谱与自动侦察结果。</div></div>
        <div class="help-card"><div class="h">侦察底数管理</div><div class="p">对自动侦察结果进行增删改查，支持一键控守与红白名单操作。</div></div>
        <div class="help-card"><div class="h">通道配置</div><div class="p">24 路控守通道（2 路高速、22 路低速），支持参数配置、码率与电平查看、星座图与通道关闭。</div></div>
        <div class="help-card"><div class="h">阅报查询</div><div class="p">按关键字与时间范围检索终端报文，展示协议、IP/MAC、终端 ID 等信息。</div></div>
        <div class="help-card"><div class="h">采集配置</div><div class="p">独立射频采集通道管理，支持 AD/DDC 采集与按大小/时间存储。</div></div>
        <div class="help-card"><div class="h">运维运控</div><div class="p">统一自检、硬件状态监视、软件启动/重启/终止及服务器状态日志。</div></div>
      </div>
    </div>`,
manual:`
    <div class="help-section">
      <h3>自动侦察</h3>
      <ul>
        <li>顶部频谱默认显示通道 1，可通过下拉框选择任意射频通道。</li>
        <li>可设置中心频点与带宽，使用频谱组件工具栏调整视图、保持曲线和瀑布图。</li>
        <li>自动侦察结果展示识别状态（等待/识别中/已识别），行右键可配置通道、查看星座图、管理红白名单。</li>
      </ul>
    </div>
    <div class="help-section">
      <h3>侦察底数管理</h3>
      <ul>
        <li>支持按关键字、名单状态查询自动侦察结果记录，列表支持分页浏览。</li>
        <li>“新增记录”可手工录入；“编辑”可修改记录；“删除”移除记录。</li>
        <li>“一键控守”自动将记录配置到空闲通道；红白名单按钮可加入或移出名单。</li>
      </ul>
    </div>
    <div class="help-section">
      <h3>通道配置</h3>
      <ul>
        <li>速率说明：高速 10MBd~30MBd，低速 10MBd 以下。</li>
        <li>控守列表展示载波类型、信道规格、帧类型、信噪比、电平等信息。</li>
        <li>行右键可进行“通道配置”“星座图”“关闭通道”操作。</li>
        <li>自动侦察结果面板的“通道配置”按钮可打开频段配置弹框，为每个通道设置单次/轮询侦察模式（默认单次）。</li>
      </ul>
    </div>
    <div class="help-section">
      <h3>采集配置</h3>
      <ul>
        <li>卡片顶部开启 DDC采集 或 AD采集 开关后，输入源下拉才可选择天线。</li>
        <li>可配置中心频点与带宽（成对设置）、幅度放大、输出类型与存储路径；采样率随带宽自动联动，不可手动修改。</li>
        <li>底部勾选解调采集 / 译码采集后，可在通道下拉中绑定对应通道。</li>
        <li>配置完成后点击卡片底部“开始采集”启动采集，点击“停止采集”结束采集。</li>
      </ul>
    </div>`
}
const tabs=[{key:'product',label:'产品说明'},{key:'manual',label:'使用说明'}]
/* 帮助内容唯一数据源为后端，后端不可用时保持为空 */
const store=reactive({product:'',manual:''})
const active=ref('product'),status=ref('只读模式，点击「编辑」后可修改'),chars=ref(0)
const textColor=ref('#0d6f96'),hlColor=ref('#fff176')
const editing=ref(false)
const editor=ref(null)
let selRange=null
function load(){
  if(!editor.value)return
  editor.value.innerHTML=store[active.value]
  count()
}
function count(){
  chars.value=(editor.value?.innerText||'').replace(/\s/g,'').length
}
function startEdit(){
  if(editing.value)return
  editing.value=true
  status.value='编辑中，修改完成后点击「保存」落盘'
  nextTick(()=>editor.value?.focus())
}
async function saveDoc(){
  if(!editing.value||!editor.value)return
  const html=editor.value.innerHTML
  try{
    await ElMessageBox.confirm(
      LIVE?'保存后将覆盖服务器上的当前内容，确定保存？':'保存后将覆盖当前内容并写入本地存储，确定保存？',
      '保存确认',{
      confirmButtonText:'保存',cancelButtonText:'取消',type:'warning'
    })
  }catch{return}
  try{
    const doc=await helpApi.saveDoc(active.value,html)
    store[active.value]=doc?.content??html
    editing.value=false
    status.value='已保存至服务器'
  }catch(err){
    status.value='保存失败：'+(err?.message||'后端接口不可用')
  }
}
async function restoreDoc(){
  const changed=editing.value&&editor.value&&editor.value.innerHTML!==store[active.value]
  if(changed){
    try{
      await ElMessageBox.confirm('放弃未保存的修改，恢复到上次保存的内容？','恢复确认',{
        confirmButtonText:'恢复',cancelButtonText:'取消',type:'warning'
      })
    }catch{return}
  }
  try{
    const doc=await helpApi.resetDoc(active.value)
    store[active.value]=doc?.content??''
    editing.value=false
    load()
    status.value='已恢复为默认内容'
  }catch(err){
    status.value='恢复失败：'+(err?.message||'后端接口不可用')
  }
}
function remember(){
  const sel=window.getSelection()
  if(sel?.rangeCount&&editor.value?.contains(sel.anchorNode))selRange=sel.getRangeAt(0).cloneRange()
}
function restore(){
  if(!selRange)return
  const sel=window.getSelection()
  sel.removeAllRanges()
  sel.addRange(selRange)
}
function run(cmd,value=null){
  if(!editing.value)return
  editor.value?.focus()
  restore()
  document.execCommand(cmd,false,value)
  remember()
  count()
}
function onInput(){count()}
function setBlock(e){
  const tag=e.target.value
  if(!editing.value)return
  editor.value?.focus()
  restore()
  document.execCommand('formatBlock',false,tag)
  remember()
  count()
}
function syncBlock(){
  const tag=document.queryCommandValue('formatBlock')
  if(['h2','h3','blockquote'].includes(tag)){
    const sel=document.querySelector('.tb-select')
    if(sel)sel.value=tag
  }
}
function addLink(){
  const url=prompt('请输入链接地址','https://')
  if(!url)return
  run('createLink',url)
}
function switchTab(key){
  if(key===active.value)return
  const dirty=editing.value&&editor.value&&editor.value.innerHTML!==store[active.value]
  editing.value=false
  active.value=key
  selRange=null
  status.value=dirty?'已切换页签，未保存的修改已放弃':'只读模式，点击「编辑」后可修改'
  nextTick(load)
}
let liveLoaded = false
async function loadLiveDocs() {
  try {
    const docs = await helpApi.docs()
    store.product = docs?.product ?? ''
    store.manual = docs?.manual ?? ''
    if (docs?.updatedAt) status.value = `在线内容 · 最近更新 ${docs.updatedAt}`
  } catch (err) {
    store.product = ''
    store.manual = ''
    editing.value = false
    status.value = '后端接口不可用'
  }
  load()
}
onMounted(() => {
  const stop = watch(sessionReady, ready => {
    if (!ready || liveLoaded) return
    liveLoaded = true
    stop()
    loadLiveDocs()
  }, {immediate: true})
  watch(() => conn.phase, (phase, prev) => {
    if (phase === 'offline') {
      store.product = ''
      store.manual = ''
      editing.value = false
      status.value = '后端接口不可用'
      load()
    } else if (phase === 'online' && prev === 'offline') {
      loadLiveDocs()
    }
  })
})
</script>
<style scoped>
.help-actions{display:flex;align-items:center;gap:8px;margin-left:auto}
.help-actions .btn:disabled{opacity:.45;cursor:not-allowed;border-color:var(--border-color);color:var(--text-muted);background:var(--input-bg)}
.help-actions .btn.primary:disabled{opacity:.4;background:var(--brand-color);color:var(--text-on-brand)}
.help-tabs{padding:10px 14px 0}
.help-workbench{flex:1;min-height:0;display:flex;flex-direction:column;margin:10px 14px 14px;border:1px solid var(--border-color);border-radius:var(--radius);overflow:hidden;background:var(--card-bg-color)}
.help-toolbar{display:flex;flex-wrap:wrap;align-items:center;gap:2px;padding:5px 8px;border-bottom:1px solid var(--border-soft);background:var(--input-bg);transition:opacity .2s ease}
.help-toolbar.locked{opacity:.45;pointer-events:none}
.tb-group{display:flex;align-items:center;gap:2px}
.tb-btn{min-width:26px;height:26px;padding:0 6px;display:inline-flex;align-items:center;justify-content:center;font-size:12.5px;color:var(--text-sub);background:transparent;border:1px solid transparent;border-radius:3px;cursor:pointer;white-space:nowrap}
.tb-btn:hover{color:var(--brand-color);background:var(--brand-soft);border-color:var(--brand-glow)}
.tb-btn:active{background:var(--brand-glow)}
.tb-btn b,.tb-btn i,.tb-btn u,.tb-btn s{pointer-events:none}
.tb-btn u{text-underline-offset:2px}
.tb-sep{width:1px;height:15px;margin:0 4px;background:var(--border-color)}
.tb-select{height:26px;padding:0 6px;font-size:12px;color:var(--text-sub);background:var(--panel-bg);border:1px solid var(--border-color);border-radius:3px;cursor:pointer}
.tb-color{position:relative;display:inline-flex;align-items:center;justify-content:center;width:28px;height:26px;border:1px solid transparent;border-radius:3px;cursor:pointer;color:var(--text-sub);font-size:12.5px}
.tb-color:hover{background:var(--brand-soft);border-color:var(--brand-glow);color:var(--brand-color)}
.tb-color input{position:absolute;inset:0;width:100%;height:100%;opacity:0;cursor:pointer;border:none;padding:0}
.ico-a{font-weight:700;border-bottom:3px solid currentColor;line-height:1.1}
.ico-hl{padding:0 2px;border-radius:2px;line-height:1.2}
#helpEditor{flex:1;min-height:0;overflow:auto;padding:14px 18px;outline:none;cursor:text;background:var(--card-bg-color)}
#helpEditor:focus{box-shadow:inset 0 0 0 1px var(--brand-glow)}
#helpEditor:not(.editing){cursor:default}
#helpEditor.editing:empty::before{content:'点击此处编辑内容…';color:var(--text-muted)}
#helpEditor.editing{box-shadow:inset 0 0 0 1px var(--brand-soft);border-radius:var(--radius-sm)}
.help-foot{display:flex;align-items:center;gap:14px;padding:5px 12px;border-top:1px solid var(--border-soft);font-size:11.5px;color:var(--text-muted)}
.help-foot .sp{margin-left:auto}
</style>
