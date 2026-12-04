<template>
  <div>
    <div class="gt-me-head">
      <div class="gt-me-head-left">
        <div class="gt-me-head-icon">👤</div>
        <div>
          <h2 class="gt-serif" style="margin: 0; font-size: 24px;">资料设置</h2>
          <div style="font-size: 13px; color: var(--ink-3);">更新您的展示昵称与通知语言偏好</div>
        </div>
      </div>
      <span class="gt-pill-badge">资料设置</span>
    </div>

    <div v-if="errorMsg" class="gt-alert gt-alert-error">{{ errorMsg }}</div>

    <div class="gt-panel" style="margin-bottom: 0;">
      <form @submit.prevent="handleSave">
        <div class="gt-form-group">
          <label class="gt-field-title" style="display: block;">注册邮箱（登录账号不可直接修改）</label>
          <input :value="email" type="email" class="gt-input" disabled style="opacity: 0.7; cursor: not-allowed;" />
        </div>

        <div class="gt-form-grid-2">
          <div>
            <label class="gt-field-title" style="display: block;">会员昵称 *</label>
            <input
              v-model.trim="nickname"
              type="text"
              class="gt-input"
              required
              maxlength="40"
              placeholder="请输入您的展示昵称"
            />
          </div>
          <div>
            <label class="gt-field-title" style="display: block;">语言偏好</label>
            <select v-model="languageCode" class="gt-input">
              <option value="zh-Hans">简体中文</option>
              <option value="en">English</option>
            </select>
          </div>
        </div>

        <button type="submit" class="gt-btn-gold gt-sheen" :disabled="saving">
          {{ saving ? '正在保存...' : '保存资料' }}
        </button>
      </form>
    </div>
  </div>
</template>

<script setup>
// 个人中心「资料设置」子视图
import { ref, onMounted } from 'vue'
import { shopApi } from '../../api/shop'
import { shopState, showToast } from '../../stores/shopState'

const email = ref('')
const nickname = ref('')
const languageCode = ref('zh-Hans')
const saving = ref(false)
const errorMsg = ref('')

onMounted(async () => {
  try {
    const res = await shopApi.meProfile()
    email.value = res.email || ''
    nickname.value = res.nickname || ''
    languageCode.value = res.languageCode || 'zh-Hans'
  } catch (e) {
    errorMsg.value = e.message || '加载个人资料失败'
  }
})

async function handleSave() {
  if (saving.value) return
  saving.value = true
  errorMsg.value = ''
  try {
    const res = await shopApi.saveProfile({
      nickname: nickname.value,
      languageCode: languageCode.value
    })
    if (res.user) {
      shopState.currentUser = res.user
    }
    showToast(res.message || '资料已保存')
  } catch (e) {
    errorMsg.value = e.message || '保存失败'
  } finally {
    saving.value = false
  }
}
</script>
