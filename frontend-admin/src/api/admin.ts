import request from './request'

// ---------- 组织架构（admin-service 领域，massage_admin.t_sys_org） ----------

export interface OrgNode {
  id: number
  parentId: number
  orgCode: string
  orgName: string
  orgType: number
  cityCode?: string
  leader?: string
  leaderPhone?: string
  sort: number
  status: number
  createTime?: string
  children?: OrgNode[]
}

export interface OrgPayload {
  parentId?: number
  orgCode?: string
  orgName?: string
  orgType?: number
  cityCode?: string
  leader?: string
  leaderPhone?: string
  sort?: number
  status?: number
}

export function fetchOrgTree() {
  return request.get<OrgNode[]>('/admin-service/admin/orgs/tree')
}

export function fetchOrgTreeEnabled() {
  return request.get<OrgNode[]>('/admin-service/admin/orgs/enabled')
}

export function createOrg(payload: OrgPayload) {
  return request.post<OrgNode>('/admin-service/admin/orgs', payload)
}

export function updateOrg(id: number, payload: OrgPayload) {
  return request.put<OrgNode>(`/admin-service/admin/orgs/${id}`, payload)
}

export function updateOrgStatus(id: number, status: number) {
  return request.put<void>(`/admin-service/admin/orgs/${id}/status`, { status })
}

export function deleteOrg(id: number) {
  return request.delete<void>(`/admin-service/admin/orgs/${id}`)
}

// ---------- 权限管理（admin-service 领域，massage_admin.t_permission，树形） ----------

export interface PermTreeNode {
  id: number
  permCode: string
  permName: string
  permType: number
  parentId?: number
  path?: string
  icon?: string
  sort: number
  status: number
  createTime?: string
  children?: PermTreeNode[]
}

export interface PermPayload {
  permCode?: string
  permName?: string
  permType?: number
  parentId?: number
  path?: string
  icon?: string
  sort?: number
  status?: number
}

export function fetchPermTree() {
  return request.get<PermTreeNode[]>('/admin-service/admin/permissions/tree')
}

export function createPerm(payload: PermPayload) {
  return request.post<PermTreeNode>('/admin-service/admin/permissions', payload)
}

export function updatePerm(id: number, payload: PermPayload) {
  return request.put<PermTreeNode>(`/admin-service/admin/permissions/${id}`, payload)
}

export function updatePermStatus(id: number, status: number) {
  return request.put<void>(`/admin-service/admin/permissions/${id}/status`, { status })
}

export function deletePerm(id: number) {
  return request.delete<void>(`/admin-service/admin/permissions/${id}`)
}

// ---------- 用户管理（user-service 数据 + admin-service 鉴权） ----------

export interface AdminUserItem {
  id: number
  phone: string
  nickname: string
  realName?: string
  isRealAuth: number
  cityCode?: string
  status: number
  createTime?: string
}

export interface AdminUserPage {
  total: number
  list: AdminUserItem[]
}

export interface AdminUserDetail {
  id: number
  phone: string
  nickname: string
  avatar?: string
  realName?: string
  cityCode?: string
  isRealAuth: number
  status: number
  createTime?: string
  updateTime?: string
  addresses: Array<{ id: number; contact?: string; phone?: string; address?: string; isDefault?: number }>
}

export function pageUsers(page = 1, size = 10, phone = '') {
  return request.get<AdminUserPage>('/admin-service/admin/users', {
    params: { page, size, phone: phone || undefined }
  })
}

export function getUserDetail(id: number) {
  return request.get<AdminUserDetail>(`/admin-service/admin/users/${id}`)
}

export function updateUserStatus(id: number, status: number) {
  return request.post<void>(`/admin-service/admin/users/${id}/status`, { status })
}

// ---------- 账号管理（admin-service 领域，massage_admin） ----------

export interface AccountItem {
  id: number
  username: string
  realName?: string
  userType: number
  agentId?: number
  cityCode?: string
  orgId?: number
  orgName?: string
  storeId?: number
  status: number
  roleId?: number
  roleCode?: string
  roleName?: string
  dataScope?: number
  createTime?: string
}

export interface AccountPage {
  total: number
  list: AccountItem[]
}

export interface AccountCreatePayload {
  username: string
  password: string
  realName?: string
  userType: number
  agentId?: number
  cityCode?: string
  orgId?: number
  storeId?: number
  roleId: number
}

