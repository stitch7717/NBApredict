<template>
  <div class="game-detail-page animate-fade-in">
    <h2 class="page-title">数据页</h2>

    <!-- 加载状态 -->
    <div v-if="loading" class="neu-card">
      <div class="loading-overlay" style="position:static;min-height:300px">
        <div class="loading-spinner"></div>
        <div class="loading-text">比赛数据加载中...</div>
      </div>
    </div>

    <template v-else-if="game">
      <!-- 比赛头部 -->
      <div class="game-header neu-card">
        <div class="header-matchup">
          <div
            class="header-team header-team--home clickable-team"
            :class="{ winner: game.homeWin === 1 }"
            @click="goToTeamDetail(homeTeam)"
          >
            <div class="ht-logo"><TeamLogo :abbr="homeTeam?.abbreviation || ''" :size="72" /></div>
            <div class="ht-abbr">{{ homeTeam?.abbreviation || 'HOM' }}</div>
            <div class="ht-name">{{ homeTeam?.teamName || '主队' }}</div>
            <div v-if="isFinished" class="ht-score">{{ game.homeScore }}</div>
          </div>
          <div class="header-vs">
            <span class="vs-badge">VS</span>
            <span v-if="game.gameDate" class="game-date">{{ formatDate(game.gameDate) }}</span>
            <span :class="['status-tag', statusTagClass]">{{ statusText }}</span>
          </div>
          <div
            class="header-team header-team--away clickable-team"
            :class="{ winner: game.homeWin === 0 }"
            @click="goToTeamDetail(awayTeam)"
          >
            <div class="ht-logo"><TeamLogo :abbr="awayTeam?.abbreviation || ''" :size="72" /></div>
            <div class="ht-abbr">{{ awayTeam?.abbreviation || 'AWY' }}</div>
            <div class="ht-name">{{ awayTeam?.teamName || '客队' }}</div>
            <div v-if="isFinished" class="ht-score">{{ game.awayScore }}</div>
          </div>
        </div>
        <div v-if="isFinished" class="header-result">
          最终比分 <strong>{{ game.homeScore }} - {{ game.awayScore }}</strong>
          <span v-if="game.scoreDiff != null">，分差 {{ Math.abs(game.scoreDiff) }}</span>
        </div>
      </div>

      <!-- Tabs -->
      <div class="detail-tabs neu-card" style="margin-top:16px">
        <el-tabs v-model="activeTab" class="dark-tabs">
          <!-- Tab 1: 比赛预测 -->
          <el-tab-pane label="比赛预测" name="predict">
            <div v-if="predicting" class="loading-inline">
              <div class="loading-spinner" style="width:24px;height:24px"></div>
              <span>预测计算中...</span>
            </div>

            <div v-else-if="predictResult" class="predict-content">
              <!-- 胜率条 -->
              <div class="prob-section">
                <div class="prob-labels">
                  <span class="prob-label prob-label--home">{{ homeTeam?.teamName || '主队' }}</span>
                  <span class="prob-label prob-label--away">{{ awayTeam?.teamName || '客队' }}</span>
                </div>
                <div class="prob-bar-track">
                  <div
                    class="prob-bar-fill prob-bar--home"
                    :style="{ width: homeWinProb + '%' }"
                  >
                    <span v-if="homeWinProb > 20">{{ homeWinProb }}%</span>
                  </div>
                  <div
                    class="prob-bar-fill prob-bar--away"
                    :style="{ width: (100 - homeWinProb) + '%' }"
                  >
                    <span v-if="(100 - homeWinProb) > 20">{{ 100 - homeWinProb }}%</span>
                  </div>
                </div>
              </div>

              <!-- 预测比分 -->
              <div class="score-display">
                <div class="team-score team-score--home">
                  <div class="ts-name"><TeamLogo :abbr="homeTeam?.abbreviation || ''" :size="28" /> {{ predictResult.homeTeamName || predictResult.home_team_name || '主队' }}</div>
                  <div class="ts-score">{{ (predictResult.predictHomeScore ?? predictResult.predict_home_score ?? predictResult.home_score ?? '-') }}</div>
                  <div class="ts-label">预测得分</div>
                </div>
                <div class="ts-vs">VS</div>
                <div class="team-score team-score--away">
                  <div class="ts-name"><TeamLogo :abbr="awayTeam?.abbreviation || ''" :size="28" /> {{ predictResult.awayTeamName || predictResult.away_team_name || '客队' }}</div>
                  <div class="ts-score">{{ (predictResult.predictAwayScore ?? predictResult.predict_away_score ?? predictResult.away_score ?? '-') }}</div>
                  <div class="ts-label">预测得分</div>
                </div>
              </div>

              <!-- 预测汇总 -->
              <div class="grid-3" style="margin-top:24px">
                <div class="summary-stat">
                  <div class="summary-label">预测总分</div>
                  <div class="summary-value">
                    {{ (predictResult.predictTotalScore ?? predictResult.predict_total_score ?? predictResult.total_score ?? '-') }}
                  </div>
                </div>
                <div class="summary-stat">
                  <div class="summary-label">预测分差</div>
                  <div class="summary-value" :style="{ color: predDiff > 0 ? $colorPositive : $colorNegative }">
                    {{ predDiff > 0 ? '+' : '' }}{{ predDiff }}
                  </div>
                </div>
                <div class="summary-stat">
                  <div class="summary-label">预测胜负</div>
                  <div class="summary-value" :style="{ color: predDiff > 0 ? $colorPositive : $colorNegative }">
                    {{ predDiff > 0 ? '主胜' : predDiff < 0 ? '客胜' : '平' }}
                  </div>
                </div>
              </div>

              <!-- 实际结果对比 (如果比赛已结束) -->
              <div v-if="isFinished" class="comparison-section">
                <div class="neu-card-header">
                  <span class="title">预测 vs 实际</span>
                </div>
                <el-descriptions :column="3" border class="dark-descriptions">
                  <el-descriptions-item label="主队得分">
                    <span class="predict-val">{{ (predictResult.predictHomeScore ?? predictResult.predict_home_score ?? predictResult.home_score ?? '-') }}</span>
                    <el-icon class="arrow-icon"><ArrowRight /></el-icon>
                    <span class="actual-val">{{ game.homeScore }}</span>
                  </el-descriptions-item>
                  <el-descriptions-item label="客队得分">
                    <span class="predict-val">{{ (predictResult.predictAwayScore ?? predictResult.predict_away_score ?? predictResult.away_score ?? '-') }}</span>
                    <el-icon class="arrow-icon"><ArrowRight /></el-icon>
                    <span class="actual-val">{{ game.awayScore }}</span>
                  </el-descriptions-item>
                  <el-descriptions-item label="总分">
                    <span class="predict-val">{{ (predictResult.predictTotalScore ?? predictResult.predict_total_score ?? predictResult.total_score ?? '-') }}</span>
                    <el-icon class="arrow-icon"><ArrowRight /></el-icon>
                    <span class="actual-val">{{ (game.homeScore || 0) + (game.awayScore || 0) }}</span>
                  </el-descriptions-item>
                </el-descriptions>
              </div>
            </div>

            <div v-else class="empty-state" style="padding:40px">
              <el-icon class="empty-icon"><TrendCharts /></el-icon>
              <div class="empty-title">暂无预测数据</div>
              <div class="empty-desc">点击下方按钮开始预测</div>
              <el-button type="primary" style="margin-top:16px" :loading="predicting" @click="runPredict">
                开始预测
              </el-button>
            </div>

            <!-- 用户预测 -->
            <div class="user-predict-section">
              <div class="up-header">
                <span class="up-title">我的预测</span>
                <span v-if="isFinished" class="up-hint">比赛已结束</span>
                <span v-else-if="!isScheduled" class="up-hint">比赛进行中</span>
              </div>
              <div v-if="myPrediction" class="up-result">
                <span>我的选择：<b>{{ myPrediction.pick === 'HOME' ? '主胜' : '客胜' }}</b></span>
                <span v-if="myPrediction.result === 'PENDING'" class="neu-tag neu-tag--gray">待结算</span>
                <span v-else-if="myPrediction.result === 'HIT'" class="neu-tag neu-tag--green">命中 +10</span>
                <span v-else class="neu-tag neu-tag--red">未命中 −10</span>
              </div>
              <div v-else-if="isScheduled" class="up-actions">
                <span class="up-hint">预测本场胜负：</span>
                <el-button type="primary" :loading="predictionSubmitting" @click="submitUserPrediction('HOME')">主胜</el-button>
                <el-button type="success" :loading="predictionSubmitting" @click="submitUserPrediction('AWAY')">客胜</el-button>
              </div>
              <div v-else class="up-hint">该比赛已开始或已结束，无法提交用户预测</div>
            </div>
          </el-tab-pane>

          <!-- Tab 2: 交手记录 -->
          <el-tab-pane label="交手记录" name="battle">
            <div v-if="battleLoading" class="loading-inline">
              <div class="loading-spinner" style="width:24px;height:24px"></div>
              <span>加载交手记录...</span>
            </div>

            <div v-else-if="battleRecords && battleRecords.length" class="battle-section">
              <el-table :data="battleRecords" stripe class="dark-table">
                <el-table-column label="日期" prop="gameDate" width="130">
                  <template #default="{ row }">
                    {{ row.gameDate || row.season || '-' }}
                  </template>
                </el-table-column>
                <el-table-column label="主队得分" width="110">
                  <template #default="{ row }">
                    <span class="team-cell"><TeamLogo :abbr="homeTeam?.abbreviation || ''" :size="18" /> <span class="score-cell">{{ row.homeScore ?? row.team1Score ?? '-' }}</span></span>
                  </template>
                </el-table-column>
                <el-table-column label="客队得分" width="110">
                  <template #default="{ row }">
                    <span class="team-cell"><TeamLogo :abbr="awayTeam?.abbreviation || ''" :size="18" /> <span class="score-cell">{{ row.awayScore ?? row.team2Score ?? '-' }}</span></span>
                  </template>
                </el-table-column>
                <el-table-column label="胜者" width="120">
                  <template #default="{ row }">
                    <span v-if="(row.homeWin ?? row.winner) === 1 || row.winner === homeTeamId" class="neu-tag neu-tag--green">主队胜</span>
                    <span v-else-if="(row.homeWin ?? row.winner) === 0 || row.winner === awayTeamId" class="neu-tag neu-tag--red">客队胜</span>
                    <span v-else class="neu-tag neu-tag--gray">-</span>
                  </template>
                </el-table-column>
                <el-table-column label="总分" width="90">
                  <template #default="{ row }">
                    {{ (row.totalScore ?? ((row.homeScore ?? 0) + (row.awayScore ?? 0))) || '-' }}
                  </template>
                </el-table-column>
              </el-table>
            </div>

            <div v-else class="empty-state">
              <el-icon class="empty-icon"><Connection /></el-icon>
              <div class="empty-title">暂无交手记录</div>
              <div class="empty-desc">这两支球队最近没有交手记录</div>
            </div>
          </el-tab-pane>

          <!-- Tab 3: 球员对位 -->
          <el-tab-pane label="球员对位" name="player">
            <div class="player-placeholder">
              <div class="empty-state">
                <el-icon class="empty-icon"><User /></el-icon>
                <div class="empty-title">球员对位数据加载中...</div>
                <div class="empty-desc">球员对位分析功能将在后续版本中上线</div>
              </div>
            </div>
          </el-tab-pane>

          <!-- Tab 球员评分 -->
          <el-tab-pane label="球员评分" name="rating">
            <div v-if="!isFinished" class="empty-state" style="padding:24px">
              <div class="empty-title">比赛结束后可评分</div>
              <div class="empty-desc">请等待比赛结束再来为出场球员打分</div>
            </div>
            <div v-else v-loading="ratingLoading">
              <div v-if="ratingData && !ratingData.degraded" class="rating-panels">
                <div v-for="team in ratingTeams" :key="team.teamId" class="rating-team">
                  <div class="rt-head">
                    <TeamLogo :abbr="team.abbreviation || ''" :size="24" />
                    <span class="rt-name">{{ team.teamName }}</span>
                    <span v-if="teamMvpName(team)" class="mvp-tag">队内 MVP：{{ teamMvpName(team) }}</span>
                  </div>
                  <el-table :data="team.players || []" stripe class="dark-table" size="small">
                    <el-table-column label="球员" min-width="160">
                      <template #default="{ row }">
                        <span class="player-name">{{ row.playerName }}</span>
                        <span v-if="row.isGameMvp" class="mvp-tag mvp-tag--gold">全场 MVP</span>
                        <span v-else-if="row.isTeamMvp" class="mvp-tag">队内 MVP</span>
                      </template>
                    </el-table-column>
                    <el-table-column label="得分" width="60">
                      <template #default="{ row }">{{ row.stats?.PTS ?? '-' }}</template>
                    </el-table-column>
                    <el-table-column label="篮板" width="60">
                      <template #default="{ row }">{{ row.stats?.REB ?? '-' }}</template>
                    </el-table-column>
                    <el-table-column label="助攻" width="60">
                      <template #default="{ row }">{{ row.stats?.AST ?? '-' }}</template>
                    </el-table-column>
                    <el-table-column label="均分" width="130">
                      <template #default="{ row }">
                        <span v-if="row.avgScore != null">{{ Number(row.avgScore).toFixed(1) }} 分（{{ row.ratingCount }}人）</span>
                        <span v-else class="text-muted">暂无评分</span>
                      </template>
                    </el-table-column>
                    <el-table-column label="我的评分" width="90">
                      <template #default="{ row }">
                        <span v-if="row.myStars != null">{{ row.myStars }} 星</span>
                        <span v-else class="text-muted">-</span>
                      </template>
                    </el-table-column>
                    <el-table-column label="操作" width="80">
                      <template #default="{ row }">
                        <el-button v-if="row.playerId" link type="primary" size="small" @click="openRating(row)">评分</el-button>
                        <span v-else class="text-muted">-</span>
                      </template>
                    </el-table-column>
                  </el-table>
                </div>
              </div>
              <div v-else class="empty-state" style="padding:24px">
                <div class="empty-title">暂无球员评分数据</div>
                <div class="empty-desc">{{ ratingData?.degraded ? '算法服务不可用，请稍后重试' : '该比赛没有可评分的出场球员' }}</div>
              </div>
            </div>
          </el-tab-pane>

          <!-- Tab 4: 赔率数据（仅管理员可见） -->
          <el-tab-pane v-if="userStore.isAdmin()" label="赔率数据" name="odds">
            <div v-loading="oddsLoading">
              <el-table v-if="oddsList.length" :data="oddsList" stripe style="width:100%">
                <el-table-column label="主胜赔率">
                  <template #default="{ row }">
                    <span class="mono-num">{{ row.homeWinOdds ?? '-' }}</span>
                  </template>
                </el-table-column>
                <el-table-column label="客胜赔率">
                  <template #default="{ row }">
                    <span class="mono-num">{{ row.awayWinOdds ?? '-' }}</span>
                  </template>
                </el-table-column>
                <el-table-column label="主胜概率">
                  <template #default="{ row }">
                    <span class="mono-num">{{ formatPctDisplay(row.homeWinProb) }}</span>
                  </template>
                </el-table-column>
                <el-table-column label="让分盘口">
                  <template #default="{ row }">
                    <span class="mono-num">{{ row.handicapLine ?? '-' }}</span>
                  </template>
                </el-table-column>
                <el-table-column label="大小分盘口">
                  <template #default="{ row }">
                    <span class="mono-num">{{ row.totalLine ?? '-' }}</span>
                  </template>
                </el-table-column>
                <el-table-column label="质量">
                  <template #default="{ row }">
                    <span class="neu-tag" :class="oddsQualityTag(row.dataQuality)">{{ row.dataQuality || '-' }}</span>
                  </template>
                </el-table-column>
              </el-table>
              <div v-else-if="!oddsLoading" class="empty-state" style="padding:24px">
                <el-icon class="empty-icon"><Money /></el-icon>
                <div class="empty-title">暂无赔率数据</div>
                <div class="empty-desc">该比赛尚未采集到赔率</div>
              </div>
            </div>
          </el-tab-pane>
        </el-tabs>
      </div>
    </template>

    <!-- 比赛不存在 -->
    <div v-else class="neu-card">
      <div class="empty-state">
        <el-icon class="empty-icon"><Warning /></el-icon>
        <div class="empty-title">比赛未找到</div>
        <div class="empty-desc">该比赛不存在或已被移除</div>
        <el-button style="margin-top:16px" @click="router.push('/')">返回首页</el-button>
      </div>
    </div>

    <!-- 球员评分弹窗 -->
    <el-dialog v-model="ratingVisible" title="球员评分" width="420px">
      <div class="rating-dialog-player">{{ ratingTarget?.playerName }}</div>
      <div class="rating-star-row">
        <el-rate v-model="ratingStars" :max="5" allow-half />
        <span class="rating-score">{{ (ratingStars * 2).toFixed(1) }} 分</span>
      </div>
      <div class="rating-tip">0.5~5.0 星（可选半星），折算为 0~10 分（星级 × 2）</div>
      <template #footer>
        <el-button @click="ratingVisible = false">取消</el-button>
        <el-button type="primary" :loading="ratingSubmitting" @click="submitRating">提交评分</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { TrendCharts, Connection, User, Warning, ArrowRight } from '@element-plus/icons-vue'
