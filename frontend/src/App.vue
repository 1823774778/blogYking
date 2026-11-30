<script setup>
import { onMounted } from 'vue'
import http from './api'
import { state, applyTheme, applySiteTheme } from './state'

onMounted(async () => {
  applyTheme(state.theme)
  applySiteTheme(state.site.theme)

  try {
    const res = await http.get('/meta/site')
    state.site = { ...state.site, ...res.data }
    applySiteTheme(state.site.theme)
  } catch {
    // 站点信息读取失败不阻塞后台入口
  }

  if (state.token || state.user) {
    try {
      const res = await http.get('/auth/me')
      state.user = res.data
      localStorage.setItem('blog_user', JSON.stringify(res.data))
    } catch {
      // token / Cookie 失效由 api 拦截器处理
    }
  }
})
</script>

<template>
  <div class="app is-admin">
    <router-view />

    <div class="toasts">
      <div v-for="t in state.toasts" :key="t.id" class="toast" :class="t.type">{{ t.message }}</div>
    </div>
  </div>
</template>
