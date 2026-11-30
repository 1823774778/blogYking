<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import http from '../../api'
import { toast } from '../../state'
import { formatDateTime } from '../../utils'

const tabs = [
  { key: 'moments', label: '瞬间', hint: 'MOMENTS' },
  { key: 'photos', label: '相册', hint: 'PHOTOS' },
  { key: 'links', label: '友链', hint: 'LINKS' },
  { key: 'pages', label: '独立页', hint: 'PAGES' },
  { key: 'categories', label: '分类', hint: 'CATEGORIES' },
  { key: 'messages', label: '留言', hint: 'MESSAGES' }
]

const tab = ref('moments')
const loading = ref(false)
const saving = ref(false)
const moments = ref({ records: [], total: 0 })
const photos = ref({ records: [], total: 0 })
const links = ref([])
const pages = ref({ records: [], total: 0 })
const categories = ref([])
const messages = ref({ records: [], total: 0 })

const editorOpen = ref(false)
const editorType = ref('')
const editingId = ref(null)
const form = reactive({})

const activeTab = computed(() => tabs.find((item) => item.key === tab.value) || tabs[0])
const counts = computed(() => ({
  moments: moments.value.total || 0,
  photos: photos.value.total || 0,
  links: links.value.length,
  pages: pages.value.total || 0,
  categories: categoryRows.value.filter((item) => item.id).length,
  messages: messages.value.total || 0
}))

const categoryRows = computed(() => flattenCategories(categories.value))

function flattenCategories(list, depth = 0, result = []) {
  for (const item of list || []) {
    result.push({ ...item, depth })
    flattenCategories(item.children, depth + 1, result)
  }
  return result
}

function prettyMedia(media) {
  try {
    return JSON.stringify(media || [], null, 2)
  } catch {
    return '[]'
  }
}

async function loadAll() {
  loading.value = true
  try {
    const [momentRes, photoRes, linkRes, pageRes, categoryRes, messageRes] = await Promise.all([
      http.get('/admin/extensions/moments', { params: { page: 1, size: 50 } }),
      http.get('/admin/extensions/photos', { params: { page: 1, size: 80 } }),
      http.get('/admin/extensions/links'),
      http.get('/admin/extensions/pages', { params: { page: 1, size: 50 } }),
      http.get('/admin/extensions/categories'),
      http.get('/admin/extensions/messages', { params: { page: 1, size: 50 } })
    ])
    moments.value = momentRes.data || { records: [], total: 0 }
    photos.value = photoRes.data || { records: [], total: 0 }
    links.value = linkRes.data || []
    pages.value = pageRes.data || { records: [], total: 0 }
    categories.value = categoryRes.data || []
    messages.value = messageRes.data || { records: [], total: 0 }
  } catch (e) {
    toast(e.message, 'error')
  } finally {
    loading.value = false
  }
}

function resetForm(type) {
  editorType.value = type
  editingId.value = null
  const base = {
    moments: { content: '', mediaJson: '[]', tags: '', visible: true, pinned: false, authorName: '站长' },
    photos: { title: '', description: '', url: '', cover: '', groupName: '', sort: 0 },
    links: { name: '', url: '', logo: '', description: '', groupName: '', email: '', backlink: '', feedUrls: '', status: 'APPROVED', sort: 0 },
    pages: { title: '', slug: '', summary: '', content: '', cover: '', template: 'page.html', status: 'DRAFT', allowComment: true },
    categories: { name: '', slug: '', parentId: null, sort: 0 }
  }[type] || {}
  Object.keys(form).forEach((key) => delete form[key])
  Object.assign(form, base)
}

function openCreate(type) {
  resetForm(type)
  editorOpen.value = true
}

