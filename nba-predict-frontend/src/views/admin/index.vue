<template>
  <div class="admin-page">
    <h2 class="page-title">后台管理</h2>

    <div class="neu-card">
      <el-tabs v-model="activeTab" class="dark-tabs">
        <!-- 用户管理 -->
        <el-tab-pane label="用户管理" name="users">
          <div class="toolbar">
            <el-input v-model="userKeyword" placeholder="搜索用户名 / 昵称" clearable style="width:240px" @keyup.enter="loadUsers" @clear="loadUsers" />
            <el-button type="primary" @click="loadUsers">查询</el-button>
          </div>
          <el-table :data="users" stripe class="dark-table" v-loading="usersLoading">
            <el-table-column prop="userId" label="ID" width="80" />
            <el-table-column prop="username" label="用户名" width="160" />
            <el-table-column prop="nickname" label="昵称" width="160" />
            <el-table-column label="角色" width="100">
              <template #default="{ row }">
                <span class="neu-tag" :class="row.role === 'ADMIN' ? 'neu-tag--orange' : 'neu-tag--blue'">{{ row.role }}</span>
              </template>
            </el-table-column>
            <el-table-column label="状态" width="100">
              <template #default="{ row }">
                <span class="neu-tag" :class="row.status === 0 ? 'neu-tag--red' : 'neu-tag--green'">{{ row.status === 0 ? '已禁用' : '正常' }}</span>
              </template>
            </el-table-column>
            <el-table-column label="注册时间" width="170">
              <template #default="{ row }">{{ formatTime(row.createTime) }}</template>
            </el-table-column>
            <el-table-column label="操作" width="220">
              <template #default="{ row }">
                <el-button
                  v-if="row.role !== 'ADMIN'"
                  link
                  size="small"
                  :type="row.status === 0 ? 'primary' : 'danger'"
                  @click="toggleUserStatus(row)"
                >{{ row.status === 0 ? '启用' : '禁用' }}</el-button>
                <el-button
                  v-if="row.role !== 'ADMIN'"
                  link
                  type="primary"
                  size="small"
                  @click="openResetPassword(row)"
                >重置密码</el-button>
                <span v-else class="text-muted">管理员账号受保护</span>
              </template>
            </el-table-column>
          </el-table>
          <div class="pagination-wrap">
            <el-pagination
              v-model:current-page="userPage"
              v-model:page-size="userSize"
              :total="userTotal"
              layout="total, prev, pager, next"
              @current-change="loadUsers"
            />
          </div>
        </el-tab-pane>

        <!-- 论坛管理 -->
        <el-tab-pane label="论坛管理" name="forum">
          <div class="toolbar">
            <el-input v-model="forumKeyword" placeholder="搜索帖子标题 / 内容" clearable style="width:240px" @keyup.enter="loadForumPosts" @clear="loadForumPosts" />
            <el-checkbox v-model="includeDeleted" @change="loadForumPosts">显示已删除</el-checkbox>
            <el-button type="primary" @click="loadForumPosts">查询</el-button>
          </div>
          <el-table :data="forumPosts" stripe class="dark-table" v-loading="forumLoading">
            <el-table-column prop="postId" label="ID" width="80" />
            <el-table-column prop="title" label="标题" min-width="220" />
            <el-table-column prop="authorName" label="作者" width="130" />
            <el-table-column prop="likeCount" label="赞" width="70" />
            <el-table-column prop="commentCount" label="评论" width="70" />
            <el-table-column label="发布时间" width="170">
              <template #default="{ row }">{{ formatTime(row.createTime) }}</template>
            </el-table-column>
            <el-table-column label="状态" width="90">
              <template #default="{ row }">
                <span class="neu-tag" :class="row.isDeleted === 1 ? 'neu-tag--red' : 'neu-tag--green'">{{ row.isDeleted === 1 ? '已删除' : '正常' }}</span>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="150">
              <template #default="{ row }">
                <el-button link type="primary" size="small" @click="router.push(`/forum/${row.postId}`)">查看</el-button>
                <el-button v-if="row.isDeleted !== 1" link type="danger" size="small" @click="deleteForumPost(row)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>
          <div class="pagination-wrap">
            <el-pagination
              v-model:current-page="forumPage"
              v-model:page-size="forumSize"
              :total="forumTotal"
              layout="total, prev, pager, next"
              @current-change="loadForumPosts"
            />
          </div>
        </el-tab-pane>

        <!-- 评分管理 -->
        <el-tab-pane label="评分管理" name="ratings">
          <div class="toolbar">
            <el-input v-model="ratingGameId" placeholder="按比赛ID筛选（可选）" clearable style="width:200px" />
            <el-button type="primary" @click="loadRatings">查询</el-button>
          </div>
          <el-table :data="ratings" stripe class="dark-table" v-loading="ratingsLoading">
            <el-table-column prop="id" label="ID" width="80" />
            <el-table-column prop="userName" label="用户" width="140" />
            <el-table-column prop="gameId" label="比赛ID" width="100" />
            <el-table-column prop="playerName" label="球员" width="180" />
            <el-table-column prop="stars" label="星级" width="90" />
            <el-table-column prop="score" label="折算分" width="90" />
            <el-table-column label="评分时间" width="170">
              <template #default="{ row }">{{ formatTime(row.createTime) }}</template>
            </el-table-column>
            <el-table-column label="操作" width="100">
              <template #default="{ row }">
                <el-button link type="danger" size="small" @click="deleteRating(row)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>
          <div class="pagination-wrap">
            <el-pagination
              v-model:current-page="ratingPage"
              v-model:page-size="ratingSize"
              :total="ratingTotal"
              layout="total, prev, pager, next"
              @current-change="loadRatings"
            />
          </div>
        </el-tab-pane>

        <!-- 积分记录 -->
        <el-tab-pane label="积分记录" name="points">
          <div class="toolbar">
            <el-input v-model="logUserId" placeholder="按用户ID筛选（可选）" clearable style="width:200px" />
            <el-button type="primary" @click="loadPointLogs">查询</el-button>
            <el-button type="warning" @click="settlePredictions">手动结算用户预测</el-button>
          </div>
          <el-table :data="pointLogs" stripe class="dark-table" v-loading="logsLoading">
            <el-table-column prop="id" label="ID" width="80" />
            <el-table-column prop="userName" label="用户" width="140" />
            <el-table-column label="积分变化" width="110">
              <template #default="{ row }">
                <span :style="{ color: row.changeAmount > 0 ? '#50C878' : '#E97451', fontWeight: 600 }">
                  {{ row.changeAmount > 0 ? '+' : '' }}{{ row.changeAmount }}
                </span>
              </template>
            </el-table-column>
            <el-table-column prop="reason" label="原因" width="140" />
            <el-table-column prop="refId" label="关联记录" width="110" />
            <el-table-column label="时间" width="170">
              <template #default="{ row }">{{ formatTime(row.createTime) }}</template>
            </el-table-column>
            <el-table-column label="操作" width="100">
              <template #default="{ row }">
                <el-button link type="danger" size="small" @click="deletePointLog(row)">删除</el-button>
              </template>
            </el-table-column>
          </el-table>
          <div class="panel-tip">积分记录仅支持删除异常流水（删除后同步修正积分汇总），不提供直接修改积分。</div>
          <div class="pagination-wrap">
            <el-pagination
              v-model:current-page="logPage"
              v-model:page-size="logSize"
              :total="logTotal"
              layout="total, prev, pager, next"
              @current-change="loadPointLogs"
            />
          </div>
        </el-tab-pane>

        <!-- 球队球员维护 -->
        <el-tab-pane label="球队球员维护" name="data">
          <div class="data-panels">
            <div class="data-panel">
              <h3 class="panel-title">球队维护</h3>
              <el-form label-width="90px" size="small">
                <el-form-item label="选择球队">
                  <el-select v-model="teamForm.teamId" placeholder="不选则新增球队" clearable filterable style="width:100%" @change="onTeamSelect">
                    <el-option v-for="t in teams" :key="t.teamId" :label="`${t.teamName} (${t.abbreviation})`" :value="t.teamId" />
                  </el-select>
                </el-form-item>
                <el-form-item label="球队名称"><el-input v-model="teamForm.teamName" /></el-form-item>
                <el-form-item label="英文名"><el-input v-model="teamForm.teamNameEn" /></el-form-item>
                <el-form-item label="缩写"><el-input v-model="teamForm.abbreviation" /></el-form-item>
                <el-form-item label="分区"><el-input v-model="teamForm.conference" placeholder="东部 / 西部" /></el-form-item>
                <el-form-item label="赛区"><el-input v-model="teamForm.division" /></el-form-item>
                <el-form-item label="城市"><el-input v-model="teamForm.city" /></el-form-item>
                <el-form-item label="主场"><el-input v-model="teamForm.arena" /></el-form-item>
                <el-form-item>
                  <el-button type="primary" :loading="savingTeam" @click="saveTeam">保存球队</el-button>
                </el-form-item>
              </el-form>
            </div>

            <div class="data-panel">
              <h3 class="panel-title">球员维护</h3>
              <el-form label-width="90px" size="small">
                <el-form-item label="球员ID">
                  <el-input v-model="playerForm.playerId" placeholder="留空则新增球员" />
                </el-form-item>
                <el-form-item label="球员姓名"><el-input v-model="playerForm.playerName" /></el-form-item>
                <el-form-item label="英文名"><el-input v-model="playerForm.playerNameEn" /></el-form-item>
                <el-form-item label="位置"><el-input v-model="playerForm.position" placeholder="PG/SG/SF/PF/C" /></el-form-item>
                <el-form-item label="球衣号"><el-input v-model="playerForm.jerseyNumber" /></el-form-item>
                <el-form-item label="球队">
                  <el-select v-model="playerForm.teamId" placeholder="选择球队" clearable filterable style="width:100%">
                    <el-option v-for="t in teams" :key="t.teamId" :label="`${t.teamName} (${t.abbreviation})`" :value="t.teamId" />
                  </el-select>
                </el-form-item>
                <el-form-item label="年龄"><el-input v-model="playerForm.age" /></el-form-item>
                <el-form-item label="身高(cm)"><el-input v-model="playerForm.height" /></el-form-item>
                <el-form-item label="体重(kg)"><el-input v-model="playerForm.weight" /></el-form-item>
                <el-form-item>
                  <el-button type="primary" :loading="savingPlayer" @click="savePlayer">保存球员</el-button>
                </el-form-item>
              </el-form>
            </div>
          </div>
        </el-tab-pane>
      </el-tabs>
    </div>

    <!-- 重置密码 -->
    <el-dialog v-model="resetVisible" title="重置用户密码" width="380px">
      <el-form label-width="80px">
        <el-form-item label="用户">
          <span>{{ resetTarget?.username }}（{{ resetTarget?.nickname }}）</span>
        </el-form-item>
        <el-form-item label="新密码">
          <el-input v-model="newPassword" type="password" show-password placeholder="6~64 位" />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="resetVisible = false">取消</el-button>
        <el-button type="primary" :loading="resetting" @click="submitResetPassword">确定</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { adminApi, teamApi } from '@/api'

