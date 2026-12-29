import { createRouter, createWebHistory } from 'vue-router'

const routes = [
  // 身份入口页（无布局）
  {
    path: '/entry',
    name: 'Entry',
    component: () => import('@/views/entry/index.vue'),
    meta: { title: '选择身份' },
  },
  {
    path: '/',
    component: () => import('@/layouts/MainLayout.vue'),
    children: [
      // === v2 新页面 ===
      {
        path: '',
        name: 'Home',
        component: () => import('@/views/home/index.vue'),
        meta: { title: '首页' },
      },
      {
        path: 'game/:gameId',
        name: 'GameDetail',
        component: () => import('@/views/game/detail.vue'),
        meta: { title: '比赛详情' },
      },
      {
        path: 'predict',
        name: 'Predict',
        component: () => import('@/views/predict/index.vue'),
        meta: { title: '预测' },
      },
      {
        path: 'players',
        name: 'Players',
        component: () => import('@/views/players/index.vue'),
        meta: { title: '球员数据' },
      },
      {
        path: 'teams',
        name: 'Teams',
        component: () => import('@/views/teams/index.vue'),
        meta: { title: '球队数据' },
      },
      {
        path: 'settings',
        name: 'Settings',
        component: () => import('@/views/settings/index.vue'),
        meta: { title: '系统设置' },
      },
      // === 旧路由保留（兼容） ===
      {
        path: 'player/list',
        name: 'PlayerList',
        component: () => import('@/views/player/list.vue'),
        meta: { title: '球员列表' },
      },
      {
        path: 'player/predict',
        name: 'PlayerPredict',
        component: () => import('@/views/player/predict.vue'),
        meta: { title: '球员预测' },
      },
      {
        path: 'player/detail/:playerId',
        name: 'PlayerDetail',
        component: () => import('@/views/player/detail.vue'),
        meta: { title: '球员信息' },
      },
      {
        path: 'team/list',
        name: 'TeamList',
        component: () => import('@/views/team/list.vue'),
        meta: { title: '球队列表' },
      },
      {
        path: 'team/predict',
        name: 'TeamPredict',
        component: () => import('@/views/team/predict.vue'),
        meta: { title: '球队预测' },
      },
      {
        path: 'team/detail/:teamId',
        name: 'TeamDetail',
        component: () => import('@/views/team/detail.vue'),
        meta: { title: '球队详情' },
      },
      {
        path: 'odds',
        name: 'Odds',
        component: () => import('@/views/odds/index.vue'),
        meta: { title: '市场数据管理' },
      },
      {
        path: 'record',
        name: 'Record',
        component: () => import('@/views/record/index.vue'),
        meta: { title: '预测记录' },
      },
      // === 冲刺新增页面 ===
      {
        path: 'forum',
        name: 'Forum',
        component: () => import('@/views/forum/index.vue'),
        meta: { title: '论坛交流' },
      },
      {
        path: 'forum/:postId',
        name: 'ForumDetail',
        component: () => import('@/views/forum/detail.vue'),
        meta: { title: '帖子详情' },
      },
      {
        path: 'leaderboard',
        name: 'Leaderboard',
        component: () => import('@/views/leaderboard/index.vue'),
        meta: { title: '积分排行榜' },
      },
      {
        path: 'profile',
        name: 'Profile',
        component: () => import('@/views/profile/index.vue'),
        meta: { title: '个人中心' },
      },
      {
        path: 'stats',
        name: 'Stats',
        component: () => import('@/views/stats/index.vue'),
        meta: { title: '统计分析' },
      },
      {
        path: 'admin',
        name: 'Admin',
        component: () => import('@/views/admin/index.vue'),
        meta: { title: '后台管理' },
      },
      {
        path: 'task',
        name: 'Task',
        component: () => import('@/views/task/index.vue'),
        meta: { title: '定时任务' },
      },
    ],
  },
]

const router = createRouter({
  history: createWebHistory(),
  routes,
})

// 管理员专属路由（含旧版带赔率融合开关的兼容页 /team/predict）
const ADMIN_ROUTES = ['/settings', '/odds', '/record', '/admin', '/task', '/team/predict']

router.beforeEach((to, from, next) => {
  document.title = `${to.meta.title || 'NBA预测系统'} - NBA预测系统`

  // 延迟导入避免循环依赖
  const role = localStorage.getItem('nba-predict-role')

  // 未选身份 → 入口页
  if (!role && to.path !== '/entry') {
    next('/entry')
    return
  }

  // 已选身份 → 入口页跳回首页
  if (role && to.path === '/entry') {
    next('/')
    return
  }

  // 访客禁止访问管理页面
  if (role === 'guest' && ADMIN_ROUTES.some(p => to.path.startsWith(p))) {
    next('/')
    return
  }

  next()
})

export default router