import { gameApi, teamApi, oddsApi, predictionApi, ratingApi } from '@/api'
import { CURRENT_SEASON } from '@/constants'
import { Money } from '@element-plus/icons-vue'
import { useUserStore } from '@/stores/user'

const userStore = useUserStore()

const route = useRoute()
const router = useRouter()

const loading = ref(true)
const game = ref(null)
const homeTeam = ref(null)
const awayTeam = ref(null)
const teamMap = ref({})

const activeTab = ref('predict')

const predicting = ref(false)
const predictResult = ref(null)

const battleLoading = ref(false)
const battleRecords = ref([])

const oddsLoading = ref(false)
const oddsList = ref([])

const STATUS = {
  FINISHED: 'FINISHED',
  SCHEDULED: 'SCHEDULED',
  LIVE: 'LIVE',
  IN_PROGRESS: 'IN_PROGRESS',
}

const $colorPositive = '#50C878'
const $colorNegative = '#E97451'

onMounted(() => {
  loadGameDetail()
})

const loadGameDetail = async () => {
  loading.value = true
  try {
    const gameId = route.params.gameId
    const res = await gameApi.getDetail(gameId)
    game.value = res.data

    // 加载球队信息
    await loadTeams()

    // 自动加载预测
    if (game.value) {
      runPredict()
      loadBattleRecords()
      if (userStore.isAdmin()) loadOdds()
      loadMyPrediction()
      if (isFinished.value) loadRatings()
    }
  } catch (e) {
    console.error('加载比赛详情失败', e)
    game.value = null
  } finally {
    loading.value = false
  }
}