export interface AccountUpdatePayload {
  realName?: string
  userType: number
  agentId?: number
  cityCode?: string
  orgId?: number
  storeId?: number
  roleId: number
  status: number
}

export function pageAccounts(page = 1, size = 10, keyword = '') {
  return request.get<AccountPage>('/admin-service/admin/accounts', {
    params: { page, size, keyword: keyword || undefined }
  })
}

export function createAccount(payload: AccountCreatePayload) {
  return request.post<AccountItem>('/admin-service/admin/accounts', payload)
}

export function updateAccount(id: number, payload: AccountUpdatePayload) {
  return request.put<AccountItem>(`/admin-service/admin/accounts/${id}`, payload)
}

export function updateAccountStatus(id: number, status: number) {
  return request.put<void>(`/admin-service/admin/accounts/${id}/status`, { status })
}

export function resetPassword(id: number, newPassword: string) {
  return request.post<void>(`/admin-service/admin/accounts/${id}/reset-password`, { newPassword })
}

// ---------- 角色与权限配置（admin-service 领域，massage_admin） ----------

export interface RoleItem {
  id: number
  roleCode: string
  roleName: string
  dataScope: number
  status: number
  permCodes?: string[]
  createTime?: string
}

export interface RolePage {
  total: number
  list: RoleItem[]
}

export interface PermissionItem {
  id: number
  permCode: string
  permName: string
  permType: number
  parentId?: number
  status: number
}

export function pageRoles(page = 1, size = 10, keyword = '') {
  return request.get<RolePage>('/admin-service/admin/roles', {
    params: { page, size, keyword: keyword || undefined }
  })
}

export function listAllRoles() {
  return request.get<RoleItem[]>('/admin-service/admin/roles/all')
}

export function listPermissions() {
  return request.get<PermissionItem[]>('/admin-service/admin/permissions')
}

export function createRole(payload: { roleCode: string; roleName: string; dataScope: number }) {
  return request.post<RoleItem>('/admin-service/admin/roles', payload)
}

export function updateRole(id: number, payload: { roleName: string; dataScope: number; status: number }) {
  return request.put<RoleItem>(`/admin-service/admin/roles/${id}`, payload)
}

export function updateRoleStatus(id: number, status: number) {
  return request.put<void>(`/admin-service/admin/roles/${id}/status`, { status })
}

export function assignPermissions(id: number, permIds: number[]) {
  return request.put<void>(`/admin-service/admin/roles/${id}/permissions`, { permIds })
}

// ---------- 订单管理（trade-service 数据 + admin-service 鉴权与数据权限） ----------

export interface OrderItem {
  id: number
  orderNo: string
  userId: number
  technicianId?: number
  serviceItemId?: number
  orderStatus: number
  amount: number
  payAmount: number
  cityCode?: string
  createTime?: string
}

export interface OrderPage {
  total: number
  list: OrderItem[]
}

export function pageOrders(page = 1, size = 10, orderNo = '', orderStatus?: number) {
  return request.get<OrderPage>('/admin-service/admin/order/list', {
    params: {
      page,
      size,
      orderNo: orderNo || undefined,
      orderStatus: orderStatus === undefined || orderStatus === -1 ? undefined : orderStatus
    }
  })
}

// ---------- 技师管理（technician-service 数据 + admin-service 鉴权与数据权限） ----------

export interface QualificationItem {
  id?: number
  type: number
  fileUrl: string
  status?: number
  remark?: string
}

export interface TechnicianItem {
  id: number
  phone: string
  nickname?: string
  avatar?: string
  realName?: string
  skillTags?: string[]
  introduce?: string
  detailRich?: string
  cityCode?: string
  province?: string
  ethnicity?: string
  education?: string
  heightCm?: number
  weightKg?: number
  storeId?: number
  storeName?: string
  status: number
  creditScore?: number
  avgScore?: number
  onlineStatus?: number
  commissionRatio?: number
  createTime?: string
  qualifications?: QualificationItem[]
  album?: string[]
  schedule?: ScheduleItem[]
}

export interface ScheduleItem {
  date?: string
  startTime?: string
  endTime?: string
}

export interface TechnicianPage {
  total: number
  records: TechnicianItem[]
}

