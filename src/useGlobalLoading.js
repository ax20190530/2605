import {reactive} from 'vue'

/* ============================================================
 * 全局加载：多来源去重 + 最短显示 320ms
 * startLoading('route', '正在载入页面…') / stopLoading('route')
 * await withLoading(task, 'history', '正在查询历史记录…')
 * ============================================================ */
const MIN_DURATION = 320
const sources = new Set()
let shownAt = 0
let hideTimer = 0

export const loadingState = reactive({
  visible: false,
  text: '数据加载中…'
})

function reveal(text) {
  clearTimeout(hideTimer)
  hideTimer = 0
  if (text) loadingState.text = text
  loadingState.visible = true
  shownAt = Date.now()
}

function conceal() {
  const rest = MIN_DURATION - (Date.now() - shownAt)
  if (rest > 0) {
    hideTimer = window.setTimeout(() => {
      hideTimer = 0
      if (!sources.size) loadingState.visible = false
    }, rest)
    return
  }
  loadingState.visible = false
}

export function startLoading(key = 'manual', text = '数据加载中…') {
  sources.add(key)
  reveal(text)
}

export function stopLoading(key = 'manual') {
  sources.delete(key)
  if (!sources.size) conceal()
}

export async function withLoading(task, key = 'manual', text = '数据加载中…') {
  startLoading(key, text)
  try {
    return await task()
  } finally {
    stopLoading(key)
  }
}