const loadTeams = async () => {
  try {
    const res = await teamApi.getList({ page: 1, size: 30 })
    const records = res.data?.records || []
    for (const t of records) {
      if (t.teamId != null) {
        teamMap.value[t.teamId] = t
      }
    }
    if (game.value) {
      homeTeam.value = teamMap.value[game.value.homeTeamId] || null
      awayTeam.value = teamMap.value[game.value.awayTeamId] || null
    }
  } catch (e) {
    console.error('加载球队列表失败', e)
  }
}

const goToTeamDetail = (team) => {
  if (team?.teamId != null) {
    router.push(`/team/detail/${team.teamId}`)
  }
}

const loadOdds = async () => {
  if (!game.value) return
  oddsLoading.value = true
  try {
    const res = await oddsApi.getList({
      homeTeamId: game.value.homeTeamId,
      awayTeamId: game.value.awayTeamId,
      page: 1,
      size: 20,
    })
    oddsList.value = res.data?.records || []
  } catch (e) {
    console.error('加载赔率失败', e)
    oddsList.value = []
  } finally {
    oddsLoading.value = false
  }
}

const oddsQualityTag = (q) => {
  if (!q) return ''
  if (q === 'HIGH' || q === '高') return 'neu-tag--green'
  if (q === 'MEDIUM' || q === '中') return 'neu-tag--orange'
  if (q === 'LOW' || q === '低') return 'neu-tag--red'
  return 'neu-tag--gray'
}

