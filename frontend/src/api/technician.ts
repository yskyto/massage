import request from './request'

/**
 * 技师端接口（client-service BFF）：入驻 / 资料 / 资质 / 时段 / 在线状态 / 信用分。
 * 身份：C 端登录态 token → userId → 真实手机号 → 技师定位，phone 由服务端注入。
 */

/** 技师信息（后端 TechnicianDTO） */
export interface TechnicianInfo {
  id: number
  phone: string
  nickname: string
  avatar?: string
  realName?: string
  skillTags?: string[]
  introduce?: string
  cityCode?: string
  /** 审核状态：0 待审核 / 1 通过 / 4 驳回 */
  status: number
  creditScore?: number
  avgScore?: number
  /** 在线状态：0 离线 / 1 空闲 / 2 服务中 */
  onlineStatus?: number
  commissionRatio?: number
  qualifications?: Qualification[]
  album?: string[]
  schedule?: Schedule[]
  createTime?: string
}

/** 资质材料 */
export interface Qualification {
  id: number
  /** 1 身份证 / 2 健康证 / 3 技能证书 */
  type: number
  fileUrl: string
  status?: number
  remark?: string
}

/** 可接时段（按具体日期） */
export interface Schedule {
  date: string
  startTime: string
  endTime: string
}

/** 信用分 */
export interface TechnicianCredit {
  creditScore: number
  logs?: { changeScore: number; reason: string; createTime?: string }[]
}

/** 入驻申请入参 */
export interface TechnicianApplyPayload {
  /** 手机号（入驻身份标识；G 阶段免登录申请，请求体直接携带） */
  phone?: string
  nickname: string
  realName: string
  idCard: string
  healthCertUrl?: string
  skillTags: string[]
  introduce?: string
  cityCode: string
  avatar?: string
  qualifications: QualificationSave[]
}

/** 资料维护入参 */
export interface TechnicianProfilePayload {
  introduce?: string
  skillTags?: string[]
  album?: string[]
  avatar?: string
}

/** 资质保存 */
export interface QualificationSave {
  type: number
  fileUrl: string
}

/** 时段保存 */
export interface ScheduleSave {
  date: string
  startTime: string
  endTime: string
}

/** 技师登录结果（后端 TechnicianLoginDTO） */
export interface TechnicianLoginResult {
  token: string
  technician: TechnicianInfo
}

/** 下发登录验证码（技师域 mock：直接返回验证码，开发期回填即可） */
export function sendTechSmsCode(phone: string) {
  return request.post<string>('/client-service/client/technician/sms-code', null, { params: { phone } })
}

/** 技师登录：验证码 → 技师 JWT；成功由调用方存入 techToken */
export function techLogin(phone: string, smsCode: string) {
  return request.post<TechnicianLoginResult>('/client-service/client/technician/login', { phone, smsCode })
}

/** 当前技师信息 */
export function getTechnicianMe() {
  return request.get<TechnicianInfo | null>('/client-service/client/technician/me')
}

/** 入驻申请（免登录：手机号 + 验证码；smsCode 由调用方传入） */
export function applyTechnician(payload: TechnicianApplyPayload, smsCode: string) {
  return request.post<TechnicianInfo>('/client-service/client/technician/apply', payload, { params: { smsCode } })
}

/** 资料维护 */
export function updateTechnicianProfile(payload: TechnicianProfilePayload) {
  return request.put<TechnicianInfo>('/client-service/client/technician/profile', payload)
}

/** 资质列表 */
export function getQualifications() {
  return request.get<Qualification[]>('/client-service/client/technician/qualifications')
}

/** 补交资质 */
export function addQualifications(list: QualificationSave[]) {
  return request.post<Qualification[]>('/client-service/client/technician/qualifications', list)
}

/** 时段列表 */
export function getSchedule() {
  return request.get<Schedule[]>('/client-service/client/technician/schedule')
}

/** 全量覆盖时段 */
export function updateSchedule(list: ScheduleSave[]) {
  return request.put<void>('/client-service/client/technician/schedule', list)
}

/** 在线状态：0 离线 / 1 空闲 / 2 服务中 */
export function updateOnlineStatus(status: number) {
  return request.put<void>('/client-service/client/technician/online-status', { status })
}

/** 信用分 */
export function getCredit() {
  return request.get<TechnicianCredit>('/client-service/client/technician/credit')
}

// ==================== 订单工作台（C8：待接单 / 接单 / 拒单 / 履约 / GPS） ====================

/** 技师端订单（复用后端 OrderDTO） */
export interface TechOrder {
  id: number
  orderNo?: string
  serviceItemId?: number
  serviceName?: string
  serviceDuration?: number
  /** 金额（元） */
  totalAmount?: number
  payAmount?: number
  /** 状态：0 待支付 / 1 待接单 / 2 已接单 / 3 出发 / 4 到达 / 5 服务中 / 7 待评价 / 8 已完成 / 9 已取消 */
  orderStatus?: number
  /** 下单类型：null=智能派单 / 有值=用户自选该技师 */
  technicianId?: number | null
  bookDate?: string
  bookStart?: string
  bookEnd?: string
  /** 上门地址/联系人快照 */
  addressSnapshot?: string
  contactName?: string
  contactPhone?: string
  remark?: string
  commissionRatio?: number
  completeTime?: string
  createTime?: string
}

/** 技师订单分页（与 admin 同结构：list 为 OrderDTO 数组） */
export interface TechOrderPage {
  total: number
  list: TechOrder[]
}

/** 技师订单分组查询 */
export function fetchTechnicianOrders(statusGroup: 'pending' | 'processing' | 'history', page = 1, size = 20) {
  return request.get<TechOrderPage>(
    `/client-service/client/technician/orders?statusGroup=${statusGroup}&page=${page}&size=${size}`
  )
}

/** 接单 */
export function acceptOrder(id: number) {
  return request.post<TechOrder>(`/client-service/client/technician/order/${id}/accept`)
}

/** 拒单 */
export function rejectOrder(id: number) {
  return request.post<TechOrder>(`/client-service/client/technician/order/${id}/reject`)
}

/** 履约节点：depart / arrive / start_service / finish_service */
export function fulfillOrder(id: number, eventType: 'depart' | 'arrive' | 'start_service' | 'finish_service') {
  return request.post<TechOrder>(`/client-service/client/technician/order/${id}/fulfill`, { eventType })
}

/** GPS 坐标上报（WGS-84） */
export function reportLocation(id: number, lat: number, lng: number) {
  return request.post<void>(`/client-service/client/technician/order/${id}/location`, { lat, lng })
}

/** 技师订单详情（含地址/联系人快照） */
export function getTechnicianOrderDetail(id: number) {
  return request.get<TechOrder>(`/client-service/client/technician/order/${id}`)
}

/** 加钟：服务中订单追加时长（技师端发起）→ 生成加钟子订单待支付 */
export function extendTechOrder(id: number, addMinutes: number) {
  return request.post<TechOrder>(`/client-service/client/technician/order/${id}/extend`, { addMinutes })
}

/** 结算池余额（已完成订单解冻合计，元） */
export function getSettleSummary() {
  return request.get<number>('/client-service/client/technician/settle-summary')
}
