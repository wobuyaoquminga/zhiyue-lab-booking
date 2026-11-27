import dayjs from 'dayjs'

export const categories = ['计算机', '生物', '化学', '物理', '工程']
export const labStatuses = ['开放中', '维护中', '暂停预约']
export const equipmentStatuses = ['正常', '维护中', '停用']
export const times = ['08:00–10:00', '10:00–12:00', '14:00–16:00', '16:00–18:00']

export function dateLabel(date) {
  return date ? dayjs(date).format('M 月 D 日') : '—'
}

export function timeLabel(date) {
  return date ? dayjs(date).format('M 月 D 日 HH:mm') : '—'
}
