import request from './request'
import type { AdminUserInfo } from '@/stores/app'

/** 管理端登录返回 */
export interface AdminLoginResult {
  token: string
  user: AdminUserInfo
}

/** 管理端登录（admin-service 领域内认证：massage_admin 库） */
export function adminLogin(username: string, password: string) {
  return request.post<AdminLoginResult>('/admin-service/admin/auth/login', { username, password })
}

/** 当前会话（刷新页面恢复账号与权限信息） */
export function adminMe() {
  return request.get<AdminUserInfo>('/admin-service/admin/auth/me')
}

/** 退出登录 */
export function adminLogout() {
  return request.post<void>('/admin-service/admin/auth/logout')
}