const formatPctDisplay = (v) => {
  if (v == null) return '-'
  return (Number(v) * 100).toFixed(1) + '%'
}

const runPredict = async () => {
  if (!game.value) return
  predicting.value = true
  try {
    const res = await teamApi.predict({
      homeTeamId: game.value.homeTeamId,
      awayTeamId: game.value.awayTeamId,
      scene: '常规赛',
      useOdds: false,
    })
    predictResult.value = res.data || res
    if ((res.data || res)?.degraded) {
      ElMessage.warning('算法服务不可用，当前为降级数据')
    }
  } catch (e) {
    console.error('预测失败', e)
    ElMessage.warning('预测服务暂不可用')
  } finally {
    predicting.value = false
  }
}

const loadBattleRecords = async () => {
  if (!game.value) return
  battleLoading.value = true
  try {
    const res = await gameApi.getBattle({
      team1Id: game.value.homeTeamId,
      team2Id: game.value.awayTeamId,
      season: game.value.season || CURRENT_SEASON,
    })
    battleRecords.value = res.data?.battle_records || res.data?.records || []
  } catch (e) {
    console.error('加载交手记录失败', e)
    battleRecords.value = []
  } finally {
    battleLoading.value = false
  }
}

// ---------------- 用户预测 ----------------
const myPrediction = ref(null)
const predictionSubmitting = ref(false)

