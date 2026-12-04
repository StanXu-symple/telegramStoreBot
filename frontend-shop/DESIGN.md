# Web 前台商城视觉与交互设计规范（流金 Gilt 主题）

> 本规范**仅适用于 `frontend-shop/`（Vue 3 Web 前台商城）**，与 Thymeleaf 管理后台（`admin.css`）完全隔离。  
> 凡涉及 `frontend-shop/` 下任何页面新增、组件开发或样式调整，必须先阅读本文件与 `src/styles/gilt.css`，确保视觉语言、暗色模式与交互细节完全一致。

---

## 1. 风格定位与单一事实来源

- **整体审美定位**：**Apple 极简中性底盘 × 轻奢流金（Gilt / Quiet Luxury）× 现代杂志编辑排印 × `1.586:1` 实体金属会员卡拟物**。
- **样式单一事实来源**：`frontend-shop/src/styles/gilt.css`。
  - 所有页面共享 `body.gilt-tokens` 根上下文与 `.gt-*` 命名体系（移动端底部栏为 `.gilt-tabbar`）。
  - 优先直接复用 `gilt.css` 中已有的布局类、组件类与 CSS 变量；确需新增样式时，统一以 `.gt-*` 前缀追加至 `gilt.css`，并同时保证亮色与 `html.dark` 暗色模式可用。

---

## 2. 强制红线（严禁事项）

1. **禁止引入第三方 UI/CSS/图标框架与外网 CDN**：
   - 严禁安装或引入 Tailwind CSS、Element Plus、Naive UI、Ant Design Vue、Bootstrap、Lucide/FontAwesome 包或任何 Google Fonts 外链；保持 `package.json` 极简（仅 Vue 3 + Vue Router），确保容器内纯离线运行（唯一例外：管理员在后台显式切换至 Cloudflare Turnstile 人机验证模式时，按需动态加载官方 `challenges.cloudflare.com` 脚本；默认自托管 PoW 模式保持 100% 离线）。
2. **禁止风格漂移与后台串味**：
   - 严禁使用通用 SaaS 蓝紫配色（如 `#2563eb`、`#6366f1`、紫蓝渐变等），严禁照搬管理后台 `admin.css` 的视觉样式，严禁在前台任何位置暴露 `/admin` 路径或后台入口。
3. **禁止破坏暗色模式的硬编码色值**：
   - 禁止在组件内联 `style` 或 `<style scoped>` 中写死背景色、文字色、边框色（如 `#ffffff`、`#000000`、`#333333`、`#f5f5f5`）。**所有表面、文字、边框、高亮色必须引用 `gilt.css` 的 CSS 变量**。
4. **禁止绕过统一封装**：
   - 所有接口请求必须经由 `src/api/shop.js`（自动附带 `credentials: 'same-origin'`，非 GET 写操作自动附带 `X-Requested-With: XMLHttpRequest`）。
   - 全局轻提示与剪贴板复制必须统一调用 `src/stores/shopState.js` 的 `showToast()` 与 `copyToClipboard()`，禁止使用裸 `alert()`（破坏性二次确认除外）。

---

## 3. 色彩与双主题 Token 体系

`index.html` 在首屏通过内联脚本读取 `localStorage.getItem('tg_shop_theme')` 决定是否在 `<html>` 上挂载 `dark` 类，运行时通过 `shopState.js` 的 `toggleTheme()` 切换。新增界面**必须同时兼容亮/暗双模式**。

