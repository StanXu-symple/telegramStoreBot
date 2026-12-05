<template>
  <canvas ref="canvasRef" class="gt-click-firework-canvas" aria-hidden="true"></canvas>
</template>

<script setup>
/**
 * Web 前台商城全局鼠标左键连击流金小烟花特效组件。
 * 特性：
 * 1. 普通单击不触发特效；仅当连续快速点击鼠标左键超过 1 下（即第 2 下及后续连击）时绽放流金小烟花；
 * 2. 动态读取 gilt.css 双主题 CSS 变量色板，自动适配亮色与 html.dark 暗色模式；
 * 3. 空闲时自动停止 requestAnimationFrame 循环（0 CPU 占用），并限制最大粒子数确保高频连点丝滑 60fps。
 */
import { ref, onMounted, onBeforeUnmount } from 'vue'

const canvasRef = ref(null)

/** 同屏最大粒子上限，防止超高频连点造成帧率下降 */
const MAX_PARTICLES = 280
/** 连续左键点击判定时间窗口（毫秒） */
const COMBO_WINDOW_MS = 450
/** 触发小烟花所需的最小连续点击次数（超过 1 下，即第 2 下起触发） */
const TRIGGER_MIN_CLICKS = 2
/** 触发后随持续连击递增的最大强度阶数 */
const MAX_COMBO_STAGE = 5

let ctx = null
let dpr = 1
let viewportWidth = 0
let viewportHeight = 0
let rafId = null
let lastFrameTime = 0
let lastClickTime = 0
let clickStreak = 0

const particles = []
const rings = []

/**
 * 从根文档读取当前主题（亮色 / html.dark）下的流金烟花色板。
 */
function readThemePalette() {
  const styles = window.getComputedStyle(document.documentElement)
  const pick = (name, fallback) => {
    const val = styles.getPropertyValue(name)
    return val ? val.trim() : fallback
  }
  return {
    sparks: [
      pick('--gt-spark-1', '#d97706'),
      pick('--gt-spark-2', '#f59e0b'),
      pick('--gt-spark-3', '#b45309'),
      pick('--gt-spark-4', '#eab308'),
      pick('--gt-spark-5', '#c9342f')
    ],
    ring: pick('--gt-spark-ring', 'rgba(217, 119, 6, 0.52)')
  }
}

/**
 * 同步高清 Retina 画布尺寸。
 */
function syncCanvasSize() {
  const canvas = canvasRef.value
  if (!canvas) return
  dpr = Math.min(window.devicePixelRatio || 1, 2)
  viewportWidth = window.innerWidth
  viewportHeight = window.innerHeight
  canvas.width = Math.floor(viewportWidth * dpr)
  canvas.height = Math.floor(viewportHeight * dpr)
  ctx = canvas.getContext('2d')
  if (ctx) {
    ctx.setTransform(dpr, 0, 0, dpr, 0, 0)
  }
}

/**
 * 在鼠标左键点击坐标处生成一簇流金小烟花粒子与扩散光环。
 *
 * @param {number} x          视口横坐标
 * @param {number} y          视口纵坐标
 * @param {number} burstStage 当前烟花强度阶数（1 ~ MAX_COMBO_STAGE）
 */
function spawnFireworkBurst(x, y, burstStage) {
  const palette = readThemePalette()
  // 第 2 下起绽放 16 颗粒子，随持续快速连点递增至最多 28 颗
  const count = 13 + burstStage * 3
  const speedScale = 1 + (burstStage - 1) * 0.14

  // 1. 中心瞬时扩散光环（持续连点阶数 >= 2 时追加第二道内层星环）
  rings.push({
    x,
    y,
    radius: 2,
    maxRadius: 22 + burstStage * 5,
    alpha: 0.78,
    lineWidth: 1.6,
    color: palette.ring
  })
  if (burstStage >= 2) {
    rings.push({
      x,
      y,
      radius: 1,
      maxRadius: 14 + burstStage * 3,
      alpha: 0.65,
      lineWidth: 1.1,
      color: palette.sparks[1]
    })
  }

  // 若超出同屏粒子上限，优先淘汰最早生成的旧粒子
  if (particles.length + count > MAX_PARTICLES) {
    particles.splice(0, particles.length + count - MAX_PARTICLES)
  }

  // 2. 放射状飞溅小烟花星火（混合圆点花火与四角星芒）
  const baseAngleOffset = Math.random() * Math.PI * 2
  for (let i = 0; i < count; i++) {
    const angle = baseAngleOffset + (Math.PI * 2 * i) / count + (Math.random() - 0.5) * 0.32
    const speed = (1.6 + Math.random() * 3.1) * speedScale
    const isStar = i % 4 === 0 || (burstStage >= 2 && i % 3 === 0)
    const color = palette.sparks[i % palette.sparks.length]

    particles.push({
      x,
      y,
      prevX: x,
      prevY: y,
      vx: Math.cos(angle) * speed,
      vy: Math.sin(angle) * speed - 0.35,
      gravity: 0.075 + Math.random() * 0.04,
      drag: 0.945,
      size: isStar ? 2.8 + Math.random() * 1.6 : 1.7 + Math.random() * 1.6,
      alpha: 1,
      decay: 0.022 + Math.random() * 0.014,
      rotation: Math.random() * Math.PI,
      spin: (Math.random() - 0.5) * 0.18,
      isStar,
      color
    })
  }

  ensureAnimationLoop()
}

