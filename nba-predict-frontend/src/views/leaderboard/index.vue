<template>
  <div class="leaderboard-page">
    <h2 class="page-title">积分排行榜</h2>

    <!-- 我的战绩与签到 -->
    <div class="my-card neu-card">
      <div class="my-stats">
        <div class="ms-item">
          <div class="ms-value">{{ myPoints.points ?? 0 }}</div>
          <div class="ms-label">我的积分</div>
        </div>
        <div class="ms-item">
          <div class="ms-value">{{ formatRate(myPoints.hitRate) }}</div>
          <div class="ms-label">命中率（{{ myPoints.hitCount ?? 0 }}/{{ myPoints.totalPredict ?? 0 }}）</div>
        </div>
        <div class="ms-item">
          <div class="ms-value">{{ myPoints.checkinStreak ?? 0 }} 天</div>
          <div class="ms-label">连续签到</div>
        </div>
      </div>
      <el-button
        type="primary"
        :disabled="myPoints.checkedInToday"
        :loading="checkingIn"
        @click="handleCheckin"
      >
        {{ myPoints.checkedInToday ? '今日已签到' : '每日签到 +5' }}
      </el-button>
    </div>

    <div class="neu-card" style="margin-top:16px">
      <el-tabs v-model="activeTab" class="dark-tabs" @tab-change="onTabChange">
        <el-tab-pane label="积分榜" name="points">
          <el-table :data="pointsRows" stripe class="dark-table" v-loading="loading">
            <el-table-column label="排名" width="80">
              <template #default="{ row }">
                <span class="rank" :class="{ top3: row.rank <= 3 }">{{ row.rank }}</span>
              </template>
            </el-table-column>
            <el-table-column label="用户" prop="nickname" />
            <el-table-column label="积分" prop="points" width="100" />
            <el-table-column label="预测场次" prop="totalPredict" width="110" />
            <el-table-column label="命中场次" prop="hitCount" width="110" />
            <el-table-column label="命中率" width="110">
              <template #default="{ row }">{{ formatRate(row.hitRate) }}</template>
            </el-table-column>
          </el-table>
          <div v-if="!loading && !pointsRows.length" class="empty-state">暂无积分数据</div>
        </el-tab-pane>

        <el-tab-pane label="命中率榜" name="accuracy">
          <el-table :data="accuracyRows" stripe class="dark-table" v-loading="loading">
            <el-table-column label="排名" width="80">
              <template #default="{ row }">
                <span class="rank" :class="{ top3: row.rank <= 3 }">{{ row.rank }}</span>
              </template>
            </el-table-column>
            <el-table-column label="用户" prop="nickname" />
            <el-table-column label="命中率" width="110">
              <template #default="{ row }">{{ formatRate(row.hitRate) }}</template>
            </el-table-column>
            <el-table-column label="预测场次" prop="totalPredict" width="110" />
            <el-table-column label="命中场次" prop="hitCount" width="110" />
            <el-table-column label="积分" prop="points" width="100" />
          </el-table>
          <div class="board-tip">命中率榜仅统计完成 5 场及以上预测的用户，并同时显示预测场次。</div>
          <div v-if="!loading && !accuracyRows.length" class="empty-state">暂无满足条件的用户（需至少 5 场预测）</div>
        </el-tab-pane>
      </el-tabs>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { leaderboardApi, pointApi } from '@/api'

const loading = ref(false)
const checkingIn = ref(false)
const activeTab = ref('points')
const pointsRows = ref([])
const accuracyRows = ref([])
const myPoints = ref({})

const formatRate = (r) => (r == null ? '0.0%' : (Number(r) * 100).toFixed(1) + '%')

const loadMyPoints = async () => {
  try {
    const res = await pointApi.me()
    myPoints.value = res.data || {}
  } catch (e) {
    console.error('加载积分汇总失败', e)
  }
}

const loadBoards = async () => {
  loading.value = true
  try {
    const [p, a] = await Promise.all([
      leaderboardApi.points({ limit: 100 }),
      leaderboardApi.accuracy({ limit: 100 }),
    ])
    pointsRows.value = p.data || []
    accuracyRows.value = a.data || []
  } catch (e) {
    console.error('加载排行榜失败', e)
  } finally {
    loading.value = false
  }
}

const handleCheckin = async () => {
  checkingIn.value = true
  try {
    const res = await pointApi.checkin()
    ElMessage.success(res.data?.message || '签到成功')
    myPoints.value = res.data || myPoints.value
    await loadBoards()
  } catch (e) {
    console.error('签到失败', e)
    await loadMyPoints()
  } finally {
    checkingIn.value = false
  }
}

const onTabChange = () => {
  // 榜单数据已同时加载，无需额外请求
}

onMounted(() => {
  loadMyPoints()
  loadBoards()
})
</script>

<style lang="scss" scoped>
.leaderboard-page { max-width: 1000px; margin: 0 auto; }

.my-card {
  display: flex;
  align-items: center;
  justify-content: space-between;
  gap: 20px;
  flex-wrap: wrap;
}
.my-stats { display: flex; gap: 36px; }
.ms-value { font-size: 24px; font-weight: 800; color: $text-primary; }
.ms-label { font-size: 12px; color: $text-muted; margin-top: 4px; }

.rank { font-weight: 700; color: $text-secondary; }
.rank.top3 { color: $color-warning; font-size: 16px; }

.board-tip { font-size: 12px; color: $text-muted; margin-top: 10px; }
.empty-state { text-align: center; color: $text-muted; padding: 24px 0; }
</style>
