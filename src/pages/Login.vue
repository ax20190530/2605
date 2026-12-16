<template>
  <div class="rlg-page" :class="{'is-dark':dark,'is-loading':loading}">
    <!-- 场景层：网格 / 辉光 / 雷达 / 频谱 / 扫描线 / 噪点 / 暗角 -->
    <div class="rlg-scene" aria-hidden="true">
      <div class="rlg-grid"></div>
      <div class="rlg-glow"></div>

      <div class="rlg-radar">
        <span v-for="w in [24,48,72,96]" :key="w" class="rlg-ring" :style="{width:w+'%',height:w+'%'}"></span>
        <span class="rlg-sweep"></span>
        <i class="rlg-contact c1"></i>
        <i class="rlg-contact c2"></i>
        <i class="rlg-contact c3"></i>
      </div>

      <div class="rlg-spectrum">
        <i v-for="(h,i) in bars" :key="i" :style="{'--h':h+'%',animationDelay:(-((i%14)*0.09))+'s'}"></i>
      </div>

      <span class="rlg-scan"></span>
      <div class="rlg-noise"></div>
      <div class="rlg-vignette"></div>
    </div>

    <main class="rlg-console">
      <!-- 左：品牌与运行状态 -->
      <aside class="rlg-brand">
        <div class="rlg-brand-head">
          <span class="rlg-chip"><i class="rlg-chip-dot"></i>SIGNAL DEMODULATOR · V2.2</span>
          <span class="rlg-secure">SECURE / DEMOD</span>
        </div>

        <h1 class="rlg-title">信号解调器</h1>
        <p class="rlg-desc">多通道卫星 / 微波信号自动侦察 · 通道控守 · 阅报查询 · 采集与运维运控</p>

        <div class="rlg-clock">
          <span class="rlg-clock-label">本地时间 / LOCAL TIME</span>
          <strong class="rlg-clock-value">{{clock.time}}<em>{{clock.ampm}}</em></strong>
          <span class="rlg-clock-meta">
            <b>{{clock.date}}</b>
            <i></i>
            <span>{{clock.week}}</span>
            <i></i>
            <span>{{clock.zone}}</span>
          </span>
          <span class="rlg-clock-progress"><i :style="{width:clock.progress+'%'}"></i></span>
        </div>

        <div class="rlg-status">
          <span class="rlg-status-label">接入状态 / LINK STATUS</span>
          <span class="rlg-pill"><i></i><span id="rlgPillText">{{pillText}}</span></span>
          <span class="rlg-status-note">SECURE ACCESS READY</span>
        </div>
      </aside>

      <!-- 右：身份核验面板 -->
      <section class="rlg-card" :class="{'is-shaking':shaking}" aria-label="登录">
        <i class="rlg-corner tl"></i>
        <i class="rlg-corner tr"></i>
        <i class="rlg-corner bl"></i>
        <i class="rlg-corner br"></i>
        <i class="rlg-topline"></i>

        <div class="rlg-card-head">
          <p class="rlg-eyebrow">IDENTITY VERIFICATION</p>
          <h2>接入解调系统</h2>
          <p class="rlg-subtitle">请使用运维账号完成身份核验</p>
        </div>

        <form class="rlg-form" novalidate @submit.prevent="submit">
          <label class="rlg-field">
            <span class="rlg-field-label">账号 <em>ACCOUNT</em></span>
            <span class="rlg-input-wrap" :class="{'has-error':!!errors.account}">
              <svg class="rlg-icon" viewBox="0 0 16 16" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" aria-hidden="true">
                <circle cx="8" cy="5.4" r="2.6"/>
                <path d="M2.9 13.4c.5-2.5 2.6-4 5.1-4s4.6 1.5 5.1 4"/>
              </svg>
              <input id="rlgAccount" v-model="account" type="text" autocomplete="username" spellcheck="false"
                placeholder="请输入账号" :disabled="busy" @input="errors.account='';formError=''">
            </span>
            <span v-show="errors.account" id="rlgAccountError" class="rlg-field-error">{{errors.account}}</span>
          </label>

          <label class="rlg-field">
            <span class="rlg-field-label">密码 <em>PASSWORD</em></span>
            <span class="rlg-input-wrap" :class="{'has-error':!!errors.password}">
              <svg class="rlg-icon" viewBox="0 0 16 16" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" aria-hidden="true">
                <rect x="3" y="7" width="10" height="6.5" rx="1"/>
                <path d="M5.5 7V5.4a2.5 2.5 0 0 1 5 0V7"/>
              </svg>
              <input id="rlgPassword" v-model="password" :type="showPwd ? 'text' : 'password'"
                autocomplete="current-password" placeholder="请输入密码" :disabled="busy"
                @input="errors.password='';formError=''">
              <button type="button" class="rlg-pwd-toggle" :title="showPwd ? '隐藏密码' : '显示密码'"
                :aria-label="showPwd ? '隐藏密码' : '显示密码'" :aria-pressed="showPwd" @click="showPwd = !showPwd">
                <svg class="rlg-icon" viewBox="0 0 16 16" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" aria-hidden="true">
                  <path d="M1.6 8S4 3.8 8 3.8 14.4 8 14.4 8 12 12.2 8 12.2 1.6 8 1.6 8z"/>
                  <circle cx="8" cy="8" r="1.9"/>
                  <path v-show="showPwd" d="M2.4 2.4l11.2 11.2"/>
                </svg>
              </button>
            </span>
            <span v-show="errors.password" id="rlgPasswordError" class="rlg-field-error">{{errors.password}}</span>
          </label>

          <p class="rlg-role-tip">登录后进入自动侦察与通道控守工作台</p>

          <p v-show="formError" id="rlgFormError" class="rlg-form-error" role="alert">{{formError}}</p>

          <button type="submit" class="rlg-submit" id="rlgSubmit" :disabled="busy">
            <svg v-show="phase!=='loading'" class="rlg-icon" viewBox="0 0 16 16" fill="none" stroke="currentColor"
              stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true">
              <path d="M9 2.5h3.7v11H9"/>
              <path d="M2.4 8h8"/>
              <path d="M7.4 4.9 10.5 8l-3.1 3.1"/>
            </svg>
            <span v-show="phase==='loading'" class="rlg-spinner"></span>
            <span class="rlg-submit-text" id="rlgSubmitText">{{submitText}}</span>
            <span v-show="phase==='loading'" class="rlg-dots"><i></i><i></i><i></i></span>
          </button>
        </form>

        <footer class="rlg-foot">
          <span>© 2026 信号解调器 V2.2</span>
          <span class="rlg-foot-link"><i></i> LINK · SECURE</span>
        </footer>
      </section>
    </main>

    <button type="button" class="rlg-theme" aria-label="切换主题" @click="$emit('toggle-theme')">
      <svg class="rlg-icon" viewBox="0 0 16 16" fill="none" stroke="currentColor" stroke-width="1.5" stroke-linecap="round" aria-hidden="true">
        <template v-if="dark">
          <circle cx="8" cy="8" r="2.8"/>
          <path d="M8 1.2v1.5M8 13.3v1.5M1.2 8h1.5M13.3 8h1.5M3.2 3.2l1.1 1.1M11.7 11.7l1.1 1.1M12.8 3.2l-1.1 1.1M4.3 11.7l-1.1 1.1"/>
        </template>
        <path v-else d="M13 9.6A5.6 5.6 0 0 1 6.4 3a5.6 5.6 0 1 0 6.6 6.6z"/>
      </svg>
      <span>{{dark ? '亮色模式' : '暗色模式'}}</span>
    </button>
  </div>
