import { createRouter, createWebHistory } from 'vue-router'
import AppShell from '@/layouts/AppShell.vue'

const router = createRouter({
  history: createWebHistory(),
  routes: [
    {
      path: '/',
      component: AppShell,
      redirect: '/discover',
      children: [
        {
          path: 'discover',
          name: 'discover',
          component: () => import('@/views/DiscoverView.vue'),
          meta: { title: '发现 · NoteFlow' },
        },
        {
          path: 'publish',
          name: 'publish',
          component: () => import('@/views/PublishView.vue'),
          meta: { title: '创作笔记 · NoteFlow' },
        },
        {
          path: 'profile/:userId?',
          name: 'profile',
          component: () => import('@/views/ProfileView.vue'),
          meta: { title: '个人主页 · NoteFlow' },
        },
        {
          path: 'relations/:userId?',
          name: 'relations',
          component: () => import('@/views/RelationView.vue'),
          meta: { title: '关注与粉丝 · NoteFlow' },
        },
      ],
    },
    {
      path: '/:pathMatch(.*)*',
      redirect: '/discover',
    },
  ],
  scrollBehavior(_to, _from, savedPosition) {
    if (savedPosition) return savedPosition
    return { top: 0 }
  },
})

router.afterEach((to) => {
  if (typeof to.meta?.title === 'string') {
    document.title = to.meta.title
  }
})

export default router
