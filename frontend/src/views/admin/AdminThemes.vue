<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import http from '../../api'
import { toast } from '../../state'
import { formatDateTime } from '../../utils'

const router = useRouter()
const loading = ref(false)
const themes = ref([])
const importOpen = ref(false)
const importFile = ref(null)
const importing = ref(false)
const dragging = ref(false)
const fileInput = ref(null)

const activeThemes = computed(() => themes.value.filter((item) => item.active))
const inactiveThemes = computed(() => themes.value.filter((item) => !item.active))

async function load() {
  loading.value = true
  try {
    const res = await http.get('/admin/themes')
    themes.value = res.data?.themes || []
  } catch (e) {
    toast(e.message, 'error')
  } finally {
    loading.value = false
  }
}

function openTheme(theme) {
  if (!theme.active) return
  router.push(`/admin/themes/${theme.id}`)
}

function openImport() {
  importFile.value = null
  importOpen.value = true
}

function pickFile(event) {
  const file = event.target.files?.[0]
  if (file) setFile(file)
  event.target.value = ''
}

function setFile(file) {
  if (!file) return
  if (!file.name.toLowerCase().endsWith('.zip')) {
    toast('请选择 .zip 主题包', 'error')
    return
  }
  importFile.value = file
}

function onDrop(event) {
  dragging.value = false
  const file = event.dataTransfer?.files?.[0]
  if (file) setFile(file)
}

async function install() {
  if (!importFile.value) {
    toast('先选择一个主题 zip 包', 'error')
    return
  }
  importing.value = true
  try {
    const form = new FormData()
    form.append('file', importFile.value)
    const res = await http.post('/admin/themes/import', form, {
      headers: { 'Content-Type': 'multipart/form-data' }
    })
    const theme = res.data
    toast(theme.active ? `主题「${theme.name}」已更新` : `主题「${theme.name}」已安装`)
    importOpen.value = false
    importFile.value = null
    await load()
    if (theme.active) {
      router.push(`/admin/themes/${theme.id}`)
    }
  } catch (e) {
    toast(e.message, 'error')
  } finally {
    importing.value = false
  }
}

async function activate(theme) {
  if (!theme.renderable) {
    toast('这个 Halo 模板主题还没有运行时适配，暂时只能保留在主题库中', 'error')
    return
  }
  try {
    await http.post(`/admin/themes/${theme.id}/activate`)
    toast(`已启用「${theme.name}」`)
    await load()
  } catch (e) {
    toast(e.message, 'error')
  }
}

async function remove(theme) {
  if (!window.confirm(`确定删除主题「${theme.name}」的安装记录吗？`)) return
  try {
    await http.delete(`/admin/themes/${theme.id}`)
    toast('主题已移除')
    await load()
  } catch (e) {
    toast(e.message, 'error')
  }
}

function sizeLabel(bytes) {
  if (!bytes) return ''
  if (bytes < 1024 * 1024) return `${Math.round(bytes / 1024)} KB`
  return `${(bytes / 1024 / 1024).toFixed(1)} MB`
}

onMounted(load)
</script>

