/** Monotonic identity for async work owned by one desktop authentication session. */
export class SessionGeneration {
  private value = 0

  advance(): number { this.value += 1; return this.value }
  capture(): number { return this.value }
  isCurrent(generation: number): boolean { return generation === this.value }
}
