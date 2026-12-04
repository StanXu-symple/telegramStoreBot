/**
 * Web 前台商城统一 HTTP 请求封装模块。
 * 所有请求均携带同源会话 Cookie，写操作自动附带 X-Requested-With 防跨站请求头。
 */
const API_BASE = '/api/shop'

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
    const errMsg = (data && data.message) ? data.message : `请求失败 (${resp.status})`
    const err = new Error(errMsg)
    err.status = resp.status
    throw err
  }
  return data
}

export const shopApi = {
  bootstrap: () => request('/bootstrap'),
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
  lookupOrders: (payload) => request('/orders/lookup', { method: 'POST', body: payload }),
  orderDetail: (orderNo) => request(`/orders/${encodeURIComponent(orderNo)}`),
  verifyOrder: (orderNo, payload) => request(`/orders/${encodeURIComponent(orderNo)}/verify`, { method: 'POST', body: payload }),
  submitProof: (orderNo, proof) => request(`/orders/${encodeURIComponent(orderNo)}/proof`, { method: 'POST', body: { proof } }),
  cancelOrder: (orderNo) => request(`/orders/${encodeURIComponent(orderNo)}/cancel`, { method: 'POST' }),
  simulateTestOrder: (orderNo) => request(`/orders/${encodeURIComponent(orderNo)}/test-simulate`, { method: 'POST' }),
  orderStatus: (orderNo) => request(`/orders/${encodeURIComponent(orderNo)}/status`),
  announcements: (type) => request(type ? `/announcements?type=${encodeURIComponent(type)}` : '/announcements')
}
