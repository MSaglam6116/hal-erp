/** Match URL components: custom schemes have opaque ("null") Node URL origins. */
export function isRendererNavigation(destination: string, rendererUrl = 'halerp://app/index.html'): boolean {
  try {
    const target = new URL(destination), renderer = new URL(rendererUrl)
    if (target.username || target.password) return false
    if (renderer.protocol === 'halerp:') {
      return renderer.host === 'app' && target.protocol === 'halerp:' && target.host === 'app'
    }
    // The configured Vite development renderer is the only HTTP(S) navigation contract.
    return (renderer.protocol === 'http:' || renderer.protocol === 'https:')
      && target.protocol === renderer.protocol && target.host === renderer.host
  } catch { return false }
}
