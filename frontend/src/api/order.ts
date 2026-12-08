import request from './request'

/** 订单 DTO（trade-service OrderDTO 全字段对齐） */
export interface OrderDTO {
  id: number
  orderNo: string
  userId: number
  technicianId?: number
  storeId?: number
  serviceItemId: number
  serviceName: string
  categoryId?: number
  durationMin: number
  cityCode: string
  orderType?: number
  bookDate: string
  bookStart: string
  bookEnd: string
  addressSnapshot: string
  contactName: string
  contactPhone: string
  totalAmount: number
  couponAmount: number
  payAmount: number
  commissionRatio?: number
  orderStatus: number
  payStatus: number
  payTime?: string
  transactionNo?: string
  cancelReason?: string
  cancelTime?: string
  cancelFee: number
  refundStatus?: number
  refundAmount: number
  refundTime?: string
  evaluateStatus?: number
  completeTime?: string
  finishTime?: string
  remark?: string
  createTime: string
}

/** 订单状态文案与分组 */
export const ORDER_STATUS_TEXT: Record<number, string> = {
  0: '待支付',
  1: '待接单',
  2: '已接单',
  3: '技师出发',
  4: '技师到达',
  5: '服务中',
  7: '待评价',
  8: '已完成',
  9: '已取消',
  10: '退款中',
  11: '已退款'
}

/** 订单列表聚合项（订单 + 技师） */
export interface MineOrderVO {
  order: OrderDTO
  technician: { id: number; nickname?: string; realName?: string; avatar?: string; avgScore?: number; onlineStatus?: number } | null
}

export interface PageResult<T> {
  total: number
  list: T[]
}

export interface PricePreview {
  serviceItemId: number
  serviceName: string
  durationMin: number
  totalAmount: number
  couponAmount: number
  payAmount: number
}

export interface ReviewItem {
  id: number
  orderId: number
  technicianId: number
  userId: number
  score: number
  content?: string
  imgUrls?: string[]
  isAnonymous: number
  createTime: string
}

export interface ReviewPage {
  total: number
  list: ReviewItem[]
}

/** 价格试算（couponId 可选：E1 带券试算，需要登录） */
export function previewPrice(serviceItemId: number, couponId?: number) {
  return request.post<PricePreview>('/client-service/client/order/preview', { serviceItemId, couponId })
}

/** 下单（technicianId 空 = 智能派单；couponId 可选） */
export function createOrder(data: {
  serviceItemId: number
  technicianId?: number
  bookDate: string
  bookStart: string
  cityCode: string
  addressSnapshot: string
  contactName: string
  contactPhone: string
  remark?: string
  couponId?: number
}) {
  return request.post<OrderDTO>('/client-service/client/order/create', data)
}

/** 模拟支付确认 */
export function payAck(id: number) {
  return request.post<OrderDTO>(`/client-service/client/order/${id}/pay-ack`, {})
}

/** 取消订单 */
export function cancelOrder(id: number, reason?: string) {
  return request.post<OrderDTO>(`/client-service/client/order/${id}/cancel`, { reason })
}

/** 加钟：服务中订单追加时长（C 端用户发起）→ 生成加钟子订单待支付 */
export function extendOrder(id: number, addMinutes: number) {
  return request.post<OrderDTO>(`/client-service/client/order/${id}/extend`, { addMinutes })
}

/** 我的订单（状态 Tab 筛选） */
export function fetchMyOrders(params: { orderStatus?: number; page?: number; size?: number }) {
  return request.get<PageResult<MineOrderVO>>('/client-service/client/orders', { params })
}

/** 提交评价 */
export function submitReview(id: number, data: { score: number; content?: string; imgUrls?: string[]; isAnonymous?: number }) {
  return request.post<ReviewItem>(`/client-service/client/order/${id}/review`, data)
}

/** 订单评价查询 */
export function fetchOrderReview(id: number) {
  return request.get<ReviewItem | null>(`/client-service/client/order/${id}/review`)
}

/** 技师评价分页 */
export function fetchTechnicianReviews(technicianId: number, params?: { page?: number; size?: number }) {
  return request.get<ReviewPage>(`/client-service/client/technician/${technicianId}/reviews`, { params })
}

/** 资金流水 DTO（担保冻结/解冻/退款审计） */
export interface FundFlow {
  id: number
  orderId: number
  userId: number
  technicianId?: number
  flowType: number
  amount: number
  balance: number
  remark?: string
  createTime: string
}

/** 资金流水类型文案 */
export const FUND_FLOW_TYPE_TEXT: Record<number, string> = {
  1: '支付冻结',
  2: '完成解冻',
  3: '取消退款',
  4: '超时退款',
  5: '违约金',
  6: '售后退款'
}

/** 订单资金流水 */
export function fetchFundFlows(id: number) {
  return request.get<FundFlow[]>(`/client-service/client/order/${id}/fund-flows`)
}

/** 评价/头像图片上传（本地上传暂代 OSS，返回可访问 URL） */
export function uploadImage(file: File) {
  const form = new FormData()
  form.append('file', file)
  return request.post<{ url: string }>('/client-service/client/files/upload', form, {
    headers: { 'Content-Type': 'multipart/form-data' }
  })
}

/** 退款申请单 DTO（D3） */
export interface RefundApplication {
  id: number
  orderId: number
  orderNo?: string
  userId?: number
  technicianId?: number
  amount: number
  reason?: string
  status: number
  auditName?: string
  auditTime?: string
  auditRemark?: string
  createTime?: string
}

export const REFUND_STATUS_TEXT: Record<number, string> = {
  0: '审核中',
  1: '退款成功',
  2: '已驳回',
  3: '已撤销'
}

/** 发起退款申请（仅本人，服务完成订单） */
export function applyRefund(id: number, data: { reason: string; amount?: number }) {
  return request.post<RefundApplication>(`/client-service/client/order/${id}/refund-apply`, data)
}

/** 订单退款申请查询（无则 null） */
export function fetchRefundApplication(id: number) {
  return request.get<RefundApplication | null>(`/client-service/client/order/${id}/refund-application`)
}