const router = useRouter()

const activeTab = ref('users')
const formatTime = (t) => (t ? String(t).replace('T', ' ').slice(0, 19) : '-')

// ---------- 用户管理 ----------
const users = ref([])
const usersLoading = ref(false)
const userKeyword = ref('')
const userPage = ref(1)
const userSize = ref(10)
const userTotal = ref(0)

const loadUsers = async () => {
  usersLoading.value = true
  try {
    const res = await adminApi.listUsers({ page: userPage.value, size: userSize.value, keyword: userKeyword.value || undefined })
    users.value = res.data?.records || []
    userTotal.value = res.data?.total || 0
  } catch (e) {
    console.error('加载用户列表失败', e)
  } finally {
    usersLoading.value = false
  }
}

const toggleUserStatus = async (row) => {
  const nextStatus = row.status === 0 ? 1 : 0
  try {
    await adminApi.setUserStatus({ userId: row.userId, status: nextStatus })
    ElMessage.success(nextStatus === 0 ? '已禁用' : '已启用')
    await loadUsers()
  } catch (e) {
    console.error('修改账号状态失败', e)
  }
}

const resetVisible = ref(false)
const resetting = ref(false)
const resetTarget = ref(null)
const newPassword = ref('')

const openResetPassword = (row) => {
  resetTarget.value = row
  newPassword.value = ''
  resetVisible.value = true
}