const isScheduled = computed(() => game.value?.status === STATUS.SCHEDULED)

const loadMyPrediction = async () => {
  if (!game.value) return
  try {
    const res = await predictionApi.byGame(game.value.gameId)
    myPrediction.value = res.data || null
  } catch (e) {
    console.error('加载我的预测失败', e)
  }
}

const submitUserPrediction = async (pick) => {
  if (!game.value) return
  predictionSubmitting.value = true
  try {
    await predictionApi.submit({ gameId: game.value.gameId, pick })
    ElMessage.success(pick === 'HOME' ? '已提交：主胜' : '已提交：客胜')
    await loadMyPrediction()
  } catch (e) {
    console.error('提交预测失败', e)
  } finally {
    predictionSubmitting.value = false
  }
}

// ---------------- 球员评分 ----------------
const ratingLoading = ref(false)
const ratingData = ref(null)
const ratingVisible = ref(false)
const ratingTarget = ref(null)
const ratingStars = ref(4)
const ratingSubmitting = ref(false)

const ratingTeams = computed(() => {
  if (!ratingData.value) return []
  return [ratingData.value.homeTeam, ratingData.value.awayTeam].filter(Boolean)
})

const teamMvpName = (team) => {
  const p = (team.players || []).find(x => x.isTeamMvp)
  return p ? p.playerName : ''
}

