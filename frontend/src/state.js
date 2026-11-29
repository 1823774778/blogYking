import { reactive } from 'vue'

function readUser() {
  try {
    return JSON.parse(localStorage.getItem('blog_user') || 'null')
  } catch {
    return null
  }
}

const savedThemeRaw = localStorage.getItem('blog_theme')
const savedTheme = ['light', 'dark', 'system'].includes(savedThemeRaw) ? savedThemeRaw : 'system'
const systemTheme = typeof window !== 'undefined' && window.matchMedia
  ? window.matchMedia('(prefers-color-scheme: dark)')
  : null

export const state = reactive({
  token: localStorage.getItem('blog_token') || '',
  user: readUser(),
  site: {
    siteName: '墨记',
    siteDesc: '一个写字的地方：代码、生活与漫长的思考。',
    siteKeywords: '',
    siteUrl: '',
    frontNavItems: '[{"label":"首页","path":"/","visible":true,"newTab":false},{"label":"关于","path":"/about","visible":true,"newTab":false}]',
    announcement: '',
    announcementEnabled: 'false',
    announcementTitle: '站点公告',
    announcementLink: '',
    heroTitle: '',
    heroSubtitle: '',
    policeRecord: '',
    customHead: '',
    customFooter: '',
    footer: '用文字抵抗遗忘',
    icp: '',
    github: '',
    email: '',
    about: '',
    avatar: '',
    logo: '',
    musicEnabled: 'false',
    musicSource: 'audio',
    musicUrl: '',
    musicTitle: '',
    musicArtist: '',
    musicCover: '',
    musicPlaylistUrl: '',
    musicPlaylistTitle: '',
    musicPlaylistPlatform: 'netease',
    commentReview: 'false',
    commentEnabled: 'true',
    registrationEnabled: 'true',
    registrationVerifyEmail: 'true',
    passwordResetEnabled: 'true',
    registrationInviteEnabled: 'false',
    registrationEmailAllowlist: '',
    registrationMinPasswordLength: '6',
    registrationMaxUsers: '0',
    registrationApproval: 'false',
    registrationAutoLogin: 'true',
    registrationNotice: '',
    registrationSuccessMessage: '',
    registrationClosedMessage: '站长暂时关闭了新用户注册。你仍然可以登录已有账号，或稍后再来看看。',
    maintenanceEnabled: 'false',
    readOnlyMode: 'false',
    maintenanceMessage: '',
    readOnlyMessage: '',
    theme: {
      id: 'theme-mochi',
      name: 'Mochi',
      settings: {}
    }
  },
  theme: savedTheme === 'system' ? (systemTheme?.matches ? 'dark' : 'light') : savedTheme,
  themePreference: savedTheme,
  setupRequired: null,
  toasts: []
})

export function setAuth(token, user) {
  state.token = token || ''
  state.user = user || null
  if (token) {
    localStorage.setItem('blog_token', token)
  } else {
    localStorage.removeItem('blog_token')
  }
  if (user) {
    localStorage.setItem('blog_user', JSON.stringify(user))
  } else {
    localStorage.removeItem('blog_user')
  }
}

export function clearAuth() {
  state.token = ''
  state.user = null
  localStorage.removeItem('blog_token')
  localStorage.removeItem('blog_user')
}

export function resolvedTheme(preference) {
  if (preference === 'system') return systemTheme?.matches ? 'dark' : 'light'
  return preference === 'dark' ? 'dark' : 'light'
}


const MOCHI_ACCENTS = {
  mochi: {
    light: ['#2563eb', '#064ce2', '#2563eb', '#2563eb14'],
    dark: ['#70aefb', '#93c5fd', '#2563eb', '#70aefb1a'],
    soft: '#f8fafc',
    grid: '#f1f5f9',
    border: '#e2e8f080'
  },
  purple: {
    light: ['#7c3aed', '#6d28d9', '#7c3aed', '#7c3aed12'],
    dark: ['#a78bfa', '#c4b5fd', '#7c3aed', '#a78bfa1a'],
    soft: '#faf7ff',
    grid: '#f4efff',
    border: '#e2e8f080'
  },
  forest: {
    light: ['#16a34a', '#116b32', '#16a34a', '#16a34a12'],
    dark: ['#4ade80', '#86efac', '#16a34a', '#4ade801a'],
    soft: '#f5fbf7',
    grid: '#edf8f1',
    border: '#e2e8f080'
  },
  rose: {
    light: ['#dc2626', '#a61d1d', '#dc2626', '#dc262612'],
    dark: ['#f87171', '#fca5a5', '#dc2626', '#f871711a'],
    soft: '#fff7f7',
    grid: '#fff0f0',
    border: '#e2e8f080'
  },
  wheat: {
    light: ['#c28303', '#b27703', '#c28303', '#c2830312'],
    dark: ['#f3c84c', '#f9dc8a', '#c28303', '#f3c84c1a'],
    soft: '#fffdf5',
    grid: '#fff8e5',
    border: '#e2e8f080'
  },
  sunset: {
    light: ['#ea580c', '#9c3b08', '#ea580c', '#ea580c12'],
    dark: ['#fb923c', '#fdba74', '#ea580c', '#fb923c1a'],
    soft: '#fff9f5',
    grid: '#fff1e7',
    border: '#e2e8f080'
  },
  sakura: {
    light: ['#db2777', '#a31d59', '#db2777', '#db277712'],
    dark: ['#f472b6', '#f9a8d4', '#db2777', '#f472b61a'],
    soft: '#fff7fb',
    grid: '#fff0f7',
    border: '#e2e8f080'
  }
}

