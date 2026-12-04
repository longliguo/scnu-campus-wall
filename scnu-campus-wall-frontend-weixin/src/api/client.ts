import { shallowRef } from 'vue'
import { ApiError, decodeResponse, decodeUpload } from './protocol'

let localOrigin = 'http://127.0.0.1:8080'
// #ifdef H5
localOrigin = ''
// #endif
const origin = (import.meta.env.VITE_API_ORIGIN || localOrigin).replace(/\/$/, '')
const sessionKey = 'campus-wall-session'
const initialToken = uni.getStorageSync(sessionKey)
export const session = shallowRef(typeof initialToken === 'string' ? initialToken : '')

export function setSession(token: string) {
  session.value = token
  if (token) uni.setStorageSync(sessionKey, token)
  else uni.removeStorageSync(sessionKey)
}

function handleError(error: unknown, token: string) {
  if (error instanceof ApiError && error.status === 401 && token && session.value === token) setSession('')
  return error
}

export function imageUrl(path: string) {
  return path ? origin + path : ''
}

type Method = 'GET' | 'POST' | 'PUT' | 'DELETE'

export function request<T>(path: string, method: Method = 'GET', data?: object, authenticated = true, timeout?: number): Promise<T> {
  const token = authenticated ? session.value : ''
  return new Promise((resolve, reject) => {
    uni.request({
      url: origin + '/api/v1' + path,
      method,
      timeout,
      data,
      header: token ? { Authorization: `Bearer ${token}` } : {},
      success(result) {
        try {
          resolve(decodeResponse<T>(result.statusCode, result.data))
        } catch (error) {
          reject(handleError(error, token))
        }
      },
      fail(error) {
        reject(new Error(error.errMsg.includes('timeout') ? '搜索超时，请重试' : '无法连接联调服务，请检查后端是否已启动'))
      },
    })
  })
}

export function upload(filePath: string): Promise<string> {
  const token = session.value
  return new Promise((resolve, reject) => {
    uni.uploadFile({
      url: origin + '/api/v1/media',
      filePath,
      name: 'file',
      header: token ? { Authorization: `Bearer ${token}` } : {},
      success(result) {
        try {
          resolve(decodeUpload(result.statusCode, result.data))
        } catch (error) {
          reject(handleError(error, token))
        }
      },
      fail() { reject(new Error('图片上传失败，请重试')) },
    })
  })
}

export function message(error: unknown) {
  return error instanceof Error ? error.message : '操作失败，请重试'
}

export function showError(error: unknown) {
  uni.showToast({ title: message(error), icon: 'none' })
}

/** 待审核图片通过认证下载，不能把会话令牌放进图片 URL。 */
export function downloadAuditImage(path: string): Promise<string> {
  if (!/^\/api\/v1\/media\/[0-9a-f-]{36}$/.test(path)) return Promise.reject(new Error('图片地址无效'))
  return new Promise((resolve, reject) => {
    uni.downloadFile({ url: imageUrl(path), header: session.value ? { Authorization: `Bearer ${session.value}` } : {},
      success(result) { result.statusCode === 200 ? resolve(result.tempFilePath) : reject(new Error('图片加载失败')) },
      fail() { reject(new Error('图片加载失败')) },
    })
  })
}
