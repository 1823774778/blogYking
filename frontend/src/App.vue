<script setup>
import { computed, onMounted, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import NavBar from './components/NavBar.vue'
import SiteMusic from './components/SiteMusic.vue'
import http from './api'
import { state, applyTheme, applySiteTheme, isAdmin } from './state'

const route = useRoute()
const router = useRouter()
const year = new Date().getFullYear()

const isAdminArea = computed(() => route.path.startsWith('/admin'))
const maintenanceMode = computed(() =>
  state.site.maintenanceEnabled === 'true'
  && !isAdminArea.value
  && !['/login', '/register', '/setup'].includes(route.path)
)
const readOnlyMode = computed(() => state.site.readOnlyMode === 'true' && !isAdminArea.value)
const showPublicChrome = computed(() =>
  !isAdminArea.value
  && !state.setupRequired
  && !maintenanceMode.value
)
const showFooter = computed(() => showPublicChrome.value)
const themeSettings = computed(() => state.site.theme?.settings || {})
const footerDescription = computed(() => themeSettings.value.footer_description || state.site.footer || '用文字抵抗遗忘')
const showThemeSocial = computed(() => themeSettings.value.show_social !== false)
const footerIcp = computed(() => themeSettings.value.icp_number || state.site.icp)
const footerPolice = computed(() => themeSettings.value.police_number || state.site.policeRecord)
const footerPoliceUrl = computed(() => themeSettings.value.police_url || 'https://beian.mps.gov.cn/')
const footerLicense = computed(() => themeSettings.value.license_name)
const footerLicenseUrl = computed(() => themeSettings.value.license_url)
const footerStartYear = computed(() => Number(themeSettings.value.start_year) || year)

function syncDocumentTitle() {
  const name = state.site?.siteName || '墨记'
  document.title = route.meta?.title ? `${route.meta.title} · ${name}` : name
}

watch(() => state.site.siteName, syncDocumentTitle)

function syncCustomHead(html) {
  document.getElementById('site-custom-head')?.remove()
  if (!html || !html.trim()) return
  const wrap = document.createElement('div')
  wrap.id = 'site-custom-head'
  wrap.innerHTML = html
  document.head.appendChild(wrap)
}

watch(() => state.site.customHead, (html) => syncCustomHead(html), { immediate: true })

onMounted(async () => {
  applyTheme(state.theme)
  applySiteTheme(state.site.theme)

  // 首次启动：还没有管理员时，所有页面都先引导到初始化向导
  try {
    const res = await http.get('/setup/status')
    state.setupRequired = Boolean(res.data.required)
    if (state.setupRequired && route.path !== '/setup') {
      router.replace('/setup')
    }
  } catch (e) {
    /* 状态获取失败不阻塞页面 */
  }

  try {
    const res = await http.get('/meta/site')
    state.site = { ...state.site, ...res.data }
    applySiteTheme(state.site.theme)
    if (!state.setupRequired) {
      syncDocumentTitle()
    }
  } catch (e) {
    /* 站点信息加载失败不阻塞页面 */
  }
  if (state.token || !state.user) {
    try {
      const res = await http.get('/auth/me')
      state.user = res.data
      localStorage.setItem('blog_user', JSON.stringify(res.data))
    } catch (e) {
      /* token / Cookie 失效由拦截器处理 */
    }
  }
})
</script>

<template>
  <div class="app" :class="{ 'is-admin': isAdminArea, 'public-ui': showPublicChrome }">
    <div v-if="maintenanceMode" class="site-mode-page">
      <span class="hero-eyebrow">Maintenance</span>
      <h1>站点维护中</h1>
      <p>{{ state.site.maintenanceMessage || '站点正在维护升级，预计很快恢复。请稍后刷新页面。' }}</p>
      <router-link v-if="isAdmin()" class="btn" to="/admin">进入后台</router-link>
      <router-link v-else class="btn" to="/login">管理员登录</router-link>
    </div>
    <div v-if="readOnlyMode" class="site-readonly-banner">
      <strong>只读模式</strong>
      <span>{{ state.site.readOnlyMessage || '站点当前为只读模式，浏览不受影响，暂时不能发布内容或评论。' }}</span>
    </div>
    <NavBar v-if="showPublicChrome" />
    <router-view v-if="isAdminArea" />
    <main v-else class="shell main" :class="{ 'setup-main': state.setupRequired }">
      <router-view />
    </main>

    <footer v-if="showFooter" class="footer ed-footer">
      <div class="shell ed-footer-inner">
        <div class="ed-footer-brand">
          <div class="ed-footer-kicker">MOCHI JOURNAL · EST. {{ footerStartYear }}</div>
          <div class="ed-footer-word">{{ state.site.siteName }}</div>
          <p>{{ footerDescription }}</p>
        </div>
        <div class="ed-footer-column">
          <span class="ed-footer-label">浏览 / READ</span>
          <router-link to="/">首页</router-link>
          <router-link to="/about">关于本站</router-link>
          <router-link to="/notifications">通知中心</router-link>
        </div>
        <div class="ed-footer-column">
          <span class="ed-footer-label">连接 / FOLLOW</span>
          <a v-if="showThemeSocial && state.site.github" :href="state.site.github" target="_blank" rel="noopener">GitHub</a>
          <a v-if="showThemeSocial && state.site.email" :href="'mailto:' + state.site.email">邮箱</a>
          <a v-if="footerLicense" :href="footerLicenseUrl || '#'" target="_blank" rel="noopener">{{ footerLicense }}</a>
          <a v-if="footerIcp" href="https://beian.miit.gov.cn" target="_blank" rel="noopener">{{ footerIcp }}</a>
          <a v-if="footerPolice" :href="footerPoliceUrl" target="_blank" rel="noopener">{{ footerPolice }}</a>
        </div>
      </div>
      <div class="shell ed-footer-bottom">
        <span>© {{ year }} {{ state.site.siteName }}</span>
        <span>ISSUE {{ String(new Date().getMonth() + 1).padStart(2, '0') }} / {{ year }}</span>
        <span>{{ footerDescription }}</span>
      </div>
      <div v-if="state.site.customFooter" class="shell footer-custom" v-html="state.site.customFooter"></div>
    </footer>

    <SiteMusic />

    <div class="toasts">
      <div v-for="t in state.toasts" :key="t.id" class="toast" :class="t.type">{{ t.message }}</div>
    </div>
  </div>
</template>
