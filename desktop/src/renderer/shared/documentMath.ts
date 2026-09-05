import { unitLabel } from './unit.ts'

interface QuantityLine { productId?: string; quantity: string; unit: string }

export function lineMoney(quantity: string, unitAmount: string): string | null {
  if (!/^\d{1,16}(\.\d{1,3})?$/.test(quantity) || !/[1-9]/.test(quantity)) return null
  if (!/^\d{1,16}(\.\d{1,4})?$/.test(unitAmount)) return null
  const left = parseDecimal(quantity)
  const right = parseDecimal(unitAmount)
  if (!left || !right) return null
  return scaledString(roundScaled(left.value * right.value, left.scale + right.scale, 2), 2)
}

export function moneySum(values: Array<string | number | null | undefined>): string {
  const total = values.reduce<bigint>((sum, value) => sum + (parseAtScale(value, 2) ?? 0n), 0n)
  return scaledString(total, 2)
}

export function subtractMoney(balance: string | number, amount: string): string | null {
  if (!validEnteredMoney(amount)) return null
  const current = parseAtScale(balance, 2)
  const entered = parseAtScale(amount, 2)
  return current === null || entered === null ? null : scaledString(current - entered, 2)
}

export function addMoney(balance: string | number, amount: string): string | null {
  if (!validEnteredMoney(amount)) return null
  const current = parseAtScale(balance, 2)
  const entered = parseAtScale(amount, 2)
  return current === null || entered === null ? null : scaledString(current + entered, 2)
}

export function projectedQuantity(current: string | number, adjustment: string, increase: boolean): string | null {
  if (!/^\d{1,16}(\.\d{1,3})?$/.test(adjustment) || !/[1-9]/.test(adjustment)) return null
  const existing = parseAtScale(current, 3)
  const entered = parseAtScale(adjustment, 3)
  if (existing === null || entered === null) return null
  return scaledString(increase ? existing + entered : existing - entered, 3)
}

export function quantitySummary(lines: QuantityLine[]): string {
  const totals = new Map<string, bigint>()
  for (const line of lines) {
    if (!line.productId || !line.unit) continue
    if (!/^\d{1,16}(\.\d{1,3})?$/.test(line.quantity) || !/[1-9]/.test(line.quantity)) continue
    const quantity = parseAtScale(line.quantity, 3)
    if (quantity === null || quantity <= 0n) continue
    totals.set(line.unit, (totals.get(line.unit) ?? 0n) + quantity)
  }
  return [...totals.entries()]
    .map(([unit, quantity]) => `${displayDecimal(quantity, 3)} ${unitLabel(unit as Parameters<typeof unitLabel>[0])}`)
    .join(' · ') || '—'
}

function validEnteredMoney(value: string): boolean {
  return /^\d{1,17}(\.\d{1,2})?$/.test(value) && /[1-9]/.test(value)
}

function parseDecimal(value: string): { value: bigint; scale: number } | null {
  if (!/^-?\d+(\.\d+)?$/.test(value)) return null
  const negative = value.startsWith('-')
  const unsigned = negative ? value.slice(1) : value
  const [whole, fraction = ''] = unsigned.split('.')
  const parsed = BigInt(`${whole}${fraction}`)
  return { value: negative ? -parsed : parsed, scale: fraction.length }
}

function parseAtScale(value: string | number | null | undefined, scale: number): bigint | null {
  if (value === null || value === undefined || value === '') return null
  const parsed = parseDecimal(String(value))
  return parsed ? roundScaled(parsed.value, parsed.scale, scale) : null
}

function roundScaled(value: bigint, fromScale: number, toScale: number): bigint {
  if (fromScale <= toScale) return value * 10n ** BigInt(toScale - fromScale)
  const divisor = 10n ** BigInt(fromScale - toScale)
  const negative = value < 0n
  const absolute = negative ? -value : value
  const rounded = absolute / divisor + (absolute % divisor * 2n >= divisor ? 1n : 0n)
  return negative ? -rounded : rounded
}

function scaledString(value: bigint, scale: number): string {
  const negative = value < 0n
  const absolute = negative ? -value : value
  const divisor = 10n ** BigInt(scale)
  return `${negative ? '-' : ''}${absolute / divisor}.${(absolute % divisor).toString().padStart(scale, '0')}`
}

function displayDecimal(value: bigint, scale: number): string {
  const raw = scaledString(value, scale)
  const [whole, fraction] = raw.split('.')
  const trimmed = fraction.replace(/0+$/, '')
  return (trimmed ? `${whole},${trimmed}` : whole).replace(/\B(?=(\d{3})+(?!\d))/g, '.')
}
