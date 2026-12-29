import test from 'node:test'
import assert from 'node:assert/strict'
import { validateSelection, chooseImages } from '../src/api/image-selection.ts'

test('H5 图片信息缺少格式时使用所选文件 MIME 类型', async () => {
  let selected = false
  const toasts = []
  globalThis.uni = {
    chooseImage(options) { return options.success({ tempFilePaths: ['blob:test'], tempFiles: [{ size: 10, type: 'image/png' }] }) },
    getImageInfo(options) { options.success({ width: 1, height: 1, path: 'blob:test' }) },
    showToast(options) { toasts.push(options.title) },
  }
  try {
    await new Promise(resolve => {
      chooseImages({ count: 1, success() { selected = true } })
      setImmediate(resolve)
    })
    assert.equal(selected, true)
    assert.deepEqual(toasts, [])
  } finally { delete globalThis.uni }
})

test('图片识别失败时解除校验状态且不提交图片', async () => {
  const states = []
  let selected = false
  globalThis.uni = {
    chooseImage(options) { options.success({ tempFilePaths: ['blob:test'], tempFiles: [{ size: 10 }] }) },
    getImageInfo(options) { options.fail({}) },
    showToast(options) { states.push(options.title) },
  }
  try {
    chooseImages({ count: 1, success() { selected = true } }, active => states.push(active))
    await new Promise(resolve => setImmediate(resolve))
    assert.deepEqual(states, [true, '无法识别图片，请重新选择', false])
    assert.equal(selected, false)
  } finally { delete globalThis.uni }
})

test('图片选择限制数量、大小和可识别类型', () => {
  assert.throws(() => validateSelection([{ size: 1, type: 'png' }, { size: 1, type: 'png' }], 1), /最多/)
  assert.throws(() => validateSelection([{ size: 5 * 1024 * 1024 + 1, type: 'png' }], 1), /5 MB/)
  assert.throws(() => validateSelection([{ size: 10, type: 'webp' }], 1), /PNG/)
  assert.throws(() => validateSelection([{ size: 0, type: 'png' }], 1), /空图片/)
  assert.doesNotThrow(() => validateSelection([{ size: 5 * 1024 * 1024, type: 'jpeg' }], 1))
})
