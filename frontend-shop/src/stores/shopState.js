import { reactive } from 'vue'
import { shopApi, setUnauthorizedHandler } from '../api/shop'

const THEME_KEY = 'tg_shop_theme'

// 全局响应式商城状态（品牌信息、当前登录会员、货币符号、购物车角标、深浅主题与全局轻提示）
export const shopState = reactive({
  loaded: false,
  storeName: 'StanStore',
  storeCurrency: 'USD',
  currencySymbol: '$',
  botLink: '',
  supportContact: '',
  supportNote: '',
  supportChannels: [],
  announceChannel: '',
  helpMessage: '',
  cartCount: 0,
  pinnedNotice: null,
  testModeEnabled: false,
  emailVerificationEnabled: false,
  captchaMode: 'POW',
  turnstileSiteKey: '',
  emailSuffixes: ['@gmail.com', '@outlook.com', '@qq.com', '@163.com', '@icloud.com', '@proton.me'],
  currentUser: null,
  isDark: document.documentElement.classList.contains('dark'),
  toastMessage: '',
  toastVisible: false
})

setUnauthorizedHandler(() => {
  shopState.currentUser = null
  shopState.cartCount = 0
})

let toastTimer = null
let bootstrapInflight = null

/**
 * 展示底部流金轻提示。
 */
export function showToast(message) {
  shopState.toastMessage = message
  shopState.toastVisible = true
  if (toastTimer) clearTimeout(toastTimer)
  toastTimer = setTimeout(() => {
    shopState.toastVisible = false
  }, 2400)
}

/**
 * 切换亮色 / 暗色主题并持久化至本地存储。
 */
export function toggleTheme() {
  const nextDark = !shopState.isDark
  shopState.isDark = nextDark
  document.documentElement.classList.toggle('dark', nextDark)
  try {
    localStorage.setItem(THEME_KEY, nextDark ? 'dark' : 'light')
  } catch (e) {}
}

/**
 * 复制文本至剪贴板并弹出反馈提示。
 */
export async function copyToClipboard(text, successHint = '已复制到剪贴板') {
  if (!text) return
  try {
    if (navigator.clipboard && navigator.clipboard.writeText) {
      await navigator.clipboard.writeText(String(text))
      showToast(successHint)
      return
    }
  } catch (e) {}
  const ta = document.createElement('textarea')
  ta.value = String(text)
  ta.style.position = 'fixed'
  ta.style.opacity = '0'
  document.body.appendChild(ta)
  ta.select()
  try {
    document.execCommand('copy')
    showToast(successHint)
  } catch (e) {
    showToast('复制失败，请手动选中复制')
  }
  document.body.removeChild(ta)
}

/**
 * 拉取全局初始化商城信息与当前会话登录态。
 */
export async function loadBootstrap() {
  bootstrapInflight = (async () => {
    try {
      const data = await shopApi.bootstrap()
      shopState.storeName = data.storeName || 'StanStore'
      shopState.storeCurrency = data.storeCurrency || 'USD'
      shopState.currencySymbol = data.currencySymbol || '$'
      shopState.botLink = data.botLink || ''
      shopState.supportContact = data.supportContact || ''
      shopState.supportNote = data.supportNote || ''
      shopState.supportChannels = Array.isArray(data.supportChannels) ? data.supportChannels : []
      shopState.announceChannel = data.announceChannel || ''
      shopState.helpMessage = data.helpMessage || ''
      shopState.cartCount = data.cartCount || 0
      shopState.pinnedNotice = data.pinnedNotice || null
      shopState.testModeEnabled = !!data.testModeEnabled
      shopState.emailVerificationEnabled = !!data.emailVerificationEnabled
      shopState.captchaMode = data.captchaMode || 'POW'
      shopState.turnstileSiteKey = data.turnstileSiteKey || ''
      if (Array.isArray(data.emailSuffixes) && data.emailSuffixes.length > 0) {
        shopState.emailSuffixes = data.emailSuffixes
      }
      shopState.currentUser = data.currentUser || null
      shopState.loaded = true
    } catch (e) {
      shopState.loaded = true
    } finally {
      bootstrapInflight = null
    }
  })()
  return bootstrapInflight
}

/**
 * 确保路由守卫判断登录态前已完成首屏会话拉取。
 */
export async function ensureBootstrapLoaded() {
  if (shopState.loaded) return
  if (bootstrapInflight) {
    await bootstrapInflight
    return
  }
  await loadBootstrap()
}

/**
 * 退出当前登录会员并清空购物车计数。
 */
export async function logoutMember() {
  try {
    await shopApi.logout()
  } catch (e) {}
  shopState.currentUser = null
  shopState.cartCount = 0
}
