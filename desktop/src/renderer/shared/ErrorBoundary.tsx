import { Component } from 'react'

interface State { failed: boolean }

/** Keeps a rendering failure from blanking the whole window; details go to the console for support. */
export class ErrorBoundary extends Component<{ children: React.ReactNode }, State> {
  state: State = { failed: false }

  static getDerivedStateFromError(): State { return { failed: true } }

  componentDidCatch(error: Error, info: React.ErrorInfo): void {
    console.error('Renderer error', error, info.componentStack)
  }

  render(): React.ReactNode {
    if (!this.state.failed) return this.props.children
    return (
      <main className="startup-error" role="alert">
        <h1>Bir sorun oluştu</h1>
        <p>Bu ekran görüntülenirken beklenmeyen bir hata oluştu. Girdiğiniz kaydedilmemiş bilgiler kaybolmuş olabilir.</p>
        <p><button type="button" className="primary-button compact" onClick={() => window.location.reload()}>Uygulamayı Yeniden Yükle</button></p>
      </main>
    )
  }
}
