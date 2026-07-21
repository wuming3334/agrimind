import request from './request'

export const getYield = (farmId) =>
  request.get('/statistics/yield', { params: { farmId } })

export const getArea = (farmId) =>
  request.get('/statistics/area', { params: { farmId } })
