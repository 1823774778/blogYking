<script setup>
import { computed, onMounted, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import http from '../api'
import { applyPreviewAccent, state, toast } from '../state'
import { formatCount, formatDate, plainExcerpt, splitTags } from '../utils'
import Pagination from '../components/Pagination.vue'
import MarkdownBody from '../components/MarkdownBody.vue'
import { coverForPost } from '../covers'

const route = useRoute()
const router = useRouter()

const posts = ref([])
const journalPosts = ref([])
const total = ref(0)
const page = ref(1)
const size = 9
const keyword = ref(route.query.keyword ? String(route.query.keyword) : '')
const activeTag = ref(route.query.tag ? String(route.query.tag) : '')
const sort = ref('latest')
const loading = ref(false)

const tags = ref([])
const hot = ref([])
const stats = ref(null)
const paletteOpen = ref(false)

const accentChoices = [
  { key: 'mochi', label: '晴空蓝', color: '#2563eb' },
  { key: 'purple', label: '鸢尾紫', color: '#7c3aed' },
  { key: 'forest', label: '青竹绿', color: '#16a34a' },
  { key: 'rose', label: '石榴红', color: '#dc2626' },
  { key: 'wheat', label: '琥珀金', color: '#c28303' },
  { key: 'sunset', label: '落日橙', color: '#ea580c' },
  { key: 'sakura', label: '蔷薇粉', color: '#db2777' }
]
const activeAccent = ref(readAccent())
const themeSettings = computed(() => state.site.theme?.settings || {})

const welcome = computed(() => themeSettings.value.welcome || '嗨！👋')
const englishName = computed(() => themeSettings.value.english_name || '')
const chineseName = computed(() => themeSettings.value.chinese_name || state.site.siteName || '墨记')
const intro = computed(() => themeSettings.value.description || state.site.siteDesc || '记录代码、生活与漫长的思考。')
const isFiltered = computed(() => Boolean(activeTag.value || keyword.value.trim()))
const filterActive = computed(() => page.value === 1 && !isFiltered.value)
const pageTitle = computed(() => {
  if (keyword.value.trim()) return `搜索「${keyword.value.trim()}」`
  if (activeTag.value) return `#${activeTag.value}`
  if (page.value > 1) return '文章存档'
  return '继续翻阅'
})
const pageKicker = computed(() => {
  if (keyword.value.trim()) return `SEARCH / ${keyword.value.trim()}`
  if (activeTag.value) return `TAG / ${activeTag.value}`
  return `ARCHIVE / PAGE ${String(page.value).padStart(2, '0')}`
})
const pageSubtitle = computed(() => {
  if (keyword.value.trim()) return '在已发布文字中检索标题、摘要或标签。'
  if (activeTag.value) return `正在浏览「${activeTag.value}」下的全部文章。`
  return '按时间、热度或标签继续翻阅。'
})
const announcementVisible = computed(() =>
  String(state.site.announcementEnabled).toLowerCase() === 'true' && String(state.site.announcement || '').trim()
)
const showStatistics = computed(() => themeSettings.value.show_statistics !== false)
const showRecentWriting = computed(() => themeSettings.value.show_recent_writing !== false)
const showRecentMoments = computed(() => themeSettings.value.show_recent_moments !== false)
const showCardCover = computed(() => themeSettings.value.show_card_cover !== false)
const techTags = computed(() => String(state.site.siteKeywords || '')
  .split(/[,，]/)
  .map((item) => item.trim())
  .filter(Boolean)
  .slice(0, 6))

const recentPosts = computed(() => posts.value.slice(0, 4))
const recentIds = computed(() => new Set(recentPosts.value.map((post) => post.id)))
const archivePosts = computed(() => {
  if (!filterActive.value) return posts.value.filter((post) => !recentIds.value.has(post.id))
  return posts.value
})
const journalMonths = computed(() => {
  const now = new Date()
  const months = []
  for (let index = 11; index >= 0; index -= 1) {
    const date = new Date(now.getFullYear(), now.getMonth() - index, 1)
    const count = journalPosts.value.filter((post) => {
      if (!post.createdAt) return false
      const created = new Date(post.createdAt)
      return created.getFullYear() === date.getFullYear() && created.getMonth() === date.getMonth()
    }).length
    months.push({
      key: `${date.getFullYear()}-${date.getMonth() + 1}`,
      label: `${date.getMonth() + 1}月`,
      count,
      level: count === 0 ? 0 : Math.min(6, Math.max(2, Math.ceil(count * 1.6)))
    })
  }
  return months
})
const recentWritingCount = computed(() => journalMonths.value.reduce((sum, month) => sum + month.count, 0))
const writingDays = computed(() => {
  const set = new Set()
  const now = new Date()
  const floor = new Date(now.getFullYear(), now.getMonth() - 11, 1)
  journalPosts.value.forEach((post) => {
    if (!post.createdAt) return
    const date = new Date(post.createdAt)
    if (date >= floor) set.add(`${date.getFullYear()}-${date.getMonth()}-${date.getDate()}`)
  })
  return set.size
})

function readAccent() {
  try {
    return localStorage.getItem('mochi.accent-preset') || 'mochi'
  } catch {
    return 'mochi'
  }
}

function chooseAccent(choice) {
  activeAccent.value = choice
  applyPreviewAccent(choice)
  paletteOpen.value = false
  toast(`已换成${accentChoices.find((item) => item.key === choice)?.label || '新配色'}`)
}

async function load() {
  loading.value = true
  try {
    const res = await http.get('/posts', {
      params: {
        keyword: keyword.value.trim() || undefined,
        tag: activeTag.value || undefined,
        sort: sort.value,
        page: page.value,
        size
      }
    })
    posts.value = res.data.records
    total.value = res.data.total
  } catch (e) {
    toast(e.message, 'error')
  } finally {
    loading.value = false
  }
}

async function loadSide() {
  try {
    const [tagsRes, hotRes, statsRes, journalRes] = await Promise.all([
      http.get('/posts/tags'),
      http.get('/posts/hot', { params: { limit: 5 } }),
      http.get('/posts/stats'),
      http.get('/posts', { params: { sort: 'latest', page: 1, size: 100 } })
    ])
    tags.value = tagsRes.data
    hot.value = hotRes.data
    stats.value = statsRes.data
    journalPosts.value = journalRes.data.records || []
  } catch (e) {
    /* 索引区加载失败不影响主列表 */
  }
}

function search() {
  page.value = 1
  const query = {}
  if (activeTag.value) query.tag = activeTag.value
  if (keyword.value.trim()) query.keyword = keyword.value.trim()
  router.replace({ path: '/', query })
  load()
}

function pickTag(tag) {
  activeTag.value = activeTag.value === tag ? '' : tag
  page.value = 1
  if (activeTag.value) {
    router.replace({ path: '/', query: { tag: activeTag.value } })
  } else {
    router.replace({ path: '/' })
  }
  load()
}

function clearFilters() {
  keyword.value = ''
  activeTag.value = ''
  page.value = 1
  router.replace({ path: '/' })
  load()
}

function setSort(value) {
  if (sort.value === value) return
  sort.value = value
  page.value = 1
  load()
}

function changePage(p) {
  page.value = p
  load()
  window.scrollTo({ top: 0, behavior: 'smooth' })
}

function scrollToStories() {
  document.getElementById('mh-stream')?.scrollIntoView({ behavior: 'smooth', block: 'start' })
}

function shortDate(value) {
  return formatDate(value).replaceAll('.', '-')
}

function tagsOf(post) {
  return splitTags(post.tags)
}

watch(
  () => route.query.keyword,
  (value) => {
    const next = value ? String(value) : ''
    if (next !== keyword.value) {
      keyword.value = next
      page.value = 1
      load()
    }
  }
)

watch(
  () => route.query.tag,
  (value) => {
    const next = value ? String(value) : ''
    if (next !== activeTag.value) {
      activeTag.value = next
      page.value = 1
      load()
    }
  }
)

onMounted(() => {
  load()
  loadSide()
})
</script>

<template>
  <div class="mh-home">
    <section v-if="filterActive" class="mh-hero mh-grid-bg">
      <div class="mh-container">
        <div class="mh-hero-grid">
          <div class="mh-identity">
            <p class="mh-welcome">{{ welcome }}</p>
            <h1 class="mh-headline">
              我是
              <strong v-if="englishName">{{ englishName }}</strong>
              <span v-if="englishName" class="mh-name-frame">{{ chineseName }}</span>
              <strong v-else>{{ chineseName }}</strong>
            </h1>
            <p class="mh-intro">{{ intro }}</p>

            <div class="mh-actions">
              <button class="mh-btn mh-btn-primary" type="button" @click="scrollToStories">
                阅读博客
                <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" aria-hidden="true">
                  <path d="M5 12h14M13 6l6 6-6 6" />
                </svg>
              </button>
              <router-link class="mh-btn mh-btn-soft" to="/about">
                <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" aria-hidden="true">
                  <circle cx="12" cy="12" r="9" /><path d="M12 11v6M12 7.5v.5" />
                </svg>
                关于我
              </router-link>
            </div>

            <div class="mh-palette-wrap">
              <button class="mh-palette-btn" type="button" :aria-expanded="paletteOpen" @click="paletteOpen = !paletteOpen">
                <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" aria-hidden="true">
                  <path d="m12 3 1.7 5.3L19 10l-5.3 1.7L12 17l-1.7-5.3L5 10l5.3-1.7Z" />
                  <path d="m19 16 .8 2.2L22 19l-2.2.8L19 22l-.8-2.2L16 19l2.2-.8Z" />
                </svg>
                想换个颜色吗？
              </button>
              <div v-if="paletteOpen" class="mh-palette-popover">
                <span>换一个站点强调色</span>
                <button
                  v-for="choice in accentChoices"
                  :key="choice.key"
                  type="button"
                  class="mh-swatch"
                  :class="{ on: activeAccent === choice.key }"
                  :title="choice.label"
                  :style="{ '--swatch': choice.color }"
                  @click="chooseAccent(choice.key)"
                >
                  <i></i>
                </button>
              </div>
            </div>

            <div v-if="techTags.length" class="mh-kit">
              <span>目前喜欢的技术栈 / 工具</span>
              <div>
                <span v-for="tech in techTags" :key="tech">{{ tech }}</span>
              </div>
            </div>
          </div>

          <aside v-if="showStatistics" class="mh-journal" aria-labelledby="mh-journal-title">
            <div class="mh-journal-tape" aria-hidden="true"></div>
            <div class="mh-journal-head">
              <div>
                <span>WRITING JOURNAL</span>
                <h2 id="mh-journal-title">过去一年写作</h2>
              </div>
              <span class="mh-journal-arrow" aria-hidden="true">↗</span>
            </div>
            <p class="mh-journal-meta">近 12 个月共 {{ recentWritingCount }} 篇文章</p>
            <div class="mh-month-grid">
              <div v-for="month in journalMonths" :key="month.key" class="mh-month">
                <span>{{ month.label }}</span>
                <div class="mh-month-dots">
                  <i v-for="dot in 6" :key="dot" :class="{ on: dot <= month.level }"></i>
                </div>
              </div>
            </div>
            <div class="mh-journal-legend">
              <span>按发文数量</span>
              <div><i></i><i></i><i></i><i></i></div>
            </div>
            <dl class="mh-journal-stats">
              <div><dt>公开文章</dt><dd>{{ stats ? formatCount(stats.posts) : '—' }}</dd></div>
              <div><dt>累计阅读</dt><dd>{{ stats ? formatCount(stats.totalViews) : '—' }}</dd></div>
              <div><dt>近一年发文</dt><dd>{{ writingDays }} 天</dd></div>
            </dl>
            <p class="mh-journal-foot">持续记录，保持好奇。</p>
          </aside>
        </div>
      </div>
    </section>

    <section v-else class="mh-pagehead mh-grid-bg">
      <div class="mh-container">
        <div class="mh-pagehead-top">
          <span>{{ pageKicker }}</span>
          <span>{{ state.site.siteName }} / {{ new Date().getFullYear() }}</span>
        </div>
        <div class="mh-pagehead-body">
          <div>
            <span class="mh-eyebrow">THE ARCHIVE</span>
            <h1>{{ pageTitle }}</h1>
          </div>
          <p>{{ pageSubtitle }}</p>
        </div>
        <div v-if="isFiltered" class="mh-filter-note">
          <span>{{ total }} 篇文章</span>
          <button type="button" @click="clearFilters">清除筛选</button>
        </div>
      </div>
    </section>

    <section v-if="announcementVisible" class="mh-container mh-notice">
      <div class="mh-notice-mark">公告</div>
      <div class="mh-notice-copy">
        <strong>{{ state.site.announcementTitle || '站点公告' }}</strong>
        <MarkdownBody :content="state.site.announcement" />
      </div>
      <a v-if="state.site.announcementLink" class="mh-notice-link" :href="state.site.announcementLink">查看详情 →</a>
    </section>

    <section v-if="filterActive && showRecentWriting && recentPosts.length" id="mh-recent" class="mh-container mh-recent-section">
      <div class="mh-section-head">
        <div>
          <span>RECENT WRITING</span>
          <h2>近期写作</h2>
        </div>
        <button class="mh-text-link" type="button" @click="scrollToStories">全部文章 →</button>
      </div>
      <div class="mh-recent-grid" :class="{ 'mh-recent-single': !showRecentMoments || !hot.length }">
        <div class="mh-recent-list">
          <router-link v-for="(post, index) in recentPosts" :key="post.id" class="mh-recent-item" :to="`/post/${post.id}`">
            <span class="mh-recent-no">{{ String(index + 1).padStart(2, '0') }}</span>
            <div class="mh-recent-copy">
              <div class="mh-recent-meta">
                <span>{{ tagsOf(post)[0] || post.category || '随笔' }}</span>
                <time>{{ shortDate(post.createdAt) }}</time>
              </div>
              <h3>{{ post.title }}</h3>
              <p v-if="post.summary">{{ plainExcerpt(post.summary, 96) }}</p>
            </div>
            <span class="mh-arrow" aria-hidden="true">↗</span>
          </router-link>
        </div>

        <aside v-if="showRecentMoments && hot.length" class="mh-moments">
          <div class="mh-section-head mh-moments-head">
            <div>
              <span>MOST READ</span>
              <h2>最近热门</h2>
            </div>
          </div>
          <div class="mh-moment-list">
            <router-link v-for="item in hot.slice(0, 4)" :key="item.id" class="mh-moment" :to="`/post/${item.id}`">
              <div class="mh-moment-date">{{ shortDate(item.createdAt) }}</div>
              <p>{{ plainExcerpt(item.summary || item.title, 72) }}</p>
              <span class="mh-arrow" aria-hidden="true">↗</span>
            </router-link>
          </div>
        </aside>
      </div>
    </section>

    <section id="mh-stream" class="mh-container mh-stream">
      <div class="mh-section-head mh-stream-head">
        <div>
          <span>{{ filterActive ? 'CONTINUE READING' : pageKicker }}</span>
          <h2>{{ filterActive ? '继续翻阅' : pageTitle }}</h2>
        </div>
        <span class="mh-total">{{ total }} 篇</span>
      </div>

      <div class="mh-toolbar">
        <div class="mh-sort">
          <button type="button" :class="{ on: sort === 'latest' }" @click="setSort('latest')">最新</button>
          <button type="button" :class="{ on: sort === 'hot' }" @click="setSort('hot')">热门</button>
        </div>
        <div class="mh-toolbar-tags">
          <button
            v-for="tag in tags.slice(0, 6)"
            :key="tag.name"
            type="button"
            :class="{ on: activeTag === tag.name }"
            @click="pickTag(tag.name)"
          >#{{ tag.name }}</button>
        </div>
        <div class="mh-search">
          <input v-model="keyword" type="search" placeholder="搜索文章…" @keyup.enter="search" />
          <button type="button" aria-label="搜索" @click="search">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" aria-hidden="true">
              <circle cx="10.8" cy="10.8" r="6.8" /><path d="m16 16 4 4" />
            </svg>
          </button>
        </div>
      </div>

      <div v-if="loading" class="mh-loading">
        <span class="mh-spinner"></span>
        正在加载文章…
      </div>

      <div v-else-if="!posts.length" class="mh-empty">
        <span>00 / EMPTY</span>
        <h2>这里还没有文章</h2>
        <p>换一个关键词，或者从标签里重新找起。</p>
        <button class="mh-text-link" type="button" @click="clearFilters">回到首页 →</button>
      </div>

      <div v-else-if="archivePosts.length" class="mh-post-list">
        <router-link
          v-for="(post, index) in archivePosts"
          :key="post.id"
          class="mh-post-card"
          :to="`/post/${post.id}`"
        >
          <div v-if="showCardCover && post.cover" class="mh-post-card-cover">
            <img :src="coverForPost(post)" :alt="post.title" loading="lazy" />
          </div>
          <div class="mh-post-card-main">
            <div class="mh-post-card-meta">
              <span>{{ String(index + 1).padStart(2, '0') }}</span>
              <span>{{ tagsOf(post)[0] || post.category || '随笔' }}</span>
              <time>{{ shortDate(post.createdAt) }}</time>
            </div>
            <h3>{{ post.title }}</h3>
            <p v-if="post.summary">{{ plainExcerpt(post.summary, 150) }}</p>
            <div class="mh-post-card-foot">
              <span>{{ formatCount(post.views) }} 次阅读</span>
              <span v-if="post.comments">{{ formatCount(post.comments) }} 条评论</span>
              <span class="mh-arrow">阅读全文 ↗</span>
            </div>
          </div>
        </router-link>
      </div>

      <div v-else-if="filterActive" class="mh-empty mh-empty-soft">
        <span>已显示全部近期文章</span>
        <button class="mh-text-link" type="button" @click="clearFilters">回到全部文章 →</button>
      </div>

      <div v-if="total > size" class="mh-pagination">
        <Pagination :total="total" :page="page" :size="size" @change="changePage" />
      </div>
    </section>

    <section class="mh-container mh-index">
      <div class="mh-index-card">
        <span class="mh-eyebrow">ABOUT THIS SITE</span>
        <h2>{{ state.site.siteName }}</h2>
        <p>{{ plainExcerpt(state.site.about || state.site.siteDesc || '', 220) }}</p>
        <router-link class="mh-text-link" to="/about">阅读关于本站 →</router-link>
      </div>
      <div class="mh-index-card">
        <span class="mh-eyebrow">TAGS / TOPICS</span>
        <div class="mh-tag-cloud">
          <button v-for="tag in tags.slice(0, 12)" :key="tag.name" type="button" @click="pickTag(tag.name)">
            #{{ tag.name }} <em>{{ tag.count }}</em>
          </button>
        </div>
      </div>
      <div v-if="showStatistics" class="mh-index-card mh-index-numbers">
        <span class="mh-eyebrow">BY THE NUMBERS</span>
        <dl>
          <div><dt>文章</dt><dd>{{ stats ? formatCount(stats.posts) : '—' }}</dd></div>
          <div><dt>阅读</dt><dd>{{ stats ? formatCount(stats.totalViews) : '—' }}</dd></div>
          <div><dt>评论</dt><dd>{{ stats ? formatCount(stats.comments) : '—' }}</dd></div>
        </dl>
      </div>
    </section>
  </div>
</template>
