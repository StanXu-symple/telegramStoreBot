<template>
  <div>
    <div class="gt-me-head">
      <div class="gt-me-head-left">
        <div class="gt-me-head-icon">📣</div>
        <div>
          <h2 class="gt-serif" style="margin: 0; font-size: 24px;">推广返利</h2>
          <div style="font-size: 13px; color: var(--ink-3);">查看推广邀请数据与预估返佣，分享专属链接赚取奖励</div>
        </div>
      </div>
      <span class="gt-pill-badge">推广联盟</span>
    </div>

    <div v-if="errorMsg" class="gt-alert gt-alert-error">{{ errorMsg }}</div>

    <!-- 未开通引导卡（对齐 shop.malong.site/me/affiliate） -->
    <div v-if="data && !data.enabled" class="gt-order-card" style="margin-top: 0;">
      <span class="gt-eyebrow">AFFILIATE PROGRAM</span>
      <h3 class="gt-serif" style="margin: 0 0 8px; font-size: 22px;">开通专属推广联盟</h3>
      <p style="margin: 0 0 18px; color: var(--ink-2); font-size: 14px;">
        你还没有开通推广返利，开通后即可获得专属推广码与邀请注册链接，受邀好友实付订单可享 <strong>{{ data.commissionRate }}</strong> 返佣统计。
      </p>
      <button type="button" class="gt-btn-gold gt-sheen" :disabled="enabling" @click="handleEnable">
        {{ enabling ? '正在开通...' : '✨ 立即开通' }}
      </button>
    </div>

    <!-- 已开通推广面板 -->
    <template v-else-if="data && data.enabled">
      <div class="gt-stat-grid gt-stat-grid--3">
        <div class="gt-stat-card">
          <div>
            <div class="gt-stat-label">累计邀请人数</div>
            <div class="gt-stat-val">{{ data.inviteCount }}</div>
          </div>
          <div class="gt-stat-icon">👥</div>
        </div>
        <div class="gt-stat-card">
          <div>
            <div class="gt-stat-label">当前返佣比例</div>
            <div class="gt-stat-val">{{ data.commissionRate }}</div>
          </div>
          <div class="gt-stat-icon">%</div>
        </div>
        <div class="gt-stat-card">
          <div>
            <div class="gt-stat-label">预估累计佣金</div>
            <div class="gt-stat-val" style="color: var(--gold-strong);">
              {{ shopState.currencySymbol }}{{ data.estimatedCommission }}
            </div>
          </div>
          <div class="gt-stat-icon">💎</div>
        </div>
      </div>

      <div class="gt-panel" style="margin-bottom: 0;">
        <h3 class="gt-panel-title">您的专属推广凭证</h3>

        <div class="gt-field-title">专属推广邀请码</div>
        <div class="gt-copy-field" style="margin-bottom: 16px;">
          <strong style="color: var(--gold-strong); font-size: 15px;">{{ data.inviteCode }}</strong>
          <button type="button" class="gt-btn-outline gt-btn-sm" @click="copyToClipboard(data.inviteCode, '邀请码已复制')">复制邀请码</button>
        </div>

        <div class="gt-field-title">Web 商城专属邀请注册链接</div>
        <div class="gt-copy-field" style="margin-bottom: 16px;">
          <span>{{ webInviteUrl }}</span>
          <button type="button" class="gt-btn-gold gt-btn-sm gt-sheen" @click="copyToClipboard(webInviteUrl, '推广注册链接已复制')">复制链接</button>
        </div>

        <template v-if="data.botInviteLink">
          <div class="gt-field-title">Telegram 机器人专属推广链接</div>
          <div class="gt-copy-field" style="margin-bottom: 16px;">
            <span>{{ data.botInviteLink }}</span>
            <button type="button" class="gt-btn-outline gt-btn-sm" @click="copyToClipboard(data.botInviteLink, '机器人推广链接已复制')">复制链接</button>
          </div>
        </template>

        <div class="gt-callout-amber">
          <strong>结算与规则说明：</strong>
          <div style="margin-top: 4px;">{{ data.withdrawNote }}</div>
        </div>
      </div>
    </template>
  </div>
</template>

<script setup>
// 个人中心「推广返利」子视图
import { ref, computed, onMounted } from 'vue'
import { shopApi } from '../../api/shop'
import { shopState, showToast, copyToClipboard } from '../../stores/shopState'

const data = ref(null)
const enabling = ref(false)
const errorMsg = ref('')

const webInviteUrl = computed(() => {
  if (!data.value?.inviteCode) return ''
  return `${window.location.origin}/auth/register?ref=${encodeURIComponent(data.value.inviteCode)}`
})

async function loadAffiliate() {
  errorMsg.value = ''
  try {
    data.value = await shopApi.meAffiliate()
  } catch (e) {
    errorMsg.value = e.message || '加载推广数据失败'
  }
}

async function handleEnable() {
  enabling.value = true
  errorMsg.value = ''
  try {
    data.value = await shopApi.enableAffiliate()
    showToast('推广返利已开通')
  } catch (e) {
    errorMsg.value = e.message || '开通失败'
  } finally {
    enabling.value = false
  }
}

onMounted(() => {
  loadAffiliate()
})
</script>