const submitResetPassword = async () => {
  if (!newPassword.value || newPassword.value.length < 6 || newPassword.value.length > 64) {
    ElMessage.warning('密码长度需在 6~64 之间')
    return
  }
  resetting.value = true
  try {
    await adminApi.resetPassword({ userId: resetTarget.value.userId, newPassword: newPassword.value })
    ElMessage.success('密码已重置')
    resetVisible.value = false
  } catch (e) {
    console.error('重置密码失败', e)
  } finally {
    resetting.value = false
  }
}

// ---------- 论坛管理 ----------
const forumPosts = ref([])
const forumLoading = ref(false)
const forumKeyword = ref('')
const includeDeleted = ref(true)
const forumPage = ref(1)
const forumSize = ref(10)
const forumTotal = ref(0)

const loadForumPosts = async () => {
  forumLoading.value = true
  try {
    const res = await adminApi.forumPosts({
      page: forumPage.value,
      size: forumSize.value,
      keyword: forumKeyword.value || undefined,
      includeDeleted: includeDeleted.value,
    })
    forumPosts.value = res.data?.records || []
    forumTotal.value = res.data?.total || 0
  } catch (e) {
    console.error('加载帖子失败', e)
  } finally {
    forumLoading.value = false
  }
}

const deleteForumPost = async (row) => {
  try {
    await ElMessageBox.confirm(`确定删除帖子「${row.title}」吗？`, '提示', { type: 'warning' })
    await adminApi.deleteForumPost(row.postId)
    ElMessage.success('已删除')
    await loadForumPosts()
  } catch (e) {
    if (e !== 'cancel') console.error('删除帖子失败', e)
  }
}

