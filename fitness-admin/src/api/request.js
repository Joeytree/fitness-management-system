import axios from 'axios'
import { ElMessage } from 'element-plus'
import router from '../router'

const request = axios.create({
  baseURL: '/api',
  timeout: 15000
})

request.interceptors.request.use(config => {
  const token = localStorage.getItem('admin_token')
  if (token) {
    config.headers.Authorization = 'Bearer ' + token
  }
  return config
})

request.interceptors.response.use(
  response => {
    const res = response.data
    if (res.code === 0) {
      return res.data
    }
    if (res.code === 401) {
      localStorage.removeItem('admin_token')
      router.push('/login')
    }
    const silent = response.config && response.config.silent
    if (!silent) ElMessage.error(res.message || '请求失败')
    const err = new Error(res.message || '请求失败')
    err.code = res.code
    return Promise.reject(err)
  },
  error => {
    const silent = error.config && error.config.silent
    if (!silent) ElMessage.error(error.message || '网络错误')
    return Promise.reject(error)
  }
)

export default request
