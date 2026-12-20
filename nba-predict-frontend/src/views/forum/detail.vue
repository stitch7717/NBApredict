<template>
  <div class="forum-detail-page">
    <div class="back-row">
      <el-button link @click="router.push('/forum')">
        <el-icon><ArrowLeft /></el-icon>返回论坛
      </el-button>
    </div>

    <div v-loading="loading" class="neu-card post-detail">
      <template v-if="post">
        <div class="post-head">
          <h2 class="post-title">{{ post.title }}</h2>
          <div class="post-meta">
            <span class="author">{{ post.authorName || '未知用户' }}</span>
            <span>{{ formatTime(post.createTime) }}</span>
            <span>浏览 {{ post.viewCount ?? 0 }}</span>
            <el-button
              v-if="canDeletePost"
              type="danger"
              link
              size="small"
              style="margin-left:auto"
              @click="handleDeletePost"
            >删除帖子</el-button>
          </div>
        </div>

        <div class="post-content">{{ post.content }}</div>

        <div v-if="post.images && post.images.length" class="post-images">
          <el-image
            v-for="(img, i) in post.images"
            :key="i"
            :src="img"
            :preview-src-list="post.images"
            :initial-index="i"
            fit="cover"
            class="post-image"
          />
        </div>

        <div class="post-actions">
          <button class="like-btn" :class="{ liked: liked }" @click="togglePostLike">
            <el-icon><Star /></el-icon>
            {{ liked ? '已点赞' : '点赞' }} ({{ post.likeCount ?? 0 }})
          </button>
        </div>

        <el-divider />

        <!-- 评论区 -->
        <div class="comments-section">
          <div class="section-title">评论 ({{ post.commentCount ?? 0 }})</div>

          <div class="comment-form">
            <el-input
              v-model="commentText"
              type="textarea"
              :rows="3"
              maxlength="2000"
              placeholder="写下你的评论（支持 emoji）"
            />
            <div class="emoji-row">
              <span v-for="e in emojis" :key="e" class="emoji-btn" @click="appendEmoji('comment', e)">{{ e }}</span>
            </div>
            <div class="form-footer">
              <el-button type="primary" :loading="submitting" @click="submitComment(null)">发表评论</el-button>
            </div>
          </div>

          <div v-if="comments.length" class="comment-list">
            <div v-for="c in comments" :key="c.commentId" class="comment-item">
              <div class="comment-head">
                <span class="author">{{ c.authorName || '未知用户' }}</span>
                <span class="time">{{ formatTime(c.createTime) }}</span>
              </div>
              <div class="comment-content">{{ c.content }}</div>
              <div class="comment-actions">
                <el-button link size="small" @click="toggleCommentLike(c)">
                  {{ c.liked ? '已赞' : '点赞' }} ({{ c.likeCount ?? 0 }})
                </el-button>
                <el-button link size="small" @click="openReply(c)">回复</el-button>
                <el-button v-if="canDeleteComment(c)" link type="danger" size="small" @click="handleDeleteComment(c)">删除</el-button>
              </div>

              <!-- 二级回复 -->
              <div v-if="c.replies && c.replies.length" class="reply-list">
                <div v-for="r in c.replies" :key="r.commentId" class="reply-item">
                  <div class="comment-head">
                    <span class="author">{{ r.authorName || '未知用户' }}</span>
                    <span class="time">{{ formatTime(r.createTime) }}</span>
                  </div>
                  <div class="comment-content">{{ r.content }}</div>
                  <div class="comment-actions">
                    <el-button link size="small" @click="toggleCommentLike(r)">
                      {{ r.liked ? '已赞' : '点赞' }} ({{ r.likeCount ?? 0 }})
                    </el-button>
                    <el-button v-if="canDeleteComment(r)" link type="danger" size="small" @click="handleDeleteComment(r)">删除</el-button>
                  </div>
                </div>
              </div>
            </div>
          </div>
          <div v-else class="no-comments">暂无评论，来抢沙发吧</div>
        </div>
      </template>
      <div v-else-if="!loading" class="empty-state">
        <div class="empty-title">帖子不存在或已删除</div>
      </div>
    </div>

    <!-- 回复弹窗 -->
    <el-dialog v-model="replyVisible" title="回复评论" width="480px">
      <div class="reply-quote">回复 @{{ replyTarget?.authorName }}：{{ replyTarget?.content }}</div>
      <el-input
        v-model="replyContent"
        type="textarea"
        :rows="3"
        maxlength="2000"
        placeholder="写下你的回复"
      />
      <div class="emoji-row">
        <span v-for="e in emojis" :key="e" class="emoji-btn" @click="appendEmoji('reply', e)">{{ e }}</span>
      </div>
      <template #footer>
        <el-button @click="replyVisible = false">取消</el-button>
        <el-button type="primary" :loading="submitting" @click="submitComment(replyTarget.commentId)">回复</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { ArrowLeft, Star } from '@element-plus/icons-vue'
import { forumApi } from '@/api'
import { useUserStore } from '@/stores/user'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const emojis = ['🏀', '🔥', '😀', '😂', '👍', '👎', '😮', '😢', '🎉', '💪', '🤔', '🏆']

const loading = ref(true)
const post = ref(null)
const comments = ref([])
const liked = ref(false)
const commentText = ref('')
const submitting = ref(false)

const replyVisible = ref(false)
const replyTarget = ref(null)
const replyContent = ref('')

const postId = computed(() => route.params.postId)

const currentUserId = computed(() => userStore.userInfo?.userId ?? null)

const canDeletePost = computed(() => {
  if (!post.value) return false
  return userStore.isAdmin() || (currentUserId.value != null && post.value.userId === currentUserId.value)
})

