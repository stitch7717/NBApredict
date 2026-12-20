<template>
  <div class="profile-page">
    <h2 class="page-title">个人中心</h2>

    <div v-loading="loading">
      <!-- 资料与统计卡片 -->
      <div class="profile-header neu-card">
        <div class="user-block">
          <div class="avatar"><el-icon><UserFilled /></el-icon></div>
          <div>
            <div class="nickname">{{ profile?.user?.nickname || profile?.user?.username || '用户' }}</div>
            <div class="username">@{{ profile?.user?.username }}</div>
            <div class="role-tag neu-tag" :class="profile?.user?.role === 'ADMIN' ? 'neu-tag--orange' : 'neu-tag--blue'">
              {{ profile?.user?.role === 'ADMIN' ? '管理员' : '普通用户' }}
            </div>
          </div>
        </div>
        <div class="stat-grid">
          <div class="stat-item">
            <div class="stat-value">{{ points.totalPredict ?? 0 }}</div>
            <div class="stat-label">预测场次</div>
          </div>
          <div class="stat-item">
            <div class="stat-value">{{ points.hitCount ?? 0 }}</div>
            <div class="stat-label">命中场次</div>
          </div>
          <div class="stat-item">
            <div class="stat-value">{{ formatRate(points.hitRate) }}</div>
            <div class="stat-label">命中率</div>
          </div>
          <div class="stat-item">
            <div class="stat-value">{{ points.points ?? 0 }}</div>
            <div class="stat-label">当前积分</div>
          </div>
        </div>
      </div>

      <div class="neu-card" style="margin-top:16px">
        <el-tabs v-model="activeTab" class="dark-tabs">
          <!-- 我的预测 -->
          <el-tab-pane label="我的预测" name="predictions">
            <el-table v-if="predictions.length" :data="predictions" stripe class="dark-table">
              <el-table-column label="比赛日期" width="120">
                <template #default="{ row }">{{ row.gameDate || '-' }}</template>
              </el-table-column>
              <el-table-column label="对阵">
                <template #default="{ row }">
                  <span class="team-cell">
                    <TeamLogo :abbr="row.homeAbbr || ''" :size="18" />
                    {{ row.homeTeamName || '主队' }}
                    <span class="matchup-vs">vs</span>
                    <TeamLogo :abbr="row.awayAbbr || ''" :size="18" />
                    {{ row.awayTeamName || '客队' }}
                  </span>
                </template>
              </el-table-column>
              <el-table-column label="我的选择" width="100">
                <template #default="{ row }">
                  <span class="neu-tag" :class="row.pick === 'HOME' ? 'neu-tag--blue' : 'neu-tag--green'">
                    {{ row.pick === 'HOME' ? '主胜' : '客胜' }}
                  </span>
                </template>
              </el-table-column>
              <el-table-column label="结果" width="120">
                <template #default="{ row }">
                  <span v-if="row.result === 'PENDING'" class="neu-tag neu-tag--gray">待结算</span>
                  <span v-else-if="row.result === 'HIT'" class="neu-tag neu-tag--green">命中</span>
                  <span v-else class="neu-tag neu-tag--red">未命中</span>
                </template>
              </el-table-column>
              <el-table-column label="积分变化" width="110">
                <template #default="{ row }">
                  <span v-if="row.pointsChange != null" :style="{ color: row.pointsChange > 0 ? $colorPositive : $colorNegative }">
                    {{ row.pointsChange > 0 ? '+' : '' }}{{ row.pointsChange }}
                  </span>
                  <span v-else>-</span>
                </template>
              </el-table-column>
              <el-table-column label="提交时间" width="170">
                <template #default="{ row }">{{ formatTime(row.createTime) }}</template>
              </el-table-column>
            </el-table>
            <div v-else class="empty-state">暂无预测记录，去 <router-link to="/">首页赛程</router-link> 选一场比赛试试吧</div>
          </el-tab-pane>

          <!-- 我的关注 -->
          <el-tab-pane label="我的关注" name="favorites">
            <div class="fav-add">
              <el-select v-model="selectedTeamId" placeholder="选择球队" filterable style="width:220px">
                <el-option v-for="t in allTeams" :key="t.teamId" :label="t.teamName" :value="t.teamId" />
              </el-select>
              <el-button type="primary" @click="addFavorite">关注球队</el-button>
            </div>
            <div v-if="favorites.length" class="fav-grid">
              <div v-for="f in favorites" :key="f.teamId" class="fav-card">
                <TeamLogo :abbr="f.abbreviation || ''" :size="40" />
                <div class="fav-info">
                  <div class="fav-name">{{ f.teamName }}</div>
                  <div class="fav-sub">{{ f.conference }} · {{ f.division }}</div>
                </div>
                <el-button link type="danger" size="small" @click="removeFavorite(f.teamId)">取消关注</el-button>
              </div>
            </div>
            <div v-else class="empty-state">还没有关注任何球队</div>
          </el-tab-pane>

          <!-- 我的发帖 -->
          <el-tab-pane label="我的发帖" name="posts">
            <div v-if="myPosts.length" class="my-post-list">
              <div v-for="p in myPosts" :key="p.postId" class="my-post-item" @click="router.push(`/forum/${p.postId}`)">
                <div class="mp-title">{{ p.title }}</div>
                <div class="mp-meta">
                  {{ formatTime(p.createTime) }} · 浏览 {{ p.viewCount ?? 0 }} · 点赞 {{ p.likeCount ?? 0 }} · 评论 {{ p.commentCount ?? 0 }}
                </div>
              </div>
            </div>
            <div v-else class="empty-state">还没有发过帖子，去论坛分享你的看法吧</div>
          </el-tab-pane>
        </el-tabs>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { UserFilled } from '@element-plus/icons-vue'