| 语义用途 | CSS 变量 | 亮色值（`:root`） | 暗色值（`html.dark`） | 使用场景 |
| :--- | :--- | :--- | :--- | :--- |
| 页面画布底色 | `--bg` | `#f5f5f7` | `#070709` | 页面主背景（Apple 中性浅灰 / 黑曜石暗底） |
| 次级暖灰背景 | `--bg-warm` | `#ececf0` | `#121215` | 过渡底块 |
| 卡片/面板表层 | `--surface` | `#ffffff` | `#18181c` | `.gt-panel`、表单输入框、公告卡、空状态容器 |
| 二级凹陷表层 | `--surface-2` | `#f2f2f4` | `#242429` | 订单条目框、页脚背景、禁用按钮、复制框 |
| 顶栏/底栏毛玻璃 | `--header-bg` | `rgba(255,255,255,0.78)` | `rgba(20,20,24,0.80)` | 搭配 `backdrop-filter: saturate(180%) blur(20px)` |
| 弹窗表层 | `--modal-bg` | `rgba(255,255,255,0.96)` | `rgba(26,26,30,0.96)` | 模态框对话框 |
| 主文字（一级墨） | `--ink` | `#1d1d1f` | `#f5f5f7` | 标题、正文主色、主数据 |
| 次文字（二级墨） | `--ink-2` | `#424245` | `#b4b4bb` | 描述段落、导航项、汇总标签 |
| 弱文字（三级墨） | `--ink-3` | `#6e6e73` | `#86868e` | 面包屑、时间戳、辅助说明、占位提示 |
| 常规/强调描边 | `--border` / `--border-strong` | 黑 10% / 20% | 白 12% / 24% | 卡片外框、分割线、输入框与次按钮边框 |
| 流金主色 / 深金 | `--gold` / `--gold-strong` | `#d97706` / `#b45309` | `#fbbf24` / `#f7bd4e` | 激活指示线、字眉、链接悬停、金额强调、勾选高亮 |
| 流金柔底 / 金边 | `--gold-soft` / `--gold-border` | 琥珀 12% / 42% | 亮金 15% / 42% | 徽标背景、选中光环、重点卡片描边 |
| 金属按钮亮金渐变 | `--gold-bright` + `--gold-btn-ink` | 5 段亮金渐变 + `#2a1a02` | 同左 | 主 CTA 按钮、激活分类胶囊、立即购买条 |
| 流金渐变标题 / 细线 | `--gold-title-text` / `--gold-hairline` | 多段金箔渐变 | 同左 | `.gt-gold-text`、`.gt-gold-rule` |
| 暖金业务底板 | `--pay-card-bg` / `--order-lookup-bg` / `--confirm-box-bg` | 奶油暖金渐变 | 暗棕金渐变 | 支付方式单选卡、查单卡、卡密保险箱、下单确认框 |
| 状态语义色 | `--success` / `--danger`（及 `*-soft`） | `#15803d` / `#c9342f` | `#4ade80` / `#f87171` | 成功/已交付、错误提示、危险取消操作 |

---

## 4. 排印、几何与动效规范

1. **三套离线字体栈**（均已定义在 `gilt.css`，禁止替换为外链字体）：
   - `--font-display`（软衬线编辑风）：`"Fraunces", "Iowan Old Style", "Palatino Linotype", "Georgia", "Noto Serif SC", "Songti SC", "STSong", serif` —— 用于 `.gt-serif` 页面标题、区块标题、`.gt-panel-title` 面板标题与 `.gt-step-num` 步骤数字。
   - `--font-body`（无衬线正文）：`"Inter", -apple-system, BlinkMacSystemFont, "SF Pro Text", "PingFang SC", ...` —— 默认字号 `15px`，行高 `1.62`。
   - `--font-mono`（等宽字体）：用于卡号、订单号、倒计时、卡密内容与复制框。
2. **编辑杂志风排印约定**：
   - 重要区块与卡片顶部使用全大写宽字距英文字眉 `.gt-eyebrow`（`11px`、`font-weight: 700`、`letter-spacing: 0.34em`、`color: var(--gold-strong)`，如 `MEMBERSHIP STORE`、`SECURITY VERIFICATION`）。
   - 所有价格、库存数、订单金额、倒计时必须启用等宽数字 `font-variant-numeric: tabular-nums`。
   - 商品价格统一拆分三段层级：`.gt-price-sym`（符号）+ `.gt-price-int`（加粗大字整数）+ `.gt-price-dec`（小数位）。
