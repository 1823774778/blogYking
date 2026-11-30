<script setup>
import { computed, onMounted, reactive, ref, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import http from '../../api'
import { toast } from '../../state'
import { formatDateTime } from '../../utils'

const route = useRoute()
const router = useRouter()
const loading = ref(false)
const saving = ref(false)
const detail = ref(null)
const groups = ref([])
const activeTab = ref('details')
const form = reactive({})
const selectorOptions = reactive({ menuSelect: [], singlePageSelect: [], userSelect: [], categorySelect: [], tagSelect: [] })

const theme = computed(() => detail.value?.theme || null)
const tabs = computed(() => [
  { key: 'details', label: '详情' },
  ...groups.value.map((group) => ({ key: group.key, label: group.label || group.key }))
])
const currentGroup = computed(() => groups.value.find((group) => group.key === activeTab.value) || null)
const canEdit = computed(() => Boolean(theme.value))

async function load() {
  loading.value = true
  try {
    const res = await http.get(`/admin/themes/${route.params.id}`)
    detail.value = res.data
    groups.value = res.data?.groups || []
    Object.keys(form).forEach((key) => delete form[key])
    Object.assign(form, res.data?.settings || {})
    hydrateDefaults()
    await loadSelectorOptions()
    if (!tabs.value.some((tab) => tab.key === activeTab.value)) activeTab.value = 'details'
  } catch (e) {
    toast(e.message, 'error')
  } finally {
    loading.value = false
  }
}


async function loadSelectorOptions() {
  const types = new Set()
  for (const group of groups.value) {
    for (const section of group.sections || []) {
      for (const field of section.fields || []) types.add(field.type)
    }
  }
  selectorOptions.menuSelect = [
    { label: '主导航', value: 'primary' },
    { label: '页脚导航', value: 'footer' }
  ]
  const jobs = []
  if (types.has('singlePageSelect')) {
    jobs.push(http.get('/admin/extensions/pages', { params: { page: 1, size: 100 } }).then((res) => {
      selectorOptions.singlePageSelect = (res.data?.records || [])
        .filter((page) => page.status === 'PUBLISHED')
        .map((page) => ({ label: `${page.title}（/${page.slug}）`, value: `page-${page.id}` }))
    }).catch(() => { selectorOptions.singlePageSelect = [] }))
  }
  if (types.has('userSelect')) {
    jobs.push(http.get('/admin/users', { params: { page: 1, size: 100 } }).then((res) => {
      selectorOptions.userSelect = (res.data?.records || [])
        .map((user) => ({ label: user.nickname || user.username, value: user.nickname || user.username }))
    }).catch(() => { selectorOptions.userSelect = [] }))
  }
  if (types.has('categorySelect')) {
    jobs.push(http.get('/admin/extensions/categories').then((res) => {
      selectorOptions.categorySelect = (res.data || []).map((item) => ({ label: item.name, value: item.slug }))
    }).catch(() => { selectorOptions.categorySelect = [] }))
  }
  if (types.has('tagSelect')) {
    jobs.push(http.get('/admin/tags').then((res) => {
      selectorOptions.tagSelect = (res.data || []).map((item) => ({ label: item.name, value: item.slug }))
    }).catch(() => { selectorOptions.tagSelect = [] }))
  }
  await Promise.all(jobs)
}

function hydrateDefaults() {
  for (const group of groups.value) {
    for (const section of group.sections || []) {
      for (const field of section.fields || []) {
        if (!(field.name in form)) {
          form[field.name] = cloneValue(field.defaultValue)
        }
      }
    }
  }
}

function cloneValue(value) {
  if (Array.isArray(value)) return [...value]
  if (value && typeof value === 'object') return { ...value }
  return value
}

function optionsFor(field) {
  return Array.isArray(field.options) ? field.options : []
}

function boolValue(value) {
  return value === true || String(value).toLowerCase() === 'true'
}

function arrayValue(value) {
  return Array.isArray(value) ? value : []
}

function isChecked(field, value) {
  return arrayValue(form[field.name]).includes(value)
}

function toggleCheckbox(field, value, checked) {
  const list = [...arrayValue(form[field.name])]
  if (checked) {
    if (!list.includes(value)) list.push(value)
  } else {
    const index = list.indexOf(value)
    if (index >= 0) list.splice(index, 1)
  }
  form[field.name] = list
}

function colorValue(value, fallback = '#2563eb') {
  return /^#[0-9a-f]{6}$/i.test(String(value || '')) ? String(value) : fallback
}

function setColor(field, value) {
  form[field.name] = String(value || '').toLowerCase()
}

function fieldWidth(field) {
  if (['textarea', 'checkbox', 'json', 'attachment', 'iconify'].includes(field.type)) return 'wide'
  return ''
}

function jsonText(value) {
  if (typeof value === 'string') return value
  try {
    return JSON.stringify(value ?? [], null, 2)
  } catch {
    return '[]'
  }
}

function setJson(field, value) {
  try {
    form[field.name] = JSON.parse(value || '[]')
  } catch {
    form[field.name] = value
  }
}

function hasInvalidJson() {
  for (const group of groups.value) {
    for (const section of group.sections || []) {
      for (const field of section.fields || []) {
        if (field.type === 'json' && typeof form[field.name] === 'string') return true
      }
    }
  }
  return false
}

function back() {
  router.push('/admin/themes')
}

function openPreview() {
  window.open(`/theme-preview/${route.params.id}/`, '_blank', 'noopener')
}

function openFront() {
  window.open('/', '_blank', 'noopener')
}

async function save() {
  if (!theme.value) return
  if (hasInvalidJson()) {
    toast('有 JSON 字段格式不正确，请修正后再保存', 'error')
    return
  }
  saving.value = true
  try {
    const payload = {}
    for (const key of Object.keys(form)) payload[key] = form[key]
    const res = await http.put(`/admin/themes/${theme.value.id}/settings`, payload)
    detail.value = res.data
    groups.value = res.data?.groups || groups.value
    Object.keys(form).forEach((key) => delete form[key])
    Object.assign(form, res.data?.settings || {})
    hydrateDefaults()
    toast(theme.value.active ? '主题设置已保存，刷新前台后生效' : '主题设置已保存')
  } catch (e) {
    toast(e.message, 'error')
  } finally {
    saving.value = false
  }
}

watch(() => route.params.id, (next, prev) => {
  if (next && next !== prev) {
    activeTab.value = 'details'
    load()
  }
})

onMounted(load)
</script>

<template>
  <div class="adm-page theme-detail-page">
    <div v-if="loading" class="theme-detail-loading">
      <span>THEME</span>
      正在读取主题…
    </div>

    <template v-else-if="theme">
      <button class="theme-back" type="button" @click="back">← 返回主题库</button>

      <header class="theme-detail-head">
        <div class="theme-detail-preview">
          <img v-if="theme.previewUrl" :src="theme.previewUrl" :alt="`${theme.name} 预览`" />
          <div v-else class="theme-detail-fallback">{{ theme.name.slice(0, 1) }}</div>
        </div>
        <div class="theme-detail-title">
          <span class="theme-detail-kicker">THEME / {{ theme.id }}</span>
          <div class="theme-detail-name-row">
            <h1>{{ theme.name }}</h1>
            <span v-if="theme.active" class="theme-state is-live"><i></i> 正在使用</span>
            <span v-else class="theme-state">未启用</span>
          </div>
          <p>v{{ theme.version }} · {{ theme.author }} · {{ theme.license || '未标注协议' }}</p>
        </div>
        <div class="theme-detail-actions">
          <button class="btn btn-ghost" type="button" @click="openPreview">主题预览 ↗</button>
          <button v-if="theme.active" class="btn btn-ghost" type="button" @click="openFront">查看前台 ↗</button>
          <button v-if="theme.active" class="btn" type="button" :disabled="saving" @click="save">
            {{ saving ? '保存中…' : '保存设置' }}
          </button>
        </div>
      </header>

      <div class="theme-tabs" role="tablist" aria-label="主题设置">
        <button
          v-for="tab in tabs"
          :key="tab.key"
          type="button"
          role="tab"
          :aria-selected="activeTab === tab.key"
          :class="{ on: activeTab === tab.key }"
          @click="activeTab = tab.key"
        >{{ tab.label }}</button>
      </div>

      <div v-if="!theme.active" class="theme-inactive-note">
        这个主题目前未启用。下面的设置会保存到主题记录，启用后才会影响前台。
      </div>

      <section v-if="activeTab === 'details'" class="theme-detail-grid">
        <div class="theme-detail-showcase">
          <div class="theme-showcase-bar">
            <span>PREVIEW</span>
            <span>{{ theme.version }}</span>
          </div>
          <div class="theme-showcase-image">
            <img v-if="theme.previewUrl" :src="theme.previewUrl" :alt="`${theme.name} 主题预览`" />
            <div v-else class="theme-detail-fallback">{{ theme.name.slice(0, 1) }}</div>
          </div>
          <p class="theme-showcase-desc">{{ theme.description }}</p>
          <div class="theme-showcase-links">
            <a v-if="theme.homepage" :href="theme.homepage" target="_blank" rel="noopener">主题主页 ↗</a>
            <a v-if="theme.repository" :href="theme.repository" target="_blank" rel="noopener">源码仓库 ↗</a>
            <a v-if="theme.issues" :href="theme.issues" target="_blank" rel="noopener">问题反馈 ↗</a>
          </div>
        </div>

        <div class="theme-detail-meta">
          <div class="theme-meta-block">
            <span class="theme-meta-kicker">METADATA</span>
            <dl>
              <div><dt>ID</dt><dd>{{ theme.id }}</dd></div>
              <div><dt>描述</dt><dd>{{ theme.description }}</dd></div>
              <div><dt>作者</dt><dd>{{ theme.author }}<a v-if="theme.authorUrl" :href="theme.authorUrl" target="_blank" rel="noopener"> ↗</a></dd></div>
              <div><dt>版本</dt><dd>{{ theme.version }}</dd></div>
              <div><dt>Halo 版本要求</dt><dd>{{ theme.requiresVersion || '不限' }}</dd></div>
              <div><dt>协议</dt><dd>{{ theme.license || '未标注' }}</dd></div>
              <div><dt>来源</dt><dd>{{ theme.source === 'builtin' ? '内置主题' : '导入 zip 包' }}</dd></div>
              <div><dt>安装时间</dt><dd>{{ formatDateTime(theme.installedAt) }}</dd></div>
              <div><dt>存储位置</dt><dd class="mono">{{ theme.storagePath }}</dd></div>
              <div><dt>页面布局</dt><dd :class="theme?.renderable ? 'layout-ok' : 'layout-pending'"><i></i> {{ theme?.renderable ? '已支持' : '待适配' }}</dd></div>
            </dl>
          </div>

          <div class="theme-meta-block theme-meta-note">
            <span class="theme-meta-kicker">RUNTIME NOTE</span>
            <h2>服务端主题运行时</h2>
            <p>主题包里的 templates/ 由本站的 Thymeleaf 运行时直接渲染，文章、归档、标签、分类、搜索与主题设置都会注入模板。上面的“主题预览”使用同一套运行时；Vue 后台继续保留，公开前台可通过 <code>APP_PUBLIC_RENDERER=theme</code> 切到主题渲染。</p>
          </div>
        </div>
      </section>

      <section v-else class="theme-settings-panel">
        <div class="theme-settings-head">
          <div>
            <span class="theme-meta-kicker">{{ currentGroup?.key?.toUpperCase() }} / SETTINGS</span>
            <h2>{{ currentGroup?.label || '主题设置' }}</h2>
            <p>这些字段来自主题包的 settings.yaml。保存后写入当前安装记录，启用主题后由前台读取。</p>
          </div>
          <button class="btn" type="button" :disabled="saving" @click="save">{{ saving ? '保存中…' : '保存设置' }}</button>
        </div>

        <div v-if="currentGroup?.sections?.length" class="theme-settings-sections">
          <section v-for="(section, sectionIndex) in currentGroup.sections" :key="`${activeTab}-${sectionIndex}`" class="theme-settings-section">
            <div v-if="section.title || section.description" class="theme-settings-section-head">
              <span v-if="section.title" class="theme-settings-marker"></span>
              <div>
                <h3 v-if="section.title">{{ section.title }}</h3>
                <p v-if="section.description">{{ section.description }}</p>
              </div>
            </div>

            <div class="theme-field-grid">
              <div
                v-for="field in section.fields"
                :key="field.name"
                class="theme-field"
                :class="fieldWidth(field)"
              >
                <div class="theme-field-head">
                  <label :for="`tf-${field.name}`">{{ field.label }}<sup v-if="field.required">*</sup></label>
                  <span class="theme-field-type">{{ field.type }}</span>
                </div>

                <div v-if="field.type === 'radio'" class="theme-choice-row">
                  <label v-for="option in optionsFor(field)" :key="option.value" class="theme-choice" :class="{ on: String(form[field.name] ?? '') === String(option.value) }">
                    <input v-model="form[field.name]" type="radio" :name="field.name" :value="option.value" />
                    <span>{{ option.label }}</span>
                  </label>
                  <span v-if="!optionsFor(field).length" class="theme-field-empty">没有可选项</span>
                </div>

                <div v-else-if="field.type === 'switch'" class="theme-switch-row">
                  <label class="theme-switch">
                    <input v-model="form[field.name]" type="checkbox" :checked="boolValue(form[field.name])" />
                    <i></i>
                  </label>
                  <span>{{ boolValue(form[field.name]) ? '已开启' : '已关闭' }}</span>
                </div>

                <div v-else-if="field.type === 'checkbox'" class="theme-check-row">
                  <label v-for="option in optionsFor(field)" :key="option.value" class="theme-check">
                    <input
                      type="checkbox"
                      :checked="isChecked(field, option.value)"
                      @change="toggleCheckbox(field, option.value, $event.target.checked)"
                    />
                    <span>{{ option.label }}</span>
                  </label>
                  <span v-if="!optionsFor(field).length" class="theme-field-empty">没有可选项</span>
                </div>

                <select v-else-if="field.type === 'select'" :id="`tf-${field.name}`" v-model="form[field.name]" class="theme-select">
                  <option v-for="option in optionsFor(field)" :key="option.value" :value="option.value">{{ option.label }}</option>
                </select>

                <select
                  v-else-if="selectorOptions[field.type]?.length"
                  :id="`tf-${field.name}`"
                  v-model="form[field.name]"
                  class="theme-select"
                >
                  <option value="">跟随默认</option>
                  <option v-for="option in selectorOptions[field.type]" :key="option.value" :value="option.value">{{ option.label }}</option>
                </select>

                <div v-else-if="field.type === 'color'" class="theme-color-row">
                  <input
                    class="theme-color-input"
                    type="color"
                    :value="colorValue(form[field.name])"
                    @input="setColor(field, $event.target.value)"
                  />
                  <input
                    :id="`tf-${field.name}`"
                    v-model="form[field.name]"
                    class="theme-text-input mono"
                    type="text"
                    placeholder="#2563eb"
                    maxlength="7"
                  />
                </div>

                <textarea
                  v-else-if="field.type === 'json'"
                  :id="`tf-${field.name}`"
                  :value="jsonText(form[field.name])"
                  class="theme-textarea mono"
                  rows="7"
                  placeholder='[{"name":"项目","url":"https://..."}]'
                  @input="setJson(field, $event.target.value)"
                ></textarea>

                <textarea
                  v-else-if="field.type === 'textarea'"
                  :id="`tf-${field.name}`"
                  v-model="form[field.name]"
                  class="theme-textarea"
                  rows="3"
                  :placeholder="field.placeholder || ''"
                ></textarea>

                <input
                  v-else-if="field.type === 'number'"
                  :id="`tf-${field.name}`"
                  v-model.number="form[field.name]"
                  class="theme-text-input"
                  type="number"
                  :min="field.min ?? undefined"
                  :max="field.max ?? undefined"
                  :step="field.step ?? 1"
                  :placeholder="field.placeholder || ''"
                />

                <input
                  v-else-if="field.type === 'date'"
                  :id="`tf-${field.name}`"
                  v-model="form[field.name]"
                  class="theme-text-input"
                  type="date"
                />

                <input
                  v-else
                  :id="`tf-${field.name}`"
                  v-model="form[field.name]"
                  class="theme-text-input"
                  :type="field.type === 'url' ? 'url' : 'text'"
                  :placeholder="field.placeholder || ''"
                />

                <p v-if="field.help" class="theme-field-help">{{ field.help }}</p>
              </div>
            </div>
          </section>
        </div>

        <div v-else class="theme-settings-empty">
          <span>NO SETTINGS</span>
          <h3>这个分组没有可编辑字段</h3>
          <p>主题包没有提供该分组的标量设置，或字段只包含复杂列表。</p>
        </div>

        <div class="theme-settings-foot">
          <span>设置字段由主题包定义，保存后写入主题安装记录。</span>
          <button class="btn" type="button" :disabled="saving" @click="save">{{ saving ? '保存中…' : '保存设置' }}</button>
        </div>
      </section>
    </template>

    <div v-else class="theme-detail-loading">
      <span>404 / THEME</span>
      没有找到这个主题。
    </div>
  </div>
</template>

<style scoped>
.theme-detail-page { max-width: 1180px; }
.theme-back { display: inline-flex; align-items: center; gap: 6px; margin: 2px 0 15px; padding: 0; border: 0; background: transparent; color: var(--adm-muted); font-size: 11px; cursor: pointer; }
.theme-back:hover { color: var(--adm-accent); }
.theme-detail-head {
  display: grid;
  grid-template-columns: 210px minmax(0, 1fr) auto;
  align-items: center;
  gap: 22px;
  padding: 18px;
  border: 1px solid var(--adm-line);
  border-radius: 18px;
  background: var(--adm-card);
  box-shadow: var(--adm-shadow-soft);
}
.theme-detail-preview { position: relative; aspect-ratio: 16 / 9; overflow: hidden; border: 1px solid var(--adm-line); border-radius: 12px; background: var(--adm-bg); }
.theme-detail-preview img { width: 100%; height: 100%; object-fit: cover; object-position: top center; display: block; }
.theme-detail-preview .theme-detail-fallback, .theme-showcase-image .theme-detail-fallback { width: 100%; height: 100%; display: grid; place-items: center; color: var(--adm-accent); background: radial-gradient(circle at 50% 10%, color-mix(in srgb, var(--adm-accent) 15%, transparent), transparent 60%), var(--adm-bg); font-size: 42px; font-weight: 850; }
.theme-detail-title { min-width: 0; }
.theme-detail-kicker { color: var(--adm-accent); font: 650 9px/1.4 "JetBrains Mono", ui-monospace, monospace; letter-spacing: .16em; }
.theme-detail-name-row { display: flex; align-items: center; gap: 10px; flex-wrap: wrap; margin-top: 8px; }
.theme-detail-name-row h1 { margin: 0; color: var(--adm-ink); font-size: 33px; line-height: 1.05; letter-spacing: -.04em; }
.theme-state { display: inline-flex; align-items: center; gap: 5px; padding: 5px 8px; border: 1px solid var(--adm-line); border-radius: 999px; color: var(--adm-muted); background: var(--adm-bg); font-size: 10px; font-weight: 650; }
.theme-state.is-live { color: #2f8c61; border-color: color-mix(in srgb, #2f9b68 28%, var(--adm-line)); background: color-mix(in srgb, #2f9b68 8%, var(--adm-card)); }
.theme-state.is-live i { width: 6px; height: 6px; border-radius: 50%; background: #35b278; box-shadow: 0 0 0 3px #35b27822; }
.theme-detail-title p { margin: 9px 0 0; color: var(--adm-muted); font-size: 11px; }
.theme-detail-actions { display: flex; align-items: center; gap: 8px; flex-wrap: wrap; justify-content: flex-end; }
.theme-tabs {
  display: flex;
  gap: 0;
  margin-top: 17px;
  padding: 0 8px;
  overflow-x: auto;
  border: 1px solid var(--adm-line);
  border-radius: 12px;
  background: var(--adm-card);
  scrollbar-width: none;
}
.theme-tabs::-webkit-scrollbar { display: none; }
.theme-tabs button {
  position: relative;
  flex: none;
  min-height: 48px;
  padding: 0 15px;
  border: 0;
  background: transparent;
  color: var(--adm-muted);
  font-size: 11.5px;
  font-weight: 600;
  cursor: pointer;
  transition: color .16s, background .16s;
}
.theme-tabs button:hover { color: var(--adm-ink); background: var(--adm-bg); }
.theme-tabs button.on { color: var(--adm-accent); font-weight: 700; }
.theme-tabs button.on::after { content: ""; position: absolute; left: 13px; right: 13px; bottom: -1px; height: 2px; border-radius: 2px; background: var(--adm-accent); }
.theme-inactive-note { margin-top: 13px; padding: 10px 13px; border: 1px solid color-mix(in srgb, var(--adm-amber) 22%, var(--adm-line)); border-radius: 9px; background: color-mix(in srgb, var(--adm-amber) 7%, var(--adm-card)); color: var(--adm-amber); font-size: 11px; line-height: 1.6; }
.theme-detail-grid { display: grid; grid-template-columns: minmax(0, 1.3fr) minmax(300px, .7fr); gap: 17px; margin-top: 17px; }
.theme-detail-showcase, .theme-meta-block { border: 1px solid var(--adm-line); border-radius: 16px; background: var(--adm-card); box-shadow: var(--adm-shadow-soft); }
.theme-detail-showcase { overflow: hidden; }
.theme-showcase-bar { display: flex; align-items: center; justify-content: space-between; gap: 12px; padding: 12px 15px; border-bottom: 1px solid var(--adm-line); color: var(--adm-muted); font: 600 9px/1 "JetBrains Mono", ui-monospace, monospace; letter-spacing: .12em; }
.theme-showcase-image { aspect-ratio: 16 / 8.2; overflow: hidden; background: var(--adm-bg); }
.theme-showcase-image img { width: 100%; height: 100%; object-fit: cover; object-position: top center; display: block; }
.theme-showcase-desc { margin: 0; padding: 17px 18px 0; color: var(--adm-muted); font-size: 12px; line-height: 1.75; }
.theme-showcase-links { display: flex; flex-wrap: wrap; gap: 14px; padding: 13px 18px 17px; }
.theme-showcase-links a { color: var(--adm-accent); font-size: 11px; }
.theme-showcase-links a:hover { text-decoration: underline; text-underline-offset: 3px; }
.theme-detail-meta { display: grid; gap: 17px; align-content: start; }
.theme-meta-block { padding: 17px 18px; }
.theme-meta-kicker { color: var(--adm-accent); font: 650 9px/1.4 "JetBrains Mono", ui-monospace, monospace; letter-spacing: .14em; }
.theme-meta-block dl { display: grid; gap: 0; margin: 10px 0 0; }
.theme-meta-block dl > div { display: grid; grid-template-columns: 92px minmax(0, 1fr); gap: 15px; padding: 9px 0; border-top: 1px solid var(--adm-line); }
.theme-meta-block dl > div:first-child { border-top: 0; padding-top: 4px; }
.theme-meta-block dt { color: var(--adm-chrome-subtle); font-size: 10px; }
.theme-meta-block dd { margin: 0; color: var(--adm-ink); overflow-wrap: anywhere; font-size: 11px; line-height: 1.55; }
.theme-meta-block dd.mono { color: var(--adm-muted); font: 9.5px/1.5 "JetBrains Mono", ui-monospace, monospace; }
.theme-meta-block dd.layout-ok { display: inline-flex; align-items: center; gap: 6px; color: #2f8c61; }
.theme-meta-block dd.layout-pending { color: #b45309; }
.layout-pending i { background: #f59e0b; }
.layout-ok i { width: 6px; height: 6px; border-radius: 50%; background: #35b278; }
.theme-meta-note h2 { margin: 9px 0 0; color: var(--adm-ink); font-size: 17px; letter-spacing: -.02em; }
.theme-meta-note p { margin: 8px 0 0; color: var(--adm-muted); font-size: 11px; line-height: 1.75; }
.theme-settings-panel { margin-top: 17px; border: 1px solid var(--adm-line); border-radius: 16px; background: var(--adm-card); box-shadow: var(--adm-shadow-soft); overflow: hidden; }
.theme-settings-head { display: flex; align-items: flex-start; justify-content: space-between; gap: 20px; padding: 19px 21px 17px; border-bottom: 1px solid var(--adm-line); background: linear-gradient(180deg, var(--adm-card), color-mix(in srgb, var(--adm-bg) 42%, var(--adm-card))); }
.theme-settings-head h2 { margin: 8px 0 0; color: var(--adm-ink); font-size: 22px; letter-spacing: -.025em; }
.theme-settings-head p { margin: 7px 0 0; color: var(--adm-muted); font-size: 11px; line-height: 1.7; }
.theme-settings-head .btn { flex: none; }
.theme-settings-sections { padding: 2px 21px 10px; }
.theme-settings-section { padding: 19px 0 4px; border-top: 1px solid var(--adm-line); }
.theme-settings-section:first-child { border-top: 0; }
.theme-settings-section-head { display: flex; align-items: flex-start; gap: 9px; margin-bottom: 12px; }
.theme-settings-marker { flex: 0 0 8px; width: 8px; height: 8px; margin-top: 6px; border-radius: 3px; background: var(--adm-accent); }
.theme-settings-section-head h3 { margin: 0; color: var(--adm-ink); font-size: 13px; }
.theme-settings-section-head p { margin: 4px 0 0; color: var(--adm-muted); font-size: 10.5px; line-height: 1.65; }
.theme-field-grid { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 14px 18px; }
.theme-field { min-width: 0; }
.theme-field.wide { grid-column: 1 / -1; }
.theme-field-head { display: flex; align-items: center; justify-content: space-between; gap: 10px; margin-bottom: 6px; }
.theme-field-head label { color: var(--adm-ink); font-size: 11px; font-weight: 600; }
.theme-field-head label sup { margin-left: 2px; color: var(--adm-danger); }
.theme-field-type { color: var(--adm-chrome-subtle); font: 8px/1 "JetBrains Mono", ui-monospace, monospace; letter-spacing: .04em; text-transform: uppercase; }
.theme-text-input, .theme-textarea, .theme-select {
  width: 100%;
  border: 1px solid var(--adm-line);
  border-radius: 8px;
  background: var(--adm-card);
  color: var(--adm-ink);
  font-size: 11px;
  outline: none;
  transition: border-color .15s, box-shadow .15s;
}
.theme-text-input, .theme-select { min-height: 36px; padding: 0 10px; }
.theme-textarea { resize: vertical; min-height: 78px; padding: 9px 10px; line-height: 1.65; }
.theme-text-input:focus, .theme-textarea:focus, .theme-select:focus { border-color: color-mix(in srgb, var(--adm-accent) 60%, var(--adm-line)); box-shadow: 0 0 0 3px color-mix(in srgb, var(--adm-accent) 9%, transparent); }
.theme-text-input.mono { font-family: "JetBrains Mono", ui-monospace, monospace; }
.theme-color-row { display: flex; align-items: center; gap: 8px; }
.theme-color-input { flex: 0 0 38px; width: 38px; height: 36px; padding: 3px; border: 1px solid var(--adm-line); border-radius: 8px; background: var(--adm-card); }
.theme-choice-row, .theme-check-row { display: flex; flex-wrap: wrap; gap: 7px; }
.theme-choice, .theme-check { display: inline-flex; align-items: center; gap: 7px; min-height: 34px; padding: 0 11px; border: 1px solid var(--adm-line); border-radius: 8px; background: var(--adm-card); color: var(--adm-muted); font-size: 10.5px; cursor: pointer; transition: border-color .15s, background .15s, color .15s; }
.theme-choice.on, .theme-check:has(input:checked) { border-color: color-mix(in srgb, var(--adm-accent) 46%, var(--adm-line)); background: color-mix(in srgb, var(--adm-accent) 7%, var(--adm-card)); color: var(--adm-accent); }
.theme-choice input, .theme-check input { width: 13px; height: 13px; margin: 0; accent-color: var(--adm-accent); }
.theme-switch-row { display: flex; align-items: center; gap: 9px; min-height: 36px; }
.theme-switch { position: relative; display: inline-flex; width: 34px; height: 20px; cursor: pointer; }
.theme-switch input { position: absolute; width: 1px; height: 1px; opacity: 0; }
.theme-switch i { position: absolute; inset: 0; border: 1px solid var(--adm-line-strong); border-radius: 999px; background: var(--adm-bg); transition: background .18s, border-color .18s; }
.theme-switch i::after { content: ""; position: absolute; top: 3px; left: 3px; width: 12px; height: 12px; border-radius: 50%; background: var(--adm-muted); transition: transform .18s, background .18s; }
.theme-switch input:checked + i { border-color: var(--adm-accent); background: color-mix(in srgb, var(--adm-accent) 16%, var(--adm-card)); }
.theme-switch input:checked + i::after { transform: translateX(14px); background: var(--adm-accent); }
.theme-switch-row > span { color: var(--adm-muted); font-size: 10px; }
.theme-field-help { margin: 6px 0 0; color: var(--adm-chrome-subtle); font-size: 9.5px; line-height: 1.6; }
.theme-field-empty { color: var(--adm-chrome-subtle); font-size: 10px; }
.theme-settings-empty { padding: 45px 22px; text-align: center; }
.theme-settings-empty span { color: var(--adm-chrome-subtle); font: 650 9px/1 "JetBrains Mono", ui-monospace, monospace; letter-spacing: .16em; }
.theme-settings-empty h3 { margin: 9px 0 0; color: var(--adm-ink); font-size: 17px; }
.theme-settings-empty p { margin: 7px 0 0; color: var(--adm-muted); font-size: 11px; }
.theme-settings-foot { display: flex; align-items: center; justify-content: space-between; gap: 16px; padding: 14px 21px; border-top: 1px solid var(--adm-line); background: color-mix(in srgb, var(--adm-bg) 60%, var(--adm-card)); }
.theme-settings-foot > span { color: var(--adm-chrome-subtle); font-size: 9.5px; }
.theme-detail-loading { display: flex; flex-direction: column; align-items: flex-start; gap: 8px; padding: 36px 28px; border: 1px dashed var(--adm-line-strong); border-radius: 16px; background: var(--adm-card); color: var(--adm-muted); font-size: 13px; }
.theme-detail-loading span { color: var(--adm-accent); font: 650 9px/1 "JetBrains Mono", ui-monospace, monospace; letter-spacing: .16em; }
@media (max-width: 980px) {
  .theme-detail-head { grid-template-columns: 150px minmax(0, 1fr); }
  .theme-detail-actions { grid-column: 1 / -1; justify-content: flex-start; padding-top: 3px; }
  .theme-detail-grid { grid-template-columns: 1fr; }
}
@media (max-width: 720px) {
  .theme-detail-head { grid-template-columns: 1fr; }
  .theme-detail-preview { max-width: 100%; }
  .theme-field-grid { grid-template-columns: 1fr; }
  .theme-settings-head, .theme-settings-foot { flex-direction: column; align-items: flex-start; }
  .theme-settings-head .btn, .theme-settings-foot .btn { width: 100%; }
  .theme-meta-block dl > div { grid-template-columns: 78px minmax(0, 1fr); }
}
</style>
