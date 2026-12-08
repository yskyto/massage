import request from './request'

/** 用户信息（后端 UserDTO） */
export interface UserInfo {
  id: number
  phone: string
  nickname: string
  avatar?: string
  realNameStatus: number
  createTime?: string
}

/** 登录/注册返回 */
export interface LoginResult {
  token: string
  user: UserInfo
}

/** 上门地址 */
export interface Address {
  id: number
  cityCode: string
  addressDetail: string
  longitude?: number
  latitude?: number
  contactName: string
  contactPhone: string
  isDefault: number
  createTime?: string
}

/** 地址新增/编辑入参 */
export interface AddressPayload {
  cityCode: string
  addressDetail: string
  longitude?: number
  latitude?: number
  contactName: string
  contactPhone: string
  isDefault?: number
}

// ---------- 认证（client-service BFF 门面，业务在 user-service） ----------

/** 发送验证码：开发期 mock 直接返回验证码 */
export function sendSmsCode(phone: string) {
  return request.post<string>('/client-service/client/account/sms-code', { phone })
}

/** 注册并自动登录 */
export function register(phone: string, smsCode: string) {
  return request.post<LoginResult>('/client-service/client/account/register', { phone, smsCode })
}

/** 验证码登录 */
export function login(phone: string, smsCode: string) {
  return request.post<LoginResult>('/client-service/client/account/login', { phone, smsCode })
}

/** 当前登录用户 */
export function getMe() {
  return request.get<UserInfo>('/client-service/client/account/me')
}

/** 实名认证 */
export function realAuth(realName: string, idCard: string) {
  return request.post<UserInfo>('/client-service/client/account/real-auth', { realName, idCard })
}

// ---------- 地址管理（client-service BFF 门面） ----------

export function listAddresses() {
  return request.get<Address[]>('/client-service/client/address/list')
}

export function addAddress(payload: AddressPayload) {
  return request.post<Address>('/client-service/client/address', payload)
}

export function updateAddress(id: number, payload: AddressPayload) {
  return request.put<Address>(`/client-service/client/address/${id}`, payload)
}

export function deleteAddress(id: number) {
  return request.delete<void>(`/client-service/client/address/${id}`)
}
