/**
 * 种植记录状态工具
 *
 * 三态逻辑(按优先级):
 * 1. harvested 已采收 —— actualYield 有值
 * 2. pending   待种植 —— plantingDate 在未来
 * 3. growing   生长中 —— 已种植但未采收
 *
 * @param {Object} record 种植记录对象,需含 actualYield / plantingDate
 * @returns {{ key: string, label: string }} 状态描述
 */
export function getRecordStatus(record) {
  if (!record) return { key: 'growing', label: '生长中' }

  // 1. 已采收:有实际产量
  if (record.actualYield != null && record.actualYield !== '') {
    return { key: 'harvested', label: '已采收' }
  }

  // 2. 待种植:种植日期在未来
  const today = new Date()
  today.setHours(0, 0, 0, 0)
  const plantingDate = record.plantingDate ? new Date(record.plantingDate) : null
  if (plantingDate && plantingDate > today) {
    return { key: 'pending', label: '待种植' }
  }

  // 3. 生长中:已种植但未采收
  return { key: 'growing', label: '生长中' }
}
