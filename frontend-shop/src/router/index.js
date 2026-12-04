import { createRouter, createWebHistory } from 'vue-router'
import HomeView from '../views/HomeView.vue'
import ProductsView from '../views/ProductsView.vue'
import ProductDetailView from '../views/ProductDetailView.vue'
import CartView from '../views/CartView.vue'
import CheckoutView from '../views/CheckoutView.vue'
import OrderDetailView from '../views/OrderDetailView.vue'
import OrderLookupView from '../views/OrderLookupView.vue'
import AnnouncementsView from '../views/AnnouncementsView.vue'
import AboutView from '../views/AboutView.vue'
import { shopState } from '../stores/shopState'

// Web 前台商城路由表（HTML5 History 模式，由容器内商城端口 Nginx try_files 兜底）
const routes = [
  { path: '/', name: 'home', component: HomeView, meta: { title: '严选数字会员商城' } },
  { path: '/products', name: 'products', component: ProductsView, meta: { title: '商品中心' } },
  { path: '/products/:id', name: 'productDetail', component: ProductDetailView, meta: { title: '商品详情' } },
  { path: '/cart', name: 'cart', component: CartView, meta: { title: '购物车' } },
  { path: '/checkout', name: 'checkout', component: CheckoutView, meta: { title: '订单结算' } },
  { path: '/orders/lookup', name: 'orderLookup', component: OrderLookupView, meta: { title: '游客订单查询' } },
  { path: '/orders/:orderNo', name: 'orderDetail', component: OrderDetailView, meta: { title: '订单收银与提卡' } },
  { path: '/announcements', name: 'announcements', component: AnnouncementsView, meta: { title: '商城公告' } },
  { path: '/about', name: 'about', component: AboutView, meta: { title: '关于与售后' } },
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

router.afterEach((to) => {
  const pageTitle = to.meta?.title || ''
  document.title = pageTitle ? `${pageTitle} · ${shopState.storeName}` : shopState.storeName
})

export default router
