export interface PageSlice<T> { content: T[]; number: number; last: boolean }

/** Reads a complete server-paged result without a silent row/page cap. */
export async function collectAllPages<T>(fetchPage: (page: number) => Promise<PageSlice<T>>): Promise<T[]> {
  const rows: T[] = []
  for (let requestedPage = 0; ; requestedPage += 1) {
    const result = await fetchPage(requestedPage)
    if (result.number !== requestedPage) throw new Error('Sunucu sayfalaması ilerlemedi; eksik dışa aktarım engellendi.')
    rows.push(...result.content)
    if (result.last) return rows
  }
}
