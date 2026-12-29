import test from 'node:test'
import assert from 'node:assert/strict'
import { readFile } from 'node:fs/promises'
import ts from 'typescript'
import { effectScope, nextTick, shallowRef, watch } from 'vue'
import { avatarUploadPath, catAvatars, defaultAvatar } from '../src/api/avatars.ts'

test('九款默认头像名称、图像各不重复，首款用于空头像', async () => {
  assert.equal(catAvatars.length, 9)
  assert.equal(new Set(catAvatars.map(item => item.name)).size, 9)
  assert.equal(defaultAvatar, catAvatars[0].path)
  const pictures = await Promise.all(catAvatars.map(item =>
    readFile(new URL('../src' + item.path, import.meta.url), 'base64')))
  assert.equal(new Set(pictures).size, 9)
  assert.ok(pictures.every(data => data.startsWith('iVBORw0KGgo')))
})

test('小程序只复制选中的包内头像，复用已有文件，保留相册路径，复制失败可重试', async () => {
  const copied = new Map()
  let attempts = 0
  const files = {
    access({ path, success, fail }) { copied.has(path) ? success() : fail() },
    copyFile({ srcPath, destPath, success, fail }) {
      if (++attempts === 1) return fail()
      copied.set(destPath, srcPath)
      success()
    },
  }
  globalThis.uni = { getFileSystemManager: () => files }
  globalThis.wx = { env: { USER_DATA_PATH: 'wxfile://usr' } }
  try {
    const album = 'wxfile://tmp/photo.png'
    assert.equal(await avatarUploadPath(album), album)
    assert.equal(attempts, 0)
    await assert.rejects(avatarUploadPath(defaultAvatar), /无法读取预设头像/)
    for (const { path } of catAvatars) {
      const dest = await avatarUploadPath(path)
      assert.ok(dest.startsWith('wxfile://usr/'))
      assert.equal(copied.get(dest), path)
      assert.equal(await avatarUploadPath(path), dest)
    }
    assert.equal(copied.size, 9)
    assert.equal(attempts, 10)
  } finally {
    delete globalThis.uni
    delete globalThis.wx
  }
})

test('私信和助手只显示当前身份的头像，忽略旧响应，退出或加载失败时回退', async () => {
  const source = await readFile(new URL('../src/composables/useMyAvatar.ts', import.meta.url), 'utf8')
  const script = source.replace(/^import .*$/gm, '').replace('export function', 'function')
  const code = ts.transpileModule(script + '\nreturn useMyAvatar()', {}).outputText
  const session = shallowRef('first')
  const calls = []
  const api = { mine: () => new Promise((resolve, reject) => calls.push({ resolve, reject })) }
  const scope = effectScope()
  const avatar = scope.run(() => new Function('shallowRef', 'watch', 'session', 'api', code)(shallowRef, watch, session, api))
  try {
    session.value = 'second'
    await nextTick()
    calls[1].resolve({ avatar: '/second.png' })
    await nextTick()
    calls[0].resolve({ avatar: '/first.png' })
    await nextTick()
    assert.equal(avatar.value, '/second.png')
    session.value = 'third'
    await nextTick()
    assert.equal(avatar.value, '')
    calls[2].reject(new Error('读取失败'))
    await nextTick()
    assert.equal(avatar.value, '')
    session.value = 'fourth'
    await nextTick()
    session.value = ''
    await nextTick()
    calls[3].resolve({ avatar: '/fourth.png' })
    await nextTick()
    assert.equal(avatar.value, '')
    assert.equal(calls.length, 4)
  } finally { scope.stop() }
})
