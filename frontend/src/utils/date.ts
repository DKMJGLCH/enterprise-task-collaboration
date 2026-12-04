import dayjs from 'dayjs'
import relativeTime from 'dayjs/plugin/relativeTime'
import 'dayjs/locale/zh-cn'

dayjs.extend(relativeTime)
dayjs.locale('zh-cn')

export function formatDate(value?: string | null, pattern = 'YYYY-MM-DD'): string {
  if (!value) return '—'
  return dayjs(value).format(pattern)
}

export function formatDateTime(value?: string | null, pattern = 'YYYY-MM-DD HH:mm'): string {
  if (!value) return '—'
  return dayjs(value).format(pattern)
}

export function fromNow(value?: string | null): string {
  if (!value) return '—'
  return dayjs(value).fromNow()
}

export function isToday(value?: string | null): boolean {
  return !!value && dayjs(value).isSame(dayjs(), 'day')
}

export function greeting(): string {
  const hour = dayjs().hour()
  if (hour < 6) return '夜深了'
  if (hour < 11) return '早上好'
  if (hour < 14) return '中午好'
  if (hour < 18) return '下午好'
  return '晚上好'
}

export function todayLongLabel(): string {
  return dayjs().format('M月D日 dddd')
}

export function dueLabel(dueDate?: string | null, overdue = false): string {
  if (!dueDate) return '未设置'
  const target = dayjs(dueDate)
  if (target.isSame(dayjs(), 'day')) return `今天 ${target.format('HH:mm')}`
  if (target.isSame(dayjs().add(1, 'day'), 'day')) return `明天 ${target.format('HH:mm')}`
  if (overdue) return `已逾期 ${Math.abs(target.startOf('day').diff(dayjs().startOf('day'), 'day'))} 天`
  return target.format('MM月DD日')
}