import { userApi, predictionApi, forumApi, teamApi } from '@/api'

const router = useRouter()

const loading = ref(true)
const $colorPositive = '#50C878'
const $colorNegative = '#E97451'
const activeTab = ref('predictions')
const profile = ref(null)
const points = ref({})
const predictions = ref([])
const favorites = ref([])
const myPosts = ref([])
const allTeams = ref([])
const selectedTeamId = ref(null)

const formatTime = (t) => (t ? String(t).replace('T', ' ').slice(0, 16) : '-')
const formatRate = (r) => (r == null ? '0.0%' : (Number(r) * 100).toFixed(1) + '%')

const loadAll = async () => {
  loading.value = true
  try {
    const res = await userApi.profile()
    profile.value = res.data
    points.value = res.data?.points || {}
  } catch (e) {
    console.error('加载个人资料失败', e)
  }
  try {
    const res = await predictionApi.my()
    predictions.value = res.data || []
  } catch (e) {
    console.error('加载我的预测失败', e)
  }
  try {
    const res = await forumApi.myPosts({ page: 1, size: 50 })
    myPosts.value = res.data?.records || []
  } catch (e) {
    console.error('加载我的发帖失败', e)
  }
  await loadFavorites()
  try {
    const res = await teamApi.getList({ page: 1, size: 30 })
    allTeams.value = res.data?.records || []
  } catch (e) {
    console.error('加载球队列表失败', e)
  }
  loading.value = false
}

const loadFavorites = async () => {
  try {
    const res = await userApi.favorites()
    favorites.value = res.data || []
  } catch (e) {
    console.error('加载关注失败', e)
  }
}

const addFavorite = async () => {
  if (!selectedTeamId.value) {
    ElMessage.warning('请选择要关注的球队')
    return
  }
  try {
    await userApi.addFavorite(selectedTeamId.value)
    ElMessage.success('关注成功')
    selectedTeamId.value = null
    await loadFavorites()
  } catch (e) {
    console.error('关注失败', e)
  }
}

const removeFavorite = async (teamId) => {
  try {
    await userApi.removeFavorite(teamId)
    ElMessage.success('已取消关注')
    await loadFavorites()
  } catch (e) {
    console.error('取消关注失败', e)
  }
}

onMounted(() => {
  loadAll()
})
</script>

<style lang="scss" scoped>
.profile-page { max-width: 1100px; margin: 0 auto; }

.profile-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 24px;
  flex-wrap: wrap;
}

.user-block {
  display: flex;
  align-items: center;
  gap: 16px;

  .avatar {
    width: 64px; height: 64px; border-radius: 50%;
    display: flex; align-items: center; justify-content: center;
    font-size: 32px; color: $color-info;
    background: $bg-elevated; border: 1px solid $border-subtle;
  }
  .nickname { font-size: 20px; font-weight: 700; color: $text-primary; }
  .username { font-size: 13px; color: $text-muted; margin: 4px 0; }
}

.stat-grid { display: flex; gap: 28px; }
.stat-item { text-align: center; }
.stat-value { font-size: 26px; font-weight: 800; color: $text-primary; font-variant-numeric: tabular-nums; }
.stat-label { font-size: 12px; color: $text-muted; margin-top: 4px; }

.empty-state { color: $text-muted; text-align: center; padding: 32px 0; }
.team-cell { display: inline-flex; align-items: center; gap: 6px; }

.fav-add { display: flex; gap: 10px; margin-bottom: 14px; }
.fav-grid { display: flex; flex-direction: column; gap: 10px; }
.fav-card {
  display: flex; align-items: center; gap: 14px;
  padding: 12px 16px; border-radius: $radius-md;
  background: $bg-elevated; border: 1px solid $border-dark;

  .fav-name { color: $text-primary; font-weight: 600; }
  .fav-sub { color: $text-muted; font-size: 12px; margin-top: 2px; }
  .fav-info { flex: 1; }
}

.my-post-list { display: flex; flex-direction: column; }
.my-post-item {
  padding: 14px 4px; border-bottom: 1px solid $border-dark; cursor: pointer;
  &:hover .mp-title { color: $color-info; }
  .mp-title { color: $text-primary; font-weight: 600; margin-bottom: 6px; }
  .mp-meta { font-size: 12px; color: $text-muted; }
}
</style>