const canDeleteComment = (c) => {
  return userStore.isAdmin() || (currentUserId.value != null && c.userId === currentUserId.value)
}

const formatTime = (t) => {
  if (!t) return '-'
  return String(t).replace('T', ' ').slice(0, 16)
}

const loadPost = async () => {
  loading.value = true
  try {
    const res = await forumApi.getPost(postId.value)
    const data = res.data || {}
    post.value = data.post || null
    comments.value = data.comments || []
    liked.value = !!data.liked
  } catch (e) {
    console.error('加载帖子详情失败', e)
    post.value = null
  } finally {
    loading.value = false
  }
}

const togglePostLike = async () => {
  if (!post.value) return
  try {
    const res = liked.value
      ? await forumApi.unlike({ targetType: 'POST', targetId: post.value.postId })
      : await forumApi.like({ targetType: 'POST', targetId: post.value.postId })
    liked.value = !!res.data?.liked
    post.value.likeCount = res.data?.likeCount ?? post.value.likeCount
  } catch (e) {
    console.error('点赞失败', e)
  }
}

const toggleCommentLike = async (c) => {
  try {
    const res = c.liked
      ? await forumApi.unlike({ targetType: 'COMMENT', targetId: c.commentId })
      : await forumApi.like({ targetType: 'COMMENT', targetId: c.commentId })
    c.liked = !!res.data?.liked
    c.likeCount = res.data?.likeCount ?? c.likeCount
  } catch (e) {
    console.error('评论点赞失败', e)
  }
}

const appendEmoji = (target, emoji) => {
  if (target === 'comment') commentText.value += emoji
  else replyContent.value += emoji
}

const submitComment = async (parentId) => {
  const content = parentId ? replyContent.value.trim() : commentText.value.trim()
  if (!content) {
    ElMessage.warning('请输入评论内容')
    return
  }
  submitting.value = true
  try {
    await forumApi.addComment({ postId: Number(postId.value), content, parentId: parentId || null })
    ElMessage.success(parentId ? '回复成功' : '评论成功')
    if (parentId) {
      replyVisible.value = false
      replyContent.value = ''
    } else {
      commentText.value = ''
    }
    await loadPost()
  } catch (e) {
    console.error('发表评论失败', e)
  } finally {
    submitting.value = false
  }
}

const openReply = (c) => {
  replyTarget.value = c
  replyContent.value = ''
  replyVisible.value = true
}

const handleDeletePost = async () => {
  try {
    await ElMessageBox.confirm('确定删除该帖子吗？', '提示', { type: 'warning' })
    await forumApi.deletePost(postId.value)
    ElMessage.success('已删除')
    router.push('/forum')
  } catch (e) {
    if (e !== 'cancel') console.error('删除帖子失败', e)
  }
}

const handleDeleteComment = async (c) => {
  try {
    await ElMessageBox.confirm('确定删除该评论吗？', '提示', { type: 'warning' })
    await forumApi.deleteComment(c.commentId)
    ElMessage.success('已删除')
    await loadPost()
  } catch (e) {
    if (e !== 'cancel') console.error('删除评论失败', e)
  }
}

onMounted(() => {
  loadPost()
})
</script>

<style lang="scss" scoped>
.forum-detail-page { max-width: 960px; margin: 0 auto; }
.back-row { margin-bottom: 12px; }

.post-detail { padding: 24px; }
.post-head { margin-bottom: 14px; }
.post-title { margin: 0 0 10px; font-size: 22px; color: $text-primary; }
.post-meta { display: flex; gap: 14px; align-items: center; font-size: 13px; color: $text-muted; .author { color: $color-info; } }
.post-content { white-space: pre-wrap; word-break: break-word; line-height: 1.8; color: $text-secondary; font-size: 15px; }

.post-images { display: flex; flex-wrap: wrap; gap: 10px; margin-top: 16px; }
.post-image { width: 180px; height: 180px; border-radius: $radius-md; cursor: pointer; }

.post-actions { margin-top: 16px; }
.like-btn {
  display: inline-flex; align-items: center; gap: 6px;
  padding: 8px 16px; border-radius: 999px; cursor: pointer;
  border: 1px solid $border-subtle; background: transparent; color: $text-secondary;
  transition: all $transition-fast;

  &:hover, &.liked { color: $color-warning; border-color: $color-warning; }
}

.section-title { font-size: 16px; font-weight: 700; color: $text-primary; margin-bottom: 12px; }

.comment-form { margin-bottom: 20px; }
.emoji-row { display: flex; flex-wrap: wrap; gap: 6px; margin: 8px 0; }
.emoji-btn { cursor: pointer; font-size: 18px; &:hover { transform: scale(1.2); } }
.form-footer { display: flex; justify-content: flex-end; }

.comment-item { padding: 14px 0; border-bottom: 1px solid $border-dark; }
.comment-head { display: flex; gap: 12px; font-size: 13px; margin-bottom: 6px; .author { color: $color-info; } .time { color: $text-muted; } }
.comment-content { color: $text-secondary; line-height: 1.6; white-space: pre-wrap; word-break: break-word; }
.comment-actions { margin-top: 4px; }

.reply-list { margin: 10px 0 0 24px; padding-left: 14px; border-left: 2px solid $border-subtle; }
.reply-item { padding: 8px 0; }

.no-comments { color: $text-muted; text-align: center; padding: 24px 0; }
.reply-quote { color: $text-muted; font-size: 13px; margin-bottom: 10px; }
.empty-state { text-align: center; padding: 40px 0; }
.empty-title { color: $text-primary; font-size: 16px; }
</style>
