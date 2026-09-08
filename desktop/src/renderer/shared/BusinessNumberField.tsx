/** The server assigns this value on save. Never preview or calculate the next number in the renderer. */
export function BusinessNumberField({ label, value }: { label: string; value?: string | null }): React.JSX.Element {
  return <label className="field">{label}<input readOnly value={value || 'Otomatik oluşturulacak'} /></label>
}