export function pageTechnicians(page = 1, size = 10, keyword = '', status?: number) {
  return request.get<TechnicianPage>('/admin-service/admin/technicians', {
    params: {
      page,
      size,
      keyword: keyword || undefined,
      status: status === undefined || status === -1 ? undefined : status
    }
  })
}

export function getTechnicianDetail(id: number) {
  return request.get<TechnicianItem>(`/admin-service/admin/technicians/${id}`)
}

export function auditTechnician(id: number, status: number, remark = '') {
  return request.post<TechnicianItem>(`/admin-service/admin/technicians/${id}/audit`, { status, remark })
}

export function getTechnicianSchedule(id: number) {
  return request.get<ScheduleItem[]>(`/admin-service/admin/technicians/${id}/schedule`)
}

export function updateTechnicianSchedule(id: number, schedule: ScheduleItem[]) {
  return request.put<void>(`/admin-service/admin/technicians/${id}/schedule`, schedule)
}

export function updateTechnicianOnlineStatus(id: number, status: number) {
  return request.post<void>(`/admin-service/admin/technicians/${id}/online-status`, { status })
}

export function bindTechnicianStore(id: number, storeId: number) {
  return request.put<void>(`/admin-service/admin/technicians/${id}/store`, { storeId })
}

/** 技师资料编辑（个人照片主图/相册/简介/技能标签，全量覆盖） */
export interface TechnicianProfilePayload {
  avatar?: string
  introduce?: string
  skillTags?: string[]
  album?: string[]
  detailRich?: string
  province?: string
  ethnicity?: string
  education?: string
  heightCm?: number
  weightKg?: number
  commissionRatio?: number
}

export function updateTechnicianProfile(id: number, payload: TechnicianProfilePayload) {
  return request.put<TechnicianItem>(`/admin-service/admin/technicians/${id}/profile`, payload)
}

/** 管理端直录技师：创建即审核通过（status=1 可上线），资质材料直接认可 */
export interface TechnicianCreatePayload {
  phone: string
  nickname?: string
  realName: string
  idCard?: string
  healthCertUrl?: string
  skillTags?: string[]
  introduce?: string
  cityCode: string
  avatar?: string
  qualifications?: QualificationItem[]
}

export function createTechnician(payload: TechnicianCreatePayload) {
  return request.post<TechnicianItem>('/admin-service/admin/technicians', payload)
}

// ---------- 文件上传（本地磁盘存储，无 OSS 临时方案） ----------
export interface FileUploadResult {
  url: string
}

export function uploadFile(file: File) {
  const fd = new FormData()
  fd.append('file', file)
  return request.post<FileUploadResult>('/admin-service/admin/files/upload', fd)
}

// ---------- Banner 运营位（ops-service 数据 + admin-service 鉴权） ----------

export interface BannerItem {
  id: number
  bannerName: string
  imageUrl: string
  linkType: number
  linkUrl?: string
  sort: number
  status: number
  createTime?: string
}

export interface BannerPayload {
  bannerName: string
  imageUrl: string
  linkType?: number
  linkUrl?: string
  sort?: number
  status?: number
}

export function listBanners() {
  return request.get<BannerItem[]>('/admin-service/admin/banners')
}

export function createBanner(payload: BannerPayload) {
  return request.post<BannerItem>('/admin-service/admin/banners', payload)
}

export function updateBanner(id: number, payload: BannerPayload) {
  return request.put<BannerItem>(`/admin-service/admin/banners/${id}`, payload)
}

export function deleteBanner(id: number) {
  return request.delete<void>(`/admin-service/admin/banners/${id}`)
}

export function updateBannerStatus(id: number, status: number) {
  return request.post<BannerItem>(`/admin-service/admin/banners/${id}/status`, { status })
}

// ---------- 限时秒杀配置（ops-service 数据 + admin-service 鉴权） ----------

export interface SeckillItem {
  id: number
  itemId: number
  itemName: string
  categoryId?: number
  categoryName?: string
  originalPrice?: number
  salePrice: number
  tagText?: string
  durationMin?: number
  imageUrl?: string
  endTime?: string
  sort: number
  status: number
  createTime?: string
}

export interface SeckillPayload {
  itemId: number
  itemName: string
  categoryId?: number
  categoryName?: string
  originalPrice?: number
  salePrice: number
  tagText?: string
  durationMin?: number
  imageUrl?: string
  endTime?: string
  sort?: number
  status?: number
}

