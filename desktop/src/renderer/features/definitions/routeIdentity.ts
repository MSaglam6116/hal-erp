export interface RouteRequest {
  readonly routeId: string
  accepts(entityId: string): boolean
  isCurrent(): boolean
  cancel(): void
}

/** Keeps async detail work bound to the route generation that started it. */
export class RouteIdentityGuard {
  private routeId: string | undefined
  private generation = 0

  routeTo(routeId: string | undefined): void {
    if (this.routeId === routeId) return
    this.routeId = routeId
    this.generation += 1
  }

  request(routeId: string): RouteRequest {
    const generation = this.generation
    let cancelled = false
    return {
      routeId,
      accepts: entityId => !cancelled
        && this.routeId === routeId
        && entityId === routeId
        && this.generation === generation,
      isCurrent: () => !cancelled && this.routeId === routeId && this.generation === generation,
      cancel: () => { cancelled = true }
    }
  }

  matches(routeId: string, entityId: string): boolean {
    return this.routeId === routeId && entityId === routeId
  }
}

/** Stable key for screens owned by more than one route/filter dimension. */
export function identityKey(...parts: Array<string | null | undefined>): string {
  return parts.map(part => part ?? '').join('\u001f')
}

export async function mutateCurrentRoute<T extends { id: string }>(
  guard: RouteIdentityGuard,
  routeId: string,
  displayedEntityId: string,
  mutation: (routeId: string) => Promise<T>
): Promise<T | null> {
  if (!guard.matches(routeId, displayedEntityId)) return null
  const request = guard.request(routeId)
  const result = await mutation(routeId)
  return request.accepts(result.id) ? result : null
}