const loadRatings = async () => {
  if (!game.value || !isFinished.value) return
  ratingLoading.value = true
  try {
    const res = await ratingApi.byGame(game.value.gameId)
    ratingData.value = res.data || null
  } catch (e) {
    console.error('加载球员评分失败', e)
  } finally {
    ratingLoading.value = false
  }
}

const openRating = (player) => {
  ratingTarget.value = player
  ratingStars.value = player.myStars != null ? Number(player.myStars) : 4
  ratingVisible.value = true
}

const submitRating = async () => {
  if (!game.value || !ratingTarget.value?.playerId) return
  ratingSubmitting.value = true
  try {
    await ratingApi.submit({
      gameId: game.value.gameId,
      playerId: ratingTarget.value.playerId,
      stars: ratingStars.value,
    })
    ElMessage.success('评分成功')
    ratingVisible.value = false
    await loadRatings()
  } catch (e) {
    console.error('提交评分失败', e)
  } finally {
    ratingSubmitting.value = false
  }
}

const isFinished = computed(() => {
  return game.value?.status === STATUS.FINISHED
})

const statusText = computed(() => {
  const s = game.value?.status
  if (s === STATUS.FINISHED) return '已结束'
  if (s === STATUS.LIVE || s === STATUS.IN_PROGRESS) return '进行中'
  return '未开始'
})

const statusTagClass = computed(() => {
  const s = game.value?.status
  if (s === STATUS.FINISHED) return 'status--finished'
  if (s === STATUS.LIVE || s === STATUS.IN_PROGRESS) return 'status--live'
  return 'status--upcoming'
})

const homeWinProb = computed(() => {
  if (!predictResult.value) return 50
  const prob = predictResult.value.homeWinProb
    ?? predictResult.value.home_win_prob
    ?? predictResult.value.home_win_probability
  if (prob != null) return Math.round(Number(prob) * 100)
  // 从分差估算
  const diff = predDiff.value
  return Math.round(Math.min(95, Math.max(5, 50 + diff * 3)))
})

const predDiff = computed(() => {
  if (!predictResult.value) return 0
  const diff = predictResult.value.predictScoreDiff
    ?? predictResult.value.score_diff
    ?? predictResult.value.predict_score_diff
  if (diff != null) return Number(diff)
  const home = Number(predictResult.value.predictHomeScore || predictResult.value.home_score || 0)
  const away = Number(predictResult.value.predictAwayScore || predictResult.value.away_score || 0)
  return home - away
})

const formatDate = (dateStr) => {
  if (!dateStr) return ''
  const d = new Date(dateStr)
  const y = d.getFullYear()
  const m = String(d.getMonth() + 1).padStart(2, '0')
  const day = String(d.getDate()).padStart(2, '0')
  return `${y}-${m}-${day}`
}
</script>

<style lang="scss" scoped>
.game-detail-page {
  max-width: 1400px;
  margin: 0 auto;
}

