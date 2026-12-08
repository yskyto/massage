import request from './request'
import type { OrderDTO } from './order'

/** client-service 聚合的订单详情（订单 + 用户 + 技师 + 优惠券） */
export interface ClientOrderDetail {
  order: OrderDTO | null
  user: Record<string, unknown> | null
  technician: {
    id: number
    nickname?: string
    realName?: string
    avatar?: string
    avgScore?: number
    orderCount?: number
    onlineStatus?: number
  } | null
  coupon: Record<string, unknown> | null
}

/** 客户端聚合接口：订单详情页数据（BFF 一次聚合 4 个功能服务） */
export function fetchClientOrder(id: number) {
  return request.get<ClientOrderDetail>(`/client-service/client/order/${id}`)
}

// ---------- C 端浏览聚合（ClientBrowseController，无需登录） ----------

export interface BannerItem {
  id: number
  bannerName: string
  imageUrl: string
  linkType: number
  linkUrl?: string
  sort: number
  status: number
}

export interface CategoryItem {
  id: number
  name: string
  icon?: string
  sort?: number
  status: number
}

export interface ServiceItem {
  id: number
  categoryId: number
  categoryName?: string
  name: string
  durationMin: number
  price: number
  introduce?: string
  status: number
}

export interface ScheduleSlot {
  date?: string
  startTime?: string
  endTime?: string
}

export interface TechnicianBrief {
  id: number
  phone?: string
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
  status: number
  creditScore?: number
  avgScore?: number
  orderCount?: number
  reviewCount?: number
  likeCount?: number
  onlineStatus?: number
  storeId?: number
  storeName?: string
  storeAddress?: string
  album?: string[]
  schedule?: ScheduleSlot[]
  serviceItems?: ServiceItem[]
  qualificationBadges?: string[]
  createTime?: string
}

/** 限时秒杀配置（首页"限时特惠"） */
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
}

/** 优选门店（首页门店卡） */
export interface StoreItem {
  id: number
  storeName: string
  storeType?: number
  cityCode: string
  rating?: number
  orderCount?: number
  technicianCount?: number
  address?: string
  status: number
}

export interface HomeData {
  banners: BannerItem[]
  seckills: SeckillItem[]
  categories: CategoryItem[]
  hotItems: ServiceItem[]
  recommended: TechnicianBrief[]
  express: TechnicianBrief[]
  stores: StoreItem[]
}

export interface TechnicianPage {
  total: number
  records: TechnicianBrief[]
}

export interface CityItem {
  cityCode: string
  cityName: string
}

/** 首页聚合：Banner + 分类 + 热门项目 + 推荐技师 */
export function fetchHome(cityCode?: string) {
  return request.get<HomeData>('/client-service/client/home', {
    params: { cityCode: cityCode || undefined }
  })
}

/** C 端技师列表：城市 / 技能标签 / 排序(rating|recommend) / 分页 */
export function fetchTechnicians(params: {
  cityCode?: string
  skillTag?: string
  sort?: string
  page?: number
  size?: number
}) {
  return request.get<TechnicianPage>('/client-service/client/technicians', { params })
}

/** 技师详情 */
export function fetchTechnicianDetail(id: number) {
  return request.get<TechnicianBrief>(`/client-service/client/technicians/${id}`)
}

/** 已开通城市 */
export function fetchCities() {
  return request.get<CityItem[]>('/client-service/client/cities')
}
