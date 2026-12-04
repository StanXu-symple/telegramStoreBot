<template>
  <div class="gt-captcha-wrap">
    <!-- 隐形反 AI 蜜罐字段：对真实人类屏幕外不可见且不可聚焦，专用于诱捕 LLM DOM Agent 与自动填表脚本 -->
    <div class="gt-honeypot-trap" aria-hidden="true">
      <label :for="honeypotId">Organization Website URL (Leave Empty)</label>
      <input
        :id="honeypotId"
        v-model="honeypot"
        type="text"
        name="organization_website_url"
        tabindex="-1"
        autocomplete="off"
        @input="emitCurrent"
      />
    </div>

    <!-- 模式 A：Cloudflare Turnstile 云端无感验证（后台显式开启并配齐密钥时生效） -->
    <div v-if="effectiveMode === 'TURNSTILE'" class="gt-turnstile-box">
      <div ref="turnstileMountRef"></div>
      <div v-if="statusError" style="font-size: 12px; color: var(--danger); margin-top: 6px;">
        {{ statusError }}
      </div>
    </div>

    <!-- 模式 B：内置自托管流金 SHA-256 工作量证明（PoW，100% 纯离线兜底，兼容 HTTP 与 HTTPS） -->
    <div
      v-else-if="effectiveMode === 'POW'"
      class="gt-captcha-box"
      :class="{ 'is-ready': !!token && !verifying, 'is-error': !!statusError }"
    >
      <div class="gt-captcha-left">
        <div class="gt-captcha-badge">
          <span v-if="verifying" class="gt-captcha-spinner"></span>
          <span v-else-if="token">✓</span>
          <span v-else>!</span>
        </div>
        <div style="min-width: 0;">
          <div class="gt-captcha-title">
            <template v-if="verifying">正在执行安全环境算力核验...</template>
            <template v-else-if="token">已通过流金安全防刷验证</template>
            <template v-else>{{ statusError || '安全验证待就绪，请点击右侧刷新' }}</template>
          </div>
          <div class="gt-captcha-sub">
            <template v-if="verifying">SHA-256 Proof-of-Work · Anti-Bot Shield</template>
            <template v-else-if="token">一次性防重放加密凭证已就绪 ({{ solveCostMs }}ms)</template>
            <template v-else>Self-Hosted PoW Protection</template>
          </div>
        </div>
      </div>

      <button
        type="button"
        class="gt-captcha-refresh"
        title="重新获取安全验证挑战"
        aria-label="刷新人机安全验证"
        :disabled="verifying"
        @click="reset"
      >
        ↻
      </button>
    </div>
  </div>
</template>

<script setup>
// Web 前台商城双模防 AI 人机安全验证组件（Cloudflare Turnstile 热切换 + 内置自托管 SHA-256 PoW 兜底 + 隐形蜜罐）
import { ref, computed, watch, onMounted, onBeforeUnmount } from 'vue'
import { shopApi } from '../api/shop'
import { shopState, ensureBootstrapLoaded } from '../stores/shopState'

const props = defineProps({
  modelValue: {
    type: Object,
    default: () => ({ captchaToken: '', honeypot: '' })
  }
})

const emit = defineEmits(['update:modelValue'])

const honeypotId = `gt_hp_${Math.random().toString(36).slice(2, 9)}`
const honeypot = ref('')
const token = ref('')
const verifying = ref(false)
const statusError = ref('')
const solveCostMs = ref(0)
const turnstileMountRef = ref(null)

let turnstileWidgetId = null
let activeSolveRunId = 0
let inflightPromise = null
let unmounted = false

const effectiveMode = computed(() => {
  if (shopState.captchaMode === 'OFF') return 'OFF'
  if (shopState.captchaMode === 'TURNSTILE' && shopState.turnstileSiteKey) {
    return 'TURNSTILE'
  }
  return 'POW'
})

function emitCurrent() {
  emit('update:modelValue', {
    captchaToken: token.value,
    honeypot: honeypot.value
  })
}

