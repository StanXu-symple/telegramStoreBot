/**
 * Web 前台商城统一 HTTP 请求封装模块。
 * 所有请求均携带同源会话 Cookie，写操作自动附带 X-Requested-With 防跨站请求头。
 */
const API_BASE = '/api/shop'

let unauthorizedHandler = null

export function setUnauthorizedHandler(fn) {
  unauthorizedHandler = fn
}

async function request(path, options = {}) {
  const method = (options.method || 'GET').toUpperCase()
  const headers = {
    Accept: 'application/json',
    ...(options.headers || {})
  }
  if (method !== 'GET') {
    headers['X-Requested-With'] = 'XMLHttpRequest'
    headers['Content-Type'] = 'application/json'
  }

  const resp = await fetch(`${API_BASE}${path}`, {
    method,
    credentials: 'same-origin',
    headers,
    body: options.body ? JSON.stringify(options.body) : undefined
  })

  let data = null
  try {
    data = await resp.json()
  } catch (e) {
    // 非 JSON 响应兜底
  }

  if (!resp.ok) {
    if (resp.status === 401 && unauthorizedHandler) {
      unauthorizedHandler(data)
    }
    const errMsg = (data && data.message) ? data.message : `请求失败 (${resp.status})`
    const err = new Error(errMsg)
    err.status = resp.status
    err.unauthorized = resp.status === 401
    throw err
  }
  return data
}

export const shopApi = {
  // 公开预览与人机验证挑战接口
  bootstrap: () => request('/bootstrap'),
  captchaChallenge: () => request('/captcha/challenge'),
  home: (categoryId) => request(categoryId ? `/home?categoryId=${encodeURIComponent(categoryId)}` : '/home'),
  products: ({ categoryId, keyword, delivery } = {}) => {
    const qs = new URLSearchParams()
    if (categoryId) qs.set('categoryId', categoryId)
    if (keyword) qs.set('keyword', keyword)
    if (delivery) qs.set('delivery', delivery)
    const str = qs.toString()
    return request(str ? `/products?${str}` : '/products')
  },
  productDetail: (id) => request(`/products/${encodeURIComponent(id)}`),
  announcements: (type) => request(type ? `/announcements?type=${encodeURIComponent(type)}` : '/announcements'),

  // 会员认证接口（均携带双模人机验证令牌与反 AI 蜜罐字段）
  sendEmailCode: (email, purpose, humanCheck = {}) =>
    request('/auth/send-code', {
      method: 'POST',
      body: {
        email,
        purpose,
        captchaToken: humanCheck.captchaToken || '',
        honeypot: humanCheck.honeypot || ''
      }
    }),
  register: (payload) => request('/auth/register', { method: 'POST', body: payload }),
  login: (payload) => request('/auth/login', { method: 'POST', body: payload }),
  logout: () => request('/auth/logout', { method: 'POST' }),
  forgotPassword: (payload) => request('/auth/forgot-password', { method: 'POST', body: payload }),

  // 会员购物车、结算与订单接口
  getCart: () => request('/cart'),
  addToCart: (productId, quantity) => request('/cart/add', { method: 'POST', body: { productId, quantity } }),
  updateCart: (productId, quantity) => request('/cart/update', { method: 'POST', body: { productId, quantity } }),
  removeFromCart: (productId) => request('/cart/remove', { method: 'POST', body: { productId } }),
  clearCart: () => request('/cart/clear', { method: 'POST' }),
  checkoutPreview: ({ productId, quantity } = {}) => {
    const qs = new URLSearchParams()
    if (productId) qs.set('productId', productId)
    if (quantity) qs.set('quantity', quantity)
    const str = qs.toString()
    return request(str ? `/checkout?${str}` : '/checkout')
  },
  submitCheckout: (payload) => request('/checkout/submit', { method: 'POST', body: payload }),
  orderDetail: (orderNo) => request(`/orders/${encodeURIComponent(orderNo)}`),
  submitProof: (orderNo, proof) => request(`/orders/${encodeURIComponent(orderNo)}/proof`, { method: 'POST', body: { proof } }),
  cancelOrder: (orderNo) => request(`/orders/${encodeURIComponent(orderNo)}/cancel`, { method: 'POST' }),
  simulateTestOrder: (orderNo) => request(`/orders/${encodeURIComponent(orderNo)}/test-simulate`, { method: 'POST' }),
  orderStatus: (orderNo) => request(`/orders/${encodeURIComponent(orderNo)}/status`),

  // 个人中心各子模块接口
  meOverview: () => request('/me/overview'),
  meOrders: ({ orderType, orderNo, status } = {}) => {
    const qs = new URLSearchParams()
    if (orderType) qs.set('orderType', orderType)
    if (orderNo) qs.set('orderNo', orderNo)
    if (status) qs.set('status', status)
    const str = qs.toString()
    return request(str ? `/me/orders?${str}` : '/me/orders')
  },
  meWallet: () => request('/me/wallet'),
  createRechargeOrder: (payload) => request('/me/wallet/recharge', { method: 'POST', body: payload }),
  meAffiliate: () => request('/me/affiliate'),
  enableAffiliate: () => request('/me/affiliate/enable', { method: 'POST' }),
  meGiftCards: () => request('/me/gift-cards'),
  redeemGiftCard: (cardCode, humanCheck = {}) =>
    request('/me/gift-cards/redeem', {
      method: 'POST',
      body: {
        cardCode,
        captchaToken: humanCheck.captchaToken || '',
        honeypot: humanCheck.honeypot || ''
      }
    }),
  meSecurity: () => request('/me/security'),
  changePassword: (payload) => request('/me/security/password', { method: 'POST', body: payload }),
  createTelegramBindCode: () => request('/me/security/telegram-bind', { method: 'POST' }),
  meApi: () => request('/me/api'),
  enableApi: () => request('/me/api/enable', { method: 'POST' }),
  createApiKey: (name) => request('/me/api/keys', { method: 'POST', body: { name } }),
  rotateApiKey: (id) => request(`/me/api/keys/${encodeURIComponent(id)}/rotate`, { method: 'POST' }),
  revokeApiKey: (id) => request(`/me/api/keys/${encodeURIComponent(id)}/revoke`, { method: 'POST' }),
  meTickets: () => request('/me/tickets'),
  createTicket: (payload) => request('/me/tickets', { method: 'POST', body: payload }),
  ticketDetail: (bareNo) => request(`/me/tickets/${encodeURIComponent(bareNo)}`),
  replyTicket: (bareNo, content) => request(`/me/tickets/${encodeURIComponent(bareNo)}/reply`, { method: 'POST', body: { content } }),
  closeTicket: (bareNo) => request(`/me/tickets/${encodeURIComponent(bareNo)}/close`, { method: 'POST' }),
  meProfile: () => request('/me/profile'),
  saveProfile: (payload) => request('/me/profile', { method: 'POST', body: payload })
}