3. **圆角、阴影与物理缓动**：
   - 圆角阶梯：`--r-sm: 0.5rem`、`--r: 0.75rem`、`--r-lg: 1rem`、`--r-xl: 1.35rem`、`--r-pill: 999px`（主次按钮与胶囊徽标一律全圆角 `--r-pill`）。
   - 阴影层级：常规面板 `--shadow-sm`，重点流金卡 `--shadow`，悬浮/模态框/金属卡 `--shadow-lg`，金色按钮 `--shadow-gold`（带顶部 `inset 0 1px 0` 金属倒角高光）。
   - 动效曲线：全局唯一缓动 `--ease: cubic-bezier(0.16, 1, 0.3, 1)`，悬停微浮 `translateY(-1px)` 至 `translateY(-4px)`。
   - 主按钮（`.gt-btn-gold`）、购买条（`.gt-buybar`）与实体卡面（`.gt-bank`）默认叠加 `.gt-sheen` 悬停斜向扫光层。

---

## 5. 核心视觉资产：`1.586:1` 实体金属会员卡

- 所有商品主视觉统一采用 `src/components/BankCard.vue`（列表页封装为 `src/components/ProductBrick.vue`），严格遵守信用卡比例 `aspect-ratio: 1.586 / 1`：
  - **正面**：品牌图标与大写品牌名、单字母金币章（`.gt-bank-coin`）、EMV 芯片（`.gt-emv-chip`）+ NFC 感应波纹（`.gt-nfc-icon`）、居中主副标题、底部掩码卡号与工艺铭文。
  - **背面（`back-side="true"`）**：顶部磁条（`.gt-bank-magstripe`）、SKU/交付方式签名栏（`.gt-bank-cvv-bar`）、分类/形态/时长/质保元数据。
- **6 种金属涂装类必须与后端 `ShopViewConstants.CARD_FINISH_CLASSES` 严格对应**，前端禁止私自创造未对齐的涂装名：
  - `gt-finish-ivory`（IVORY GOLD）
  - `gt-finish-emerald`（GREEN GOLD）
  - `gt-finish-obsidian`（BLACK GOLD）
  - `gt-finish-sapphire`（SAPPHIRE GOLD）
  - `gt-finish-bronze`（AMBER GOLD）
  - `gt-finish-crimson`（CRIMSON GOLD）

---

## 6. 页面标准骨架与既有类/组件复用清单

### 标准内页结构模板

新增独立业务页时，应沿用与 `ProductsView` / `CheckoutView` / `OrderLookupView` / `AboutView` 一致的骨架：

```html
<div class="gt-container" style="padding-bottom: 56px;">
  <!-- 1. 页头：面包屑 + 衬线大标题 + 副标题 -->
  <div class="gt-page-head">
    <div class="gt-breadcrumb">
      <RouterLink to="/">首页</RouterLink>
      <span>&gt;</span>
      <span>当前页面名</span>
    </div>
    <h1 class="gt-serif gt-page-title">页面主标题</h1>
    <p class="gt-page-sub">一句话说明当前页面用途</p>
  </div>

  <!-- 可选：流金渐隐分割线 -->
  <hr class="gt-gold-rule" style="margin-bottom: 24px;" />

  <!-- 2. 主内容区：单栏 .gt-panel 或双栏 .gt-checkout-grid / .gt-catalog-layout -->
  <div class="gt-panel">
    <span class="gt-eyebrow">SECTION LABEL</span>
    <h2 class="gt-panel-title">区块标题</h2>
    ...
  </div>
</div>
```

### 常用复用类速查

