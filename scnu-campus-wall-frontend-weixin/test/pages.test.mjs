import test from 'node:test'
import assert from 'node:assert/strict'
import { readFileSync } from 'node:fs'

test('用户端默认启动校园页，不再注册独立审核页', () => {
  const { pages } = JSON.parse(readFileSync(new URL('../src/pages.json', import.meta.url), 'utf8'))
  assert.equal(pages[0].path, 'pages/campus/index')
  assert.equal(pages.filter(page => page.path === 'pages/audits/index').length, 0)
})
