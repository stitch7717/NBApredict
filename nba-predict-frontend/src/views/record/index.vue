<template>
  <div class="record-page">
    <h2 class="page-title">预测记录</h2>

    <div class="search-bar">
      <el-select v-model="predictType" placeholder="预测类型" clearable style="width:120px">
        <el-option label="球员预测" value="PLAYER" />
        <el-option label="球队预测" value="TEAM" />
      </el-select>
      <el-select v-model="statusFilter" placeholder="状态" clearable style="width:120px">
        <el-option label="待校准" value="PREDICTED" />
        <el-option label="已校准" value="CALIBRATED" />
      </el-select>
      <el-date-picker v-model="dateRange" type="daterange" range-separator="至" start-placeholder="开始日期" end-placeholder="结束日期" />
      <el-button type="primary" @click="loadRecords">
        <el-icon><Search /></el-icon>查询
      </el-button>
    </div>

    <div class="neu-card" style="padding:0;overflow:hidden">
      <el-table :data="records" stripe v-loading="loading" style="width:100%">
        <el-table-column prop="predictType" label="类型" width="100">
          <template #default="{ row }">
            <span class="neu-tag" :class="row.predictType === 'PLAYER' ? 'neu-tag--blue' : 'neu-tag--green'">
              {{ row.predictType === 'PLAYER' ? '球员' : '球队' }}
            </span>
          </template>
        </el-table-column>
        <el-table-column prop="playerName" label="球员/球队" width="200">
          <template #default="{ row }">
            <span v-if="row.predictType === 'TEAM'" class="team-cell">
              <TeamLogo :abbr="teamAbbrOf(row.homeTeamName)" :size="20" />
              <span>{{ row.homeTeamName }}</span>
              <span class="matchup-vs">vs</span>
              <TeamLogo :abbr="teamAbbrOf(row.awayTeamName)" :size="20" />
              <span>{{ row.awayTeamName }}</span>
            </span>
            <span v-else class="name-cell">{{ row.playerName }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="scene" label="场景" width="100" />
        <el-table-column prop="predictPointsMid" label="预测得分" width="100">
          <template #default="{ row }">
            <span :style="{ fontWeight: 600 }">{{ row.predictPointsMid ?? row.predictTotalScore ?? '-' }}</span>
          </template>
        </el-table-column>
        <el-table-column prop="realPoints" label="真实得分" width="100">
          <template #default="{ row }">
            {{ row.realPoints ?? row.realTotalScore ?? '-' }}
          </template>
        </el-table-column>
        <el-table-column prop="errorPoints" label="误差" width="100">
          <template #default="{ row }">
            <template v-if="(row.errorPoints ?? row.errorTotal) !== null && (row.errorPoints ?? row.errorTotal) !== undefined">
              <span class="error-value" :class="{ 'error-high': (row.errorPoints ?? row.errorTotal) > 5 }">
                {{ (row.errorPoints ?? row.errorTotal).toFixed(1) }}
              </span>
            </template>
            <span v-else class="text-muted">-</span>
          </template>
        </el-table-column>
        <el-table-column prop="status" label="状态" width="100">
          <template #default="{ row }">
            <span class="neu-tag" :class="statusClass(row.status)">
              {{ statusLabel(row.status) }}
            </span>
          </template>
        </el-table-column>
        <el-table-column prop="createTime" label="预测时间" width="180" />
        <el-table-column label="分析" width="90">
          <template #default="{ row }">
            <el-button v-if="row.analysisText" type="primary" link size="small" @click="showAnalysis(row)">
              查看
            </el-button>
            <span v-else class="text-muted">-</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="120" fixed="right">
          <template #default="{ row }">
            <el-button v-if="row.status !== 'CALIBRATED'" type="primary" link size="small" @click="openCalibrate(row)">
              校准
            </el-button>
            <span v-else class="text-muted">已校准</span>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <div class="pagination-wrap">
      <el-pagination
        v-model:current-page="page"
        v-model:page-size="size"
        :total="total"
        :page-sizes="[20, 50, 100]"
        layout="total, sizes, prev, pager, next"
        @current-change="loadRecords"
        @size-change="loadRecords"
      />
    </div>

    <!-- 预测分析报告 -->
    <el-dialog v-model="analysisVisible" title="预测分析报告" width="620px">
      <p class="analysis-dialog-text">{{ analysisContent }}</p>
      <template #footer>
        <el-button @click="analysisVisible = false">关闭</el-button>
      </template>
    </el-dialog>

    <!-- 赛果回填与校准 -->
    <el-dialog v-model="calibrateVisible" title="赛果回填与校准" width="420px">
      <el-form label-width="110px">
        <el-form-item label="对阵">
          <span>{{ calibrateRow?.homeTeamName || calibrateRow?.playerName || '-' }} vs {{ calibrateRow?.awayTeamName || '' }}</span>
        </el-form-item>
        <el-form-item label="真实主队得分">
          <el-input-number v-model="calibrateForm.realHomeScore" :min="0" :step="1" step-strictly />
        </el-form-item>
        <el-form-item label="真实客队得分">
          <el-input-number v-model="calibrateForm.realAwayScore" :min="0" :step="1" step-strictly />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="calibrateVisible = false">取消</el-button>
        <el-button type="primary" :loading="calibrating" @click="submitCalibrate">提交校准</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { ElMessage } from 'element-plus'
import { recordApi } from '@/api'
import { teamAbbrOf } from '@/constants/teams'
import { Search } from '@element-plus/icons-vue'

const predictType = ref('')
const statusFilter = ref('')
const dateRange = ref([])
const records = ref([])
const loading = ref(false)
const page = ref(1)
const size = ref(20)
const total = ref(0)

// 分析报告弹窗
const analysisVisible = ref(false)
const analysisContent = ref('')
const showAnalysis = (row) => {
  analysisContent.value = row.analysisText || ''
  analysisVisible.value = true
}

onMounted(() => { loadRecords() })

const statusLabel = (s) => ({ PREDICTED: '待校准', PENDING: '待校准', FINISHED: '已完成', CALIBRATED: '已校准' }[s] || s)
const statusClass = (s) => ({ PREDICTED: 'neu-tag--orange', PENDING: 'neu-tag--orange', FINISHED: 'neu-tag--blue', CALIBRATED: 'neu-tag--green' }[s] || 'neu-tag--gray')

const loadRecords = async () => {
  loading.value = true
  try {
    const res = await recordApi.getList({ page: page.value, size: size.value, predictType: predictType.value, status: statusFilter.value })
    records.value = res.data?.records || []
    total.value = res.data?.total || 0
  } catch (e) { console.error(e) } finally { loading.value = false }
}

// 赛果回填与校准
const calibrateVisible = ref(false)
const calibrating = ref(false)
const calibrateRow = ref(null)
const calibrateForm = reactive({ realHomeScore: null, realAwayScore: null })

const openCalibrate = (row) => {
  calibrateRow.value = row
  calibrateForm.realHomeScore = row.realHomeScore ?? null
  calibrateForm.realAwayScore = row.realAwayScore ?? null
  calibrateVisible.value = true
}

const submitCalibrate = async () => {
  if (calibrateForm.realHomeScore === null || calibrateForm.realAwayScore === null) {
    ElMessage.warning('请填写真实主队得分与客队得分')
    return
  }
  calibrating.value = true
  try {
    await recordApi.calibrate({
      predictId: calibrateRow.value.predictId,
      realHomeScore: calibrateForm.realHomeScore,
      realAwayScore: calibrateForm.realAwayScore,
    })
    ElMessage.success('校准完成')
    calibrateVisible.value = false
    loadRecords()
  } catch (e) {
    console.error('校准失败', e)
  } finally {
    calibrating.value = false
  }
}
</script>

<style lang="scss" scoped>
.record-page { max-width: 1400px; margin: 0 auto; }

.name-cell { font-weight: 600; color: $text-primary; }

.error-value {
  font-weight: 600;
  color: $color-positive;
  &.error-high { color: $color-negative; }
}

.text-muted { color: $text-muted; }

.pagination-wrap {
  display: flex;
  justify-content: flex-end;
  margin-top: 20px;
}

.analysis-dialog-text {
  margin: 0;
  font-size: 14px;
  line-height: 2;
  color: $text-secondary;
  white-space: pre-wrap;
}
</style>