// ==================== 纯 JS 标准 FIPS 180-4 SHA-256（兼容非 HTTPS 的 http://IP:端口 环境） ====================
const SHA256_K = new Int32Array([
  0x428a2f98, 0x71374491, 0xb5c0fbcf, 0xe9b5dba5, 0x3956c25b, 0x59f111f1, 0x923f82a4, 0xab1c5ed5,
  0xd807aa98, 0x12835b01, 0x243185be, 0x550c7dc3, 0x72be5d74, 0x80deb1fe, 0x9bdc06a7, 0xc19bf174,
  0xe49b69c1, 0xefbe4786, 0x0fc19dc6, 0x240ca1cc, 0x2de92c6f, 0x4a7484aa, 0x5cb0a9dc, 0x76f988da,
  0x983e5152, 0xa831c66d, 0xb00327c8, 0xbf597fc7, 0xc6e00bf3, 0xd5a79147, 0x06ca6351, 0x14292967,
  0x27b70a85, 0x2e1b2138, 0x4d2c6dfc, 0x53380d13, 0x650a7354, 0x766a0abb, 0x81c2c92e, 0x92722c85,
  0xa2bfe8a1, 0xa81a664b, 0xc24b8b70, 0xc76c51a3, 0xd192e819, 0xd6990624, 0xf40e3585, 0x106aa070,
  0x19a4c116, 0x1e376c08, 0x2748774c, 0x34b0bcb5, 0x391c0cb3, 0x4ed8aa4a, 0x5b9cca4f, 0x682e6ff3,
  0x748f82ee, 0x78a5636f, 0x84c87814, 0x8cc70208, 0x90befffa, 0xa4506ceb, 0xbef9a3f7, 0xc67178f2
])
const SHA256_W = new Int32Array(64)
const TEXT_ENCODER = new TextEncoder()

function sha256HexPure(input) {
  const bytes = TEXT_ENCODER.encode(input)
  const bitLen = bytes.length * 8
  const wordCount = (((bytes.length + 8) >> 6) + 1) << 4
  const blocks = new Int32Array(wordCount)
  for (let i = 0; i < bytes.length; i++) {
    blocks[i >> 2] |= bytes[i] << (24 - (i & 3) * 8)
  }
  blocks[bytes.length >> 2] |= 0x80 << (24 - (bytes.length & 3) * 8)
  blocks[wordCount - 2] = Math.floor(bitLen / 0x100000000)
  blocks[wordCount - 1] = bitLen | 0

  let h0 = 0x6a09e667
  let h1 = 0xbb67ae85
  let h2 = 0x3c6ef372
  let h3 = 0xa54ff53a
  let h4 = 0x510e527f
  let h5 = 0x9b05688c
  let h6 = 0x1f83d9ab
  let h7 = 0x5be0cd19

  for (let offset = 0; offset < wordCount; offset += 16) {
    for (let i = 0; i < 16; i++) {
      SHA256_W[i] = blocks[offset + i]
    }
    for (let i = 16; i < 64; i++) {
      const x = SHA256_W[i - 15]
      const y = SHA256_W[i - 2]
      const s0 = ((x >>> 7) | (x << 25)) ^ ((x >>> 18) | (x << 14)) ^ (x >>> 3)
      const s1 = ((y >>> 17) | (y << 15)) ^ ((y >>> 19) | (y << 13)) ^ (y >>> 10)
      SHA256_W[i] = (SHA256_W[i - 16] + s0 + SHA256_W[i - 7] + s1) | 0
    }

    let a = h0
    let b = h1
    let c = h2
    let d = h3
    let e = h4
    let f = h5
    let g = h6
    let h = h7

    for (let i = 0; i < 64; i++) {
      const S1 = ((e >>> 6) | (e << 26)) ^ ((e >>> 11) | (e << 21)) ^ ((e >>> 25) | (e << 7))
      const ch = (e & f) ^ (~e & g)
      const t1 = (h + S1 + ch + SHA256_K[i] + SHA256_W[i]) | 0
      const S0 = ((a >>> 2) | (a << 30)) ^ ((a >>> 13) | (a << 19)) ^ ((a >>> 22) | (a << 10))
      const maj = (a & b) ^ (a & c) ^ (b & c)
      const t2 = (S0 + maj) | 0

      h = g
      g = f
      f = e
      e = (d + t1) | 0
      d = c
      c = b
      b = a
      a = (t1 + t2) | 0
    }

    h0 = (h0 + a) | 0
    h1 = (h1 + b) | 0
    h2 = (h2 + c) | 0
    h3 = (h3 + d) | 0
    h4 = (h4 + e) | 0
    h5 = (h5 + f) | 0
    h6 = (h6 + g) | 0
    h7 = (h7 + h) | 0
  }

  return (
    (h0 >>> 0).toString(16).padStart(8, '0') +
    (h1 >>> 0).toString(16).padStart(8, '0') +
    (h2 >>> 0).toString(16).padStart(8, '0') +
    (h3 >>> 0).toString(16).padStart(8, '0') +
    (h4 >>> 0).toString(16).padStart(8, '0') +
    (h5 >>> 0).toString(16).padStart(8, '0') +
    (h6 >>> 0).toString(16).padStart(8, '0') +
    (h7 >>> 0).toString(16).padStart(8, '0')
  )
}

