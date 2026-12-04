<template>
  <div>
    <div class="gt-me-head">
      <div class="gt-me-head-left">
        <div class="gt-me-head-icon">🛡</div>
        <div>
          <h2 class="gt-serif" style="margin: 0; font-size: 24px;">安全中心</h2>
          <div style="font-size: 13px; color: var(--ink-3);">管理 Telegram 账号互通绑定、登录密码更新与最近登录审计</div>
        </div>
      </div>
      <span class="gt-pill-badge">安全中心</span>
    </div>

    <div v-if="errorMsg" class="gt-alert gt-alert-error">{{ errorMsg }}</div>

    <!-- 1. Telegram 账号互通绑定卡片 -->
    <div class="gt-panel">
      <div style="display: flex; flex-wrap: wrap; align-items: center; justify-content: space-between; gap: 10px; margin-bottom: 10px;">
        <h3 class="gt-panel-title" style="margin: 0;">🤖 Telegram 账号绑定</h3>
        <span
          class="gt-pill-badge"
          :style="security.telegramBound ? 'background: var(--success-soft); color: var(--success);' : ''"
        >
          {{ security.telegramBound ? `已绑定 (TG ID: ${security.telegramId})` : '未绑定' }}
        </span>
      </div>

      <p style="font-size: 13.5px; color: var(--ink-2); margin: 0 0 14px;">
        绑定您的 Telegram 账号后，网页商城与机器人将共享同一份钱包余额、会员等级、订单记录与自动发货消息推送。
      </p>

      <div v-if="!security.telegramBound">
        <button type="button" class="gt-btn-outline gt-btn-sm" :disabled="generatingBind" @click="handleGenerateBind">
          {{ generatingBind ? '正在生成...' : '🔗 生成一次性绑定码（10 分钟有效）' }}
        </button>

        <div v-if="bindTicket" class="gt-secret-vault" style="margin-bottom: 0;">
          <div style="font-size: 13px; font-weight: 700; color: var(--gold-strong); margin-bottom: 8px;">
            请在 10 分钟内向商城机器人发送以下指令完成绑定：
          </div>
          <div class="gt-copy-field" style="margin-bottom: 12px;">
            <strong>{{ bindTicket.commandText }}</strong>
            <button type="button" class="gt-btn-outline gt-btn-sm" @click="copyToClipboard(bindTicket.commandText, '绑定指令已复制')">
              复制指令
            </button>
          </div>
          <div style="display: flex; flex-wrap: wrap; gap: 10px;">
            <a
              v-if="bindTicket.botDeepLink"
              :href="bindTicket.botDeepLink"
              target="_blank"
              rel="noopener"
              class="gt-btn-gold gt-btn-sm gt-sheen"
            >
              🚀 一键唤起 Telegram 自动绑定
            </a>
            <button type="button" class="gt-btn-outline gt-btn-sm" @click="loadSecurity">已完成发送，刷新状态</button>
          </div>
        </div>
      </div>
    </div>

    <!-- 2. 修改登录密码卡片 -->
    <div class="gt-panel">
      <h3 class="gt-panel-title" style="margin-bottom: 6px;">🔒 修改登录密码</h3>
      <p style="font-size: 13px; color: var(--ink-3); margin: 0 0 16px;">为保障账户与卡密安全，建议定期更新高强度密码</p>

      <form @submit.prevent="handleChangePassword">
        <div class="gt-form-group">
          <label class="gt-field-title" style="display: block;">当前密码 *</label>
          <input v-model="oldPassword" type="password" class="gt-input" required placeholder="请输入当前登录密码" />
        </div>
        <div class="gt-form-grid-2">
          <div>
            <label class="gt-field-title" style="display: block;">新密码（6 ~ 64 位） *</label>
            <input v-model="newPassword" type="password" class="gt-input" required minlength="6" maxlength="64" placeholder="请输入新密码" />
          </div>
          <div>
            <label class="gt-field-title" style="display: block;">确认新密码 *</label>
            <input v-model="confirmNewPassword" type="password" class="gt-input" required minlength="6" maxlength="64" placeholder="再次输入新密码" />
          </div>
        </div>
        <button type="submit" class="gt-btn-gold gt-sheen" :disabled="savingPwd">
          {{ savingPwd ? '正在更新密码...' : '确认修改密码' }}
        </button>
      </form>
    </div>

    <!-- 3. 最近登录记录卡片 -->
    <div class="gt-panel" style="margin-bottom: 0;">
      <h3 class="gt-panel-title" style="margin-bottom: 6px;">📋 最近登录记录</h3>
      <p style="font-size: 13px; color: var(--ink-3); margin: 0 0 14px;">用于确认账号是否存在异地或异常设备登录</p>

      <div v-if="security.loginLogs.length > 0" style="display: flex; flex-direction: column; gap: 10px;">
        <div v-for="log in security.loginLogs" :key="log.id" class="gt-lookup-row" style="padding: 12px 16px;">
          <div style="min-width: 0;">
            <div style="font-family: var(--font-mono); font-size: 13.5px; font-weight: 700;">IP: {{ log.clientIp }}</div>
            <div style="font-size: 12px; color: var(--ink-3); white-space: nowrap; overflow: hidden; text-overflow: ellipsis; max-width: 520px;">
              {{ log.userAgent || 'Web Browser' }}
            </div>
          </div>
          <div style="text-align: right; flex-shrink: 0;">
            <span class="gt-pill-badge" style="background: var(--success-soft); color: var(--success);">登录成功</span>
            <div style="font-size: 12px; color: var(--ink-3); font-family: var(--font-mono); margin-top: 4px;">{{ log.createdAt }}</div>
          </div>
        </div>
      </div>
      <div v-else class="gt-empty-dashed" style="margin-bottom: 0; padding: 32px 16px;">暂无登录记录</div>
    </div>
  </div>
