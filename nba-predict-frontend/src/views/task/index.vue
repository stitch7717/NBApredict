<template>
  <div class="task-page">
    <h2 class="page-title">定时任务</h2>

    <div class="neu-card">
      <div class="neu-card-header">
        <span class="title">Quartz 任务列表</span>
        <el-button type="primary" size="small" @click="loadJobs">刷新</el-button>
      </div>
      <el-table :data="jobs" stripe class="dark-table" v-loading="jobsLoading">
        <el-table-column prop="taskName" label="任务名" min-width="180" />
        <el-table-column prop="cron" label="Cron 表达式" width="150" />
        <el-table-column label="上次触发" width="170">
          <template #default="{ row }">{{ formatTime(row.previousFireTime) }}</template>
        </el-table-column>
        <el-table-column label="下次触发" width="170">
          <template #default="{ row }">{{ formatTime(row.nextFireTime) }}</template>
        </el-table-column>
        <el-table-column label="状态" width="110">
          <template #default="{ row }">
            <span class="neu-tag" :class="row.triggerState === 'NORMAL' ? 'neu-tag--green' : 'neu-tag--orange'">{{ row.triggerState }}</span>
          </template>
        </el-table-column>
        <el-table-column label="锁" width="90">
          <template #default="{ row }">
            <span class="neu-tag" :class="row.locked ? 'neu-tag--red' : 'neu-tag--gray'">{{ row.locked ? '占用' : '空闲' }}</span>
          </template>
        </el-table-column>
        <el-table-column label="操作" width="300" fixed="right">
          <template #default="{ row }">
            <el-button link type="primary" size="small" @click="trigger(row)">立即触发</el-button>
            <el-button link type="warning" size="small" @click="pause(row)">暂停</el-button>
            <el-button link type="success" size="small" @click="resume(row)">恢复</el-button>
            <el-button link type="primary" size="small" @click="editCron(row)">改 Cron</el-button>
          </template>
        </el-table-column>
      </el-table>
    </div>

    <div class="neu-card" style="margin-top:16px">
      <div class="neu-card-header">
        <span class="title">执行日志</span>
        <el-button type="primary" size="small" @click="loadLogs">刷新</el-button>
      </div>
      <el-table :data="logs" stripe class="dark-table" v-loading="logsLoading">
        <el-table-column prop="taskName" label="任务名" width="180" />
        <el-table-column prop="taskGroup" label="分组" width="120" />
        <el-table-column prop="triggerType" label="触发方式" width="100" />
        <el-table-column label="状态" width="100">
          <template #default="{ row }">
            <span class="neu-tag" :class="statusClass(row.executeStatus)">{{ row.executeStatus }}</span>
          </template>
        </el-table-column>
        <el-table-column label="开始时间" width="170">
          <template #default="{ row }">{{ formatTime(row.executeTime) }}</template>
        </el-table-column>
        <el-table-column prop="duration" label="耗时(s)" width="90" />
        <el-table-column label="结果 / 错误" min-width="200">
          <template #default="{ row }">
            <span class="log-text">{{ row.errorMsg || row.result || '-' }}</span>
          </template>
        </el-table-column>
      </el-table>
      <div class="pagination-wrap">
        <el-pagination
          v-model:current-page="logPage"
          v-model:page-size="logSize"
          :total="logTotal"
          layout="total, prev, pager, next"
          @current-change="loadLogs"
        />
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { taskApi } from '@/api'

const jobs = ref([])
const jobsLoading = ref(false)
const logs = ref([])
const logsLoading = ref(false)
const logPage = ref(1)
const logSize = ref(10)
const logTotal = ref(0)

const formatTime = (t) => {
  if (!t) return '-'
  if (Array.isArray(t)) {
    const [y, m, d, h = 0, mi = 0, s = 0] = t
    return `${y}-${String(m).padStart(2, '0')}-${String(d).padStart(2, '0')} ${String(h).padStart(2, '0')}:${String(mi).padStart(2, '0')}:${String(s).padStart(2, '0')}`
  }
  return String(t).replace('T', ' ').slice(0, 19)
}

const statusClass = (s) => {
  if (s === 'SUCCESS') return 'neu-tag--green'
  if (s === 'FAIL') return 'neu-tag--red'
  if (s === 'RUNNING') return 'neu-tag--blue'
  return 'neu-tag--gray'
}

const loadJobs = async () => {
  jobsLoading.value = true
  try {
    const res = await taskApi.getJobs()
    jobs.value = res.data || []
  } catch (e) {
    console.error('加载任务列表失败', e)
  } finally {
    jobsLoading.value = false
  }
}

const loadLogs = async () => {
  logsLoading.value = true
  try {
    const res = await taskApi.getLogs({ page: logPage.value, size: logSize.value })
    logs.value = res.data?.records || []
    logTotal.value = res.data?.total || 0
  } catch (e) {
    console.error('加载任务日志失败', e)
  } finally {
    logsLoading.value = false
  }
}

const trigger = async (row) => {
  try {
    await taskApi.trigger(row.taskName)
    ElMessage.success(`已触发: ${row.taskName}`)
    setTimeout(loadLogs, 1000)
  } catch (e) {
    console.error('触发任务失败', e)
  }
}

const pause = async (row) => {
  try {
    await taskApi.pause(row.taskName)
    ElMessage.success('已暂停')
    await loadJobs()
  } catch (e) {
    console.error('暂停任务失败', e)
  }
}

const resume = async (row) => {
  try {
    await taskApi.resume(row.taskName)
    ElMessage.success('已恢复')
    await loadJobs()
  } catch (e) {
    console.error('恢复任务失败', e)
  }
}

const editCron = async (row) => {
  try {
    const { value } = await ElMessageBox.prompt('请输入新的 Cron 表达式', `修改 ${row.taskName} 的 Cron`, {
      inputValue: row.cron,
      inputPattern: /^\S+\s+\S+\s+\S+\s+\S+\s+\S+(\s+\S+)?$/,
      inputErrorMessage: 'Cron 表达式格式不正确',
    })
    await taskApi.updateCron(row.taskName, value)
    ElMessage.success('Cron 已更新')
    await loadJobs()
  } catch (e) {
    if (e !== 'cancel') console.error('修改 Cron 失败', e)
  }
}

onMounted(() => {
  loadJobs()
  loadLogs()
})
</script>

<style lang="scss" scoped>
.task-page { max-width: 1200px; margin: 0 auto; }
.pagination-wrap { display: flex; justify-content: flex-end; margin-top: 14px; }
.log-text { font-size: 12px; color: $text-secondary; word-break: break-all; }
</style>
