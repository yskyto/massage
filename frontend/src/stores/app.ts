import { defineStore } from 'pinia'
import { ref } from 'vue'

/**
 * C 端登录态：用户 / 技师（G 阶段拆分）/ 代理共用三套独立 token。
 * - token：C 端消费者 JWT（user-service 签发，localStorage massage_h5_token）
 * - techToken：技师端 JWT（technician-service 签发，localStorage massage_tech_token；与 C 端完全解耦）
 */
export const useAppStore = defineStore('app', () => {
  const token = ref<string>('')
  const techToken = ref<string>('')
  const clientType = ref<'user' | 'technician' | 'agent'>('user')

  // ---------- C 端用户 ----------
  function setToken(t: string) {
    token.value = t
    localStorage.setItem('massage_h5_token', t)
  }

  function clearToken() {
    token.value = ''
    localStorage.removeItem('massage_h5_token')
  }

  function restore() {
    token.value = localStorage.getItem('massage_h5_token') || ''
  }

  function setClientType(t: 'user' | 'technician' | 'agent') {
    clientType.value = t
  }

  // ---------- 技师端（独立体系） ----------
  function setTechToken(t: string) {
    techToken.value = t
    localStorage.setItem('massage_tech_token', t)
  }

  function clearTechToken() {
    techToken.value = ''
    localStorage.removeItem('massage_tech_token')
  }

  function restoreTech() {
    techToken.value = localStorage.getItem('massage_tech_token') || ''
  }

  return { token, techToken, clientType, setToken, setClientType, clearToken, restore, setTechToken, clearTechToken, restoreTech }
})
