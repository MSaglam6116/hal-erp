/** One form's submission identity; never shared/deduplicated by customer names or business fields. */
export class CreateSubmission {
  private attempt: { payload: string; key: string } | null = null
  private pending: Promise<unknown> | null = null

  execute<T>(payload: unknown, send: (key: string) => Promise<T>): Promise<T> {
    if (this.pending) return this.pending as Promise<T>
    const serialized = JSON.stringify(payload)
    if (this.attempt?.payload !== serialized) this.attempt = { payload: serialized, key: crypto.randomUUID() }
    const key = this.attempt.key
    // Defer the callback until pending is assigned, including callbacks that throw synchronously.
    const request = Promise.resolve().then(() => send(key)).then(result => {
      this.attempt = null
      return result
    }).finally(() => { this.pending = null })
    this.pending = request
    // Keep the key after failure: a lost response may have committed. Edited input starts a new submission.
    return request
  }
}
