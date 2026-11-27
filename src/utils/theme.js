// 全局主题（暗色/亮色）切换
// 通过 <html class="dark"> 启用 src/assets/styles/theme-dark.scss
const STORAGE_KEY = 'sks-theme-mode' // auto | dark | light

const media = typeof window !== 'undefined' && window.matchMedia
  ? window.matchMedia('(prefers-color-scheme: dark)')
  : null

export function getThemeMode() {
  const mode = localStorage.getItem(STORAGE_KEY)
  if (mode === 'dark' || mode === 'light' || mode === 'auto') return mode
  // 默认亮色主题
  return 'light'
}

export function isDarkMode(mode) {
  const m = mode || getThemeMode()
  if (m === 'dark') return true
  if (m === 'light') return false
  return !!(media && media.matches)
}

export function applyTheme(mode) {
  const dark = isDarkMode(mode)
  document.documentElement.classList.toggle('dark', dark)
  document.documentElement.style.colorScheme = dark ? 'dark' : 'light'
  return dark
}

export function setThemeMode(mode) {
  localStorage.setItem(STORAGE_KEY, mode)
  return applyTheme(mode)
}

export function toggleTheme() {
  return setThemeMode(isDarkMode() ? 'light' : 'dark')
}

// 启动时应用；auto 模式下跟随系统实时切换
export function initTheme() {
  const dark = applyTheme(getThemeMode())
  if (media) {
    const handler = () => {
      if (getThemeMode() === 'auto') applyTheme('auto')
    }
    if (media.addEventListener) {
      media.addEventListener('change', handler)
    } else if (media.addListener) {
      media.addListener(handler)
    }
  }
  return dark
}