</template>

<script setup>
import {computed, onBeforeUnmount, onMounted, reactive, ref} from 'vue'
import {auth} from '../auth'

defineProps({dark: Boolean})
const emit = defineEmits(['success', 'toggle-theme'])

/* 演示账号：联调用，接入真实鉴权后删除 */
const DEMO = {account:'operator', password:'123456'}

const account = ref('')
const password = ref('')
const showPwd = ref(false)
const phase = ref('idle')
const loading = computed(() => phase.value === 'loading')
const busy = computed(() => phase.value !== 'idle')
const shaking = ref(false)
const errors = reactive({account:'', password:''})
const formError = ref('')
const pillText = ref('等待身份核验')
const submitText = computed(() => {
  if (phase.value === 'loading') return '链路建立中'
  if (phase.value === 'success') return '链路已建立'
  return '接入解调系统'
})

/* 频谱柱：固定种子生成，避免每帧抖动 */
const bars = Array.from({length:32}, (_, i) => Math.round(16 + Math.abs(Math.sin(i * 0.55) * Math.cos(i * 0.21)) * 74))

const pad = v => String(v).padStart(2, '0')
const clock = reactive({time:'00:00:00', ampm:'AM', date:'', week:'', zone:'', progress:0})
let clockTimer = 0

function tickClock() {
  const now = new Date()
  const hour = now.getHours()
  clock.time = `${pad(hour)}:${pad(now.getMinutes())}:${pad(now.getSeconds())}`
  clock.ampm = hour < 12 ? 'AM' : 'PM'
  clock.date = `${now.getFullYear()}-${pad(now.getMonth() + 1)}-${pad(now.getDate())}`
  clock.week = '星期' + '日一二三四五六'[now.getDay()]
  const offset = -now.getTimezoneOffset()
  const sign = offset >= 0 ? '+' : '-'
  const absolute = Math.abs(offset)
  clock.zone = `UTC${sign}${pad(Math.floor(absolute / 60))}:${pad(absolute % 60)}`
  clock.progress = (now.getSeconds() + now.getMilliseconds() / 1000) / 60 * 100
}

