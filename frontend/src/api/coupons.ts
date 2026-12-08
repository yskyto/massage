import request from './request'

/** 券模板（领券中心） */
export interface CouponTemplate {
  id: number
  name: string
  couponType: number
  value: number
  threshold: number
  totalCount: number
  perUserLimit: number
  validFrom: string
  validTo: string
  status: number
  remark?: string
  claimedCount?: number
}

/** 用户券（我的券 / 下单选券） */
export interface UserCoupon {
  id: number
  templateId?: number
  userId?: number
  name: string
  couponType: number
  value: number
  threshold: number
  status: number
  validFrom: string
  validTo: string
  usedOrderId?: number
  usedTime?: string
  createTime?: string
}

export const COUPON_TYPE_TEXT: Record<number, string> = { 1: '新人券', 2: '满减券', 3: '折扣券' }
export const USER_COUPON_STATUS_TEXT: Record<number, string> = { 0: '未使用', 1: '已使用', 2: '已过期' }

/** 领券中心：可领列表 */
export function fetchClaimableCoupons() {
  return request.get<CouponTemplate[]>('/client-service/client/coupons/claimable')
}

/** 领取 */
export function claimCoupon(id: number) {
  return request.post<UserCoupon>(`/client-service/client/coupons/${id}/claim`, {})
}

/** 我的券 */
export function fetchMyCoupons(status?: number) {
  return request.get<UserCoupon[]>('/client-service/client/coupons/mine', { params: { status } })
}

/** 下单选券：可用券（按金额门槛过滤） */
export function fetchUsableCoupons(amount: number) {
  return request.get<UserCoupon[]>('/client-service/client/coupons/usable', { params: { amount } })
}

/** 优惠金额换算（与后端口径一致） */
export function couponDiscount(c: UserCoupon, amount: number) {
  if (c.couponType === 3) return Math.round(amount * (1 - c.value) * 100) / 100
  return Math.min(c.value, amount)
}
