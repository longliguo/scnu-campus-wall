import test from 'node:test'
import assert from 'node:assert/strict'
import { readFile } from 'node:fs/promises'
import ts from 'typescript'
test('聊天合并按大整数序号去重，检测缺口且不推进连续位置', async () => {
 const source = await readFile(new URL('../src/api/chat-sync.ts', import.meta.url), 'utf8')
 const code = ts.transpileModule(source, { compilerOptions: { target: ts.ScriptTarget.ES2020, module: ts.ModuleKind.ESNext } }).outputText
 const { mergeMessages, contiguousSeq, maxSeq } = await import('data:text/javascript;base64,' + Buffer.from(code).toString('base64'))
 assert.equal(maxSeq('9007199254740994', '9007199254740992'), '9007199254740994')
 const rows = [{ id: 'a', seq: '9007199254740992' }, { id: 'c', seq: '9007199254740994' }]
 assert.equal(contiguousSeq(rows, '9007199254740991'), '9007199254740992')
 const merged = mergeMessages(rows, [{ id: 'b', seq: '9007199254740993' }, rows[0]])
 assert.deepEqual(merged.map(row => row.id), ['a', 'b', 'c'])
 assert.equal(contiguousSeq(merged, '9007199254740991'), '9007199254740994')
})
