<template>
  <div class="gt-container">
    <div class="gt-auth-shell">
      <div class="gt-auth-top">
        <RouterLink to="/" class="gt-auth-back">&larr; 返回首页</RouterLink>
        <span class="gt-pill-badge">用户注册</span>
      </div>

      <div class="gt-auth-card">
        <div class="gt-auth-head">
          <span class="gt-eyebrow">{{ shopState.storeName }}</span>
          <h1 class="gt-serif gt-auth-title">用户注册</h1>
          <p class="gt-auth-sub">
            {{ shopState.emailVerificationEnabled ? '使用邮箱注册账号并完成验证码核验。' : '使用邮箱快速注册会员账号，解锁下单与个人中心。' }}
          </p>
        </div>

        <div v-if="errorMsg" class="gt-alert gt-alert-error">{{ errorMsg }}</div>

        <form @submit.prevent="handleRegister">
          <!-- 邮箱：支持前缀 + 常用后缀下拉拼接，或切换自定义完整邮箱 -->
          <div class="gt-form-group">
            <div style="display: flex; align-items: center; justify-content: space-between; margin-bottom: 8px;">
              <label class="gt-field-title" style="margin-bottom: 0;">✉ 邮箱</label>
              <button type="button" class="gt-text-btn" @click="customEmailMode = !customEmailMode">
                {{ customEmailMode ? '切换常用后缀选择' : '使用其他自定义域名邮箱' }}
              </button>
            </div>

            <div v-if="!customEmailMode" class="gt-email-split">
              <input
                v-model.trim="emailPrefix"
                type="text"
                class="gt-input"
                required
                placeholder="请输入邮箱前缀"
              />
              <select v-model="selectedSuffix" class="gt-input" aria-label="选择邮箱后缀">
                <option v-for="suf in shopState.emailSuffixes" :key="suf" :value="suf">{{ suf }}</option>
              </select>
            </div>
            <input
              v-else
              v-model.trim="fullCustomEmail"
              type="email"
              class="gt-input"
              required
              placeholder="请输入完整邮箱地址（如 you@domain.com）"
            />
            <div style="font-size: 12px; color: var(--ink-3); margin-top: 5px;">
              {{ customEmailMode ? '请填写完整电子邮箱地址' : `当前完整邮箱预览：${composedEmail || '前缀' + selectedSuffix}` }}
            </div>
          </div>

          <!-- 登录密码 -->
          <div class="gt-form-group">
            <label class="gt-field-title" style="display: block;">🔒 密码</label>
            <div class="gt-input-wrap">
              <input
                v-model="password"
                :type="showPwd ? 'text' : 'password'"
                class="gt-input"
                required
                minlength="6"
                maxlength="64"
                autocomplete="new-password"
                placeholder="设置登录密码（6 ~ 64 位）"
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

          <!-- 可选 SMTP 开启时显示 6 位邮箱验证码 -->
          <div v-if="shopState.emailVerificationEnabled" class="gt-form-group">
            <label class="gt-field-title" style="display: block;">🛡 邮箱验证码</label>
            <div class="gt-code-row">
              <input
                v-model.trim="emailCode"
                type="text"
                class="gt-input"
                required
                maxlength="6"
                placeholder="输入 6 位邮箱验证码"
              />
              <button
                type="button"
                class="gt-btn-outline"
                style="height: 44px; white-space: nowrap;"
                :disabled="sendingCode || cooldown > 0"
                @click="handleSendCode"
              >
                {{ cooldown > 0 ? `${cooldown}s 后重发` : (sendingCode ? '发送中...' : '发送验证码') }}
              </button>
            </div>
          </div>

          <!-- 推广邀请码（URL 携带 ?ref= 时自动带出，也可手动展开填写） -->
          <div class="gt-form-group">
            <label class="gt-field-title" style="display: block;">🎁 推广邀请码（选填）</label>
            <input
              v-model.trim="inviteCode"
              type="text"
              class="gt-input"
              maxlength="24"
              placeholder="如有好友邀请码可在此填写（选填）"
            />
          </div>

          <HumanVerifyBox ref="captchaRef" v-model="captchaPayload" />

          <label class="gt-auth-agree">
            <input v-model="agreed" type="checkbox" />
            <span>
              我已阅读并同意
              <RouterLink to="/about" style="color: var(--gold-strong); font-weight: 700;">购买须知与售后服务条款</RouterLink>
            </span>
          </label>

          <button
            type="submit"
            class="gt-btn-gold gt-sheen"
            style="width: 100%; height: 48px; font-size: 15px;"
            :disabled="submitting || !agreed"
          >
            {{ submitting ? '正在创建账号...' : '创建账号' }}
          </button>
        </form>
      </div>

      <div class="gt-auth-foot">
        已有账号？
        <RouterLink :to="loginLink">直接登录</RouterLink>
      </div>
    </div>
  </div>
