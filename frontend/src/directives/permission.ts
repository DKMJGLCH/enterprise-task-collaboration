import type { Directive } from 'vue'
import { useAuthStore } from '@/stores/auth'

type PermissionValue = string | string[]

function canAccess(value: PermissionValue): boolean {
  const auth = useAuthStore()
  const list = Array.isArray(value) ? value : [value]
  return list.every((permission) => auth.hasPermission(permission))
}

export const permissionDirective: Directive<HTMLElement, PermissionValue> = {
  mounted(el, binding) {
    if (!canAccess(binding.value)) {
      el.parentNode?.removeChild(el)
    }
  },
}