<template>
  <div class="adm-page theme-library">
    <div class="theme-hero">
      <div class="theme-hero-copy">
        <span class="theme-kicker">APPEARANCE / THEMES</span>
        <h1>主题</h1>
        <p>管理站点外观。上传主题 zip 包后会解析主题清单、预览图与设置表单，启用后全站套用；正在使用的主题可进入独立设置页。</p>
      </div>
      <div class="theme-hero-actions">
        <span class="adm-total-pill">{{ themes.length }} 个主题</span>
        <button class="btn" type="button" @click="openImport">
          <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.8" aria-hidden="true">
            <path d="M12 4v11M7 9l5-5 5 5M5 20h14" />
          </svg>
          安装主题
        </button>
      </div>
    </div>

    <section class="theme-section">
      <div class="theme-section-head">
        <div>
          <span class="theme-kicker">IN USE</span>
          <h2>正在使用</h2>
        </div>
        <span class="theme-count">{{ activeThemes.length }}</span>
      </div>

      <div v-if="loading" class="theme-skeleton-grid">
        <div v-for="i in 2" :key="i" class="theme-skeleton"></div>
      </div>
      <div v-else-if="activeThemes.length" class="theme-grid">
        <article
          v-for="theme in activeThemes"
          :key="theme.id"
          class="theme-card is-active"
          tabindex="0"
          role="link"
          @click="openTheme(theme)"
          @keyup.enter="openTheme(theme)"
        >
          <div class="theme-preview">
            <img v-if="theme.previewUrl" :src="theme.previewUrl" :alt="`${theme.name} 主题预览`" />
            <div v-else class="theme-preview-fallback">
              <span>{{ theme.name.slice(0, 1) }}</span>
            </div>
            <span class="theme-live-badge"><i></i> 正在使用</span>
            <div class="theme-preview-shade"></div>
            <span class="theme-open-hint">打开主题设置 <b>↗</b></span>
          </div>
          <div class="theme-card-body">
            <div class="theme-title-row">
              <div class="theme-title">
                <span class="theme-logo">
                  <img v-if="theme.logoUrl" :src="theme.logoUrl" alt="" />
                  <template v-else>{{ theme.name.slice(0, 1) }}</template>
                </span>
                <div>
                  <h3>{{ theme.name }}</h3>
                  <p>v{{ theme.version }} · {{ theme.author }}</p>
                </div>
              </div>
              <span class="theme-supported">已适配</span>
            </div>
            <p class="theme-desc">{{ theme.description }}</p>
            <div class="theme-meta">
              <span>{{ theme.source === 'builtin' ? '内置主题' : '导入主题' }}</span>
              <span>更新于 {{ formatDateTime(theme.updatedAt) }}</span>
            </div>
            <div class="theme-actions" @click.stop>
              <button class="btn btn-sm" type="button" @click="openTheme(theme)">主题设置</button>
              <span class="theme-active-note">前台全站生效</span>
            </div>
          </div>
        </article>
      </div>
      <div v-else class="theme-empty-card">
        <span>NO ACTIVE THEME</span>
        <h3>还没有启用的主题</h3>
        <p>安装一个已适配的主题包并启用，前台会立即使用新的视觉。</p>
      </div>
    </section>

    <section class="theme-section theme-section-inactive">
      <div class="theme-section-head">
        <div>
          <span class="theme-kicker">LIBRARY</span>
          <h2>未使用</h2>
        </div>
        <span class="theme-count">{{ inactiveThemes.length }}</span>
      </div>

      <div v-if="!loading && inactiveThemes.length" class="theme-grid">
        <article v-for="theme in inactiveThemes" :key="theme.id" class="theme-card">
          <div class="theme-preview">
            <img v-if="theme.previewUrl" :src="theme.previewUrl" :alt="`${theme.name} 主题预览`" />
            <div v-else class="theme-preview-fallback">
              <span>{{ theme.name.slice(0, 1) }}</span>
            </div>
            <span class="theme-badge">未启用</span>
          </div>
          <div class="theme-card-body">
            <div class="theme-title-row">
              <div class="theme-title">
                <span class="theme-logo">
                  <img v-if="theme.logoUrl" :src="theme.logoUrl" alt="" />
                  <template v-else>{{ theme.name.slice(0, 1) }}</template>
                </span>
                <div>
                  <h3>{{ theme.name }}</h3>
                  <p>v{{ theme.version }} · {{ theme.author }}</p>
                </div>
              </div>
              <span class="theme-supported" :class="{ muted: !theme.renderable }">
                {{ theme.renderable ? '已适配' : '仅导入' }}
              </span>
            </div>
            <p class="theme-desc">{{ theme.description }}</p>
            <p v-if="!theme.renderable" class="theme-warning">
              这是一个 Halo 模板主题。当前博客还没有对应模板运行时，已保留元数据与设置，暂不能启用。
            </p>
            <div class="theme-meta">
              <span>{{ theme.requiresVersion ? `需要 Halo ${theme.requiresVersion}` : '主题包' }}</span>
              <span>{{ formatDateTime(theme.installedAt) }}</span>
            </div>
            <div class="theme-actions">
              <button class="btn btn-sm" type="button" :disabled="!theme.renderable" @click="activate(theme)">
                启用主题
              </button>
              <button class="btn-text danger" type="button" @click="remove(theme)">移除</button>
            </div>
          </div>
        </article>
      </div>
      <div v-else-if="!loading" class="theme-empty-inactive">
        <span>还没有额外安装的主题。上传 zip 后会出现在这里。</span>
        <button class="btn-text" type="button" @click="openImport">安装一个 →</button>
      </div>
    </section>

    <div v-if="importOpen" class="theme-import-mask" @click.self="importOpen = false">
      <section class="theme-import-dialog" role="dialog" aria-modal="true" aria-labelledby="theme-import-title">
        <button class="theme-dialog-close" type="button" aria-label="关闭" @click="importOpen = false">×</button>
        <span class="theme-kicker">INSTALL THEME</span>
        <h2 id="theme-import-title">安装主题包</h2>
        <p class="theme-dialog-intro">支持 Halo 2.x 风格的 zip 主题包。系统会读取 <code>theme.yaml</code>、<code>settings.yaml</code> 与预览图，并把主题加入主题库。</p>

        <label
          class="theme-dropzone"
          :class="{ dragging, filled: importFile }"
          @dragover.prevent="dragging = true"
          @dragleave.prevent="dragging = false"
          @drop.prevent="onDrop"
        >
          <input ref="fileInput" type="file" accept=".zip,application/zip" @change="pickFile" />
          <span class="theme-drop-icon">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" aria-hidden="true">
              <path d="M12 16V4M7 9l5-5 5 5M5 20h14" />
            </svg>
          </span>
          <strong>{{ importFile ? importFile.name : '把主题 zip 拖到这里' }}</strong>
          <span v-if="importFile" class="theme-file-meta">{{ sizeLabel(importFile.size) }} · 点击重新选择</span>
          <span v-else>或点击选择本地文件，最大 32MB</span>
        </label>

        <div class="theme-dialog-note">
          <strong>关于 Halo 主题</strong>
          <p>Mochi 已完成原生视觉适配，导入后会全站套用。其他 Halo 主题会解析元数据、设置表单和预览图并保留为未使用，等待后续运行时适配；不会把 Thymeleaf 模板直接加载到当前 Vue 站点。</p>
        </div>

        <div class="theme-dialog-actions">
          <button class="btn btn-ghost" type="button" :disabled="importing" @click="importOpen = false">取消</button>
          <button class="btn" type="button" :disabled="importing || !importFile" @click="install">
            {{ importing ? '正在解析…' : '安装主题' }}
          </button>
        </div>
      </section>
    </div>
  </div>