export function listSeckills() {
  return request.get<SeckillItem[]>('/admin-service/admin/seckills')
}

export function createSeckill(payload: SeckillPayload) {
  return request.post<SeckillItem>('/admin-service/admin/seckills', payload)
}

export function updateSeckill(id: number, payload: SeckillPayload) {
  return request.put<SeckillItem>(`/admin-service/admin/seckills/${id}`, payload)
}

export function deleteSeckill(id: number) {
  return request.delete<void>(`/admin-service/admin/seckills/${id}`)
}

export function updateSeckillStatus(id: number, status: number) {
  return request.post<SeckillItem>(`/admin-service/admin/seckills/${id}/status`, { status })
}

// ---------- 服务分类 / 服务项目（technician-service 数据 + admin-service 鉴权） ----------

export interface ServiceCategoryItem {
  id: number
  categoryName?: string
  name?: string
  icon?: string
  sort?: number
  status: number
  createTime?: string
}

export interface ServiceItemRow {
  id: number
  categoryId: number
  categoryName?: string
  name: string
  durationMin: number
  price: number
  introduce?: string
  status: number
  createTime?: string
}

export interface ServiceItemPayload {
  categoryId: number
  name: string
  durationMin: number
  price: number
  introduce?: string
  status?: number
}

export function listServiceCategories(status?: number) {
  return request.get<ServiceCategoryItem[]>('/admin-service/admin/service/categories', {
    params: { status: status === undefined || status === -1 ? undefined : status }
  })
}

export function createServiceCategory(payload: { name: string; icon?: string; sort?: number; status?: number }) {
  return request.post<ServiceCategoryItem>('/admin-service/admin/service/categories', payload)
}

export function updateServiceCategory(id: number, payload: { name: string; icon?: string; sort?: number; status?: number }) {
  return request.put<ServiceCategoryItem>(`/admin-service/admin/service/categories/${id}`, payload)
}

export function listServiceItems(categoryId?: number, status?: number) {
  return request.get<ServiceItemRow[]>('/admin-service/admin/service/items', {
    params: {
      categoryId: categoryId === undefined || categoryId === -1 ? undefined : categoryId,
      status: status === undefined || status === -1 ? undefined : status
    }
  })
}

export function createServiceItem(payload: ServiceItemPayload) {
  return request.post<ServiceItemRow>('/admin-service/admin/service/items', payload)
}

export function updateServiceItem(id: number, payload: ServiceItemPayload) {
  return request.put<ServiceItemRow>(`/admin-service/admin/service/items/${id}`, payload)
}

export function updateServiceItemStatus(id: number, status: number) {
  return request.post<void>(`/admin-service/admin/service/items/${id}/status`, { status })
}

// ---------- 门店管理（technician-service 数据 + admin-service 鉴权） ----------

export interface StoreItem {
  id: number
  storeName: string
  storeType?: number
  cityCode: string
  rating?: number
  orderCount?: number
  technicianCount?: number
  orgId?: number
  address?: string
  contactName?: string
  contactPhone?: string
  status: number
  createTime?: string
}

export interface StorePayload {
  storeName: string
  cityCode: string
  orgId?: number
  address?: string
  contactName?: string
  contactPhone?: string
  status?: number
}

export function listStores(params?: { cityCode?: string; status?: number }) {
  return request.get<StoreItem[]>('/admin-service/admin/stores', { params })
}

export function createStore(payload: StorePayload) {
  return request.post<StoreItem>('/admin-service/admin/stores', payload)
}

export function updateStore(id: number, payload: StorePayload) {
  return request.put<StoreItem>(`/admin-service/admin/stores/${id}`, payload)
}

export function updateStoreStatus(id: number, status: number) {
  return request.post<void>(`/admin-service/admin/stores/${id}/status`, { status })
}

export function deleteStore(id: number) {
  return request.delete<void>(`/admin-service/admin/stores/${id}`)
}

// ---------- 省市区县字典（ops-service 数据 + admin-service 鉴权） ----------

export interface RegionItem {
  id: number
  code: string
  name: string
  level?: number
  parentCode?: string
}

export function getRegionChildren(parentCode = '') {
  return request.get<RegionItem[]>('/admin-service/admin/regions/children', { params: { parentCode } })
}

