import { defineStore } from 'pinia'
import { ref } from 'vue'

/** 管理端账号信息 */
export interface AdminUserInfo {
  id: number
  username: string
  realName?: string
  userType: number
  agentId?: number
  /** 归属组织 ID（数据权限主依据） */
  orgId?: number
  /** 归属组织名称 */
  orgName?: string
  /** 归属城市编码（兼容保留） */
  cityCode?: string
  /** 角色编码：super_admin / agent_admin / cs_admin */
  roleCode?: string
  /** 角色名称 */
  roleName?: string
  /** 数据范围：0全部数据 1本组织及子组织 2仅本组织 3仅本人 */
  dataScope?: number
  /** 角色拥有的权限点编码（菜单渲染） */
  permCodes?: string[]
}

/** 管理端登录态（独立于 C 端 token） */
export const useAppStore = defineStore('app', () => {
  const token = ref<string>('')
  const adminInfo = ref<AdminUserInfo | null>(null)

  function setToken(t: string) {
    token.value = t
    localStorage.setItem('massage_admin_token', t)
  }

  function setAdminInfo(info: AdminUserInfo) {
    adminInfo.value = info
    localStorage.setItem('massage_admin_info', JSON.stringify(info))
  }

  function clearToken() {
    token.value = ''
    adminInfo.value = null
    localStorage.removeItem('massage_admin_token')
    localStorage.removeItem('massage_admin_info')
  }

  function restore() {
    token.value = localStorage.getItem('massage_admin_token') || ''
    const raw = localStorage.getItem('massage_admin_info')
    if (raw) {
      try {
        adminInfo.value = JSON.parse(raw) as AdminUserInfo
      } catch {
        adminInfo.value = null
      }
    }
  }

  /** 功能权限判断：当前账号是否拥有某权限点 */
  function hasPerm(perm: string) {
    return adminInfo.value?.permCodes?.includes(perm) ?? false
  }

  return { token, adminInfo, setToken, setAdminInfo, clearToken, restore, hasPerm }
})
