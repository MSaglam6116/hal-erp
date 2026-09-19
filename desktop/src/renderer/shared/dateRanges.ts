/** Local calendar date `daysBack` days ago as yyyy-MM-dd, the value a date input holds. */
export function localDateString(daysBack = 0): string {
  const date = new Date()
  date.setDate(date.getDate() - daysBack)
  return `${date.getFullYear()}-${String(date.getMonth() + 1).padStart(2, '0')}-${String(date.getDate()).padStart(2, '0')}`
}
