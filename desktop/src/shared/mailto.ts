const MAIL_ADDRESS = /^[^\s@<>"'`,;]{1,64}@[^\s@<>"'`,;]{1,190}$/
const stripControls = (value: string, limit: number): string => value.replace(/[\u0000-\u0008\u000B\u000C\u000E-\u001F\u007F]/g, '').slice(0, limit)

/** Builds a `mailto:` URL from validated parts; anything that is not a plain address is rejected. */
export function buildMailtoUrl(address: unknown, subject: unknown, body: unknown): string | null {
  if (typeof address !== 'string' || typeof subject !== 'string' || typeof body !== 'string') return null
  if (!MAIL_ADDRESS.test(address)) return null
  return `mailto:${address}?subject=${encodeURIComponent(stripControls(subject, 150))}&body=${encodeURIComponent(stripControls(body, 1500))}`
}
