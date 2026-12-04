<template>
  <div class="gt-container">
    <div class="gt-auth-shell">
      <div class="gt-auth-top">
        <RouterLink to="/" class="gt-auth-back">&larr; 返回首页</RouterLink>
        <span class="gt-pill-badge">个人中心</span>
      </div>

      <div class="gt-auth-card">
        <div class="gt-auth-head">
          <span class="gt-eyebrow">{{ shopState.storeName }}</span>
          <h1 class="gt-serif gt-auth-title">用户登录</h1>
          <p class="gt-auth-sub">欢迎回来，继续你的订单与会员流程。</p>
        </div>

        <div v-if="errorMsg" class="gt-alert gt-alert-error">{{ errorMsg }}</div>

        <form @submit.prevent="handleLogin">
          <div class="gt-form-group">
            <label class="gt-field-title" style="display: block;">✉ 邮箱</label>
            <input
              v-model.trim="email"
              type="email"
              class="gt-input"
              required
              autocomplete="email"
              placeholder="请输入注册邮箱"
            />
          </div>

          <div class="gt-form-group">
            <label class="gt-field-title" style="display: block;">🔒 密码</label>
            <div class="gt-input-wrap">
              <input
                v-model="password"
                :type="showPwd ? 'text' : 'password'"
                class="gt-input"
                required
                autocomplete="current-password"
                placeholder="请输入登录密码"
              />
              <button
                type="button"
                class="gt-eye-btn"
                :aria-label="showPwd ? '隐藏密码' : '显示密码'"
                @click="showPwd = !showPwd"
              >
                <svg v-if="!showPwd" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                  <path d="M1 12s4-8 11-8 11 8 11 8-4 8-11 8-11-8-11-8z"></path>
                  <circle cx="12" cy="12" r="3"></circle>
                </svg>
                <svg v-else viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2">
                  <path d="M17.94 17.94A10.07 10.07 0 0 1 12 20c-7 0-11-8-11-8a18.45 18.45 0 0 1 5.06-5.94"></path>
                  <path d="M9.9 4.24A9.12 9.12 0 0 1 12 4c7 0 11 8 11 8a18.5 18.5 0 0 1-2.16 3.19"></path>
                  <line x1="1" y1="1" x2="23" y2="23"></line>
                </svg>
              </button>
            </div>
          </div>

          <div style="display: flex; align-items: center; justify-content: space-between; margin-bottom: 16px; font-size: 13px;">
            <label style="display: inline-flex; align-items: center; gap: 7px; color: var(--ink-2); cursor: pointer;">
              <input v-model="rememberMe" type="checkbox" style="accent-color: var(--gold);" />
              <span>记住邮箱</span>
            </label>
            <RouterLink to="/auth/forgot" style="color: var(--gold-strong); font-weight: 600;">忘记密码？</RouterLink>
          </div>

          <HumanVerifyBox ref="captchaRef" v-model="captchaPayload" />

          <button
            type="submit"
            class="gt-btn-gold gt-sheen"
            style="width: 100%; height: 48px; font-size: 15px;"
            :disabled="submitting"
          >
            {{ submitting ? '正在验证登录...' : '登录' }}
          </button>
        </form>
      </div>

      <div class="gt-auth-foot">
        还没有账号？
        <RouterLink :to="registerLink">立即注册</RouterLink>
      </div>
    </div>
  </div>
</template>

<script setup>
// 会员登录页视图组件（对齐流金卡片式认证视觉）
import { ref, computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { shopApi } from '../api/shop'
import { shopState, showToast } from '../stores/shopState'
import HumanVerifyBox from '../components/HumanVerifyBox.vue'

const SAVED_EMAIL_KEY = 'tg_shop_saved_email'

const route = useRoute()
const router = useRouter()

const email = ref('')
const password = ref('')
const showPwd = ref(false)
const rememberMe = ref(true)
const errorMsg = ref('')
const submitting = ref(false)
const captchaRef = ref(null)
const captchaPayload = ref({ captchaToken: '', honeypot: '' })

const registerLink = computed(() => {
  const redirect = route.query.redirect
  return redirect ? { path: '/auth/register', query: { redirect } } : '/auth/register'
})

onMounted(() => {
  if (shopState.currentUser) {
    router.replace(resolveRedirectTarget())
    return
  }
  try {
    const saved = localStorage.getItem(SAVED_EMAIL_KEY)
    if (saved) email.value = saved
  } catch (e) {}
})

function resolveRedirectTarget() {
  const raw = typeof route.query.redirect === 'string' ? route.query.redirect : ''
  return raw && raw.startsWith('/') && !raw.startsWith('//') ? raw : '/me'
}

async function handleLogin() {
  if (submitting.value) return
  submitting.value = true
  errorMsg.value = ''
  try {
    const humanCheck = captchaRef.value ? await captchaRef.value.ensurePayload() : captchaPayload.value
    const res = await shopApi.login({
      email: email.value,
      password: password.value,
      captchaToken: humanCheck.captchaToken,
      honeypot: humanCheck.honeypot
    })
    shopState.currentUser = res.user || null
    shopState.cartCount = res.cartCount || 0
    try {
      if (rememberMe.value) {
        localStorage.setItem(SAVED_EMAIL_KEY, email.value)
      } else {
        localStorage.removeItem(SAVED_EMAIL_KEY)
      }
    } catch (e) {}
    showToast(res.message || '登录成功')
    router.replace(resolveRedirectTarget())
  } catch (e) {
    errorMsg.value = e.message || '登录失败'
    captchaRef.value?.reset()
  } finally {
    submitting.value = false
  }
}
</script>
