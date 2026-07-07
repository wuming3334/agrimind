import dayjs from 'dayjs'
import 'dayjs/locale/zh-cn'
import weekday from 'dayjs/plugin/weekday'

dayjs.locale('zh-cn')
dayjs.extend(weekday)

/** 格式化日期: yyyy-MM-dd HH:mm */
export const fmtDateTime = (val) => {
  if (!val) return '-'
  return dayjs(val).format('YYYY-MM-DD HH:mm')
}

/** 格式化日期: yyyy-MM-dd */
export const fmtDate = (val) => {
  if (!val) return '-'
  return dayjs(val).format('YYYY-MM-DD')
}

/**
 * 微信风格聊天时间格式化
 * - < 60s          -> 刚刚
 * - 当天(<24h)     -> HH:mm
 * - 昨天           -> 昨天 HH:mm
 * - 本周(<7d)      -> 星期X HH:mm
 * - 其它           -> YYYY/MM/DD HH:mm
 */
export const formatChatTime = (val) => {
  if (!val) return ''
  const d = dayjs(val)
  if (!d.isValid()) return ''
  const now = dayjs()
  const diffSec = now.diff(d, 'second')
  if (diffSec < 60) return '刚刚'
  if (diffSec < 60 * 60 * 24 && d.isSame(now, 'day')) {
    return d.format('HH:mm')
  }
  if (diffSec < 60 * 60 * 48 && d.isSame(now.subtract(1, 'day'), 'day')) {
    return `昨天 ${d.format('HH:mm')}`
  }
  if (diffSec < 60 * 60 * 24 * 7 && d.isSame(now, 'week')) {
    const w = d.weekday() // 0=周日 … 6=周六
    const names = ['星期日', '星期一', '星期二', '星期三', '星期四', '星期五', '星期六']
    return `${names[w]} ${d.format('HH:mm')}`
  }
  return d.format('YYYY/MM/DD HH:mm')
}

/** 数字千分位 */
export const fmtNumber = (val, digits = 2) => {
  if (val == null || isNaN(val)) return '-'
  return Number(val).toLocaleString('zh-CN', {
    minimumFractionDigits: 0,
    maximumFractionDigits: digits
  })
}

/** 拼接上传图片完整 URL */
export const imgUrl = (path) => {
  if (!path) return ''
  if (path.startsWith('http')) return path
  const base = import.meta.env.VITE_UPLOAD_BASE || '/uploads'
  return path.startsWith(base) ? path : base + path.replace(/^\//, '/')
}
