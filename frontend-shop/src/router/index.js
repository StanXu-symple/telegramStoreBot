import { createRouter, createWebHistory } from 'vue-router'
import HomeView from '../views/HomeView.vue'
import ProductsView from '../views/ProductsView.vue'
import ProductDetailView from '../views/ProductDetailView.vue'
import CartView from '../views/CartView.vue'
import CheckoutView from '../views/CheckoutView.vue'
import OrderDetailView from '../views/OrderDetailView.vue'
import AnnouncementsView from '../views/AnnouncementsView.vue'
import AboutView from '../views/AboutView.vue'
import AuthLoginView from '../views/AuthLoginView.vue'
import AuthRegisterView from '../views/AuthRegisterView.vue'
import AuthForgotView from '../views/AuthForgotView.vue'
import MeLayout from '../views/me/MeLayout.vue'
import MeOverviewView from '../views/me/MeOverviewView.vue'
import MeOrdersView from '../views/me/MeOrdersView.vue'
import MeWalletView from '../views/me/MeWalletView.vue'
import MeAffiliateView from '../views/me/MeAffiliateView.vue'
import MeGiftCardsView from '../views/me/MeGiftCardsView.vue'
import MeSecurityView from '../views/me/MeSecurityView.vue'
import MeApiView from '../views/me/MeApiView.vue'
import MeTicketsView from '../views/me/MeTicketsView.vue'
import MeProfileView from '../views/me/MeProfileView.vue'
import { shopState, ensureBootstrapLoaded } from '../stores/shopState'

// Web 前台商城路由表（游客仅可浏览公开页，加购/结算/订单/个人中心均由 requiresAuth 门控保护）
const routes = [
  { path: '/', name: 'home', component: HomeView, meta: { title: '' } },
  { path: '/products', name: 'products', component: ProductsView, meta: { title: '商品中心' } },
  { path: '/products/:id', name: 'productDetail', component: ProductDetailView, meta: { title: '商品详情' } },
  { path: '/announcements', name: 'announcements', component: AnnouncementsView, meta: { title: '商城公告' } },
  { path: '/about', name: 'about', component: AboutView, meta: { title: '关于与售后' } },

  // 会员认证页面
  { path: '/auth/login', name: 'authLogin', component: AuthLoginView, meta: { title: '用户登录' } },
  { path: '/auth/register', name: 'authRegister', component: AuthRegisterView, meta: { title: '用户注册' } },
  { path: '/auth/forgot', name: 'authForgot', component: AuthForgotView, meta: { title: '找回密码' } },

  // 受保护会员专属路由
  { path: '/cart', name: 'cart', component: CartView, meta: { title: '购物车', requiresAuth: true } },
  { path: '/checkout', name: 'checkout', component: CheckoutView, meta: { title: '订单结算', requiresAuth: true } },
  { path: '/orders/:orderNo', name: 'orderDetail', component: OrderDetailView, meta: { title: '订单收银与提卡', requiresAuth: true } },
  {
    path: '/me',
    component: MeLayout,
    meta: { requiresAuth: true },
    children: [
      { path: '', name: 'meOverview', component: MeOverviewView, meta: { title: '个人中心' } },
      { path: 'orders', name: 'meOrders', component: MeOrdersView, meta: { title: '我的订单' } },
      { path: 'wallet', name: 'meWallet', component: MeWalletView, meta: { title: '我的钱包' } },
      { path: 'affiliate', name: 'meAffiliate', component: MeAffiliateView, meta: { title: '推广返利' } },
      { path: 'gift-cards', name: 'meGiftCards', component: MeGiftCardsView, meta: { title: '礼品卡兑换' } },
      { path: 'security', name: 'meSecurity', component: MeSecurityView, meta: { title: '安全中心' } },
      { path: 'api', name: 'meApi', component: MeApiView, meta: { title: 'API 对接' } },
      { path: 'tickets', name: 'meTickets', component: MeTicketsView, meta: { title: '售后工单' } },
      { path: 'profile', name: 'meProfile', component: MeProfileView, meta: { title: '资料设置' } }
    ]
  },

  { path: '/:pathMatch(.*)*', redirect: '/' }
]

const router = createRouter({
  history: createWebHistory(),
  routes,
  scrollBehavior(to, from, savedPosition) {
    if (to.hash) {
      return { el: to.hash, behavior: 'smooth' }
    }
    return savedPosition || { top: 0 }
  }
})

router.beforeEach(async (to) => {
  await ensureBootstrapLoaded()
  const needsAuth = to.matched.some((record) => record.meta?.requiresAuth)
  if (needsAuth && !shopState.currentUser) {
    return { path: '/auth/login', query: { redirect: to.fullPath } }
  }
  return true
})

router.afterEach((to) => {
  const pageTitle = to.meta?.title || ''
  document.title = pageTitle ? `${pageTitle} · ${shopState.storeName}` : shopState.storeName
})

export default router