export function getRegionByCode(code: string) {
  return request.get<RegionItem>(`/admin-service/admin/regions/${code}`)
}

export function getRegionsByLevel(level: number) {
  return request.get<RegionItem[]>(`/admin-service/admin/regions/level/${level}`)
}

/** 全量城市编码→名称映射（level=2 的 342 个地级市），列表城市列显示名称用 */
let cityNameMapCache: Map<string, string> | null = null
export async function loadCityNameMap(): Promise<Map<string, string>> {
  if (cityNameMapCache) return cityNameMapCache
  const cities = await getRegionsByLevel(2)
  cityNameMapCache = new Map(cities.map((c) => [c.code, c.name]))
  return cityNameMapCache
}
export function cityNameOf(code?: string): string {
  if (!code) return '—'
  return cityNameMapCache?.get(code) || code
}

// ---------- 退款审核（D3：trade-service 数据 + admin-service 鉴权） ----------

export interface RefundApplicationItem {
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

export interface RefundPage {
  total: number
  list: RefundApplicationItem[]
}

export function pageRefunds(status?: number, page = 1, size = 10) {
  return request.get<RefundPage>('/admin-service/admin/refund/list', {
    params: {
      status: status === undefined || status === -1 ? undefined : status,
      page,
      size
    }
  })
}

export function auditRefund(id: number, action: 'approve' | 'reject', auditRemark = '') {
  return request.post<RefundApplicationItem>(`/admin-service/admin/refund/${id}/audit`, {
    action,
    auditRemark: auditRemark || undefined
  })
}

// ---------- 财务结算（D4：trade-service 数据 + admin-service 鉴权） ----------

export interface FinanceSummary {
  platformIncome: number
  technicianSettled: number
  agentIncome: number
  orderCount: number
  finishedOrderCount: number
  paidAmount: number
  refundAmount: number
  penaltyAmount: number
  frozenAmount: number
  unfrozenAmount: number
}

export interface ReconcileResult {
  balanced: boolean
  frozenAmount: number
  outflowAmount: number
  diffAmount: number
  wechat: { matched: boolean; fileDate?: string; remark?: string }
  items: string[]
}

export function fetchFinanceSummary() {
  return request.get<FinanceSummary>('/admin-service/admin/finance/summary')
}

export function runReconcile() {
  return request.get<ReconcileResult>('/admin-service/admin/finance/reconcile')
}

// ---------- 优惠券（E1：管理端模板配置） ----------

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

export interface CouponPayload {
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
}

export function fetchCoupons(params: { status?: number; page?: number; size?: number }) {
  return request.get<{ total: number; list: CouponTemplate[] }>('/admin-service/admin/coupons', { params })
}

export function createCoupon(data: CouponPayload) {
  return request.post<CouponTemplate>('/admin-service/admin/coupons', data)
}

export function updateCoupon(id: number, data: CouponPayload) {
  return request.put<CouponTemplate>(`/admin-service/admin/coupons/${id}`, data)
}

export function deleteCoupon(id: number) {
  return request.delete<null>(`/admin-service/admin/coupons/${id}`)
}

export function updateCouponStatus(id: number, status: number) {
  return request.post<CouponTemplate>(`/admin-service/admin/coupons/${id}/status`, { status })
}

// ---------- BI 看板（F1） ----------

export interface DashboardSummary {
  orderCountTotal: number
  orderCountToday: number
  orderCountYesterday: number
  gmvTotal: number
  gmvToday: number
  gmvYesterday: number
  userCount: number
  technicianCount: number
}

export interface TrendPoint {
  date: string
  orderCount: number
  gmv: number
}

export interface CityHeat {
  cityCode: string
  cityName?: string
  orderCount: number
  gmv: number
}

export interface FunnelPoint {
  step: string
  name: string
  count: number
}

export function fetchDashboardSummary() {
  return request.get<DashboardSummary>('/admin-service/admin/dashboard/summary')
}

export function fetchDashboardTrend(days = 7) {
  return request.get<TrendPoint[]>('/admin-service/admin/dashboard/trend', { params: { days } })
}

export function fetchDashboardCityHeat(top = 10) {
  return request.get<CityHeat[]>('/admin-service/admin/dashboard/city-heat', { params: { top } })
}

export function fetchDashboardFunnel() {
  return request.get<FunnelPoint[]>('/admin-service/admin/dashboard/funnel')
}