function shakeCard() {
  shaking.value = true
  setTimeout(() => { shaking.value = false }, 420)
}

async function submit() {
  if (busy.value) return
  errors.account = ''
  errors.password = ''
  formError.value = ''
  const name = account.value.trim()
  if (!name) {
    errors.account = '请输入账号'
    document.getElementById('rlgAccount')?.focus()
    return
  }
  if (!password.value) {
    errors.password = '请输入密码'
    document.getElementById('rlgPassword')?.focus()
    return
  }
  phase.value = 'loading'
  pillText.value = '正在核验身份'
  const ok = await auth.login(name, password.value)
  if (!ok) {
    phase.value = 'idle'
    pillText.value = '等待身份核验'
    formError.value = auth.error
    shakeCard()
    document.getElementById('rlgAccount')?.focus()
    return
  }
  phase.value = 'success'
  pillText.value = '身份核验通过'
  setTimeout(() => emit('success'), 1000)
}

onMounted(() => {
  tickClock()
  clockTimer = setInterval(tickClock, 1000)
  account.value = DEMO.account
  password.value = DEMO.password
  document.getElementById('rlgAccount')?.focus()
})
onBeforeUnmount(() => clearInterval(clockTimer))
</script>

<style scoped>
/* ============================================================
   主题令牌：亮色默认，.is-dark 覆盖
   ============================================================ */
.rlg-page {
  --rlg-scene-1: #e9f0f6;
  --rlg-scene-2: #cfdde8;
  --rlg-grid: rgba(13, 74, 100, 0.09);
  --rlg-glow: rgba(24, 118, 158, 0.17);
  --rlg-card: rgba(248, 252, 253, 0.92);
  --rlg-card-edge: rgba(13, 77, 105, 0.27);
  --rlg-ink: #0d2733;
  --rlg-muted: #47656f;
  --rlg-field: rgba(255, 255, 255, 0.7);
  --rlg-line: rgba(13, 77, 105, 0.22);
  --rlg-brand: #0d6f96;
  --rlg-brand-strong: #08536f;
  --rlg-brand-soft: rgba(13, 111, 150, 0.12);
  --rlg-glow-brand: rgba(13, 111, 150, 0.35);
  --rlg-amber: #c47a1c;
  --rlg-danger: #b8443a;
  --rlg-on-brand: #f4ffff;
  --rlg-shadow: 0 32px 70px rgba(8, 32, 36, 0.28);
  --rlg-font: 'Segoe UI', 'PingFang SC', 'Microsoft YaHei', sans-serif;
  --rlg-mono: 'Consolas', 'SFMono-Regular', Menlo, monospace;

  position: relative;
  flex: 1;
  min-height: 0;
  display: flex;
  overflow: auto;
  background:
    radial-gradient(80% 60% at 18% 12%, var(--rlg-glow), transparent 62%),
    radial-gradient(70% 60% at 82% 18%, var(--rlg-glow), transparent 60%),
    linear-gradient(160deg, var(--rlg-scene-1) 0%, var(--rlg-scene-2) 100%);
  color: var(--rlg-ink);
  font-family: var(--rlg-font);
}
.rlg-page,.rlg-page *,.rlg-page *::before,.rlg-page *::after{box-sizing:border-box;}
.rlg-page button,.rlg-page input{font-family:inherit;}

