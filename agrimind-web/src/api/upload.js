import request from './request'

export const uploadImage = (file) => {
  const fd = new FormData()
  fd.append('file', file)
  return request.post('/upload/image', fd, {
    headers: { 'Content-Type': 'multipart/form-data' }
  })
}

export const uploadAudio = (file) => {
  const fd = new FormData()
  fd.append('file', file)
  return request.post('/upload/audio', fd, {
    headers: { 'Content-Type': 'multipart/form-data' }
  })
}
