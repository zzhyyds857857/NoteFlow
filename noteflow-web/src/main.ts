import { createApp } from 'vue'
import { createPinia } from 'pinia'
import App from './App.vue'
import router from './router'
import { registerHttpHooks } from '@/utils/request'
import { useAuthStore } from '@/stores/auth'
import { useToastStore } from '@/stores/toast'
import './style.css'

const app = createApp(App)
const pinia = createPinia()

app.use(pinia)
app.use(router)

const authStore = useAuthStore(pinia)
const toastStore = useToastStore(pinia)

// 注入 Axios 全局回调：自动取 Token、401 唤起登录、统一 Toast（含 429 限流提示）
registerHttpHooks({
  getToken: () => authStore.token,
  onUnauthorized: (silentAuth) => {
    authStore.clearSession()
    if (!silentAuth) {
      toastStore.show('登录状态已失效，请重新登录', 'warning')
      authStore.openAuthModal('当前操作需要登录 NoteFlow 账号')
    }
  },
  onToast: (message, tone) => {
    toastStore.show(message, tone)
  },
})

// 若本地留有 token，静默刷新当前用户资料
if (authStore.isLoggedIn) {
  void authStore.fetchCurrentProfile(true)
}

app.mount('#app')
