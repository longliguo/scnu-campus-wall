import test from 'node:test'
import assert from 'node:assert/strict'
import { decodeResponse, decodeUpload, mergePage } from '../src/api/protocol.ts'

test('失效会话保留 401，调用方可以撤销本地登录态', () => {
  assert.throws(() => decodeResponse(401, { message: '请重新选择测试身份' }),
    error => error.status === 401 && error.message === '请重新选择测试身份')
})

test('上传错误和无效响应均转为明确的异常', () => {
  assert.throws(() => decodeUpload(413, '{"message":"图片超过 5 MB"}'), /图片超过 5 MB/)
  assert.throws(() => decodeUpload(200, '无效'), /图片上传响应异常/)
  assert.throws(() => decodeUpload(200, '{}'), /图片上传响应异常/)
  assert.equal(decodeUpload(200, '{"url":"/api/v1/media/demo"}'), '/api/v1/media/demo')
})

test('分页合并时保留唯一的条目，刷新时丢弃旧列表', () => {
  const previous = [{ id: 1 }]
  const page = { items: [{ id: 1 }, { id: 2 }], hasMore: false }
  assert.deepEqual(mergePage(previous, page, false), { items: [{ id: 1 }, { id: 2 }], hasMore: false })
  assert.deepEqual(mergePage(previous, { items: [{ id: 3 }], hasMore: true }, true),
    { items: [{ id: 3 }], hasMore: true })
})

test('分页响应缺少列表时保留旧数据并报告异常', () => {
  assert.throws(() => mergePage([{ id: 1 }], {}, true), /分页响应异常/)
})