</template>

<script setup>
// 个人中心「安全中心」子视图
import { ref, reactive, onMounted } from 'vue'
import { shopApi } from '../../api/shop'
import { showToast, copyToClipboard, loadBootstrap } from '../../stores/shopState'

const errorMsg = ref('')
const generatingBind = ref(false)
const bindTicket = ref(null)

const oldPassword = ref('')
const newPassword = ref('')
const confirmNewPassword = ref('')
const savingPwd = ref(false)

const security = reactive({
  email: '',
  emailVerified: false,
  telegramBound: false,
  telegramId: null,
  botLink: '',
  loginLogs: []
})

async function loadSecurity() {
  errorMsg.value = ''
  try {
    const res = await shopApi.meSecurity()
    security.email = res.email || ''
    security.emailVerified = !!res.emailVerified
    security.telegramBound = !!res.telegramBound
    security.telegramId = res.telegramId || null
    security.botLink = res.botLink || ''
    security.loginLogs = res.loginLogs || []
    if (security.telegramBound) {
      bindTicket.value = null
      loadBootstrap()
    }
  } catch (e) {
    errorMsg.value = e.message || '加载安全信息失败'
  }
}

async function handleGenerateBind() {
  generatingBind.value = true
  errorMsg.value = ''
  try {
    bindTicket.value = await shopApi.createTelegramBindCode()
  } catch (e) {
    errorMsg.value = e.message || '生成绑定码失败'
  } finally {
    generatingBind.value = false
  }
}

async function handleChangePassword() {
  if (newPassword.value !== confirmNewPassword.value) {
    errorMsg.value = '两次输入的新密码不一致'
    return
  }
  savingPwd.value = true
  errorMsg.value = ''
  try {
    const res = await shopApi.changePassword({
      oldPassword: oldPassword.value,
      newPassword: newPassword.value
    })
    oldPassword.value = ''
    newPassword.value = ''
    confirmNewPassword.value = ''
    showToast(res.message || '密码修改成功')
  } catch (e) {
    errorMsg.value = e.message || '修改密码失败'
  } finally {
    savingPwd.value = false
  }
}

onMounted(() => {
  loadSecurity()
})
</script>
