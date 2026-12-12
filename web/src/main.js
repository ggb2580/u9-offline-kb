import { createApp } from 'vue'
import { createPinia } from 'pinia'
import App from './App.vue'
import router from './router'
import { installDevGuard } from './utils/devGuard'
import './styles/km.css'

createApp(App).use(createPinia()).use(router).mount('#app')

installDevGuard()
