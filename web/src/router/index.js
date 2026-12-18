import { createRouter, createWebHistory } from 'vue-router'
import { getToken } from '../api'
import HomeView from '../views/HomeView.vue'
import AiView from '../views/AiView.vue'
import LoginView from '../views/LoginView.vue'
import AdminView from '../views/admin/AdminView.vue'
import ArticleListView from '../views/admin/ArticleListView.vue'
import ArticleEditView from '../views/admin/ArticleEditView.vue'
import CategoryView from '../views/admin/CategoryView.vue'
import GrantView from '../views/admin/GrantView.vue'
import FileView from '../views/admin/FileView.vue'
import UserView from '../views/admin/UserView.vue'
import SecurityView from '../views/admin/SecurityView.vue'
import LogView from '../views/admin/LogView.vue'
import AiSettingsView from '../views/admin/AiSettingsView.vue'
import KnowledgeView from '../views/admin/KnowledgeView.vue'
import ArticleImportView from '../views/admin/ArticleImportView.vue'
import RagSettingsView from '../views/admin/RagSettingsView.vue'
import FeedbackView from '../views/admin/FeedbackView.vue'
import UsageView from '../views/admin/UsageView.vue'
import AgentAdminView from '../views/admin/AgentAdminView.vue'
import DashboardView from '../views/admin/DashboardView.vue'
import AccountView from '../views/admin/AccountView.vue'
import TenantView from '../views/admin/TenantView.vue'
import KnowledgeBaseView from '../views/admin/KnowledgeBaseView.vue'

const routes = [
  { path: '/', name: 'home', component: HomeView },
  { path: '/ai', name: 'ai', component: AiView },
  { path: '/login', name: 'login', component: LoginView },
  {
    path: '/admin',
    component: AdminView,
    meta: { requiresAuth: true },
    children: [
      { path: '', redirect: '/admin/articles' },
      { path: 'articles', name: 'admin-articles', component: ArticleListView },
      { path: 'articles/new', name: 'admin-article-new', component: ArticleEditView },
      { path: 'articles/import', name: 'admin-article-import', component: ArticleImportView },
      { path: 'articles/:id/edit', name: 'admin-article-edit', component: ArticleEditView },
      { path: 'categories', name: 'admin-categories', component: CategoryView },
      { path: 'grants', name: 'admin-grants', component: GrantView },
      { path: 'users', name: 'admin-users', component: UserView },
      { path: 'accounts', name: 'admin-accounts', component: AccountView },
      { path: 'tenants', name: 'admin-tenants', component: TenantView },
      { path: 'bases', name: 'admin-bases', component: KnowledgeBaseView },
      { path: 'files', name: 'admin-files', component: FileView },
      { path: 'security', name: 'admin-security', component: SecurityView },
      { path: 'ai', name: 'admin-ai', component: AiSettingsView },
      { path: 'rag', name: 'admin-rag', component: RagSettingsView },
      { path: 'knowledge', name: 'admin-knowledge', component: KnowledgeView },
      { path: 'feedback', name: 'admin-feedback', component: FeedbackView },
      { path: 'usage', name: 'admin-usage', component: UsageView },
      { path: 'agent', name: 'admin-agent', component: AgentAdminView },
      { path: 'dashboard', name: 'admin-dashboard', component: DashboardView },
      { path: 'logs', name: 'admin-logs', component: LogView }
    ]
  }
]

const router = createRouter({
  history: createWebHistory(),
  routes
})

router.beforeEach((to, from, next) => {
  if (to.meta.requiresAuth && !getToken()) {
    next('/login')
  } else {
    next()
  }
})

export default router
