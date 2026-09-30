/**
 * Client-side input rules. They mirror the backend `InputRules` class so users get immediate feedback, but the
 * backend remains the only security boundary and always re-validates every value.
 */

export const MESSAGES = {
  email: 'Lütfen geçerli bir e-posta adresi girin.',
  phone: 'Lütfen geçerli bir telefon numarası girin.',
  tcKn: 'Lütfen geçerli bir T.C. Kimlik No girin.',
  taxNumber: 'Lütfen geçerli bir vergi numarası girin.',
  text: 'Bu alan geçersiz karakterler içeriyor.',
  required: 'Bu alan zorunludur.'
} as const

const EMAIL_LOCAL_SYMBOLS = "!#$%&'*+/=?^_`{|}~-"

function isLetterOrDigit(char: string): boolean {
  return /[\p{L}\p{N}]/u.test(char)
}

export function isValidEmail(value: string): boolean {
  const email = value.trim()
  if (!email || email.length > 150) return false
  const at = email.indexOf('@')
  if (at <= 0 || at !== email.lastIndexOf('@') || at === email.length - 1) return false
  const local = email.slice(0, at)
  const domain = email.slice(at + 1)
  if (local.length > 64 || local.startsWith('.') || local.endsWith('.') || local.includes('..')) return false
  for (const char of local) {
    if (!(isLetterOrDigit(char) || char === '.' || EMAIL_LOCAL_SYMBOLS.includes(char))) return false
  }
  if (domain.length > 253 || !domain.includes('.')) return false
  const labels = domain.split('.')
  for (const label of labels) {
    if (!label || label.length > 63 || label.startsWith('-') || label.endsWith('-')) return false
    for (const char of label) if (!(isLetterOrDigit(char) || char === '-')) return false
  }
  const tld = labels[labels.length - 1]
  return tld.length >= 2 && !/^\d+$/.test(tld)
}

function isTurkishNational(national: string): boolean {
  return national.length === 10 && '23458'.includes(national[0])
}

/** Returns the E.164 form (`+905321234567`) or `null` for an implausible number. */
export function normalizePhone(value: string): string | null {
  const trimmed = value.trim()
  if (!trimmed) return null
  const plus = trimmed.startsWith('+')
  let digits = ''
  for (const char of plus ? trimmed.slice(1) : trimmed) {
    if (char >= '0' && char <= '9') digits += char
    else if (!' -.()'.includes(char)) return null
  }
  if (plus) {
    if (digits.startsWith('90')) return isTurkishNational(digits.slice(2)) ? `+${digits}` : null
    return digits.length >= 8 && digits.length <= 15 && digits[0] !== '0' ? `+${digits}` : null
  }
  if (digits.startsWith('0090')) digits = digits.slice(4)
  else if (digits.startsWith('90') && digits.length === 12) digits = digits.slice(2)
  else if (digits.startsWith('0') && digits.length === 11) digits = digits.slice(1)
  return isTurkishNational(digits) ? `+90${digits}` : null
}

export function isValidTcKn(value: string): boolean {
  if (!/^\d{11}$/.test(value) || value[0] === '0') return false
  const d = [...value].map(Number)
  const odd = d[0] + d[2] + d[4] + d[6] + d[8]
  const even = d[1] + d[3] + d[5] + d[7]
  if ((((odd * 7 - even) % 10) + 10) % 10 !== d[9]) return false
  return d.slice(0, 10).reduce((sum, digit) => sum + digit, 0) % 10 === d[10]
}

export function isValidVkn(value: string): boolean {
  if (!/^\d{10}$/.test(value)) return false
  const d = [...value].map(Number)
  let sum = 0
  for (let i = 0; i < 9; i += 1) {
    const tmp = (d[i] + (9 - i)) % 10
    let v = (tmp * 2 ** (9 - i)) % 9
    if (tmp !== 0 && v === 0) v = 9
    sum += v
  }
  return (10 - (sum % 10)) % 10 === d[9]
}

export function isValidTaxNumber(value: string): boolean {
  return isValidVkn(value) || isValidTcKn(value)
}

export function isSafeText(value: string): boolean {
  // eslint-disable-next-line no-control-regex
  if (/[\u0000-\u0008\u000B\u000C\u000E-\u001F\u007F-\u009F\u200B\u202E\uFEFF]/.test(value)) return false
  return !/<[A-Za-z/!?]/.test(value)
}

type Rule = (value: string) => string | null

/** Optional fields: a blank value passes, anything else must satisfy the rule. */
function optional(rule: (value: string) => boolean, message: string): Rule {
  return value => (!value.trim() || rule(value.trim()) ? null : message)
}

export const rules = {
  required: ((value: string) => (value.trim() ? null : MESSAGES.required)) as Rule,
  email: optional(isValidEmail, MESSAGES.email),
  phone: optional(v => normalizePhone(v) !== null, MESSAGES.phone),
  tcKn: optional(isValidTcKn, MESSAGES.tcKn),
  taxNumber: optional(isValidTaxNumber, MESSAGES.taxNumber),
  text: optional(isSafeText, MESSAGES.text),
  maxLength: (max: number): Rule => value => (value.length > max ? `En fazla ${max} karakter girilebilir.` : null)
}

