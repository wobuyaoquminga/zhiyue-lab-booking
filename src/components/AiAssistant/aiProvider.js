// AI 接口层：界面只调用这里导出的三个函数，不关心后端用的是哪家模型。
// 以后切换模型服务，只需保持 streamChat 的事件约定（delta / tool / error / done）不变。
import { XStream } from 'ant-design-x-vue'
import axios from '../../api.js'

const baseURL = new URL('api', document.baseURI).pathname

// Axios 在浏览器里不能逐段读取响应，流式对话改用 fetch，再用 Ant Design X 的 XStream 解析 SSE。
export async function streamChat({ sessionId, message, regenerate, signal, onEvent }) {
  const response = await fetch(baseURL + '/ai/chat', {
    method: 'POST',
    headers: { 'Content-Type': 'application/json', Accept: 'text/event-stream, application/json' },
    body: JSON.stringify({ sessionId, message, regenerate }),
    credentials: 'same-origin',
    signal,
  })
  if (!response.ok) {
    let reason = ''
    try {
      reason = (await response.json()).message
    } catch {
      reason = ''
    }
    if (response.status === 401) reason = '登录已过期，请重新登录'
    throw new Error(reason || '请求失败（' + response.status + '），请稍后重试')
  }
  for await (const chunk of XStream({ readableStream: response.body })) {
    if (!chunk.data) continue
    onEvent(chunk.event || 'message', JSON.parse(chunk.data))
  }
}

export async function fetchStatus() {
  const response = await axios.get('/ai/status')
  return response.data
}

export async function clearSession(sessionId) {
  await axios.delete('/ai/sessions/' + sessionId)
}
