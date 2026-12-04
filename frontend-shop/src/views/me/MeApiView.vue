<template>
  <div>
    <div class="gt-me-head">
      <div class="gt-me-head-left">
        <div class="gt-me-head-icon">🔑</div>
        <div>
          <h2 class="gt-serif" style="margin: 0; font-size: 24px;">API 对接</h2>
          <div style="font-size: 13px; color: var(--ink-3);">管理您的分销对接 API 密钥，实现自动化拉取商品目录与余额提卡</div>
        </div>
      </div>
      <span class="gt-pill-badge">API 凭证</span>
    </div>

    <div v-if="errorMsg" class="gt-alert gt-alert-error">{{ errorMsg }}</div>

    <!-- 新生成密钥一次性明文保险箱 -->
    <div v-if="latestRawKey" class="gt-secret-vault" style="margin-top: 0;">
      <div style="font-size: 13.5px; font-weight: 700; color: var(--gold-strong);">
        ⚠️ 新生成的 API 密钥（数据库仅保存加密摘要，明文仅展示本次，请立即复制保存）：
      </div>
      <pre class="gt-secret-body">{{ latestRawKey }}</pre>
      <div style="display: flex; gap: 10px;">
        <button type="button" class="gt-btn-gold gt-btn-sm gt-sheen" @click="copyToClipboard(latestRawKey, 'API 密钥已复制')">
          📋 复制密钥
        </button>
        <button type="button" class="gt-btn-outline gt-btn-sm" @click="latestRawKey = ''">我已妥善保存</button>
      </div>
    </div>

    <!-- 未开通引导卡（对齐 shop.malong.site/me/api） -->
    <div v-if="apiData && !apiData.apiEnabled" class="gt-order-card" style="margin-top: 0;">
      <span class="gt-eyebrow">DEVELOPER & RESELLER API</span>
      <h3 class="gt-serif" style="margin: 0 0 8px; font-size: 22px;">开通 API 对接权限</h3>
      <p style="margin: 0 0 18px; color: var(--ink-2); font-size: 14px;">
        您尚未开通 API 对接功能。开通后可生成专属 <code>X-Reseller-Key</code> 凭证，通过标准 REST 接口自动查询在售库存并使用钱包余额进货提卡。
      </p>
      <button type="button" class="gt-btn-gold gt-sheen" :disabled="enabling" @click="handleEnable">
        {{ enabling ? '正在开通...' : '🚀 立即开通' }}
      </button>
    </div>

    <!-- 已开通密钥管理面板 -->
    <template v-else-if="apiData && apiData.apiEnabled">
      <div class="gt-panel">
        <h3 class="gt-panel-title">生成新 API 密钥</h3>
        <form style="display: flex; gap: 10px; flex-wrap: wrap;" @submit.prevent="handleCreateKey">
          <input
            v-model.trim="newKeyName"
            type="text"
            class="gt-input"
            style="flex: 1; min-width: 220px;"
            maxlength="40"
            placeholder="输入密钥备注名称（例如：我的下游发卡站）"
          />
          <button type="submit" class="gt-btn-gold gt-sheen" :disabled="creating">
            {{ creating ? '生成中...' : '+ 生成密钥' }}
          </button>
        </form>
      </div>

      <div class="gt-panel" style="margin-bottom: 0;">
        <h3 class="gt-panel-title">我的密钥列表</h3>

        <div v-if="apiData.keys.length > 0" style="display: flex; flex-direction: column; gap: 10px; margin-bottom: 18px;">
          <div v-for="k in apiData.keys" :key="k.id" class="gt-lookup-row" style="padding: 14px 18px;">
            <div>
              <div style="display: flex; align-items: center; gap: 8px; margin-bottom: 4px;">
                <strong>{{ k.name || '默认密钥' }}</strong>
                <code style="font-size: 12.5px; color: var(--gold-strong);">{{ k.keyPrefix }}••••••••••••</code>
                <span
                  class="gt-pill-badge"
                  :style="k.enabled ? 'background: var(--success-soft); color: var(--success);' : 'background: var(--surface-2); color: var(--ink-3);'"
                >
                  {{ k.enabled ? '生效中' : '已停用' }}
                </span>
              </div>
              <div style="font-size: 12px; color: var(--ink-3); font-family: var(--font-mono);">
                创建于 {{ k.createdAt }}{{ k.lastUsedAt ? ` · 最近调用 ${k.lastUsedAt}` : '' }}
              </div>
            </div>

            <div v-if="k.enabled" style="display: flex; gap: 8px; flex-shrink: 0;">
              <button type="button" class="gt-btn-outline gt-btn-sm" @click="handleRotate(k.id)">轮换</button>
              <button type="button" class="gt-btn-outline gt-btn-sm" style="color: var(--danger);" @click="handleRevoke(k.id)">停用</button>
            </div>
          </div>
        </div>

        <div v-else class="gt-empty-dashed" style="margin-bottom: 18px; padding: 34px 16px;">
          暂无 API 密钥，请在上方生成一个新密钥
        </div>

        <div class="gt-callout-amber" style="margin-top: 0;">
          <strong>标准请求头鉴权：</strong>
          调用分销商接口时在 HTTP Header 携带 <code>X-Reseller-Key: &lt;您的密钥&gt;</code>（注意：分销商 API 归属独立回调/后台域名端口暴露）。
        </div>
      </div>
    </template>
  </div>
</template>

<script setup>
// 个人中心「API 对接」子视图
import { ref, onMounted } from 'vue'
import { shopApi } from '../../api/shop'
import { showToast, copyToClipboard } from '../../stores/shopState'

const apiData = ref(null)
const newKeyName = ref('')
const latestRawKey = ref('')
const enabling = ref(false)
const creating = ref(false)
const errorMsg = ref('')

async function loadApiData() {
  errorMsg.value = ''
  try {
    apiData.value = await shopApi.meApi()
  } catch (e) {
    errorMsg.value = e.message || '加载 API 信息失败'
  }
}

async function handleEnable() {
  enabling.value = true
  errorMsg.value = ''
  try {
    apiData.value = await shopApi.enableApi()
    showToast('API 对接已开通')
  } catch (e) {
    errorMsg.value = e.message || '开通失败'
  } finally {
    enabling.value = false
  }
}

async function handleCreateKey() {
  creating.value = true
  errorMsg.value = ''
  try {
    const res = await shopApi.createApiKey(newKeyName.value)
    latestRawKey.value = res.rawKey || ''
    newKeyName.value = ''
    showToast('新密钥已生成，请立即复制保存')
    await loadApiData()
  } catch (e) {
    errorMsg.value = e.message || '生成密钥失败'
  } finally {
    creating.value = false
  }
}

async function handleRotate(id) {
  if (!window.confirm('轮换后旧密钥将立即失效并生成新密钥，确认继续吗？')) return
  try {
    const res = await shopApi.rotateApiKey(id)
    latestRawKey.value = res.rawKey || ''
    showToast('密钥已轮换，请复制新密钥')
    await loadApiData()
  } catch (e) {
    errorMsg.value = e.message || '轮换失败'
  }
}

async function handleRevoke(id) {
  if (!window.confirm('确认停用该 API 密钥吗？')) return
  try {
    await shopApi.revokeApiKey(id)
    showToast('密钥已停用')
    await loadApiData()
  } catch (e) {
    errorMsg.value = e.message || '停用失败'
  }
}

onMounted(() => {
  loadApiData()
})
</script>
