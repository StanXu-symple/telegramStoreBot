<template>
  <div>
    <!-- 紧凑模式（用于商品详情页底部、个人中心工单页快捷条） -->
    <template v-if="variant === 'compact'">
      <div v-if="channels.length > 0" class="gt-support-compact-grid">
        <div v-for="ch in channels" :key="ch.code" class="gt-support-chip">
          <span class="gt-support-chip-label">
            <!-- QQ 线条图标 -->
            <svg v-if="ch.channel === 'QQ'" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
              <circle cx="12" cy="10" r="6"></circle>
              <path d="M6 16c-1.5 1.5-2 3.5-1 4.5 1 .8 3 .2 4.5-.8h5c1.5 1 3.5 1.6 4.5.8 1-1 .5-3-1-4.5"></path>
            </svg>
            <!-- 微信线条图标 -->
            <svg v-else-if="ch.channel === 'WECHAT'" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
              <path d="M21 11.5a8.38 8.38 0 0 1-.9 3.8 8.5 8.5 0 0 1-7.6 4.7 8.38 8.38 0 0 1-3.8-.9L3 21l1.9-5.7a8.38 8.38 0 0 1-.9-3.8 8.5 8.5 0 0 1 4.7-7.6 8.38 8.38 0 0 1 3.8-.9h.5a8.48 8.48 0 0 1 8 8v.5z"></path>
            </svg>
            <!-- Telegram 纸飞机线条图标 -->
            <svg v-else viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
              <line x1="22" y1="2" x2="11" y2="13"></line>
              <polygon points="22 2 15 22 11 13 2 9 22 2"></polygon>
            </svg>
            <span>{{ ch.label }}</span>
          </span>

          <template v-if="ch.account">
            <span class="gt-support-chip-code">{{ ch.account }}</span>
            <button
              type="button"
              class="gt-text-btn"
              style="font-weight: 700; color: var(--gold-strong);"
              @click="copyToClipboard(ch.account, `${ch.label}账号已复制`)"
            >
              复制
            </button>
          </template>

          <a
            v-if="ch.actionUrl"
            :href="ch.actionUrl"
            target="_blank"
            rel="noopener"
            class="gt-text-btn"
            style="font-weight: 700; color: var(--gold-strong);"
          >
            直达 ↗
          </a>

          <button
            v-if="ch.qrCodeUrl"
            type="button"
            class="gt-btn-outline gt-btn-sm"
            style="padding: 3px 10px; font-size: 12px;"
            @click="openQrModal(ch)"
          >
            二维码
          </button>
        </div>
      </div>

      <p v-else style="margin: 0; font-size: 13.5px; color: var(--ink-3);">
        {{ shopState.supportNote || '如需协助，请前往「个人中心 · 售后工单」提交咨询，客服将尽快响应处理。' }}
      </p>

      <p v-if="channels.length > 0 && shopState.supportNote" style="margin: 10px 0 0; font-size: 12.5px; color: var(--ink-3); white-space: pre-line;">
        {{ shopState.supportNote }}
      </p>
    </template>

    <!-- 完整卡片模式（用于关于与售后页、订单提卡页售后栏、找回密码页） -->
    <template v-else>
      <div v-if="channels.length > 0" class="gt-support-list">
        <div v-for="ch in channels" :key="ch.code" class="gt-support-card">
          <div class="gt-support-head">
            <div class="gt-support-head-left">
              <span class="gt-support-badge-icon">
                <svg v-if="ch.channel === 'QQ'" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                  <circle cx="12" cy="10" r="6"></circle>
                  <path d="M6 16c-1.5 1.5-2 3.5-1 4.5 1 .8 3 .2 4.5-.8h5c1.5 1 3.5 1.6 4.5.8 1-1 .5-3-1-4.5"></path>
                </svg>
                <svg v-else-if="ch.channel === 'WECHAT'" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                  <path d="M21 11.5a8.38 8.38 0 0 1-.9 3.8 8.5 8.5 0 0 1-7.6 4.7 8.38 8.38 0 0 1-3.8-.9L3 21l1.9-5.7a8.38 8.38 0 0 1-.9-3.8 8.5 8.5 0 0 1 4.7-7.6 8.38 8.38 0 0 1 3.8-.9h.5a8.48 8.48 0 0 1 8 8v.5z"></path>
                </svg>
                <svg v-else viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">
                  <line x1="22" y1="2" x2="11" y2="13"></line>
                  <polygon points="22 2 15 22 11 13 2 9 22 2"></polygon>
                </svg>
              </span>
              <span>{{ ch.label }}</span>
            </div>
            <span class="gt-pill-badge" style="font-size: 11.5px; padding: 3px 9px;">官方售后</span>
          </div>

          <!-- 方式一：联系账号（支持一键复制与 Telegram 直链） -->
          <div v-if="ch.account" class="gt-support-account-row">
            <div style="min-width: 0;">
              <div style="font-size: 11.5px; color: var(--ink-3); margin-bottom: 2px;">{{ ch.accountLabel }}</div>
              <div class="gt-support-account-val">{{ ch.account }}</div>
            </div>
            <div class="gt-support-actions">
              <button
                type="button"
                class="gt-btn-outline gt-btn-sm"
                @click="copyToClipboard(ch.account, `${ch.label}账号已复制`)"
              >
                📋 复制账号
              </button>
              <a
                v-if="ch.actionUrl"
                :href="ch.actionUrl"
                target="_blank"
                rel="noopener"
                class="gt-btn-outline gt-btn-sm"
              >
                直达对话 ↗
              </a>
            </div>
          </div>

          <!-- 方式二：二维码（可与上方账号同时展示，点击放大高清扫码） -->
          <div
            v-if="ch.qrCodeUrl"
            class="gt-support-qr-row"
            :class="{ 'gt-support-qr-row--solo': !ch.account }"
          >
            <button
              type="button"
              class="gt-qr-frame"
              :aria-label="`放大查看${ch.label}二维码`"
              @click="openQrModal(ch)"
            >
              <img :src="ch.qrCodeUrl" :alt="`${ch.label}二维码`" loading="lazy" />
            </button>
            <div class="gt-support-qr-info">
              <div class="gt-support-qr-hint">打开手机扫一扫添加{{ ch.label }}，质保核查请附上订单号</div>
              <div>
                <button type="button" class="gt-btn-outline gt-btn-sm" @click="openQrModal(ch)">
                  🔍 点击放大二维码
                </button>
              </div>
            </div>
          </div>
        </div>
      </div>

      <div v-else class="gt-callout-amber" style="margin-top: 0;">
        {{ shopState.supportNote || '如遇卡密提取或质保问题，请点击下方「提交在线售后工单」，客服核实后将第一时间处理。' }}
      </div>

      <div v-if="channels.length > 0 && shopState.supportNote" class="gt-callout-amber" style="margin-top: 12px; white-space: pre-line;">
        {{ shopState.supportNote }}
      </div>
    </template>

    <!-- 高清二维码扫码弹窗（挂载到 body，遵循 Gilt 模态框视觉规范） -->
    <Teleport to="body">
      <div v-if="activeQrChannel" class="gt-modal-backdrop" @click.self="closeQrModal">
        <div class="gt-modal-dialog" style="max-width: 400px;" role="dialog" aria-modal="true">
          <button type="button" class="gt-modal-close" aria-label="关闭二维码弹窗" @click="closeQrModal">&times;</button>

          <div class="gt-modal-head">
            <div class="gt-modal-icon">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" width="19" height="19">
                <rect x="3" y="3" width="7" height="7"></rect>
                <rect x="14" y="3" width="7" height="7"></rect>
                <rect x="14" y="14" width="7" height="7"></rect>
                <rect x="3" y="14" width="7" height="7"></rect>
              </svg>
            </div>
            <div>
              <span class="gt-eyebrow" style="margin-bottom: 2px;">AFTER-SALES SUPPORT</span>
              <h3 class="gt-serif" style="margin: 0; font-size: 19px;">{{ activeQrChannel.label }}二维码</h3>
            </div>
          </div>

          <div class="gt-qr-modal-box">
            <div class="gt-qr-modal-pad">
              <img :src="activeQrChannel.qrCodeUrl" :alt="`${activeQrChannel.label}高清二维码`" />
            </div>
            <div v-if="activeQrChannel.account" style="font-size: 13.5px; color: var(--ink-2); margin-bottom: 8px;">
              {{ activeQrChannel.accountLabel }}：<strong style="font-family: var(--font-mono); color: var(--ink);">{{ activeQrChannel.account }}</strong>
            </div>
            <div style="font-size: 12.5px; color: var(--ink-3);">
              请使用对应客户端扫描上方二维码联系官方客服
            </div>
          </div>

          <div class="gt-modal-foot" style="margin-top: 14px;">
            <button
              v-if="activeQrChannel.account"
              type="button"
              class="gt-btn-outline gt-btn-sm"
              @click="copyToClipboard(activeQrChannel.account, `${activeQrChannel.label}账号已复制`)"
            >
              📋 复制账号
            </button>
            <span v-else></span>
            <button type="button" class="gt-btn-gold gt-btn-sm gt-sheen" @click="closeQrModal">关闭窗口</button>
          </div>
        </div>
      </div>
    </Teleport>
  </div>
</template>

<script setup>
// Web 前台商城流金（Gilt）多渠道售后客服（QQ / 微信 / Telegram 账号 + 二维码）统一展示组件
import { ref, computed, onMounted, onBeforeUnmount } from 'vue'
import { shopState, copyToClipboard } from '../stores/shopState'

defineProps({
  variant: {
    type: String,
    default: 'full'
  }
})

const activeQrChannel = ref(null)

const channels = computed(() => {
  return Array.isArray(shopState.supportChannels) ? shopState.supportChannels : []
})

function openQrModal(ch) {
  activeQrChannel.value = ch
}

function closeQrModal() {
  activeQrChannel.value = null
}

function handleKeydown(e) {
  if (e.key === 'Escape' && activeQrChannel.value) {
    closeQrModal()
  }
}

onMounted(() => {
  window.addEventListener('keydown', handleKeydown)
})

onBeforeUnmount(() => {
  window.removeEventListener('keydown', handleKeydown)
})
</script>
