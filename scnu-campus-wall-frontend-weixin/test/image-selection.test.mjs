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

test('图片选择限制数量、大小和可识别类型', () => {
  assert.throws(() => validateSelection([{ size: 1, type: 'png' }, { size: 1, type: 'png' }], 1), /最多/)
  assert.throws(() => validateSelection([{ size: 5 * 1024 * 1024 + 1, type: 'png' }], 1), /5 MB/)
  assert.throws(() => validateSelection([{ size: 10, type: 'webp' }], 1), /PNG/)
  assert.throws(() => validateSelection([{ size: 0, type: 'png' }], 1), /空图片/)
  assert.doesNotThrow(() => validateSelection([{ size: 5 * 1024 * 1024, type: 'jpeg' }], 1))
})