function encodeBase64Url(jsonStr) {
  const bytes = TEXT_ENCODER.encode(jsonStr)
  let binary = ''
  for (let i = 0; i < bytes.length; i++) {
    binary += String.fromCharCode(bytes[i])
  }
  return btoa(binary).replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '')
}

function sleep(ms) {
  return new Promise((resolve) => setTimeout(resolve, ms))
}

// ==================== Cloudflare Turnstile 脚本单例加载器 ====================
let turnstileScriptPromise = null

function loadTurnstileScript() {
  if (window.turnstile) return Promise.resolve(window.turnstile)
  if (turnstileScriptPromise) return turnstileScriptPromise
  turnstileScriptPromise = new Promise((resolve, reject) => {
    const existing = document.querySelector('script[data-gt-turnstile="1"]')
    if (existing && window.turnstile) {
      resolve(window.turnstile)
      return
    }
    const script = document.createElement('script')
    script.src = 'https://challenges.cloudflare.com/turnstile/v0/api.js?render=explicit'
    script.async = true
    script.defer = true
    script.dataset.gtTurnstile = '1'
    script.onload = () => {
      if (window.turnstile) resolve(window.turnstile)
      else reject(new Error('Turnstile SDK 加载异常'))
    }
    script.onerror = () => {
      turnstileScriptPromise = null
      reject(new Error('无法连接 Cloudflare 验证服务，请检查网络或刷新重试'))
    }
    document.head.appendChild(script)
  })
  return turnstileScriptPromise
}

async function initTurnstileWidget() {
  token.value = ''
  statusError.value = ''
  emitCurrent()
  try {
    const ts = await loadTurnstileScript()
    if (unmounted || !turnstileMountRef.value) return
    if (turnstileWidgetId !== null) {
      try {
        ts.remove(turnstileWidgetId)
      } catch (e) {}
      turnstileWidgetId = null
    }
    turnstileWidgetId = ts.render(turnstileMountRef.value, {
      sitekey: shopState.turnstileSiteKey,
      theme: shopState.isDark ? 'dark' : 'light',
      callback: (issuedToken) => {
        token.value = issuedToken || ''
        statusError.value = ''
        emitCurrent()
      },
      'expired-callback': () => {
        token.value = ''
        emitCurrent()
      },
      'error-callback': () => {
        token.value = ''
        statusError.value = '云端人机验证未通过，请点击重试'
        emitCurrent()
      }
    })
  } catch (e) {
    statusError.value = e.message || '加载验证组件失败'
  }
}