// ---------- 评分管理 ----------
const ratings = ref([])
const ratingsLoading = ref(false)
const ratingGameId = ref('')
const ratingPage = ref(1)
const ratingSize = ref(10)
const ratingTotal = ref(0)

const loadRatings = async () => {
  ratingsLoading.value = true
  try {
    const res = await adminApi.listRatings({
      page: ratingPage.value,
      size: ratingSize.value,
      gameId: ratingGameId.value || undefined,
    })
    ratings.value = res.data?.records || []
    ratingTotal.value = res.data?.total || 0
  } catch (e) {
    console.error('加载评分失败', e)
  } finally {
    ratingsLoading.value = false
  }
}

const deleteRating = async (row) => {
  try {
    await ElMessageBox.confirm(`确定删除该条评分（ID ${row.id}）吗？`, '提示', { type: 'warning' })
    await adminApi.deleteRating(row.id)
    ElMessage.success('已删除')
    await loadRatings()
  } catch (e) {
    if (e !== 'cancel') console.error('删除评分失败', e)
  }
}

// ---------- 积分记录 ----------
const pointLogs = ref([])
const logsLoading = ref(false)
const logUserId = ref('')
const logPage = ref(1)
const logSize = ref(10)
const logTotal = ref(0)

const loadPointLogs = async () => {
  logsLoading.value = true
  try {
    const res = await adminApi.listPointLogs({
      page: logPage.value,
      size: logSize.value,
      userId: logUserId.value || undefined,
    })
    pointLogs.value = res.data?.records || []
    logTotal.value = res.data?.total || 0
  } catch (e) {
    console.error('加载积分流水失败', e)
  } finally {
    logsLoading.value = false
  }
}

const deletePointLog = async (row) => {
  try {
    await ElMessageBox.confirm(`确定删除该条积分流水（${row.changeAmount > 0 ? '+' : ''}${row.changeAmount}）吗？删除后将同步修正积分汇总。`, '提示', { type: 'warning' })
    await adminApi.deletePointLog(row.id)
    ElMessage.success('已删除并同步汇总')
    await loadPointLogs()
  } catch (e) {
    if (e !== 'cancel') console.error('删除积分流水失败', e)
  }
}

