import request from './request'

export const getSummary = () => request.get('/dashboard/summary')
