import { reactive } from 'vue'
import { shopApi } from '../api/shop'

const THEME_KEY = 'tg_shop_theme'

// 全局响应式商城状态（品牌信息、货币符号、购物车角标、深浅主题与全局轻提示）
export const shopState = reactive({
  loaded: false,
  storeName: 'StanStore',
  storeCurrency: 'USD',
  currencySymbol: '$',
  botLink: '',
  supportContact: '',
  announceChannel: '',
  helpMessage: '',
  cartCount: 0,
  pinnedNotice: null,
  testModeEnabled: false,
  isDark: document.documentElement.classList.contains('dark'),
  toastMessage: '',
  toastVisible: false
})

let toastTimer = null

/**
 * 展示底部流金轻提示。
 */
export function showToast(message) {
  shopState.toastMessage = message
  shopState.toastVisible = true
  if (toastTimer) clearTimeout(toastTimer)
  toastTimer = setTimeout(() => {
    shopState.toastVisible = false
  }, 2300)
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
 * 拉取全局初始化商城信息。
 */
export async function loadBootstrap() {
  try {
    const data = await shopApi.bootstrap()
    shopState.storeName = data.storeName || 'StanStore'
    shopState.storeCurrency = data.storeCurrency || 'USD'
    shopState.currencySymbol = data.currencySymbol || '$'
    shopState.botLink = data.botLink || ''
    shopState.supportContact = data.supportContact || ''
    shopState.announceChannel = data.announceChannel || ''
    shopState.helpMessage = data.helpMessage || ''
    shopState.cartCount = data.cartCount || 0
    shopState.pinnedNotice = data.pinnedNotice || null
    shopState.testModeEnabled = !!data.testModeEnabled
    shopState.loaded = true
    document.title = shopState.storeName
  } catch (e) {
    shopState.loaded = true
  }
}
