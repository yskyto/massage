import axios, { type AxiosRequestConfig } from 'axios'
import { useAppStore } from '@/stores/app'

/** 类型化请求客户端：get/post/put/delete 直接返回解包后的 data（与拦截器行为一致） */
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

/** 401：清除会话并整页跳登录（整页跳转避免 api 层与 router 循环依赖） */
function handleUnauthorized() {
  const app = useAppStore()
  app.clearToken()
  if (!window.location.pathname.startsWith('/admin/login')) {
    window.location.href = '/admin/login'
  }
}

service.interceptors.request.use((config) => {
  const app = useAppStore()
  if (app.token) {
    config.headers.Authorization = `Bearer ${app.token}`
  }
  return config
})

service.interceptors.response.use(
  (response) => {
    const res = response.data
    if (res && typeof res === 'object' && 'code' in res) {
      if (res.code === 0) {
        return res.data
      }
      if (res.code === 401) {
        handleUnauthorized()
      }
      const err = new Error(res.message || '请求失败') as Error & { code?: number }
      err.code = res.code
      return Promise.reject(err)
    }
    return res
  },
  (error) => {
    // HTTP 401/403/400 等状态：body 仍是 MassageResult，按业务码统一处理（与 200 分支一致）
    const res = error.response?.data
    if (res && typeof res === 'object' && 'code' in res) {
      if (res.code === 401) {
        handleUnauthorized()
      }
      const err = new Error(res.message || '请求失败') as Error & { code?: number }
      err.code = res.code
      return Promise.reject(err)
    }
    return Promise.reject(new Error(error.message || '网络异常'))
  }
)

export default service as unknown as RequestClient