function openEdit(type, item) {
  resetForm(type)
  editingId.value = item.id
  if (type === 'moments') {
    Object.assign(form, {
      content: item.content || '',
      mediaJson: prettyMedia(item.media),
      tags: item.tags || '',
      visible: item.visible !== false,
      pinned: Boolean(item.pinned),
      authorName: item.authorName || '站长'
    })
  } else if (type === 'photos') {
    Object.assign(form, {
      title: item.title || '', description: item.description || '', url: item.url || '',
      cover: item.cover || '', groupName: item.groupName || '', sort: item.sort || 0
    })
  } else if (type === 'links') {
    Object.assign(form, {
      name: item.name || '', url: item.url || '', logo: item.logo || '',
      description: item.description || '', groupName: item.groupName || '',
      email: item.email || '', backlink: item.backlink || '', feedUrls: item.feedUrls || '',
      status: item.status || 'APPROVED', sort: item.sort || 0
    })
  } else if (type === 'pages') {
    Object.assign(form, {
      title: item.title || '', slug: item.slug || '', summary: item.summary || '',
      content: item.content || '', cover: item.cover || '', template: item.template || 'page.html',
      status: item.status || 'DRAFT', allowComment: item.allowComment !== false
    })
  } else if (type === 'categories') {
    Object.assign(form, {
      name: item.name || '', slug: item.slug || '', parentId: item.parentId || null, sort: item.sort || 0
    })
  }
  editorOpen.value = true
}

function endpoint(type) {
  return { moments: 'moments', photos: 'photos', links: 'links', pages: 'pages', categories: 'categories', messages: 'messages' }[type]
}

async function save() {
  const type = editorType.value
  if (type === 'moments' && !form.content.trim()) {
    toast('瞬间内容不能为空', 'error')
    return
  }
  if (type === 'photos' && !form.url.trim()) {
    toast('照片地址不能为空', 'error')
    return
  }
  if (type === 'links' && (!form.name.trim() || !form.url.trim())) {
    toast('友链名称和地址不能为空', 'error')
    return
  }
  if (type === 'pages' && (!form.title.trim() || !form.slug.trim())) {
    toast('页面标题和 slug 不能为空', 'error')
    return
  }
  if (type === 'categories' && !form.name.trim()) {
    toast('分类名称不能为空', 'error')
    return
  }
  saving.value = true
  try {
    let payload = { ...form }
    if (type === 'moments') {
      try {
        payload.mediaJson = JSON.stringify(JSON.parse(form.mediaJson || '[]'))
      } catch {
        toast('媒体列表必须是合法 JSON', 'error')
        return
      }
      payload.tags = form.tags.trim()
    }
    if (type === 'photos') payload.sort = Number(form.sort) || 0
    if (type === 'links') payload.sort = Number(form.sort) || 0
    if (type === 'categories') {
      payload.sort = Number(form.sort) || 0
      payload.parentId = form.parentId ? Number(form.parentId) : null
    }
    if (type === 'pages') payload.allowComment = Boolean(form.allowComment)
    const base = `/admin/extensions/${endpoint(type)}`
    if (editingId.value) {
      await http.put(`${base}/${editingId.value}`, payload)
      toast('已保存')
    } else {
      await http.post(base, payload)
      toast('已创建')
    }
    editorOpen.value = false
    await loadAll()
  } catch (e) {
    toast(e.message, 'error')
  } finally {
    saving.value = false
  }
}

async function remove(type, item) {
  if (!window.confirm(`确定删除「${item.title || item.name || item.content?.slice(0, 20) || '这条内容'}」吗？`)) return
  try {
    await http.delete(`/admin/extensions/${endpoint(type)}/${item.id}`)
    toast('已删除')
    await loadAll()
  } catch (e) {
    toast(e.message, 'error')
  }
}

async function setLinkStatus(item, status) {
  try {
    await http.post(`/admin/extensions/links/${item.id}/status`, null, { params: { status } })
    toast(status === 'APPROVED' ? '友链已通过' : '友链已拒绝')
    await loadAll()
  } catch (e) {
    toast(e.message, 'error')
  }
}

async function setMessageStatus(item, status) {
  try {
    await http.post(`/admin/extensions/messages/${item.id}/status`, null, { params: { status } })
    toast('留言状态已更新')
    await loadAll()
  } catch (e) {
    toast(e.message, 'error')
  }
}

function linkStatusLabel(status) {
  return { PENDING: '待审核', APPROVED: '已展示', REJECTED: '已拒绝' }[status] || status
}