.rlg-page.is-dark {
  --rlg-scene-1: #04101a;
  --rlg-scene-2: #071c2a;
  --rlg-grid: rgba(70, 190, 235, 0.07);
  --rlg-glow: rgba(53, 163, 204, 0.13);
  --rlg-card: rgba(5, 20, 30, 0.9);
  --rlg-card-edge: rgba(53, 163, 204, 0.24);
  --rlg-ink: #d6f2fb;
  --rlg-muted: #7ea3b2;
  --rlg-field: rgba(3, 16, 24, 0.62);
  --rlg-line: rgba(70, 190, 235, 0.18);
  --rlg-brand: #35a3cc;
  --rlg-brand-strong: #4db8dd;
  --rlg-brand-soft: rgba(53, 163, 204, 0.12);
  --rlg-glow-brand: rgba(53, 163, 204, 0.42);
  --rlg-amber: #ffb454;
  --rlg-danger: #ff7a6e;
  --rlg-on-brand: #032030;
  --rlg-shadow: 0 34px 80px rgba(0, 0, 0, 0.62);
}

/* ============================================================
   背景场景
   ============================================================ */
.rlg-scene{position:absolute;inset:0;overflow:hidden;pointer-events:none;}
.rlg-grid{
  position:absolute;inset:-12%;
  background-image:
    linear-gradient(var(--rlg-grid) 1px, transparent 1px),
    linear-gradient(90deg, var(--rlg-grid) 1px, transparent 1px);
  background-size:56px 56px;
  -webkit-mask-image:radial-gradient(62% 62% at 50% 46%, #000 18%, transparent 80%);
  mask-image:radial-gradient(62% 62% at 50% 46%, #000 18%, transparent 80%);
}
.rlg-glow{
  position:absolute;inset:0;
  background:
    radial-gradient(38% 46% at 50% 52%, var(--rlg-glow), transparent 70%),
    radial-gradient(24% 30% at 76% 78%, var(--rlg-glow), transparent 72%);
}
.rlg-radar{
  position:absolute;top:7vh;right:5vw;width:min(44vw,560px);height:min(44vw,560px);
  border-radius:50%;opacity:.62;
}
.rlg-ring{
  position:absolute;top:50%;left:50%;border:1px solid var(--rlg-line);border-radius:50%;
  transform:translate(-50%,-50%);
}
.rlg-sweep{
  position:absolute;inset:0;border-radius:50%;
  background:conic-gradient(from 0deg, var(--rlg-glow-brand), transparent 28%, transparent 100%);
  animation:rlg-radar-spin 7.5s linear infinite;
}
@keyframes rlg-radar-spin{to{transform:rotate(360deg);}}
.rlg-contact{
  position:absolute;width:5px;height:5px;border-radius:50%;
  background:var(--rlg-brand);box-shadow:0 0 10px var(--rlg-brand);
  animation:rlg-contact-ping 2.6s ease-out infinite;
}
.rlg-contact.c1{top:28%;left:62%;}
.rlg-contact.c2{top:64%;left:34%;animation-delay:.9s;}
.rlg-contact.c3{top:48%;left:76%;animation-delay:1.7s;}
@keyframes rlg-contact-ping{
  0%{box-shadow:0 0 0 0 var(--rlg-glow-brand);opacity:.9;}
  70%{box-shadow:0 0 0 14px transparent;opacity:.55;}
  100%{box-shadow:0 0 0 0 transparent;opacity:.35;}
}
.rlg-spectrum{
  position:absolute;right:0;bottom:0;left:0;display:flex;height:15vh;min-height:100px;
  align-items:flex-end;gap:6px;padding:0 2vw;opacity:.5;
  -webkit-mask-image:linear-gradient(180deg, transparent, #000 35%);
  mask-image:linear-gradient(180deg, transparent, #000 35%);
}
.rlg-spectrum i{
  flex:1;height:var(--h);border-radius:1px 1px 0 0;
  background:linear-gradient(180deg, var(--rlg-brand), transparent 92%);
  transform-origin:bottom;
  animation:rlg-spectrum-breathe 1.7s ease-in-out infinite alternate;
}
@keyframes rlg-spectrum-breathe{
  0%{opacity:.35;transform:scaleY(.55);}
  100%{opacity:.9;transform:scaleY(1);}
}
.rlg-page.is-loading .rlg-spectrum i{animation-duration:.45s;}
.rlg-page.is-loading .rlg-sweep{animation-duration:2.2s;}
.rlg-scan{
  position:absolute;right:0;left:0;top:-24vh;height:22vh;
  background:linear-gradient(180deg, transparent, var(--rlg-glow), transparent);
  opacity:.55;animation:rlg-scan-down 9s linear infinite;
}
@keyframes rlg-scan-down{to{transform:translateY(150vh);}}
.rlg-noise{
  position:absolute;inset:0;
  background-image:radial-gradient(rgba(255,255,255,.05) 1px, transparent 1px);
  background-size:4px 4px;opacity:.35;
}
.rlg-page:not(.is-dark) .rlg-noise{
  background-image:radial-gradient(rgba(10,52,70,.05) 1px, transparent 1px);
}
.rlg-vignette{
  position:absolute;inset:0;
  background:radial-gradient(78% 72% at 50% 48%, transparent 52%, rgba(2,10,18,.34) 100%);
}
.rlg-page:not(.is-dark) .rlg-vignette{
  background:radial-gradient(80% 74% at 50% 48%, transparent 56%, rgba(14,44,60,.16) 100%);
}

/* ============================================================
   主布局
   ============================================================ */
.rlg-console{
  position:relative;z-index:2;display:grid;width:100%;max-width:1180px;align-items:center;
  gap:clamp(32px,5vw,76px);
  grid-template-columns:minmax(0,1fr) minmax(360px,430px);
  margin:auto;padding:48px 5vw;
}

/* 左侧品牌与状态 */
.rlg-brand{min-width:0;animation:rlg-rise .85s .05s cubic-bezier(.2,.7,.2,1) both;}
.rlg-brand-head{display:flex;align-items:center;gap:12px;margin-bottom:22px;}
.rlg-chip{
  display:inline-flex;align-items:center;gap:8px;padding:5px 10px;
  border:1px solid var(--rlg-line);color:var(--rlg-muted);
  font-family:var(--rlg-mono);font-size:10px;letter-spacing:.14em;
}
.rlg-chip-dot{
  width:5px;height:5px;border-radius:50%;background:var(--rlg-brand);
  box-shadow:0 0 8px var(--rlg-brand);animation:rlg-led-blink 2.2s ease-in-out infinite;
}
.rlg-secure{color:var(--rlg-brand);font-family:var(--rlg-mono);font-size:10px;letter-spacing:.18em;}
.rlg-title{
  margin:0;color:var(--rlg-ink);font-size:clamp(34px,4.6vw,58px);font-weight:800;
  letter-spacing:.16em;line-height:1.05;text-shadow:0 0 34px var(--rlg-glow-brand);
}
.rlg-desc{
  max-width:460px;margin:18px 0 30px;color:var(--rlg-muted);
  font-size:12px;line-height:1.8;letter-spacing:.04em;
}
.rlg-clock{
  position:relative;max-width:430px;padding:14px 0 18px 18px;
  border-left:2px solid var(--rlg-brand);
  background:linear-gradient(90deg, var(--rlg-brand-soft), transparent 78%);
}
.rlg-clock-label{display:block;color:var(--rlg-muted);font-family:var(--rlg-mono);font-size:9px;letter-spacing:.18em;}
.rlg-clock-value{
  display:flex;align-items:baseline;gap:9px;margin:4px 0 6px;
  color:var(--rlg-ink);font-family:var(--rlg-mono);
  font-size:clamp(34px,3.8vw,50px);font-weight:700;letter-spacing:.04em;line-height:1;
  text-shadow:0 0 22px var(--rlg-glow-brand);font-variant-numeric:tabular-nums;
}
.rlg-clock-value em{color:var(--rlg-brand);font-size:10px;font-style:normal;letter-spacing:.2em;}
.rlg-clock-meta{
  display:flex;align-items:center;gap:10px;color:var(--rlg-muted);
  font-family:var(--rlg-mono);font-size:9px;letter-spacing:.16em;
}
.rlg-clock-meta b{color:var(--rlg-ink);font-weight:600;}
.rlg-clock-meta i{width:3px;height:3px;border-radius:50%;background:var(--rlg-muted);opacity:.6;}
.rlg-clock-progress{position:absolute;right:0;bottom:8px;left:18px;height:1px;background:var(--rlg-line);}
.rlg-clock-progress i{
  display:block;height:100%;background:linear-gradient(90deg, var(--rlg-brand), transparent);
  box-shadow:0 0 8px var(--rlg-brand);transition:width 1s linear;
}
.rlg-status{
  display:flex;max-width:430px;flex-wrap:wrap;align-items:center;gap:10px;
  margin-top:18px;padding-left:18px;
}
.rlg-status-label{color:var(--rlg-muted);font-size:10px;letter-spacing:.14em;}
.rlg-pill{
  display:inline-flex;align-items:center;gap:7px;padding:4px 10px;
  border:1px solid var(--rlg-brand);background:var(--rlg-brand-soft);color:var(--rlg-brand);
  font-family:var(--rlg-mono);font-size:9px;letter-spacing:.12em;
}
.rlg-pill i{
  width:5px;height:5px;border-radius:50%;background:var(--rlg-brand);
  box-shadow:0 0 7px var(--rlg-brand);animation:rlg-led-blink 1.8s ease-in-out infinite;
}
.rlg-status-note{
  color:var(--rlg-muted);font-family:var(--rlg-mono);font-size:9px;
  letter-spacing:.14em;opacity:.75;
}

/* ============================================================
   登录卡
   ============================================================ */
.rlg-card{
  position:relative;padding:0 30px;border:1px solid var(--rlg-card-edge);background:var(--rlg-card);
  box-shadow:var(--rlg-shadow), inset 0 1px 0 rgba(255,255,255,.1);
  animation:rlg-rise .85s .16s cubic-bezier(.2,.7,.2,1) both;
}
.rlg-card.is-shaking{animation:rlg-card-shake .4s ease;}
@keyframes rlg-card-shake{
  0%,100%{transform:translateX(0);}
  20%{transform:translateX(-7px);}
  40%{transform:translateX(6px);}
  60%{transform:translateX(-4px);}
  80%{transform:translateX(3px);}
}
.rlg-topline{
  position:absolute;top:-1px;left:50%;width:56%;height:1px;
  background:linear-gradient(90deg, transparent, var(--rlg-brand), transparent);
  transform:translateX(-50%);box-shadow:0 0 12px var(--rlg-brand);
}
.rlg-corner{position:absolute;width:14px;height:14px;border:0 solid var(--rlg-brand);opacity:.85;}
.rlg-corner.tl{top:-1px;left:-1px;border-width:2px 0 0 2px;}
.rlg-corner.tr{top:-1px;right:-1px;border-width:2px 2px 0 0;}
.rlg-corner.bl{bottom:-1px;left:-1px;border-width:0 0 2px 2px;}
.rlg-corner.br{right:-1px;bottom:-1px;border-width:0 2px 2px 0;}
@keyframes rlg-led-blink{0%,100%{opacity:1;}50%{opacity:.25;}}
.rlg-card-head{padding:26px 0 0;animation:rlg-rise .7s .26s both;}
.rlg-eyebrow{margin:0 0 6px;color:var(--rlg-muted);font-family:var(--rlg-mono);font-size:9px;letter-spacing:.2em;}
.rlg-card-head h2{margin:0;color:var(--rlg-ink);font-size:26px;font-weight:700;letter-spacing:.1em;}
.rlg-subtitle{margin:8px 0 0;color:var(--rlg-muted);font-size:11px;letter-spacing:.06em;}

/* 表单 */
.rlg-form{display:flex;flex-direction:column;gap:12px;animation:rlg-rise .7s .4s both;}
.rlg-field{display:flex;flex-direction:column;gap:6px;}
.rlg-field-label{color:var(--rlg-muted);font-size:11px;letter-spacing:.1em;}
.rlg-field-label em{font-family:var(--rlg-mono);font-size:9px;font-style:normal;letter-spacing:.16em;opacity:.75;}
.rlg-input-wrap{
  display:flex;height:42px;align-items:center;gap:8px;padding:0 8px 0 11px;
  border:1px solid var(--rlg-line);background:var(--rlg-field);
  transition:border-color .18s ease, box-shadow .18s ease;
}
.rlg-input-wrap:focus-within{
  border-color:var(--rlg-brand);
  box-shadow:0 0 0 3px var(--rlg-brand-soft), 0 0 18px var(--rlg-brand-soft);
}
.rlg-input-wrap.has-error{border-color:var(--rlg-danger);box-shadow:0 0 0 3px rgba(184,68,58,.12);}
.rlg-icon{
  width:15px;height:15px;flex:none;color:var(--rlg-muted);transition:color .18s ease;
}
.rlg-input-wrap:focus-within .rlg-icon{color:var(--rlg-brand);}
.rlg-input-wrap input{
  min-width:0;flex:1;height:100%;padding:0;border:0;background:transparent;
  color:var(--rlg-ink);font-size:13px;letter-spacing:.04em;outline:none;
}
.rlg-input-wrap input::placeholder{color:var(--rlg-muted);opacity:.55;}
.rlg-input-wrap input:disabled{cursor:not-allowed;opacity:.6;}
/* 隔离宿主全局 input 焦点环，视觉只由外层 wrapper 承担 */
.rlg-page .rlg-input-wrap input,
.rlg-page .rlg-input-wrap input:hover,
.rlg-page .rlg-input-wrap input:focus{
  border:0;background:transparent;box-shadow:none;outline:none;border-radius:0;
}
.rlg-pwd-toggle{
  display:inline-flex;width:30px;height:30px;flex:none;align-items:center;justify-content:center;
  border:0;border-radius:2px;background:transparent;color:var(--rlg-muted);cursor:pointer;
  font-size:15px;transition:color .16s ease, background .16s ease;
}
.rlg-pwd-toggle:hover{background:var(--rlg-brand-soft);color:var(--rlg-brand);}
.rlg-pwd-toggle:focus-visible{outline:1px solid var(--rlg-brand);outline-offset:1px;}
.rlg-field-error{color:var(--rlg-danger);font-size:11px;}
.rlg-role-tip{margin:2px 0 0;color:var(--rlg-muted);font-size:11px;line-height:1.6;}
.rlg-role-tip::before{margin-right:6px;color:var(--rlg-brand);content:'//';font-family:var(--rlg-mono);}
.rlg-form-error{
  margin:0;padding:7px 10px;border-left:2px solid var(--rlg-danger);
  background:rgba(184,68,58,.1);color:var(--rlg-danger);font-size:11px;
}

/* 主按钮：切角 + 扫光 */
.rlg-submit{
  position:relative;display:flex;height:44px;align-items:center;justify-content:center;gap:8px;
  margin-top:2px;overflow:hidden;border:1px solid var(--rlg-brand-strong);
  background:var(--rlg-brand);color:var(--rlg-on-brand);cursor:pointer;
  font-size:13px;letter-spacing:.26em;
  clip-path:polygon(0 0, calc(100% - 13px) 0, 100% 13px, 100% 100%, 13px 100%, 0 calc(100% - 13px));
  box-shadow:0 8px 22px var(--rlg-glow-brand);
  transition:background .18s ease, transform .12s ease, box-shadow .18s ease;
}
.rlg-submit::after{
  position:absolute;top:0;bottom:0;left:-42%;width:34%;
  background:linear-gradient(90deg, transparent, rgba(255,255,255,.4), transparent);
  content:'';transform:skewX(-18deg);transition:left .55s ease;
}
.rlg-submit:hover:not(:disabled){background:var(--rlg-brand-strong);box-shadow:0 10px 28px var(--rlg-glow-brand);}
.rlg-submit:hover:not(:disabled)::after{left:118%;}
.rlg-submit:active:not(:disabled){transform:translateY(1px);}
.rlg-submit:disabled{cursor:progress;opacity:.82;}
.rlg-submit .rlg-icon{width:16px;height:16px;color:currentColor;}
.rlg-submit-text{padding-left:.26em;}
.rlg-spinner{
  width:13px;height:13px;border:2px solid rgba(255,255,255,.35);border-top-color:currentColor;
  border-radius:50%;animation:rlg-spin .8s linear infinite;
}
@keyframes rlg-spin{to{transform:rotate(360deg);}}
.rlg-dots{display:inline-flex;gap:4px;}
.rlg-dots i{
  width:3px;height:3px;border-radius:50%;background:currentColor;
  animation:rlg-dot-wave 1s ease-in-out infinite;
}
.rlg-dots i:nth-child(2){animation-delay:.15s;}
.rlg-dots i:nth-child(3){animation-delay:.3s;}
@keyframes rlg-dot-wave{
  0%,100%{opacity:.2;transform:translateY(0);}
  50%{opacity:1;transform:translateY(-3px);}
}

/* 页脚与主题浮标 */
.rlg-foot{
  display:flex;align-items:center;justify-content:space-between;
  margin:22px -30px 0;padding:11px 30px;border-top:1px solid var(--rlg-line);
  color:var(--rlg-muted);font-family:var(--rlg-mono);font-size:9px;letter-spacing:.1em;
  animation:rlg-rise .7s .48s both;
}
.rlg-foot-link{display:inline-flex;align-items:center;gap:6px;color:var(--rlg-brand);}
.rlg-foot-link i{
  width:4px;height:4px;border-radius:50%;background:var(--rlg-brand);
  box-shadow:0 0 6px var(--rlg-brand);animation:rlg-led-blink 2s ease-in-out infinite;
}
.rlg-theme{
  position:fixed;right:20px;bottom:20px;z-index:3;display:flex;height:32px;align-items:center;gap:7px;
  padding:0 12px;border:1px solid var(--rlg-line);border-radius:2px;background:var(--rlg-card);
  color:var(--rlg-muted);cursor:pointer;font-size:11px;letter-spacing:.08em;
  transition:color .18s ease, border-color .18s ease;
}
.rlg-theme:hover{border-color:var(--rlg-brand);color:var(--rlg-brand);}
.rlg-theme .rlg-icon{width:14px;height:14px;}
@keyframes rlg-rise{
  from{opacity:0;transform:translateY(26px);}
  to{opacity:1;transform:translateY(0);}
}

/* ============================================================
   响应式
   ============================================================ */
@media(max-width:1024px){
  .rlg-console{grid-template-columns:minmax(0,1fr) minmax(340px,400px);gap:36px;padding:40px 4vw;}
  .rlg-title span{font-size:clamp(36px,5.6vw,58px);}
}
@media(max-width:880px){
  .rlg-console{max-width:520px;grid-template-columns:minmax(0,1fr);gap:26px;padding:36px 20px 56px;}
  .rlg-brand{text-align:center;}
  .rlg-brand-head{justify-content:center;margin-bottom:16px;}
  .rlg-title span{font-size:clamp(34px,10vw,48px);}
  .rlg-desc{margin:12px auto 20px;}
  .rlg-clock,.rlg-status{max-width:100%;padding-left:14px;text-align:left;}
  .rlg-clock-progress{left:14px;}
  .rlg-radar{top:4vh;right:-12vw;width:70vw;height:70vw;opacity:.32;}
  .rlg-card{width:100%;margin:0;}
}
@media(max-width:520px){
  .rlg-card{padding:0 20px;}
  .rlg-foot{margin-right:-20px;margin-left:-20px;padding:10px 20px;}
  .rlg-card-head h2{font-size:22px;}
  .rlg-theme{right:12px;bottom:12px;}
}
@media(prefers-reduced-motion:reduce){
  .rlg-brand,.rlg-card,.rlg-card-head,.rlg-form,.rlg-foot{animation:none;}
  .rlg-sweep,.rlg-spectrum i,.rlg-scan,.rlg-contact,.rlg-chip-dot,.rlg-pill i,.rlg-foot-link i{animation:none;}
  .rlg-clock-progress i{transition:none;}
}
</style>