// Header
.game-header {
  text-align: center;
}

.header-matchup {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 48px;
  padding: 24px 0;
}

.header-team {
  text-align: center;
  min-width: 140px;

  .ht-logo {
    margin-bottom: 10px;
  }

  &.clickable-team {
    cursor: pointer;
    border-radius: $radius-lg;
    padding: 8px 12px;
    transition: transform $transition-fast, box-shadow $transition-fast;

    &:hover {
      transform: translateY(-3px);
      box-shadow: $neu-raised-sm;
    }

    &:active {
      transform: translateY(0);
    }
  }

  .ht-abbr {
    font-size: 36px;
    font-weight: 800;
    color: $text-primary;
    letter-spacing: 1px;
    line-height: 1.2;
  }

  .ht-name {
    font-size: 14px;
    color: $text-secondary;
    margin-top: 4px;
  }

  .ht-score {
    font-size: 56px;
    font-weight: 800;
    color: $text-primary;
    line-height: 1;
    margin-top: 8px;
    font-variant-numeric: tabular-nums;
  }

  &--home {
    .ht-abbr { color: $color-nba-blue; }
    &.winner .ht-score { color: $color-positive; }
  }

  &--away {
    .ht-abbr { color: $color-nba-red; }
    &.winner .ht-score { color: $color-positive; }
  }
}

.header-vs {
  display: flex;
  flex-direction: column;
  align-items: center;
  gap: 8px;

  .vs-badge {
    font-size: 18px;
    font-weight: 800;
    color: $text-muted;
    padding: 10px 18px;
    border-radius: $radius-full;
    background: $bg-elevated;
    border: 1px solid $border-dark;
    box-shadow: $neu-pressed;
  }

  .game-date {
    font-size: 13px;
    color: $text-secondary;
  }
}

.status-tag {
  display: inline-block;
  padding: 2px 12px;
  border-radius: $radius-full;
  font-size: 12px;
  font-weight: 600;

  &.status--finished {
    background: rgba($text-secondary, 0.1);
    color: $text-secondary;
    border: 1px solid rgba($text-secondary, 0.2);
  }
  &.status--upcoming {
    background: rgba($color-nba-blue, 0.12);
    color: color.adjust($color-nba-blue, $lightness: 20%);
    border: 1px solid rgba($color-nba-blue, 0.25);
  }
  &.status--live {
    background: rgba($color-nba-red, 0.12);
    color: $color-nba-red;
    border: 1px solid rgba($color-nba-red, 0.25);
    animation: pulse 1.5s ease-in-out infinite;
  }
}

.header-result {
  margin-top: 16px;
  padding: 12px 20px;
  background: $bg-elevated;
  border-radius: $radius-md;
  font-size: 15px;
  color: $text-secondary;
  border: 1px solid $border-dark;

  strong {
    color: $text-primary;
    font-size: 18px;
    margin: 0 4px;
  }
}

// Tabs
.dark-tabs {
  :deep(.el-tabs__header) {
    margin-bottom: 20px;
  }
  :deep(.el-tabs__item) {
    color: $text-secondary;
    font-size: 15px;
    font-weight: 500;
    &.is-active { color: $color-nba-blue; }
  }
  :deep(.el-tabs__active-bar) { background: $color-nba-blue; }
  :deep(.el-tabs__nav-wrap::after) { background: $border-dark; }
}

// Predict: Win probability bar
.prob-section {
  margin-bottom: 24px;
}

.prob-labels {
  display: flex;
  justify-content: space-between;
  margin-bottom: 8px;
}

.prob-label {
  font-size: 13px;
  font-weight: 600;
  color: $text-secondary;

  &--home { color: $color-nba-blue; }
  &--away { color: $color-nba-red; }
}

.prob-bar-track {
  display: flex;
  height: 32px;
  border-radius: $radius-md;
  overflow: hidden;
  background: $bg-elevated;
  border: 1px solid $border-dark;
  box-shadow: $neu-pressed;
}

.prob-bar-fill {
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 13px;
  font-weight: 700;
  color: #fff;
  transition: width 0.6s ease;

  &.prob-bar--home {
    background: linear-gradient(90deg, $color-nba-blue, color.adjust($color-nba-blue, $lightness: 8%));
  }
  &.prob-bar--away {
    background: linear-gradient(90deg, color.adjust($color-nba-red, $lightness: 8%), $color-nba-red);
  }
}