function pageStatusLabel(status) {
  return status === 'PUBLISHED' ? '已发布' : '草稿'
}

onMounted(loadAll)
</script>

<template>
  <div class="adm-page extensions-page">
    <div class="adm-page-toolbar">
      <div>
        <span class="adm-card-kicker">CONTENT EXTENSIONS</span>
        <h1>扩展内容</h1>
        <p class="meta">瞬间、相册、友链、独立页、分类与留言，都是 Mochi 主题页面直接读取的数据。</p>
      </div>
      <div class="adm-head-actions">
        <span class="adm-total-pill">共 {{ Object.values(counts).reduce((sum, value) => sum + value, 0) }} 条</span>
        <button v-if="tab !== 'messages'" class="adm-btn adm-btn-primary" type="button" @click="openCreate(tab)">
          + 新增{{ activeTab.label }}
        </button>
      </div>
    </div>

    <div class="ext-tabs">
      <button v-for="item in tabs" :key="item.key" type="button" class="ext-tab"
        :class="{ active: tab === item.key }" @click="tab = item.key">
        <span>{{ item.label }}</span>
        <b>{{ counts[item.key] || 0 }}</b>
      </button>
    </div>

    <section class="adm-card adm-callout">
      <div>
        <span class="adm-card-kicker">{{ activeTab.hint }}</span>
        <h2>{{ activeTab.label }}</h2>
        <p class="meta">
          主题页面会实时读取这里的数据。
          <template v-if="tab === 'pages'">独立页模板支持 page.html、page_home.html、page_message.html、page_about.html。</template>
          <template v-if="tab === 'links'">待审核友链出现在“待审核”，通过后才会展示在 /links。</template>
          <template v-if="tab === 'categories'">分类支持父子层级，文章分类可用英文逗号填写多个。</template>
        </p>
      </div>
    </section>

    <div v-if="loading" class="adm-loading">正在读取扩展内容…</div>

    <section v-else-if="tab === 'moments'" class="adm-card adm-table-card">
      <div class="ext-list">
        <article v-for="item in moments.records" :key="item.id" class="ext-row">
          <div class="ext-row-main">
            <div class="ext-row-title">
              <strong>{{ item.content }}</strong>
              <span v-if="item.pinned" class="ext-badge">置顶</span>
              <span v-if="!item.visible" class="ext-badge muted">隐藏</span>
            </div>
            <p class="meta">{{ item.authorName || '站长' }} · {{ formatDateTime(item.createdAt) }} · {{ item.media?.length || 0 }} 个媒体 · {{ item.likeCount }} 赞</p>
          </div>
          <div class="adm-row-actions">
            <button class="adm-icon-btn" type="button" @click="openEdit('moments', item)">编辑</button>
            <button class="adm-icon-btn danger" type="button" @click="remove('moments', item)">删除</button>
          </div>
        </article>
        <div v-if="!moments.records.length" class="adm-empty">还没有瞬间。发布第一条文字或图片动态。</div>
      </div>
    </section>

    <section v-else-if="tab === 'photos'" class="adm-card adm-table-card">
      <div class="ext-photo-grid">
        <article v-for="item in photos.records" :key="item.id" class="ext-photo-card">
          <img :src="item.cover || item.url" :alt="item.title" loading="lazy" />
          <div class="ext-photo-copy">
            <strong>{{ item.title }}</strong>
            <p class="meta">{{ item.groupName || '未分组' }} · 排序 {{ item.sort }}</p>
          </div>
          <div class="adm-row-actions">
            <button class="adm-icon-btn" type="button" @click="openEdit('photos', item)">编辑</button>
            <button class="adm-icon-btn danger" type="button" @click="remove('photos', item)">删除</button>
          </div>
        </article>
      </div>
      <div v-if="!photos.records.length" class="adm-empty">还没有照片。添加图片地址后会出现在 /photos 和首页照片模块。</div>
    </section>

    <section v-else-if="tab === 'links'" class="adm-card adm-table-card">
      <div class="ext-list">
        <article v-for="item in links" :key="item.id" class="ext-row">
          <img v-if="item.logo" class="ext-link-logo" :src="item.logo" alt="" />
          <div class="ext-row-main">
            <div class="ext-row-title">
              <strong>{{ item.name }}</strong>
              <span class="ext-badge" :class="{ muted: item.status !== 'APPROVED' }">{{ linkStatusLabel(item.status) }}</span>
            </div>
            <p class="meta">{{ item.url }} · {{ item.groupName || '未分组' }}</p>
            <p v-if="item.description" class="meta">{{ item.description }}</p>
          </div>
          <div class="adm-row-actions">
            <button v-if="item.status === 'PENDING'" class="adm-icon-btn" type="button" @click="setLinkStatus(item, 'APPROVED')">通过</button>
            <button v-if="item.status === 'PENDING'" class="adm-icon-btn danger" type="button" @click="setLinkStatus(item, 'REJECTED')">拒绝</button>
            <button class="adm-icon-btn" type="button" @click="openEdit('links', item)">编辑</button>
            <button class="adm-icon-btn danger" type="button" @click="remove('links', item)">删除</button>
          </div>
        </article>
        <div v-if="!links.length" class="adm-empty">还没有友链。可以通过新增添加，或在 /links/apply 接收申请。</div>
      </div>
    </section>

    <section v-else-if="tab === 'pages'" class="adm-card adm-table-card">
      <div class="ext-list">
        <article v-for="item in pages.records" :key="item.id" class="ext-row">
          <div class="ext-row-main">
            <div class="ext-row-title">
              <strong>{{ item.title }}</strong>
              <span class="ext-badge" :class="{ muted: item.status !== 'PUBLISHED' }">{{ pageStatusLabel(item.status) }}</span>
            </div>
            <p class="meta">/pages/{{ item.slug }} · {{ item.template }} · {{ item.allowComment ? '可留言' : '关闭留言' }}</p>
          </div>
          <div class="adm-row-actions">
            <button class="adm-icon-btn" type="button" @click="openEdit('pages', item)">编辑</button>
            <button class="adm-icon-btn danger" type="button" @click="remove('pages', item)">删除</button>
          </div>
        </article>
        <div v-if="!pages.records.length" class="adm-empty">还没有独立页。可新建 page_home / page_message 页面并绑定主题模板。</div>
      </div>
    </section>

    <section v-else-if="tab === 'categories'" class="adm-card adm-table-card">
      <div class="adm-table-wrap">
        <table class="adm-table">
          <thead><tr><th>分类</th><th>slug</th><th>层级</th><th>排序</th><th class="right">操作</th></tr></thead>
          <tbody>
            <tr v-for="item in categoryRows" :key="item.id">
              <td><span :style="{ paddingLeft: `${item.depth * 18}px` }">{{ item.depth ? '↳ ' : '' }}{{ item.name }}</span></td>
              <td>{{ item.slug }}</td>
              <td>{{ item.depth ? `子分类 · ${item.depth} 级` : '根分类' }}</td>
              <td>{{ item.sort }}</td>
              <td class="right">
                <button class="adm-icon-btn" type="button" @click="openEdit('categories', item)">编辑</button>
                <button class="adm-icon-btn danger" type="button" @click="remove('categories', item)">删除</button>
              </td>
            </tr>
          </tbody>
        </table>
        <div v-if="!categoryRows.length" class="adm-empty">还没有分类。创建后主题的分类树和面包屑会使用它。</div>
      </div>
    </section>

    <section v-else class="adm-card adm-table-card">
      <div class="ext-list">
        <article v-for="item in messages.records" :key="item.id" class="ext-row">
          <div class="ext-row-main">
            <div class="ext-row-title">
              <strong>{{ item.authorName || '访客' }}</strong>
              <span v-if="item.pinned" class="ext-badge">置顶</span>
            </div>
            <p>{{ item.content }}</p>
            <p class="meta">{{ formatDateTime(item.createdAt) }}</p>
          </div>
          <div class="adm-row-actions">
            <button class="adm-icon-btn" type="button" @click="setMessageStatus(item, 'HIDDEN')">隐藏</button>
            <button class="adm-icon-btn" type="button" @click="setMessageStatus(item, 'VISIBLE')">公开</button>
            <button class="adm-icon-btn danger" type="button" @click="remove('messages', item)">删除</button>
          </div>
        </article>
        <div v-if="!messages.records.length" class="adm-empty">还没有留言。留言板页面提交的内容会出现在这里。</div>
      </div>
    </section>

    <div v-if="editorOpen" class="adm-modal-wrap" @click.self="editorOpen = false">
      <div class="adm-modal ext-modal">
        <div class="adm-modal-head">
          <div>
            <span class="adm-card-kicker">{{ editorType.toUpperCase() }}</span>
            <h2>{{ editingId ? '编辑' : '新增' }}{{ activeTab.label }}</h2>
            <p class="meta">保存后会立即同步到主题页面。</p>
          </div>
          <button class="adm-drawer-close" type="button" aria-label="关闭" @click="editorOpen = false">×</button>
        </div>

        <div v-if="editorType === 'moments'" class="adm-form-grid">
          <label class="adm-field full"><span>正文</span><textarea v-model="form.content" rows="5" placeholder="记录此刻…"></textarea></label>
          <label class="adm-field full"><span>媒体 JSON</span><textarea v-model="form.mediaJson" rows="5" placeholder='[{"type":"PHOTO","url":"https://...","cover":""}]'></textarea></label>
          <label class="adm-field"><span>标签（逗号分隔）</span><input v-model="form.tags" placeholder="日常, 摄影" /></label>
          <label class="adm-field"><span>作者</span><input v-model="form.authorName" /></label>
          <label class="adm-switch-label"><input v-model="form.visible" type="checkbox" /><i class="adm-switch"></i><span>公开显示</span></label>
          <label class="adm-switch-label"><input v-model="form.pinned" type="checkbox" /><i class="adm-switch"></i><span>置顶</span></label>
        </div>

        <div v-else-if="editorType === 'photos'" class="adm-form-grid">
          <label class="adm-field"><span>标题</span><input v-model="form.title" /></label>
          <label class="adm-field"><span>分组</span><input v-model="form.groupName" placeholder="旅行 / 生活" /></label>
          <label class="adm-field full"><span>原图地址</span><input v-model="form.url" placeholder="https://..." /></label>
          <label class="adm-field full"><span>封面地址</span><input v-model="form.cover" placeholder="留空使用原图" /></label>
          <label class="adm-field full"><span>描述</span><input v-model="form.description" /></label>
          <label class="adm-field"><span>排序</span><input v-model="form.sort" type="number" /></label>
        </div>

        <div v-else-if="editorType === 'links'" class="adm-form-grid">
          <label class="adm-field"><span>名称</span><input v-model="form.name" /></label>
          <label class="adm-field"><span>地址</span><input v-model="form.url" placeholder="https://..." /></label>
          <label class="adm-field"><span>Logo</span><input v-model="form.logo" /></label>
          <label class="adm-field"><span>分组</span><input v-model="form.groupName" /></label>
          <label class="adm-field full"><span>描述</span><input v-model="form.description" /></label>
          <label class="adm-field"><span>邮箱</span><input v-model="form.email" /></label>
          <label class="adm-field"><span>回链</span><input v-model="form.backlink" /></label>
          <label class="adm-field full"><span>Feed</span><input v-model="form.feedUrls" /></label>
          <label class="adm-field"><span>状态</span>
            <select v-model="form.status"><option value="APPROVED">已展示</option><option value="PENDING">待审核</option><option value="REJECTED">已拒绝</option></select>
          </label>
          <label class="adm-field"><span>排序</span><input v-model="form.sort" type="number" /></label>
        </div>

        <div v-else-if="editorType === 'pages'" class="adm-form-grid">
          <label class="adm-field"><span>标题</span><input v-model="form.title" /></label>
          <label class="adm-field"><span>slug</span><input v-model="form.slug" placeholder="home" /></label>
          <label class="adm-field"><span>模板</span>
            <select v-model="form.template">
              <option value="page.html">通用 page.html</option>
              <option value="page_home.html">个人主页 page_home.html</option>
              <option value="page_message.html">留言板 page_message.html</option>
              <option value="page_about.html">关于页 page_about.html</option>
            </select>
          </label>
          <label class="adm-field"><span>状态</span>
            <select v-model="form.status"><option value="PUBLISHED">已发布</option><option value="DRAFT">草稿</option></select>
          </label>
          <label class="adm-field full"><span>摘要</span><input v-model="form.summary" /></label>
          <label class="adm-field full"><span>正文（Markdown）</span><textarea v-model="form.content" rows="8"></textarea></label>
          <label class="adm-field full"><span>封面</span><input v-model="form.cover" /></label>
          <label class="adm-switch-label"><input v-model="form.allowComment" type="checkbox" /><i class="adm-switch"></i><span>允许留言</span></label>
        </div>

        <div v-else class="adm-form-grid">
          <label class="adm-field"><span>分类名称</span><input v-model="form.name" /></label>
          <label class="adm-field"><span>slug</span><input v-model="form.slug" placeholder="留空自动生成" /></label>
          <label class="adm-field"><span>父分类</span>
            <select v-model="form.parentId">
              <option :value="null">根分类</option>
              <option v-for="item in categoryRows" :key="item.id" :value="item.id" :disabled="item.id === editingId">
                {{ '— '.repeat(item.depth) }}{{ item.name }}
              </option>
            </select>
          </label>
          <label class="adm-field"><span>排序</span><input v-model="form.sort" type="number" /></label>
        </div>

        <div class="adm-modal-actions">
          <button class="adm-btn" type="button" @click="editorOpen = false">取消</button>
          <button class="adm-btn adm-btn-primary" type="button" :disabled="saving" @click="save">{{ saving ? '保存中…' : '保存' }}</button>
        </div>
      </div>
    </div>
  </div>
