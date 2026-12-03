import axios from 'axios'
import { ElMessage } from 'element-plus'

/**
 * axios 封装 —— 前端在认证里承担三个职责
 *
 *   1. 请求前：把令牌塞进请求头
 *   2. 响应后：统一识别 401，清理并跳登录页
 *   3. 路由层：进页面前检查有没有令牌（见 README 里的路由守卫片段）
 *
 * 这个文件是主项目 frontend/src/api/request.js 的原样拷贝，
 * 只额外加了注释，逻辑一行没改。
 */

const request = axios.create({
  baseURL: '/api',
  timeout: 20000
})

// ---------------------------------------------------------------
// 请求拦截器：自动带上令牌
// ---------------------------------------------------------------
request.interceptors.request.use((config) => {
  // 同一个 axios 实例要服务管理端和用户端两个前端，
  // 靠 url 前缀判断这次请求属于哪一端，从而决定带哪把令牌。
  // 两把令牌存在不同的 key 里，互不覆盖 —— 同一个人可以同时登录两个端。
  const isUserApi = (config.url || '').startsWith('/user')
  const token = isUserApi ? localStorage.getItem('user_token') : localStorage.getItem('admin_token')

  if (token) {
    // 后端拦截器读的就是这个 header（也兼容 Authorization: Bearer xxx）
    config.headers.token = token
  }
  return config
})

// ---------------------------------------------------------------
// 响应拦截器：统一处理业务码
// ---------------------------------------------------------------
request.interceptors.response.use(
  (response) => {
    const res = response.data

    // code = 1 成功，把 data 直接交给业务代码
    if (res.code === 1) {
      return res
    }

    // code = 401 登录失效：清令牌 + 跳登录页
    // 注意这里是「统一兜底」—— 几十个页面都不用各写一遍过期处理
    if (res.code === 401) {
      const isUser = window.location.pathname.startsWith('/u')
      if (isUser) {
        localStorage.removeItem('user_token')
        localStorage.removeItem('user_info')
        // 已经在登录页就不要再跳，否则会无限刷新
        if (!window.location.pathname.startsWith('/u/login')) {
          window.location.replace('/u/login')
        }
      } else {
        localStorage.removeItem('admin_token')
        localStorage.removeItem('admin_info')
        if (!window.location.pathname.startsWith('/admin/login')) {
          window.location.replace('/admin/login')
        }
      }
      return Promise.reject(new Error('登录已失效'))
    }

    // code = 0 业务失败：弹出后端给的提示语
    ElMessage.error(res.msg || '操作失败')
    return Promise.reject(new Error(res.msg || '操作失败'))
  },
  (error) => {
    const msg = error.response ? `请求失败（${error.response.status}）` : '网络异常，请检查后端服务是否已启动'
    ElMessage.error(msg)
    return Promise.reject(error)
  }
)

export default request
