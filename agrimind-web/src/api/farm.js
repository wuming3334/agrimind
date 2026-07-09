import request from './request'

export const listFarms = (keyword) => {
    const params = {}
    if (keyword) params.keyword = keyword
    return request.get('/farms', { params })
}
export const getFarm = (id) => request.get(`/farms/${id}`)
export const createFarm = (data) => request.post('/farms', data)
export const updateFarm = (id, data) => request.put(`/farms/${id}`, data)
export const deleteFarm = (id) => request.delete(`/farms/${id}`)
export const batchDeleteFarms = (ids) =>
    request.post('/farms/batch-delete', { ids })
export const getReminders = () => request.get('/farm/reminders')