/** Runs several rules per field and keeps the first message for each failing field. */
export function validateFields<T extends Record<string, string>>(
  values: T,
  schema: Partial<Record<keyof T, Rule[]>>
): Record<string, string> {
  const errors: Record<string, string> = {}
  for (const key of Object.keys(schema) as (keyof T)[]) {
    for (const rule of schema[key] ?? []) {
      const message = rule(values[key] ?? '')
      if (message) { errors[key as string] = message; break }
    }
  }
  return errors
}

export interface FieldErrorEntry { code?: string; field: string; message: string }

/** Picks the per-field messages out of an API error body (new `fieldErrors`, or legacy `validationErrors`). */
export function fieldErrorsFrom(details: { fieldErrors?: FieldErrorEntry[]; validationErrors?: Record<string, string> } | undefined): Record<string, string> {
  const result: Record<string, string> = {}
  if (!details) return result
  for (const entry of details.fieldErrors ?? []) result[entry.field] = entry.message
  for (const [field, message] of Object.entries(details.validationErrors ?? {})) result[field] ??= message
  return result
}

export function maskIdentifier(value: string | null | undefined): string {
  if (!value) return '—'
  return value.length <= 3 ? value : `${'•'.repeat(value.length - 3)}${value.slice(-3)}`
}

const passwordCommon = new Set([
  'password', 'password1', 'password12', 'password123', 'password1234', 'passw0rd', 'p@ssw0rd', 'p@ssword',
  'qwerty', 'qwerty123', 'qwertyuiop', 'qwerty1234', 'asdfghjkl', 'zxcvbnm', '1q2w3e4r', '1qaz2wsx',
  'iloveyou', 'welcome', 'welcome1', 'welcome123', 'admin', 'admin123', 'admin1234', 'administrator',
  'letmein', 'monkey', 'dragon', 'football', 'baseball', 'abc123', 'abcd1234', 'abcdef123', 'trustno1',
  'sifre', 'sifre123', 'sifre1234', 'parola', 'parola123', 'parola1234', 'halerp', 'halerp123', 'halerp1234',
  'istanbul', 'istanbul34', 'ankara06', 'izmir35', 'fenerbahce', 'galatasaray', 'besiktas', 'trabzonspor',
  'changeme', 'changeme1', 'default', 'test1234', 'testtest', 'test123456', '123456789', '1234567890',
  '12345678', '0123456789', '987654321', '111111111', '1234qwer', 'qwer1234', 'asdf1234', 'zaq12wsx'
])

/** Same rules as the backend PasswordPolicy; returns a Turkish reason or `null`. */
export function passwordViolation(password: string, username?: string): string | null {
  if (password.length < 10) return 'Şifre en az 10 karakter olmalıdır.'
  if (password.length > 64 || new TextEncoder().encode(password).length > 72) return 'Şifre en fazla 64 karakter olabilir.'
  if (/[\u0000-\u001f\u007f-\u009f]/u.test(password) || password !== password.trim()) {
    return 'Şifre başında/sonunda boşluk veya geçersiz karakter içeremez.'
  }
  if (!/\p{L}/u.test(password) || !/[^\p{L}]/u.test(password)) return 'Şifre en az bir harf ile bir rakam veya sembol içermelidir.'
  const folded = password.toLowerCase()
  if (passwordCommon.has(folded) || passwordCommon.has(folded.replace(/[^a-z0-9]/g, ''))) {
    return 'Bu şifre çok yaygın kullanılıyor. Lütfen daha özgün bir şifre seçin.'
  }
  if (new Set(password).size <= 2 || isPasswordSequence(folded)) return 'Şifre tekrar eden veya ardışık karakterlerden oluşamaz.'
  const normalizedUsername = username?.trim().toLowerCase()
  if (normalizedUsername && normalizedUsername.length >= 3 && folded.includes(normalizedUsername)) return 'Şifre kullanıcı adınızı içeremez.'
  return null
}

function isPasswordSequence(value: string): boolean {
  if (value.length < 2) return false
  const step = value.charCodeAt(1) - value.charCodeAt(0)
  if (Math.abs(step) !== 1) return false
  for (let index = 1; index < value.length; index += 1) {
    if (value.charCodeAt(index) - value.charCodeAt(index - 1) !== step) return false
  }
  return true
}

/** One readable sentence for forms that show a single error banner: "Telefon: Lütfen geçerli …". */
export function describeProblems<T extends Record<string, string>>(
  values: T,
  schema: Partial<Record<keyof T, Rule[]>>,
  labels: Partial<Record<keyof T, string>>
): string | null {
  const problems = Object.entries(validateFields(values, schema))
  return problems.length ? problems.map(([key, message]) => `${labels[key as keyof T] ?? key}: ${message}`).join(' ') : null
}
