/**
 * 管理后台共享字典（原分散在各视图的重复 map 统一收敛于此）
 */

/** 账号类型：0 平台运营 / 1 代理商 / 2 客服 */
export const userTypeMap: Record<number, string> = { 0: '平台运营', 1: '代理商', 2: '客服' }

/** 数据范围：0 全部数据 / 1 本组织及子组织 / 2 仅本组织 / 3 仅本人 */
export const dataScopeMap: Record<number, string> = {
  0: '全部数据',
  1: '本组织及子组织',
  2: '仅本组织',
  3: '仅本人'
}

/** 组织类型：1 总部 / 2 大区 / 3 城市 / 4 片区 */
export const orgTypeMap: Record<number, string> = { 1: '总部', 2: '大区', 3: '城市', 4: '片区' }

/** 权限类型：1 菜单 / 2 操作按钮 / 3 接口 */
export const permTypeMap: Record<number, string> = { 1: '菜单', 2: '操作/按钮', 3: '接口' }

/** 订单状态 */
export const orderStatusMap: Record<number, string> = {
  0: '待支付',
  1: '待接单',
  2: '已接单',
  3: '技师出发',
  4: '已到达',
  5: '服务中',
  6: '已完成',
  7: '已取消',
  8: '退款中'
}

/** 数据范围名称（undefined → 占位） */
export function dataScopeName(s?: number): string {
  return s === undefined ? '—' : (dataScopeMap[s] ?? '—')
}

/** 账号类型名称 */
export function userTypeName(t: number): string {
  return userTypeMap[t] ?? String(t)
}