</template>

<script setup>
// 会员注册页视图组件（支持邮箱前缀+后缀下拉拼接与可选 SMTP 邮件验证码）
import { ref, computed, onMounted, onBeforeUnmount } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { shopApi } from '../api/shop'
import { shopState, showToast } from '../stores/shopState'
import HumanVerifyBox from '../components/HumanVerifyBox.vue'

const route = useRoute()
const router = useRouter()

const customEmailMode = ref(false)
const emailPrefix = ref('')
const selectedSuffix = ref('@gmail.com')
const fullCustomEmail = ref('')
const password = ref('')
const showPwd = ref(false)
const emailCode = ref('')
const inviteCode = ref('')
const agreed = ref(false)
const errorMsg = ref('')
const submitting = ref(false)
const sendingCode = ref(false)
const cooldown = ref(0)
const captchaRef = ref(null)
const captchaPayload = ref({ captchaToken: '', honeypot: '' })

let cooldownTimer = null

const composedEmail = computed(() => {
  if (customEmailMode.value) {
    return fullCustomEmail.value.trim()
  }
  const cleanPrefix = emailPrefix.value.replace(/@.*/, '').trim()
  return cleanPrefix ? `${cleanPrefix}${selectedSuffix.value}` : ''
})

const loginLink = computed(() => {
  const redirect = route.query.redirect
  return redirect ? { path: '/auth/login', query: { redirect } } : '/auth/login'
})

onMounted(() => {
  if (shopState.emailSuffixes?.length > 0) {
    selectedSuffix.value = shopState.emailSuffixes[0]
  }
  if (typeof route.query.ref === 'string' && route.query.ref.trim()) {
    inviteCode.value = route.query.ref.trim()
  }
})

onBeforeUnmount(() => {
  if (cooldownTimer) clearInterval(cooldownTimer)
})

function startCooldown() {
  cooldown.value = 60
  if (cooldownTimer) clearInterval(cooldownTimer)
  cooldownTimer = setInterval(() => {
    cooldown.value -= 1
    if (cooldown.value <= 0) {
      clearInterval(cooldownTimer)
      cooldownTimer = null
    }
  }, 1000)
}

async function handleSendCode() {
  if (!composedEmail.value) {
    errorMsg.value = '请先输入注册邮箱'
    return
  }
  sendingCode.value = true
  errorMsg.value = ''
  try {
    const humanCheck = captchaRef.value ? await captchaRef.value.ensurePayload() : captchaPayload.value
    const res = await shopApi.sendEmailCode(composedEmail.value, 'REGISTER', humanCheck)
    showToast(res.message || '验证码已发送')
    startCooldown()
    // 发送验证码已消耗当前一次性令牌，立即自动刷新下一枚令牌供提交注册使用
    captchaRef.value?.reset()
  } catch (e) {
    errorMsg.value = e.message || '发送验证码失败'
    captchaRef.value?.reset()
  } finally {
    sendingCode.value = false
  }
}

async function handleRegister() {
  if (submitting.value || !agreed.value) return
  if (!composedEmail.value) {
    errorMsg.value = '请填写有效的注册邮箱'
    return
  }
  submitting.value = true
  errorMsg.value = ''
  try {
    const humanCheck = captchaRef.value ? await captchaRef.value.ensurePayload() : captchaPayload.value
    const res = await shopApi.register({
      email: composedEmail.value,
      password: password.value,
      emailCode: emailCode.value,
      inviteCode: inviteCode.value,
      captchaToken: humanCheck.captchaToken,
      honeypot: humanCheck.honeypot
    })
    shopState.currentUser = res.user || null
    shopState.cartCount = res.cartCount || 0
    showToast(res.message || '注册成功')
    const raw = typeof route.query.redirect === 'string' ? route.query.redirect : ''
    const target = raw && raw.startsWith('/') && !raw.startsWith('//') ? raw : '/me'
    router.replace(target)
  } catch (e) {
    errorMsg.value = e.message || '注册失败'
    captchaRef.value?.reset()
  } finally {
    submitting.value = false
  }
}
</script>