// Predict: Score display
.score-display {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 48px;
  padding: 24px 0;
}

.team-score {
  text-align: center;

  .ts-name { font-size: 15px; color: $text-secondary; margin-bottom: 8px; }
  .ts-score { font-size: 52px; font-weight: 800; line-height: 1; }
  .ts-label { font-size: 12px; color: $text-muted; margin-top: 8px; text-transform: uppercase; letter-spacing: 0.5px; }

  &--home .ts-score { color: $color-nba-blue; }
  &--away .ts-score { color: $color-nba-red; }
}

.ts-vs {
  font-size: 18px;
  font-weight: 800;
  color: $text-muted;
  padding: 10px 16px;
  border-radius: $radius-full;
  background: $bg-elevated;
  border: 1px solid $border-dark;
  box-shadow: $neu-pressed;
}

// Summary stats
.summary-stat {
  text-align: center;
  padding: 18px;
  background: $bg-elevated;
  border-radius: $radius-md;
  border: 1px solid $border-dark;

  .summary-label { font-size: 12px; color: $text-muted; margin-bottom: 8px; text-transform: uppercase; letter-spacing: 0.5px; }
  .summary-value { font-size: 28px; font-weight: 800; color: $text-primary; }
}

// Comparison
.comparison-section {
  margin-top: 24px;
  padding-top: 24px;
  border-top: 1px solid $border-dark;
}

.predict-val { color: $text-secondary; }
.actual-val { color: $text-primary; font-weight: 700; }
.arrow-icon { margin: 0 6px; color: $text-muted; font-size: 12px; }

// Table dark override
.dark-table {
  :deep(.el-table) {
    --el-table-bg-color: transparent;
    --el-table-tr-bg-color: transparent;
  }
}

// Loading inline
.loading-inline {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 12px;
  padding: 48px;
  color: $text-secondary;
  font-size: 14px;
}

// Descriptions dark
.dark-descriptions {
  :deep(.el-descriptions__label) {
    color: $text-secondary !important;
    background: $bg-elevated !important;
    border-color: $border-dark !important;
  }
  :deep(.el-descriptions__content) {
    color: $text-primary !important;
    background: $bg-card !important;
    border-color: $border-dark !important;
  }
}

@keyframes pulse {
  0%, 100% { opacity: 1; }
  50% { opacity: 0.5; }
}

.ts-name {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 8px;
}

@media (max-width: $breakpoint-lg) {
  .header-matchup {
    gap: 20px;
    flex-wrap: wrap;
  }
  .header-team { min-width: 100px; }
  .score-display { gap: 24px; }
}

// 用户预测
.user-predict-section {
  margin-top: 24px;
  padding: 16px 18px;
  border-radius: $radius-md;
  background: $bg-elevated;
  border: 1px solid $border-dark;

  .up-header { display: flex; align-items: center; gap: 12px; margin-bottom: 10px; }
  .up-title { font-size: 15px; font-weight: 700; color: $text-primary; }
  .up-hint { font-size: 13px; color: $text-muted; }
  .up-result { display: flex; align-items: center; gap: 14px; color: $text-secondary; font-size: 14px; }
  .up-actions { display: flex; align-items: center; gap: 10px; }
}

// 球员评分
.rating-panels { display: flex; flex-direction: column; gap: 18px; }
.rating-team {
  padding: 14px;
  border-radius: $radius-md;
  background: $bg-elevated;
  border: 1px solid $border-dark;
}
.rt-head { display: flex; align-items: center; gap: 10px; margin-bottom: 10px; color: $text-primary; font-weight: 600; }
.rt-name { margin-right: auto; }
.player-name { color: $text-dark; margin-right: 6px; font-weight: 600; }
.mvp-tag {
  display: inline-block; margin-left: 6px; padding: 1px 8px;
  font-size: 11px; border-radius: 999px;
  color: $color-warning; border: 1px solid $color-warning;
  &.mvp-tag--gold { color: #FFD700; border-color: #FFD700; }
}
.rating-dialog-player { font-size: 16px; font-weight: 700; color: $text-primary; margin-bottom: 10px; }
.rating-star-row { display: flex; align-items: center; gap: 14px; }
.rating-score { font-size: 18px; font-weight: 700; color: $color-info; }
.rating-tip { font-size: 12px; color: $text-muted; margin-top: 8px; }
.text-muted { color: $text-muted; font-size: 12px; }
</style>
