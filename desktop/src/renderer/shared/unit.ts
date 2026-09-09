export type DisplayUnit = 'KG' | 'PIECE' | 'CRATE' | 'BOX' | 'BAG' | 'BUNCH'

export function unitLabel(unit: DisplayUnit): string {
  return ({ KG: 'KG', PIECE: 'ADET', CRATE: 'KASA', BOX: 'KUTU', BAG: 'ÇUVAL', BUNCH: 'BAĞ' } as const)[unit]
}
