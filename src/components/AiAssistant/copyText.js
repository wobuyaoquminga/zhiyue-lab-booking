import { message } from 'ant-design-vue'

// 复制文本。HTTP 部署时浏览器没有剪贴板 API，退回到选中文本复制。
export async function copyText(text) {
  try {
    await navigator.clipboard.writeText(text)
  } catch {
    const area = document.createElement('textarea')
    area.value = text
    document.body.appendChild(area)
    area.select()
    document.execCommand('copy')
    area.remove()
  }
  message.success('已复制')
}