/**
 * 绘制精致四角星芒粒子。
 */
function drawFourPointStar(context, x, y, radius, rotation) {
  const inner = radius * 0.36
  context.save()
  context.translate(x, y)
  context.rotate(rotation)
  context.beginPath()
  for (let i = 0; i < 8; i++) {
    const r = i % 2 === 0 ? radius : inner
    const a = (i * Math.PI) / 4
    const px = Math.cos(a) * r
    const py = Math.sin(a) * r
    if (i === 0) {
      context.moveTo(px, py)
    } else {
      context.lineTo(px, py)
    }
  }
  context.closePath()
  context.fill()
  context.restore()
}

/**
 * 渲染帧更新：仅在存在活跃烟花粒子或光环时持续调度。
 */
function renderFrame(timestamp) {
  if (!ctx) {
    rafId = null
    return
  }

  const dt = lastFrameTime ? Math.min((timestamp - lastFrameTime) / 16.667, 2.2) : 1
  lastFrameTime = timestamp

  ctx.clearRect(0, 0, viewportWidth, viewportHeight)

  // 更新并绘制扩散光环
  for (let i = rings.length - 1; i >= 0; i--) {
    const ring = rings[i]
    ring.radius += (ring.maxRadius - ring.radius) * 0.22 * dt
    ring.alpha -= 0.045 * dt
    if (ring.alpha <= 0.02) {
      rings.splice(i, 1)
      continue
    }
    ctx.save()
    ctx.globalAlpha = Math.max(0, ring.alpha)
    ctx.strokeStyle = ring.color
    ctx.lineWidth = ring.lineWidth
    ctx.beginPath()
    ctx.arc(ring.x, ring.y, ring.radius, 0, Math.PI * 2)
    ctx.stroke()
    ctx.restore()
  }

  // 更新并绘制烟花尾迹与星芒粒子
  for (let i = particles.length - 1; i >= 0; i--) {
    const p = particles[i]
    p.prevX = p.x
    p.prevY = p.y

    const dragFactor = Math.pow(p.drag, dt)
    p.vx *= dragFactor
    p.vy = p.vy * dragFactor + p.gravity * dt
    p.x += p.vx * dt
    p.y += p.vy * dt
    p.rotation += p.spin * dt
    p.alpha -= p.decay * dt

    if (p.alpha <= 0.02) {
      particles.splice(i, 1)
      continue
    }

    ctx.save()
    const safeAlpha = Math.max(0, p.alpha)

    // 微光花火尾迹线
    ctx.globalAlpha = safeAlpha * 0.48
    ctx.strokeStyle = p.color
    ctx.lineWidth = Math.max(0.9, p.size * 0.55)
    ctx.lineCap = 'round'
    ctx.beginPath()
    ctx.moveTo(p.prevX, p.prevY)
    ctx.lineTo(p.x, p.y)
    ctx.stroke()

    // 粒子核心（四角星芒或流金圆珠）
    ctx.globalAlpha = safeAlpha
    ctx.fillStyle = p.color
    if (p.isStar) {
      drawFourPointStar(ctx, p.x, p.y, p.size * 1.25, p.rotation)
    } else {
      ctx.beginPath()
      ctx.arc(p.x, p.y, p.size, 0, Math.PI * 2)
      ctx.fill()
    }
    ctx.restore()
  }

  if (particles.length > 0 || rings.length > 0) {
    rafId = window.requestAnimationFrame(renderFrame)
  } else {
    ctx.clearRect(0, 0, viewportWidth, viewportHeight)
    rafId = null
    lastFrameTime = 0
  }
}

function ensureAnimationLoop() {
  if (rafId === null) {
    lastFrameTime = 0
    rafId = window.requestAnimationFrame(renderFrame)
  }
}

/**
 * 监听全局鼠标左键按下事件：单击不触发，连续快速点击超过 1 下（第 2 下起）才触发小烟花。
 */
function handlePointerDown(event) {
  if (event.button !== 0) {
    return
  }
  if (event.pointerType === 'touch') {
    return
  }

  const now = performance.now()
  if (now - lastClickTime <= COMBO_WINDOW_MS) {
    clickStreak += 1
  } else {
    clickStreak = 1
  }
  lastClickTime = now

  // 第 1 下点击静默不触发，连续第 2 下及后续连击才绽放小烟花
  if (clickStreak < TRIGGER_MIN_CLICKS) {
    return
  }

  const burstStage = Math.min(clickStreak - TRIGGER_MIN_CLICKS + 1, MAX_COMBO_STAGE)
  spawnFireworkBurst(event.clientX, event.clientY, burstStage)
}

onMounted(() => {
  syncCanvasSize()
  window.addEventListener('resize', syncCanvasSize, { passive: true })
  window.addEventListener('pointerdown', handlePointerDown, { passive: true })
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', syncCanvasSize)
  window.removeEventListener('pointerdown', handlePointerDown)
  if (rafId !== null) {
    window.cancelAnimationFrame(rafId)
    rafId = null
  }
})
</script>
