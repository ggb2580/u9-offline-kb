import { createRouter, createWebHistory } from 'vue-router'
import HomeView from '../views/HomeView.vue'
import AdminView from '../views/admin/AdminView.vue'
import ArticleListView from '../views/admin/ArticleListView.vue'
import ArticleEditView from '../views/admin/ArticleEditView.vue'
import CategoryView from '../views/admin/CategoryView.vue'
import GrantView from '../views/admin/GrantView.vue'
import FileView from '../views/admin/FileView.vue'
import UserView from '../views/admin/UserView.vue'

const routes = [
  { path: '/', name: 'home', component: HomeView },
  {
    path: '/admin',
    component: AdminView,
    children: [
      { path: '', redirect: '/admin/articles' },
      { path: 'articles', name: 'admin-articles', component: ArticleListView },
      { path: 'articles/new', name: 'admin-article-new', component: ArticleEditView },
      { path: 'articles/:id/edit', name: 'admin-article-edit', component: ArticleEditView },
      { path: 'categories', name: 'admin-categories', component: CategoryView },
      { path: 'grants', name: 'admin-grants', component: GrantView },
      { path: 'users', name: 'admin-users', component: UserView },
      { path: 'files', name: 'admin-files', component: FileView }
    ]
  }
]

export default createRouter({
  history: createWebHistory(),
  routes
})
