/** Preserve UTF-8 without creating an unbounded list of function arguments. */
export function toBase64(text: string): string {
  const bytes = new TextEncoder().encode(text), chunks: string[] = []
  for (let offset = 0; offset < bytes.length; offset += 8192) {
    chunks.push(String.fromCharCode(...bytes.subarray(offset, offset + 8192)))
  }
  return btoa(chunks.join(''))
}
