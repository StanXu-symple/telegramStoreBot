import { createApp } from 'vue'
import App from './App.vue'
import router from './router'
import './styles/gilt.css'

// 启动 Vue 3 流金数字商城单页应用
createApp(App).use(router).mount('#app')