const settlePredictions = async () => {
  try {
    const res = await adminApi.settlePredictions()
    const d = res.data || {}
    ElMessage.success(`结算完成：共 ${d.settled ?? 0} 条（命中 ${d.hit ?? 0}，未命中 ${d.miss ?? 0}）`)
    await loadPointLogs()
  } catch (e) {
    console.error('结算失败', e)
  }
}

// ---------- 球队球员维护 ----------
const teams = ref([])
const teamForm = reactive({
  teamId: null, teamName: '', teamNameEn: '', abbreviation: '',
  conference: '', division: '', city: '', arena: '',
})
const playerForm = reactive({
  playerId: '', playerName: '', playerNameEn: '', position: '',
  jerseyNumber: '', teamId: null, age: '', height: '', weight: '',
})
const savingTeam = ref(false)
const savingPlayer = ref(false)

const loadTeams = async () => {
  try {
    const res = await teamApi.getList({ page: 1, size: 30 })
    teams.value = res.data?.records || []
  } catch (e) {
    console.error('加载球队失败', e)
  }
}

const onTeamSelect = (teamId) => {
  const t = teams.value.find(x => x.teamId === teamId)
  if (!t) return
  teamForm.teamName = t.teamName || ''
  teamForm.teamNameEn = t.teamNameEn || ''
  teamForm.abbreviation = t.abbreviation || ''
  teamForm.conference = t.conference || ''
  teamForm.division = t.division || ''
  teamForm.city = t.city || ''
  teamForm.arena = t.arena || ''
}

const saveTeam = async () => {
  if (!teamForm.teamName) {
    ElMessage.warning('请填写球队名称')
    return
  }
  savingTeam.value = true
  try {
    await adminApi.saveTeam({
      teamId: teamForm.teamId || null,
      teamName: teamForm.teamName,
      teamNameEn: teamForm.teamNameEn,
      abbreviation: teamForm.abbreviation,
      conference: teamForm.conference,
      division: teamForm.division,
      city: teamForm.city,
      arena: teamForm.arena,
    })
    ElMessage.success('球队已保存')
    await loadTeams()
  } catch (e) {
    console.error('保存球队失败', e)
  } finally {
    savingTeam.value = false
  }
}

const savePlayer = async () => {
  if (!playerForm.playerId && !playerForm.playerName) {
    ElMessage.warning('新增球员需填写球员姓名')
    return
  }
  savingPlayer.value = true
  try {
    await adminApi.savePlayer({
      playerId: playerForm.playerId ? Number(playerForm.playerId) : null,
      playerName: playerForm.playerName || null,
      playerNameEn: playerForm.playerNameEn || null,
      position: playerForm.position || null,
      jerseyNumber: playerForm.jerseyNumber !== '' ? Number(playerForm.jerseyNumber) : null,
      teamId: playerForm.teamId || null,
      age: playerForm.age !== '' ? Number(playerForm.age) : null,
      height: playerForm.height !== '' ? Number(playerForm.height) : null,
      weight: playerForm.weight !== '' ? Number(playerForm.weight) : null,
    })
    ElMessage.success('球员已保存')
  } catch (e) {
    console.error('保存球员失败', e)
  } finally {
    savingPlayer.value = false
  }
}

onMounted(() => {
  loadUsers()
  loadForumPosts()
  loadRatings()
  loadPointLogs()
  loadTeams()
})
</script>

<style lang="scss" scoped>
.admin-page { max-width: 1280px; margin: 0 auto; }

.toolbar {
  display: flex;
  align-items: center;
  gap: 12px;
  flex-wrap: wrap;
  margin-bottom: 14px;
}

.pagination-wrap { display: flex; justify-content: flex-end; margin-top: 14px; }
.panel-tip { font-size: 12px; color: $text-muted; margin-top: 8px; }
.text-muted { color: $text-muted; font-size: 12px; }

.data-panels { display: flex; gap: 24px; flex-wrap: wrap; }
.data-panel {
  flex: 1;
  min-width: 320px;
  padding: 16px;
  border-radius: $radius-md;
  background: $bg-elevated;
  border: 1px solid $border-dark;
}
.panel-title { margin: 0 0 14px; font-size: 15px; color: $text-primary; }
</style>
