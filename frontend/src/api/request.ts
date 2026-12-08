import axios, { type AxiosRequestConfig } from 'axios'
import { useAppStore } from '@/stores/app'

/**
 * 统一请求封装：走网关 /api 前缀，自动携带 token。
 * 后端统一返回 { code, data, message }，code === 0 时拦截器直接解包返回 data。
 */

/** 类型化的请求客户端：get/post/put/delete 直接返回解包后的 data（与拦截器行为一致） */
export interface RequestClient {
  get<T = unknown>(url: string, config?: AxiosRequestConfig): Promise<T>
  post<T = unknown>(url: string, data?: unknown, config?: AxiosRequestConfig): Promise<T>
  put<T = unknown>(url: string, data?: unknown, config?: AxiosRequestConfig): Promise<T>
  delete<T = unknown>(url: string, config?: AxiosRequestConfig): Promise<T>
}

const service = axios.create({
  baseURL: '/api',
  timeout: 15000
})

service.interceptors.request.use((config) => {
  const app = useAppStore()
  const isTechPath = (config.url || '').includes('/client-service/client/technician')
  if (isTechPath && app.techToken) {
    // 技师端接口：优先带技师 JWT（G 阶段独立登录体系）
    config.headers.Authorization = `Bearer ${app.techToken}`
  } else if (app.token) {
    config.headers.Authorization = `Bearer ${app.token}`
  }
  return config
})

service.interceptors.response.use(
  (response) => {
    const res = response.data
    // 后端 Result 包装：code === 0 表示成功
    if (res && typeof res === 'object' && 'code' in res) {
      if (res.code === 0) {
        return res.data
      }
      // 未登录 / 登录过期：清除本地 token 并回到登录页
      if (res.code === 401) {
        const app = useAppStore()
        const isTechPath = (location.href || '').includes('/technician')
        if (isTechPath) {
          app.clearTechToken()
          const from = encodeURIComponent(window.location.pathname + window.location.search)
          if (!window.location.pathname.startsWith('/technician/login')) {
            window.location.href = `/technician/login?redirect=${from}`
          }
        } else {
          app.clearToken()
          const from = encodeURIComponent(window.location.pathname + window.location.search)
          if (!window.location.pathname.startsWith('/user/login')) {
            window.location.href = `/user/login?redirect=${from}`
          }
        }
      }
      const err = new Error(res.message || '请求失败') as Error & { code?: number }
      err.code = res.code
      return Promise.reject(err)
    }
    return res
  },
  (error) => {
    return Promise.reject(new Error(error.message || '网络异常'))
  }
)

export default service as unknown as RequestClient
