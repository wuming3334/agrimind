import request from './request'

/** 用户分页条件查询(所有) */
export const listUsers = (params) => request.get('/admin/users', { params })

/** 农场分页条件查询(跨用户) */
export const listAllFarms = (params) => request.get('/admin/farms', { params })

/** 种植记录分页条件查询(跨用户) */
export const listAllRecords = (params) => request.get('/admin/records', { params })

/** 修改用户角色 */
export const updateUserRole = (id, role) =>
  request.put(`/admin/users/${id}/role`, { role })

/** 删除用户(逻辑删除) */
export const deleteUser = (id) => request.delete(`/admin/users/${id}`)

/** 重置用户密码为默认值 123456 */
export const resetPassword = (id) =>
  request.put(`/admin/users/${id}/password/reset`)

// ============================================
// 操作日志
// ============================================

/** 分页查询操作日志 */
export const getLogList = (params) => request.get('/admin/logs', { params })

/** 枚举日志模块列表(用于前端过滤下拉) */
export const getLogModules = () => request.get('/admin/logs/modules')

// ============================================
// 批量操作
// ============================================

/** 批量删除用户(超管) */
export const batchDeleteUsers = (ids) =>
  request.post('/admin/users/batch-delete', { ids })

/** 批量删除农场(管理员) */
export const batchDeleteFarms = (ids) =>
  request.post('/admin/farms/batch-delete', { ids })

/** 批量删除种植记录(管理员) */
export const batchDeleteRecords = (ids) =>
  request.post('/admin/records/batch-delete', { ids })

/** 批量归档删除日志(超管) */
export const batchDeleteLogs = (ids) =>
  request.post('/admin/logs/batch-delete', ids)

/** 导出日志 Excel(管理员) */
export const exportLogs = (params) =>
  request.get('/admin/logs/export', { params, responseType: 'blob' })

/** 导入日志 Excel 恢复(超管) */
export const importLogs = (file) => {
  const fd = new FormData()
  fd.append('file', file)
  return request.post('/admin/logs/import', fd, {
    headers: { 'Content-Type': 'multipart/form-data' }
  })
}
