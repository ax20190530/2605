import {reactive} from 'vue'
import {LIVE, authApi, setToken, getToken, clearToken} from './api'

/* 登录态：统一走后端 /api/auth/login，不存在本地演示账号登录 */
const SESSION_KEY = 'demodulator-auth'

/* 仅用于角色文案映射 */
const ACCOUNTS = {
  operator: {label: '操作员'},
  admin: {label: '管理员'}
}

function readSession() {
  try {
    return JSON.parse(sessionStorage.getItem(SESSION_KEY) || 'null')
  } catch {
    return null
  }
}

const saved = readSession()

export const auth = reactive({
  live: LIVE,
  logged: !!saved,
  username: saved?.username || '',
  role: saved?.role || '',
  roleLabel: saved?.roleLabel || (saved ? ACCOUNTS[saved.role]?.label || '' : ''),
  token: saved?.token || getToken(),
  loading: false,
  error: '',

  async login(username, password) {
    this.loading = true
    this.error = ''
    const name = username.trim()

    try {
      const data = await authApi.login(name, password)
      setToken(data.token)
      this.logged = true
      this.username = data.username || name
      this.role = data.role || ''
      this.roleLabel = data.roleLabel || ACCOUNTS[data.role]?.label || ''
      this.token = data.token
      sessionStorage.setItem(SESSION_KEY, JSON.stringify({
        username: this.username, role: this.role, roleLabel: this.roleLabel,
        token: data.token, loginAt: data.loginAt || Date.now()
      }))
      this.loading = false
      return true
    } catch (err) {
      this.loading = false
      this.logged = false
      this.error = (err && err.message) || '账号或密码不正确，请重新输入'
      return false
    }
  },

  async logout() {
    if (this.token) {
      try { await authApi.logout() } catch { /* 后端不可用时仍清理本地登录态 */ }
    }
    this.logged = false
    this.username = ''
    this.role = ''
    this.roleLabel = ''
    this.token = ''
    this.error = ''
    clearToken()
    sessionStorage.removeItem(SESSION_KEY)
  }
})
