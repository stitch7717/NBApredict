<template>
  <div class="forum-page">
    <div class="page-head">
      <h2 class="page-title">论坛交流</h2>
      <div class="head-actions">
        <el-input
          v-model="keyword"
          placeholder="搜索帖子标题或内容"
          clearable
          style="width:240px"
          @keyup.enter="handleSearch"
          @clear="handleSearch"
        />
        <el-button type="primary" @click="handleSearch">搜索</el-button>
        <el-button type="primary" @click="openPublish">
          <el-icon><Plus /></el-icon>发布帖子
        </el-button>
      </div>
    </div>

    <div v-loading="loading" class="post-list">
      <div
        v-for="post in posts"
        :key="post.postId"
        class="post-card neu-card"
        @click="goDetail(post.postId)"
      >
        <div class="post-main">
          <div class="post-title">{{ post.title }}</div>
          <div class="post-excerpt">{{ post.excerpt || post.content }}</div>
          <div v-if="post.images && post.images.length" class="post-thumbs">
            <img v-for="(img, i) in post.images.slice(0, 3)" :key="i" :src="img" class="thumb" alt="帖子图片" />
            <span v-if="post.images.length > 3" class="more-imgs">+{{ post.images.length - 3 }}</span>
          </div>
        </div>
        <div class="post-meta">
          <span class="author">{{ post.authorName || '未知用户' }}</span>
          <span class="time">{{ formatTime(post.createTime) }}</span>
          <span class="counts">
            <span>浏览 {{ post.viewCount ?? 0 }}</span>
            <span>点赞 {{ post.likeCount ?? 0 }}</span>
            <span>评论 {{ post.commentCount ?? 0 }}</span>
          </span>
        </div>
      </div>
      <div v-if="!loading && !posts.length" class="empty-state neu-card">
        <div class="empty-title">暂无帖子</div>
        <div class="empty-desc">点击右上角「发布帖子」分享你的看法</div>
      </div>
    </div>

    <div class="pagination-wrap">
      <el-pagination
        v-model:current-page="page"
        v-model:page-size="size"
        :total="total"
        :page-sizes="[10, 20, 50]"
        layout="total, sizes, prev, pager, next"
        @current-change="loadPosts"
        @size-change="loadPosts"
      />
    </div>

    <!-- 发布帖子 -->
    <el-dialog v-model="publishVisible" title="发布帖子" width="600px">
      <el-form label-width="70px">
        <el-form-item label="标题">
          <el-input v-model="publishForm.title" maxlength="200" show-word-limit placeholder="请输入标题" />
        </el-form-item>
        <el-form-item label="正文">
          <el-input
            v-model="publishForm.content"
            type="textarea"
            :rows="6"
            maxlength="10000"
            show-word-limit
            placeholder="分享你对比赛的看法（支持 emoji）"
          />
        </el-form-item>
        <el-form-item label="图片">
          <el-upload
            v-model:file-list="publishForm.files"
            list-type="picture-card"
            :auto-upload="false"
            :limit="9"
            accept=".jpg,.jpeg,.png,.gif,.webp"
            :on-exceed="() => ElMessage.warning('最多上传 9 张图片')"
          >
            <el-icon><Plus /></el-icon>
          </el-upload>
          <div class="upload-tip">支持 jpg / png / gif / webp，单张不超过 5MB，不支持 SVG</div>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="publishVisible = false">取消</el-button>
        <el-button type="primary" :loading="publishing" @click="submitPublish">发布</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { Plus } from '@element-plus/icons-vue'
import { forumApi } from '@/api'

const router = useRouter()

const keyword = ref('')
const posts = ref([])
const loading = ref(false)
const page = ref(1)
const size = ref(10)
const total = ref(0)

const publishVisible = ref(false)
const publishing = ref(false)
const publishForm = reactive({
  title: '',
  content: '',
  files: [],
})

const formatTime = (t) => {
  if (!t) return '-'
  return String(t).replace('T', ' ').slice(0, 16)
}

const loadPosts = async () => {
  loading.value = true
  try {
    const res = await forumApi.getPosts({ page: page.value, size: size.value, keyword: keyword.value || undefined })
    posts.value = res.data?.records || []
    total.value = res.data?.total || 0
  } catch (e) {
    console.error('加载帖子列表失败', e)
  } finally {
    loading.value = false
  }
}

const handleSearch = () => {
  page.value = 1
  loadPosts()
}

const goDetail = (postId) => {
  router.push(`/forum/${postId}`)
}

const openPublish = () => {
  publishForm.title = ''
  publishForm.content = ''
  publishForm.files = []
  publishVisible.value = true
}

const submitPublish = async () => {
  if (!publishForm.title.trim() || !publishForm.content.trim()) {
    ElMessage.warning('请填写标题和正文')
    return
  }
  publishing.value = true
  try {
    const formData = new FormData()
    formData.append('title', publishForm.title.trim())
    formData.append('content', publishForm.content.trim())
    for (const f of publishForm.files) {
      if (f.raw) formData.append('images', f.raw)
    }
    const res = await forumApi.createPost(formData)
    ElMessage.success('发布成功')
    publishVisible.value = false
    const newId = res.data?.postId
    if (newId) {
      router.push(`/forum/${newId}`)
    } else {
      loadPosts()
    }
  } catch (e) {
    console.error('发布帖子失败', e)
  } finally {
    publishing.value = false
  }
}

onMounted(() => {
  loadPosts()
})
</script>

<style lang="scss" scoped>
.forum-page { max-width: 1200px; margin: 0 auto; }

.page-head {
  display: flex;
  align-items: center;
  justify-content: space-between;
  flex-wrap: wrap;
  gap: 12px;
  margin-bottom: 16px;

  .page-title { margin: 0; }
  .head-actions { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; }
}

.post-list { display: flex; flex-direction: column; gap: 14px; }

.post-card {
  cursor: pointer;
  transition: transform $transition-fast, box-shadow $transition-fast;

  &:hover { transform: translateY(-2px); box-shadow: $neu-raised-sm; }
}

.post-title { font-size: 18px; font-weight: 700; color: $text-primary; margin-bottom: 8px; }
.post-excerpt { font-size: 14px; color: $text-secondary; line-height: 1.6; white-space: pre-wrap; word-break: break-word; }

.post-thumbs {
  display: flex;
  gap: 8px;
  margin-top: 10px;

  .thumb { width: 84px; height: 84px; object-fit: cover; border-radius: $radius-md; border: 1px solid $border-subtle; }
  .more-imgs { align-self: center; color: $text-muted; font-size: 13px; }
}

.post-meta {
  display: flex;
  align-items: center;
  gap: 14px;
  margin-top: 12px;
  font-size: 12px;
  color: $text-muted;

  .author { color: $color-info; }
  .counts { margin-left: auto; display: flex; gap: 12px; }
}

.empty-state { text-align: center; padding: 48px 0; }
.empty-title { font-size: 16px; color: $text-primary; }
.empty-desc { color: $text-muted; margin-top: 6px; }

.pagination-wrap { display: flex; justify-content: flex-end; margin-top: 18px; }
.upload-tip { font-size: 12px; color: $text-muted; margin-top: 6px; width: 100%; }
</style>
