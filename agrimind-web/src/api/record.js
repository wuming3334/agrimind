import request from './request'

/** 全局分页查询种植记录(可按 farmId 筛选) */
export const pageRecords = (params) => request.get('/records', { params })

/** 某农场的种植记录分页 */
export const pageFarmRecords = (farmId, params) =>
  request.get(`/farms/${farmId}/records`, { params })

export const getRecord = (id) => request.get(`/records/${id}`)
export const createRecord = (farmId, data) => request.post(`/farms/${farmId}/records`, data)
export const updateRecord = (id, data) => request.put(`/records/${id}`, data)
export const deleteRecord = (id) => request.delete(`/records/${id}`)
export const batchDeleteRecords = (ids) =>
  request.post('/records/batch-delete', { ids })
