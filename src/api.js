import axios from 'axios'
import { message } from 'ant-design-vue'

const api = axios.create({ baseURL: new URL('api', document.baseURI).pathname, timeout: 15000 })

api.interceptors.response.use(
  (response) => response,
  (error) => {
    message.error(error.response?.data?.message || '请求失败，请稍后重试')
    return Promise.reject(error)
  },
)

export default api