// ==================== 自托管 SHA-256 PoW 异步分片求解器 ====================
async function runPowChallenge() {
  const runId = ++activeSolveRunId
  verifying.value = true
  token.value = ''
  statusError.value = ''
  emitCurrent()

  const task = (async () => {
    try {
      const challenge = await shopApi.captchaChallenge()
      if (unmounted || runId !== activeSolveRunId) return null

      const startedAt = Date.now()
      const target = String(challenge.challenge || '').toLowerCase()
      const saltPrefix = `${challenge.salt}:`
      const maxNum = Number(challenge.maxNumber || 20000)

      let solvedNumber = -1
      const chunkSize = 3000
      for (let n = 0; n <= maxNum; n++) {
        if (sha256HexPure(saltPrefix + n) === target) {
          solvedNumber = n
          break
        }
        if (n > 0 && n % chunkSize === 0) {
          await sleep(0)
          if (unmounted || runId !== activeSolveRunId) return null
        }
      }

      if (solvedNumber < 0) {
        throw new Error('算力挑战未命中，请点击刷新重试')
      }

      const computeMs = Math.max(1, Date.now() - startedAt)
      // 保证满足服务端最小物理耗时门禁（默认 250ms），同时让流金微动效自然过渡
      const remainMs = 275 - (Date.now() - startedAt)
      if (remainMs > 0) {
        await sleep(remainMs)
      }
      if (unmounted || runId !== activeSolveRunId) return null

      const solutionJson = JSON.stringify({
        challengeId: challenge.challengeId,
        salt: challenge.salt,
        challenge: challenge.challenge,
        number: solvedNumber,
        maxNumber: challenge.maxNumber,
        issuedAtMs: challenge.issuedAtMs,
        expiresAtEpochSec: challenge.expiresAtEpochSec,
        signature: challenge.signature
      })

      solveCostMs.value = computeMs
      token.value = encodeBase64Url(solutionJson)
      emitCurrent()
      return token.value
    } catch (e) {
      if (!unmounted && runId === activeSolveRunId) {
        statusError.value = e.message || '获取安全验证失败'
      }
      return null
    } finally {
      if (!unmounted && runId === activeSolveRunId) {
        verifying.value = false
      }
      inflightPromise = null
    }
  })()

  inflightPromise = task
  return task
}

async function initializeCheck() {
  await ensureBootstrapLoaded()
  if (unmounted) return
  if (effectiveMode.value === 'OFF') {
    token.value = 'OFF'
    emitCurrent()
    return
  }
  if (effectiveMode.value === 'TURNSTILE') {
    await initTurnstileWidget()
  } else {
    await runPowChallenge()
  }
}

/**
 * 刷新或重新签发一次性人机验证凭证（在发送验证码后或表单提交报错后调用）。
 */
async function reset() {
  if (effectiveMode.value === 'OFF') return
  if (effectiveMode.value === 'TURNSTILE') {
    token.value = ''
    statusError.value = ''
    emitCurrent()
    if (window.turnstile && turnstileWidgetId !== null) {
      try {
        window.turnstile.reset(turnstileWidgetId)
        return
      } catch (e) {}
    }
    await initTurnstileWidget()
  } else {
    await runPowChallenge()
  }
}

/**
 * 供父表单提交前调用：若自托管 PoW 正在毫秒级计算中则自动等待其完成并返回最新载荷。
 */
async function ensurePayload() {
  if (effectiveMode.value === 'POW' && !token.value) {
    if (inflightPromise) {
      await inflightPromise
    } else {
      await runPowChallenge()
    }
  }
  return {
    captchaToken: token.value,
    honeypot: honeypot.value
  }
}

watch(
  () => [effectiveMode.value, shopState.isDark],
  ([nextMode], [prevMode]) => {
    if (nextMode === 'TURNSTILE') {
      initTurnstileWidget()
    } else if (nextMode === 'POW' && prevMode !== 'POW') {
      runPowChallenge()
    }
  }
)

onMounted(() => {
  initializeCheck()
})

onBeforeUnmount(() => {
  unmounted = true
  activeSolveRunId += 1
  if (window.turnstile && turnstileWidgetId !== null) {
    try {
      window.turnstile.remove(turnstileWidgetId)
    } catch (e) {}
    turnstileWidgetId = null
  }
})

defineExpose({
  reset,
  ensurePayload
})
</script>
