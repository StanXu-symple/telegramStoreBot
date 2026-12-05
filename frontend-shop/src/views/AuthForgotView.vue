<template>
  <div class="gt-container">
    <div class="gt-auth-shell">
      <div class="gt-auth-top">
        <RouterLink to="/" class="gt-auth-back">&larr; 返回首页</RouterLink>
        <span class="gt-pill-badge">找回密码</span>
      </div>

      <div class="gt-auth-card">
        <div class="gt-auth-head">
          <span class="gt-eyebrow">{{ shopState.storeName }}</span>
          <h1 class="gt-serif gt-auth-title">找回密码</h1>
          <p class="gt-auth-sub">验证注册邮箱后重置登录密码。</p>
        </div>

        <div v-if="errorMsg" class="gt-alert gt-alert-error">{{ errorMsg }}</div>

        <!-- 已开启 SMTP 邮箱验证码模式 -->
        <form v-if="shopState.emailVerificationEnabled" @submit.prevent="handleReset">
          <div class="gt-form-group">
            <label class="gt-field-title" style="display: block;">✉ 注册邮箱</label>
            <input v-model.trim="email" type="email" class="gt-input" required placeholder="请输入注册邮箱" />
          </div>

          <div class="gt-form-group">
            <label class="gt-field-title" style="display: block;">🛡 邮箱验证码</label>
            <div class="gt-code-row">
              <input v-model.trim="emailCode" type="text" class="gt-input" required maxlength="6" placeholder="输入 6 位验证码" />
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

          <div class="gt-form-group">
            <label class="gt-field-title" style="display: block;">🔒 设置新密码</label>
            <input
              v-model="newPassword"
              type="password"
              class="gt-input"
              required
              minlength="6"
              maxlength="64"
              placeholder="输入 6 ~ 64 位新登录密码"
            />
          </div>

          <HumanVerifyBox ref="captchaRef" v-model="captchaPayload" />

          <button
            type="submit"
            class="gt-btn-gold gt-sheen"
            style="width: 100%; height: 48px; font-size: 15px;"
            :disabled="submitting"
          >
            {{ submitting ? '正在重置密码...' : '重置密码' }}
          </button>
        </form>

        <!-- 未配置 SMTP 时的友好客服协助指引 -->
        <div v-else>
          <div class="gt-callout-amber" style="margin-top: 0; margin-bottom: 18px;">
            <strong>温馨提示：</strong>
            <p style="margin: 6px 0 0;">
              当前站点暂未启用自助邮件找回服务。如您忘记登录密码，请联系在线客服核实注册邮箱协助重置。
            </p>
          </div>
          <div style="margin-bottom: 18px;">
            <SupportChannelsPanel />
          </div>
          <a
            v-if="shopState.botLink"
            :href="shopState.botLink"
            target="_blank"
            rel="noopener"
            class="gt-btn-outline"
            style="width: 100%; height: 46px;"
          >
            🤖 前往 Telegram 机器人商城
          </a>
        </div>
      </div>

      <div class="gt-auth-foot">
        想起密码了？
        <RouterLink to="/auth/login">返回登录</RouterLink>
      </div>
    </div>
  </div>
</template>

<script setup>
// 找回密码视图组件
import { ref, onBeforeUnmount } from 'vue'
import { useRouter } from 'vue-router'
import { shopApi } from '../api/shop'
import { shopState, showToast } from '../stores/shopState'
import HumanVerifyBox from '../components/HumanVerifyBox.vue'
import SupportChannelsPanel from '../components/SupportChannelsPanel.vue'

const router = useRouter()

const email = ref('')
const emailCode = ref('')
const newPassword = ref('')
const errorMsg = ref('')
const sendingCode = ref(false)
const submitting = ref(false)
const cooldown = ref(0)
const captchaRef = ref(null)
const captchaPayload = ref({ captchaToken: '', honeypot: '' })

let cooldownTimer = null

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
  if (!email.value) {
    errorMsg.value = '请先输入注册邮箱'
    return
  }
  sendingCode.value = true
  errorMsg.value = ''
  try {
    const humanCheck = captchaRef.value ? await captchaRef.value.ensurePayload() : captchaPayload.value
    const res = await shopApi.sendEmailCode(email.value, 'RESET_PASSWORD', humanCheck)
    showToast(res.message || '验证码已发送')
    startCooldown()
    captchaRef.value?.reset()
  } catch (e) {
    errorMsg.value = e.message || '发送验证码失败'
    captchaRef.value?.reset()
  } finally {
    sendingCode.value = false
  }
}

async function handleReset() {
  if (submitting.value) return
  submitting.value = true
  errorMsg.value = ''
  try {
    const humanCheck = captchaRef.value ? await captchaRef.value.ensurePayload() : captchaPayload.value
    const res = await shopApi.forgotPassword({
      email: email.value,
      emailCode: emailCode.value,
      newPassword: newPassword.value,
      captchaToken: humanCheck.captchaToken,
      honeypot: humanCheck.honeypot
    })
    showToast(res.message || '密码已重置，请登录')
    router.push('/auth/login')
  } catch (e) {
    errorMsg.value = e.message || '重置密码失败'
    captchaRef.value?.reset()
  } finally {
    submitting.value = false
  }
}
</script>
