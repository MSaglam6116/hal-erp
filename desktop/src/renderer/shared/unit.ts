export type DisplayUnit = 'KG' | 'PIECE' | 'CRATE' | 'BOX' | 'BAG'

export function unitLabel(unit: DisplayUnit): string {
  return ({ KG: 'KG', PIECE: 'ADET', CRATE: 'KASA', BOX: 'KUTU', BAG: 'ÇUVAL' } as const)[unit]
}