function validHex(value) {
  return /^#[0-9a-f]{6}$/i.test(String(value || ''))
}

function mixHex(value, target, weight) {
  if (!validHex(value) || !validHex(target)) return value
  const parse = (hex) => [1, 3, 5].map((start) => parseInt(hex.slice(start, start + 2), 16))
  const first = parse(value)
  const second = parse(target)
  const channels = first.map((channel, index) => Math.round(channel * (1 - weight) + second[index] * weight))
  return '#' + channels.map((channel) => channel.toString(16).padStart(2, '0')).join('')
}

function accentFromSettings(settings, override) {
  const choice = override || settings.accent_preset || 'mochi'
  if (choice === 'custom' && validHex(settings.accent_light)) {
    const light = settings.accent_light
    const solid = light
    return {
      light: [light, mixHex(light, '#000000', 0.12), solid, `${light}18`],
      dark: [
        validHex(settings.accent_dark) ? settings.accent_dark : (settings.accent_preset_dark === 'custom' && validHex(settings.accent_dark) ? settings.accent_dark : light),
        validHex(settings.accent_dark) ? mixHex(settings.accent_dark, '#ffffff', 0.12) : mixHex(light, '#ffffff', 0.2),
        solid,
        `${validHex(settings.accent_dark) ? settings.accent_dark : light}1a`
      ],
      soft: '#f8fafc',
      grid: '#f1f5f9',
      border: '#e2e8f080'
    }
  }
  return MOCHI_ACCENTS[choice] || MOCHI_ACCENTS.mochi
}

function applyAccentVariables(theme, override) {
  const settings = theme?.settings || {}
  const preset = accentFromSettings(settings, override)
  const root = document.documentElement
  root.style.setProperty('--mo-accent', preset.light[0])
  root.style.setProperty('--mo-accent-hover', preset.light[1])
  root.style.setProperty('--mo-accent-solid', preset.light[2])
  root.style.setProperty('--mo-accent-soft', preset.light[3])
  root.style.setProperty('--mo-accent-dark', preset.dark[0])
  root.style.setProperty('--mo-accent-dark-hover', preset.dark[1])
  root.style.setProperty('--mo-accent-dark-solid', preset.dark[2])
  root.style.setProperty('--mo-accent-dark-soft', preset.dark[3])
  root.style.setProperty('--mo-soft-light', preset.soft)
  root.style.setProperty('--mo-grid-light', preset.grid)
  root.style.setProperty('--mo-border-light', preset.border)
}

export function applySiteTheme(theme) {
  const source = theme && theme.id ? theme : { id: 'theme-mochi', settings: {} }
  document.documentElement.dataset.siteTheme = source.id
  const settings = source.settings || {}
  const root = document.documentElement
  root.dataset.moGrid = String(settings.grid_background !== false)
  root.dataset.moMotion = settings.motion || 'full'
  try {
    if (!localStorage.getItem('blog_theme') && ['light', 'dark', 'system'].includes(settings.color_scheme)) {
      state.themePreference = settings.color_scheme
      state.theme = resolvedTheme(settings.color_scheme)
      root.setAttribute('data-theme', state.theme)
      root.setAttribute('data-theme-preference', state.themePreference)
    }
  } catch {
    /* 浏览器禁读本地存储时保持系统偏好 */
  }
  root.style.setProperty('--mo-reading-size', settings.body_size === 'small' ? '15px' : settings.body_size === 'large' || settings.body_size === 'comfortable' ? '18px' : '16px')
  let storedAccent = ''
  try {
    storedAccent = localStorage.getItem('mochi.accent-preset') || ''
  } catch {
    storedAccent = ''
  }
  applyAccentVariables(source, storedAccent || '')
}

export function applyPreviewAccent(choice) {
  const source = state.site.theme || { settings: {} }
  applyAccentVariables(source, choice)
  try {
    if (choice === 'default' || !choice) localStorage.removeItem('mochi.accent-preset')
    else localStorage.setItem('mochi.accent-preset', choice)
  } catch {
    /* 浏览器禁写本地存储时仍然即时生效 */
  }
}

export function applyTheme(preference) {
  const next = ['light', 'dark', 'system'].includes(preference) ? preference : 'system'
  state.themePreference = next
  state.theme = resolvedTheme(next)
  document.documentElement.setAttribute('data-theme', state.theme)
  document.documentElement.setAttribute('data-theme-preference', next)
  localStorage.setItem('blog_theme', next)
}

if (systemTheme) {
  const syncSystemTheme = () => {
    if (state.themePreference !== 'system') return
    state.theme = resolvedTheme('system')
    document.documentElement.setAttribute('data-theme', state.theme)
  }
  if (systemTheme.addEventListener) systemTheme.addEventListener('change', syncSystemTheme)
  else systemTheme.addListener?.(syncSystemTheme)
}

let toastTimer = null

export function toast(message, type = 'info') {
  if (state.toasts.some((item) => item.message === message && item.type === type)) {
    return
  }
  const id = Date.now() + Math.random()
  state.toasts.push({ id, message, type })
  if (state.toasts.length > 4) {
    state.toasts = state.toasts.slice(-4)
  }
  setTimeout(() => {
    state.toasts = state.toasts.filter((t) => t.id !== id)
  }, 2600)
}

export function hasPermission(code) {
  if (!code) return false
  return Array.isArray(state.user?.permissions) && state.user.permissions.includes(code)
}

export function hasAnyPermission(codes) {
  return Array.isArray(codes) && codes.some((code) => hasPermission(code))
}

export function isAdmin() {
  return state.user?.role === 'ADMIN' || hasPermission('system:admin')
}
