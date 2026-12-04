<template>
  <div class="gt-container" style="padding-bottom: 56px;">
    <div class="gt-page-head">
      <div class="gt-breadcrumb">
        <RouterLink to="/">首页</RouterLink>
        <span>&gt;</span>
        <span>关于与售后</span>
      </div>
      <h1 class="gt-serif gt-page-title">购买须知与售后服务</h1>
      <p class="gt-page-sub">{{ shopState.storeName }} · 自营数字会员商城服务说明</p>
    </div>

    <hr class="gt-gold-rule" style="margin-bottom: 28px;" />

    <div class="gt-checkout-grid">
      <div>
        <div class="gt-panel">
          <h2 class="gt-panel-title">📖 购卡与提取指南</h2>
          <div class="gt-prose-text">{{ shopState.helpMessage }}</div>
        </div>

        <div class="gt-panel">
          <h2 class="gt-panel-title">🛡️ 发货机制与质保政策</h2>
          <div class="gt-steps-grid" style="padding: 8px 0 0;">
            <div class="gt-step-item">
              <h3>⚡ 自动交付商品</h3>
              <p>系统完成链上或网关收款核验后，立即从独立卡密池为您分配专属卡密，全程自动化零等待。</p>
            </div>
            <div class="gt-step-item">
              <h3>✎ 人工 / 代发商品</h3>
              <p>针对定制升级或官方直充规格，付款确认后店长将按订单顺序第一时间完成交付并更新至订单页。</p>
            </div>
            <div class="gt-step-item">
              <h3>🔐 隐私与查单保障</h3>
              <p>订单查询密码经 BCrypt 单向加密存储，请妥善保管您的下单邮箱与查询密码以便随时提取凭证。</p>
            </div>
          </div>
        </div>
      </div>

      <aside class="gt-checkout-aside">
        <div class="gt-panel">
          <h2 class="gt-panel-title">🎧 联系客服</h2>
          <p style="color: var(--ink-2); white-space: pre-line; margin: 0 0 16px;">{{ shopState.supportContact }}</p>

          <div v-if="shopState.announceChannel" style="margin-bottom: 14px; font-size: 13.5px; color: var(--ink-2);">
            <strong>官方公告频道：</strong>
            <span>{{ shopState.announceChannel }}</span>
          </div>

          <div style="display: flex; flex-direction: column; gap: 10px;">
            <a
              v-if="shopState.botLink"
              :href="shopState.botLink"
              target="_blank"
              rel="noopener"
              class="gt-btn-gold gt-sheen"
              style="width: 100%;"
            >
              🤖 打开 Telegram 机器人商城
            </a>
            <RouterLink to="/orders/lookup" class="gt-btn-outline" style="width: 100%;">
              📋 前往游客订单查询
            </RouterLink>
          </div>
        </div>
      </aside>
    </div>
  </div>
</template>

<script setup>
// 关于我们与售后服务说明视图组件
import { shopState } from '../stores/shopState'
</script>