| 类别 | 优先复用的类名 / 组件 | 说明 |
| :--- | :--- | :--- |
| **容器与布局** | `.gt-container`、`.gt-section`、`.gt-section-head`、`.gt-catalog-layout`、`.gt-checkout-grid`、`.gt-checkout-aside`、`.gt-product-grid`、`.gt-news-grid`、`.gt-steps-grid` | 最大宽度 `1200px`，左右 `24px` 留白（移动端 `16px`） |
| **卡片与容器** | `.gt-panel`、`.gt-order-card`、`.gt-secret-vault`、`.gt-confirm-box`、`.gt-callout-amber`、`.gt-reassure-bar`、`.gt-empty-dashed` | 常规信息用 `.gt-panel`，重点金边操作卡用 `.gt-order-card`，空状态用虚线框 `.gt-empty-dashed` |
| **按钮与标签** | `.gt-btn-gold.gt-sheen`、`.gt-btn-outline`、`.gt-btn-sm`、`.gt-text-btn`、`.gt-icon-btn`、`.gt-pill-badge`、`.gt-cat-pills` / `.gt-cat-pill` | 每屏只保留 1 个高视觉权重 `.gt-btn-gold.gt-sheen` 主动作，次要动作一律用 `.gt-btn-outline` |
| **表单与控件** | `.gt-input`、`.gt-textarea`、`.gt-field-title`、`.gt-form-grid-2`、`.gt-stepper`、`.gt-pay-list` / `.gt-pay-option`、`.gt-copy-field` | 统一 `44px` 输入高度，聚焦态带金色外光环 |
| **状态与反馈** | `.gt-alert.gt-alert-success`、`.gt-alert.gt-alert-error`、`.gt-countdown`、`.gt-steps-bar`、`.gt-dot`（`--low` / `--out`） | 轻提示统一调 `showToast()`，弹窗复用 `.gt-modal-backdrop` + `.gt-modal-dialog` |
| **共享组件** | `ShopHeader.vue`、`ShopFooter.vue`、`BankCard.vue`、`ProductBrick.vue`、`NoticeModal.vue` | 顶栏与页脚（含移动端底栏）已由 `App.vue` 全局挂载，子页面无需重复引入 |

### 图标使用规范

- 导航栏、功能卡片、空状态、箭头等**结构性图标**：使用内联纯线条 SVG（`viewBox="0 0 24 24"`、`fill="none"`、`stroke="currentColor"`、`stroke-width="2"`、`stroke-linecap="round"`、`stroke-linejoin="round"`），不引入第三方图标字体或图标库。
- 按钮前缀、状态提示、分类标识等**业务文案装饰**：可克制使用语义清晰的 Emoji（如 `⚡`、`📋`、`🔒`、`🛒`），与既有页面保持一致。

---

## 7. 响应式与移动端底栏兼容

必须遵守 `gilt.css` 既有的两档断点：
- **`<= 960px`（平板 / 移动端）**：
  - 顶部 `.gt-nav` 隐藏，底部固定出现 `62px` 高的 5 栏毛玻璃导航 `.gilt-tabbar`，且 `body.gilt-tokens` 自动附加 `padding-bottom: 68px`。
  - `.gt-hero-grid`、`.gt-detail-grid`、`.gt-checkout-grid`、`.gt-catalog-layout` 自动单列堆叠，粘性侧栏取消 `sticky`。
  - **新增页面若包含底部固定栏或悬浮元素，必须避让底栏高度（`bottom >= 72px`）**，避免被 `.gilt-tabbar` 遮挡。
- **`<= 640px`（手机窄屏）**：
  - `.gt-container` 左右内边距缩为 `16px`，页面/区块大标题缩为 `25px`，双列表单 `.gt-form-grid-2` 与查单网格 `.gt-lookup-grid` 切换为单列，主次按钮组垂直堆叠。

---

## 8. 新增或改造页面的交付自检清单

每次提交 `frontend-shop/` 代码前，逐项确认：
1. **视觉一致性**：页面骨架、字眉、衬线标题、流金按钮、圆角与阴影均复用 `gilt.css`（无蓝紫默认样式、无后台风格渗入）。
2. **双主题无破版**：组件内无硬编码明暗色值，亮色与 `html.dark` 暗色下文字对比度、边框与面板层次均清晰可读。
3. **零外部依赖**：未向 `package.json` 引入额外 UI/CSS/图标库，未引入任何外网字体/CDN 链接。
4. **响应式适配**：在 `>960px`、`<=960px`、`<=640px` 均无横向溢出，核心 CTA 不被移动端 `.gilt-tabbar` 遮挡。
5. **路由与元信息**：新增路由已在 `src/router/index.js` 注册并配置中文 `meta.title`，导航高亮与 `ShopHeader.vue` / `ShopFooter.vue` 保持一致。
6. **构建验证**：在 `frontend-shop/` 目录执行 `npm run build` 无报错。
