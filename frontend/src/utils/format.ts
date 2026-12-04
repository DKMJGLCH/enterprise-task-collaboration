const AVATAR_GRADIENTS = [
  ['#6366f1', '#818cf8'],
  ['#0ea5e9', '#22d3ee'],
  ['#f59e0b', '#f97316'],
  ['#10b981', '#34d399'],
  ['#ec4899', '#f472b6'],
  ['#8b5cf6', '#a78bfa'],
  ['#14b8a6', '#2dd4bf'],
]

export function initials(name?: string | null): string {
  if (!name) return '?'
  const trimmed = name.trim()
  if (!trimmed) return '?'
  if (/[\u4e00-\u9fa5]/.test(trimmed)) {
    return trimmed.slice(-2)
  }
  const parts = trimmed.split(/\s+/).filter(Boolean)
  if (parts.length > 1) {
    return (parts[0][0] + parts[1][0]).toUpperCase()
  }
  return trimmed.slice(0, 2).toUpperCase()
}

export function avatarGradient(seed?: string | number | null): string {
  const key = String(seed ?? 'x')
  let hash = 0
  for (let i = 0; i < key.length; i += 1) {
    hash = (hash * 31 + key.charCodeAt(i)) % 997
  }
  const [from, to] = AVATAR_GRADIENTS[hash % AVATAR_GRADIENTS.length]
  return `linear-gradient(135deg, ${from}, ${to})`
}

export function formatFileSize(bytes?: number | null): string {
  if (!bytes || bytes <= 0) return '0 B'
  const units = ['B', 'KB', 'MB', 'GB']
  let value = bytes
  let index = 0
  while (value >= 1024 && index < units.length - 1) {
    value /= 1024
    index += 1
  }
  return `${value >= 10 || index === 0 ? Math.round(value) : value.toFixed(1)} ${units[index]}`
}

export function fileExtension(name?: string | null): string {
  if (!name) return 'file'
  const dot = name.lastIndexOf('.')
  if (dot < 0) return 'file'
  return name.slice(dot + 1).toLowerCase()
}

export function prettyJson(value?: string | null): string {
  if (!value) return '—'
  try {
    return JSON.stringify(JSON.parse(value), null, 2)
  } catch {
    return value
  }
}

export function clip(value: string, max = 80): string {
  return value.length > max ? `${value.slice(0, max)}…` : value
}

export function percent(value: number, total: number): number {
  if (!total) return 0
  return Math.round((value / total) * 100)
}
