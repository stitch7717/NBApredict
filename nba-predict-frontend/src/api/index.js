import request, { pythonRequest } from './request'

// 定时任务接口
export const taskApi = {
  getStatus: () => request.get('/task/status'),
  getLogs: (params) => request.get('/task/log', { params }),
  getJobs: () => request.get('/task/jobs'),
  trigger: (taskName) => request.post(`/task/trigger/${taskName}`),
  pause: (taskName) => request.post(`/task/pause/${taskName}`),
  resume: (taskName) => request.post(`/task/resume/${taskName}`),
  updateCron: (taskName, cron) => request.post(`/task/cron/${taskName}`, null, { params: { cron } }),
}

// 论坛接口
export const forumApi = {
  getPosts: (params) => request.get('/forum/posts', { params }),
  getPost: (postId) => request.get(`/forum/post/${postId}`),
  createPost: (formData) => request.post('/forum/post', formData),
  deletePost: (postId) => request.delete(`/forum/post/${postId}`),
  addComment: (data) => request.post('/forum/comment', data),
  deleteComment: (commentId) => request.delete(`/forum/comment/${commentId}`),
  like: (data) => request.post('/forum/like', data),
  unlike: (params) => request.delete('/forum/like', { params }),
  myPosts: (params) => request.get('/forum/my-posts', { params }),
  myComments: (params) => request.get('/forum/my-comments', { params }),
}

// 用户预测接口
export const predictionApi = {
  submit: (data) => request.post('/prediction/submit', data),
  my: () => request.get('/prediction/my'),
  byGame: (gameId) => request.get(`/prediction/game/${gameId}`),
}

// 积分 / 签到 / 排行榜接口
export const pointApi = {
  me: () => request.get('/points/me'),
  checkin: () => request.post('/points/checkin'),
}

export const leaderboardApi = {
  points: (params) => request.get('/leaderboard/points', { params }),
  accuracy: (params) => request.get('/leaderboard/accuracy', { params }),
}

// 球员评分接口
export const ratingApi = {
  submit: (data) => request.post('/rating/submit', data),
  byGame: (gameId) => request.get(`/rating/game/${gameId}`),
}

// 统计分析接口
export const statsApi = {
  model: () => request.get('/stats/model'),
  personal: (range) => request.get('/stats/personal', { params: { range } }),
  community: () => request.get('/stats/community'),
}

// 个人中心接口
export const userApi = {
  profile: () => request.get('/user/profile'),
  favorites: () => request.get('/user/favorites'),
  addFavorite: (teamId) => request.post('/user/favorite', { teamId }),
  removeFavorite: (teamId) => request.delete(`/user/favorite/${teamId}`),
}

// 后台管理接口
export const adminApi = {
  listUsers: (params) => request.get('/admin/user/list', { params }),
  setUserStatus: (data) => request.post('/admin/user/status', data),
  resetPassword: (data) => request.post('/admin/user/reset-password', data),
  forumPosts: (params) => request.get('/admin/forum/posts', { params }),
  deleteForumPost: (postId) => request.delete(`/admin/forum/post/${postId}`),
  deleteForumComment: (commentId) => request.delete(`/admin/forum/comment/${commentId}`),
  listRatings: (params) => request.get('/admin/rating/list', { params }),
  deleteRating: (id) => request.delete(`/admin/rating/${id}`),
  listPointLogs: (params) => request.get('/admin/point-log/list', { params }),
  deletePointLog: (id) => request.delete(`/admin/point-log/${id}`),
  settlePredictions: () => request.post('/admin/prediction/settle'),
  saveTeam: (data) => request.post('/admin/team/save', data),
  savePlayer: (data) => request.post('/admin/player/save', data),
}

// 认证接口
export const authApi = {
  login: (data) => request.post('/auth/login', data),
  register: (data) => request.post('/auth/register', data),
}

// 球员接口
export const playerApi = {
  getList: (params) => request.get('/player/list', { params }),
  getDetail: (id, config) => request.get(`/player/detail/${id}`, config),
  predict: (data) => request.post('/player/predict', data),
  backtest: (data) => request.post('/player/backtest', data),
}

// 球队接口
export const teamApi = {
  getList: (params) => request.get('/team/list', { params }),
  getDetail: (id) => request.get(`/team/detail/${id}`),
  predict: (data) => request.post('/team/predict', data),
  backtest: (data) => request.post('/team/backtest', data),
  getBattleRecord: (params) => request.get('/game/battle', { params }),
}

// 预测记录接口
export const recordApi = {
  getList: (params) => request.get('/record/list', { params }),
  getDetail: (id) => request.get(`/record/detail/${id}`),
  calibrate: (params) => request.post('/record/calibrate', null, { params }),
}

// 赔率接口
export const oddsApi = {
  getSource: () => request.get('/datasource/list'),
  getList: (params) => request.get('/odds/list', { params }),
  evaluate: () => request.post('/datasource/evaluate'),
  switch: (data) => request.post('/datasource/switch', null, { params: data }),
  collect: (data) => request.post('/odds/collect', data),
  backtest: (data) => request.post('/odds/backtest', data),
}

// 数据源接口
export const datasourceApi = {
  getList: () => request.get('/datasource/list'),
  getPage: (params) => request.get('/datasource/page', { params }),
  getDetail: (id) => request.get(`/datasource/detail/${id}`),
  evaluate: () => request.post('/datasource/evaluate'),
  switch: (sourceId) => request.post('/datasource/switch', null, { params: { sourceId } }),
}

// 系统配置接口
export const configApi = {
  get: () => request.get('/config/get'),
  getByGroup: (group) => request.get(`/config/group/${group}`),
  update: (params) => request.post('/config/update', null, { params }),
}

// 赛程接口
export const gameApi = {
  getList: (params) => request.get('/game/list', { params }),
  getDetail: (id) => request.get(`/game/detail/${id}`),
  getRecent: (params) => request.get('/game/recent', { params }),
  getBattle: (params) => request.get('/game/battle', { params }),
}

// 数据接口 (Python 算法层直连，无 /api 前缀)
export const dataApi = {
  update: () => pythonRequest.post('/data/update'),
  getHistory: (params) => pythonRequest.get('/data/history', { params }),
  backup: () => pythonRequest.post('/data/backup'),
  getTeams: (season = '2025-26') => pythonRequest.get('/data/teams', { params: { season } }),
  getTeamDetail: (id, season = '2025-26') => pythonRequest.get(`/data/teams/${id}`, { params: { season } }),
  getTeamRoster: (id, season = '2025-26') => pythonRequest.get(`/data/teams/${id}/roster`, { params: { season } }),
  getPlayers: (params) => pythonRequest.get('/data/players', { params }),
  getPlayerDetail: (id, season = '2025-26') => pythonRequest.get(`/data/players/${id}`, { params: { season } }),
  getStandings: (season = '2025-26') => pythonRequest.get('/data/standings', { params: { season } }),
  getTodayGames: () => pythonRequest.get('/data/games/today'),
  getUpcomingGames: () => pythonRequest.get('/data/games/upcoming'),
  getGameBoxscore: (gameId) => pythonRequest.get(`/data/games/${gameId}/boxscore`),
  getTeamPercentiles: (id, season = '2025-26') => pythonRequest.get(`/data/teams/${id}/percentiles`, { params: { season } }),
  getPlayerPercentiles: (id, season = '2025-26') => pythonRequest.get(`/data/players/${id}/percentiles`, { params: { season } }),
}