</template>

<style scoped>
.theme-library { --theme-card-radius: 18px; }
.theme-hero {
  position: relative;
  overflow: hidden;
  display: flex;
  justify-content: space-between;
  align-items: flex-end;
  gap: 24px;
  padding: 30px 32px;
  border: 1px solid var(--adm-line);
  border-radius: 20px;
  background:
    radial-gradient(ellipse 42% 120% at 8% 0%, color-mix(in srgb, var(--adm-accent) 12%, transparent), transparent 70%),
    linear-gradient(135deg, var(--adm-card), var(--adm-card));
  box-shadow: var(--adm-shadow-soft);
}
.theme-hero::after {
  content: "";
  position: absolute;
  inset: 0;
  background-image:
    linear-gradient(color-mix(in srgb, var(--adm-line) 36%, transparent) 1px, transparent 1px),
    linear-gradient(90deg, color-mix(in srgb, var(--adm-line) 36%, transparent) 1px, transparent 1px);
  background-size: 28px 28px;
  mask-image: linear-gradient(90deg, transparent 46%, #000 100%);
  opacity: .9;
  pointer-events: none;
}
.theme-hero-copy { position: relative; z-index: 1; max-width: 670px; }
.theme-kicker {
  color: var(--adm-accent);
  font: 700 10px/1.4 "JetBrains Mono", ui-monospace, monospace;
  letter-spacing: .16em;
  text-transform: uppercase;
}
.theme-hero h1 { margin: 9px 0 0; color: var(--adm-chrome-fg); font-size: clamp(30px, 4vw, 44px); line-height: 1.02; letter-spacing: -.04em; }
.theme-hero p { max-width: 650px; margin: 14px 0 0; color: var(--adm-muted); font-size: 13px; line-height: 1.75; }
.theme-hero-actions { position: relative; z-index: 1; display: flex; align-items: center; gap: 10px; flex-wrap: wrap; }
.theme-hero-actions .btn { display: inline-flex; align-items: center; gap: 7px; }
.theme-hero-actions .btn svg { width: 16px; height: 16px; }
.theme-section { margin-top: 30px; }
.theme-section-head { display: flex; align-items: flex-end; justify-content: space-between; gap: 16px; margin-bottom: 14px; padding: 0 2px; }
.theme-section-head h2 { margin: 5px 0 0; color: var(--adm-ink); font-size: 21px; letter-spacing: -.02em; }
.theme-count {
  min-width: 31px;
  height: 31px;
  display: grid;
  place-items: center;
  color: var(--adm-muted);
  border: 1px solid var(--adm-line);
  border-radius: 999px;
  background: var(--adm-card);
  font: 650 12px/1 "JetBrains Mono", ui-monospace, monospace;
}
.theme-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 18px; }
.theme-card {
  overflow: hidden;
  border: 1px solid var(--adm-line);
  border-radius: var(--theme-card-radius);
  background: var(--adm-card);
  box-shadow: var(--adm-shadow-soft);
  transition: border-color .18s ease, box-shadow .18s ease, transform .18s ease;
}
.theme-card.is-active {
  cursor: pointer;
  border-color: color-mix(in srgb, var(--adm-accent) 44%, var(--adm-line));
  box-shadow: 0 18px 48px -34px color-mix(in srgb, var(--adm-accent) 40%, transparent);
}
.theme-card.is-active:hover,
.theme-card.is-active:focus-visible {
  transform: translateY(-2px);
  outline: none;
  box-shadow: 0 24px 60px -36px color-mix(in srgb, var(--adm-accent) 40%, transparent);
}
.theme-preview {
  position: relative;
  aspect-ratio: 16 / 8.7;
  overflow: hidden;
  background: color-mix(in srgb, var(--adm-bg) 76%, var(--adm-card));
}
.theme-preview img { width: 100%; height: 100%; object-fit: cover; object-position: top center; display: block; transition: transform .5s cubic-bezier(.2, .8, .2, 1); }
.theme-card.is-active:hover .theme-preview img { transform: scale(1.025); }
.theme-preview-fallback { display: grid; place-items: center; width: 100%; height: 100%; color: var(--adm-accent); background: radial-gradient(circle at 50% 10%, color-mix(in srgb, var(--adm-accent) 19%, transparent), transparent 56%), var(--adm-bg); font-size: 52px; font-weight: 800; }
.theme-live-badge {
  position: absolute;
  top: 13px;
  left: 13px;
  display: inline-flex;
  align-items: center;
  gap: 6px;
  padding: 6px 10px;
  color: #fff;
  border: 1px solid #ffffff33;
  border-radius: 999px;
  background: color-mix(in srgb, var(--adm-action-bg) 90%, transparent);
  backdrop-filter: blur(10px);
  font-size: 10px;
  font-weight: 700;
  letter-spacing: .05em;
}
.theme-live-badge i { width: 6px; height: 6px; border-radius: 50%; background: #72e6a4; box-shadow: 0 0 0 3px #72e6a433; }
.theme-badge { position: absolute; top: 13px; left: 13px; padding: 5px 9px; color: var(--adm-chrome-fg); border: 1px solid var(--adm-line); border-radius: 999px; background: color-mix(in srgb, var(--adm-card) 86%, transparent); backdrop-filter: blur(8px); font-size: 10px; font-weight: 650; }
.theme-preview-shade { position: absolute; inset: 0; background: linear-gradient(180deg, transparent 58%, #07111fcc 100%); opacity: .86; pointer-events: none; }
.theme-open-hint { position: absolute; right: 15px; bottom: 13px; display: inline-flex; align-items: center; gap: 5px; color: #fff; font-size: 11px; font-weight: 650; opacity: 0; transform: translateY(4px); transition: opacity .2s ease, transform .2s ease; }
.theme-card.is-active:hover .theme-open-hint { opacity: 1; transform: none; }
.theme-open-hint b { display: grid; place-items: center; width: 20px; height: 20px; border: 1px solid #ffffff3d; border-radius: 50%; font-size: 12px; }
.theme-card-body { padding: 18px 19px 17px; }
.theme-title-row { display: flex; align-items: flex-start; justify-content: space-between; gap: 12px; }
.theme-title { display: flex; align-items: center; gap: 10px; min-width: 0; }
.theme-logo { display: grid; place-items: center; flex: 0 0 34px; width: 34px; height: 34px; overflow: hidden; border: 1px solid var(--adm-line); border-radius: 10px; background: var(--adm-bg); color: var(--adm-accent); font-size: 13px; font-weight: 800; }
.theme-logo img { width: 100%; height: 100%; object-fit: cover; }
.theme-title h3 { margin: 0; color: var(--adm-ink); font-size: 16px; letter-spacing: -.02em; }
.theme-title p { margin: 3px 0 0; color: var(--adm-muted); font-size: 11px; }
.theme-supported { flex: none; padding: 4px 8px; border: 1px solid color-mix(in srgb, #2f9b68 30%, var(--adm-line)); border-radius: 7px; background: color-mix(in srgb, #2f9b68 8%, transparent); color: #2f8c61; font-size: 10px; font-weight: 650; }
.theme-supported.muted { color: var(--adm-amber); border-color: color-mix(in srgb, var(--adm-amber) 26%, var(--adm-line)); background: color-mix(in srgb, var(--adm-amber) 8%, transparent); }
.theme-desc { display: -webkit-box; overflow: hidden; -webkit-line-clamp: 2; -webkit-box-orient: vertical; margin: 13px 0 0; color: var(--adm-muted); font-size: 12px; line-height: 1.7; }
.theme-warning { margin: 10px 0 0; padding: 8px 10px; border: 1px solid color-mix(in srgb, var(--adm-amber) 20%, var(--adm-line)); border-radius: 8px; background: color-mix(in srgb, var(--adm-amber) 7%, transparent); color: var(--adm-amber); font-size: 10.5px; line-height: 1.6; }
.theme-meta { display: flex; align-items: center; justify-content: space-between; gap: 12px; margin-top: 13px; color: var(--adm-chrome-subtle); font-size: 10px; }
.theme-actions { display: flex; align-items: center; gap: 10px; margin-top: 15px; padding-top: 13px; border-top: 1px solid var(--adm-line); }
.theme-actions .btn { min-height: 32px; padding: 0 13px; font-size: 11px; }
.theme-actions .danger { margin-left: auto; }
.theme-active-note { color: var(--adm-chrome-subtle); font-size: 10px; }
.theme-empty-card, .theme-empty-inactive {
  display: flex;
  flex-direction: column;
  align-items: flex-start;
  justify-content: center;
  min-height: 150px;
  padding: 26px 28px;
  border: 1px dashed var(--adm-line-strong);
  border-radius: var(--theme-card-radius);
  background: color-mix(in srgb, var(--adm-bg) 74%, var(--adm-card));
}
.theme-empty-card > span { color: var(--adm-chrome-subtle); font: 650 9px/1 "JetBrains Mono", ui-monospace, monospace; letter-spacing: .16em; }
.theme-empty-card h3 { margin: 9px 0 0; color: var(--adm-ink); font-size: 17px; }
.theme-empty-card p { max-width: 520px; margin: 8px 0 0; color: var(--adm-muted); font-size: 12px; line-height: 1.7; }
.theme-empty-inactive { min-height: 86px; flex-direction: row; align-items: center; justify-content: space-between; gap: 20px; color: var(--adm-muted); font-size: 12px; }
.theme-empty-inactive .btn-text { flex: none; color: var(--adm-accent); }
.theme-skeleton-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 18px; }
.theme-skeleton { height: 380px; border: 1px solid var(--adm-line); border-radius: var(--theme-card-radius); background: linear-gradient(100deg, var(--adm-card) 8%, var(--adm-bg) 18%, var(--adm-card) 33%); background-size: 200% 100%; animation: theme-shimmer 1.4s linear infinite; }
@keyframes theme-shimmer { to { background-position: -200% 0; } }
.theme-import-mask { position: fixed; inset: 0; z-index: 80; display: grid; place-items: center; padding: 24px; background: #07111fb8; backdrop-filter: blur(8px); }
.theme-import-dialog { position: relative; width: min(640px, 100%); max-height: calc(100vh - 48px); overflow-y: auto; padding: 30px; border: 1px solid var(--adm-line); border-radius: 20px; background: var(--adm-card); box-shadow: 0 36px 100px -42px #000; }
.theme-dialog-close { position: absolute; top: 15px; right: 15px; display: grid; place-items: center; width: 32px; height: 32px; border: 1px solid var(--adm-line); border-radius: 50%; background: var(--adm-bg); color: var(--adm-muted); font-size: 19px; line-height: 1; }
.theme-import-dialog h2 { margin: 8px 0 0; color: var(--adm-ink); font-size: 27px; letter-spacing: -.03em; }
.theme-dialog-intro { margin: 10px 0 0; color: var(--adm-muted); font-size: 12px; line-height: 1.75; }
.theme-dialog-intro code { padding: 2px 5px; border-radius: 5px; background: var(--adm-bg); color: var(--adm-accent); font: 10px "JetBrains Mono", ui-monospace, monospace; }
.theme-dropzone { position: relative; display: flex; flex-direction: column; align-items: center; justify-content: center; min-height: 188px; margin-top: 21px; padding: 20px; border: 1px dashed var(--adm-line-strong); border-radius: 15px; background: color-mix(in srgb, var(--adm-bg) 64%, var(--adm-card)); text-align: center; cursor: pointer; transition: border-color .18s, background .18s; }
.theme-dropzone.dragging { border-color: var(--adm-accent); background: color-mix(in srgb, var(--adm-accent) 8%, var(--adm-card)); }
.theme-dropzone.filled { border-style: solid; }
.theme-dropzone input { position: absolute; width: 1px; height: 1px; opacity: 0; pointer-events: none; }
.theme-drop-icon { display: grid; place-items: center; width: 46px; height: 46px; margin-bottom: 12px; border: 1px solid color-mix(in srgb, var(--adm-accent) 22%, var(--adm-line)); border-radius: 14px; background: color-mix(in srgb, var(--adm-accent) 8%, var(--adm-card)); color: var(--adm-accent); }
.theme-drop-icon svg { width: 22px; height: 22px; }
.theme-dropzone strong { max-width: 100%; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; color: var(--adm-ink); font-size: 14px; }
.theme-dropzone > span:last-child, .theme-file-meta { margin-top: 6px; color: var(--adm-muted); font-size: 11px; }
.theme-dialog-note { margin-top: 15px; padding: 13px 15px; border: 1px solid var(--adm-line); border-radius: 11px; background: var(--adm-bg); }
.theme-dialog-note strong { color: var(--adm-ink); font-size: 11px; }
.theme-dialog-note p { margin: 6px 0 0; color: var(--adm-muted); font-size: 11px; line-height: 1.7; }
.theme-dialog-actions { display: flex; justify-content: flex-end; gap: 9px; margin-top: 20px; }
@media (max-width: 900px) {
  .theme-grid, .theme-skeleton-grid { grid-template-columns: 1fr; }
  .theme-hero { align-items: flex-start; flex-direction: column; padding: 24px; }
}
@media (max-width: 620px) {
  .theme-hero { padding: 20px; }
  .theme-hero-actions { width: 100%; justify-content: space-between; }
  .theme-import-dialog { padding: 24px 18px; }
  .theme-empty-inactive { align-items: flex-start; flex-direction: column; }
}
</style>