</template>

<style scoped>
.ext-tabs { display: flex; gap: 8px; flex-wrap: wrap; margin: 18px 0; }
.ext-tab { display: inline-flex; align-items: center; gap: 8px; border: 1px solid var(--adm-border, #e5e7eb); background: var(--adm-card, #fff); color: inherit; padding: 9px 14px; border-radius: 999px; cursor: pointer; font: inherit; }
.ext-tab.active { background: #2563eb; border-color: #2563eb; color: #fff; }
.ext-tab b { min-width: 20px; padding: 1px 6px; border-radius: 999px; background: rgba(100, 116, 139, .14); font-size: 12px; }
.ext-tab.active b { background: rgba(255,255,255,.2); }
.ext-list { display: flex; flex-direction: column; gap: 10px; padding: 6px; }
.ext-row { display: flex; align-items: flex-start; gap: 12px; padding: 14px; border: 1px solid var(--adm-border, #e5e7eb); border-radius: 12px; }
.ext-row-main { flex: 1; min-width: 0; }
.ext-row-title { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; }
.ext-row-title strong { font-size: 15px; white-space: pre-wrap; overflow-wrap: anywhere; }
.ext-row p { margin: 6px 0 0; white-space: pre-wrap; overflow-wrap: anywhere; }
.ext-badge { font-size: 12px; padding: 2px 8px; border-radius: 999px; background: #e8f5ee; color: #16794f; }
.ext-badge.muted { background: #f1f5f9; color: #64748b; }
.ext-link-logo { width: 42px; height: 42px; border-radius: 10px; object-fit: cover; background: #f8fafc; }
.ext-photo-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(190px, 1fr)); gap: 12px; padding: 6px; }
.ext-photo-card { border: 1px solid var(--adm-border, #e5e7eb); border-radius: 12px; overflow: hidden; }
.ext-photo-card img { width: 100%; height: 130px; object-fit: cover; display: block; background: #f8fafc; }
.ext-photo-copy { padding: 10px 12px 0; }
.ext-photo-copy strong { display: block; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
.ext-photo-card .adm-row-actions { padding: 8px 12px 12px; }
.ext-modal { max-width: 760px; }
@media (max-width: 640px) {
  .ext-row { flex-wrap: wrap; }
  .ext-row .adm-row-actions { width: 100%; }
}
</style>
