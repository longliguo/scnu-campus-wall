/** 序号以十进制字符串比较，兼容小程序且避免 JS 大整数精度丢失。 */
export function compareSeq(a: string, b: string) { return a.length - b.length || a.localeCompare(b) }
export function maxSeq(a: string, b: string) { return compareSeq(a, b) >= 0 ? a : b }
export function nextSeq(value: string) {
  const digits = value.split('')
  for (let i = digits.length - 1; i >= 0; i--) {
    if (digits[i] !== '9') { digits[i] = String(Number(digits[i]) + 1); return digits.join('') }
    digits[i] = '0'
  }
  return '1' + digits.join('')
}
export function mergeMessages<T extends { id: string; seq: string }>(current: T[], incoming: T[]): T[] {
  return [...new Map([...current, ...incoming].map(row => [row.id, row])).values()].sort((a, b) => compareSeq(a.seq, b.seq))
}
export function contiguousSeq(rows: { seq: string }[], from: string) {
  let value = from
  for (const row of rows) {
    if (compareSeq(row.seq, value) <= 0) continue
    if (row.seq !== nextSeq(value)) break
    value = row.seq
  }
  return value
}
