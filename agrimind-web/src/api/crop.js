import request from './request'

export const listCrops = (farmId) => request.get(`/farms/${farmId}/crops`)
export const getCrop = (id) => request.get(`/crops/${id}`)
export const createCrop = (farmId, data) => request.post(`/farms/${farmId}/crops`, data)
export const updateCrop = (id, data) => request.put(`/crops/${id}`, data)
export const deleteCrop = (id) => request.delete(`/crops/${id}`)
