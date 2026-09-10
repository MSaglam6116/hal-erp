import { unsavedChangesCopy } from '../../shared/unsavedChanges'
import { ConfirmDialog } from './ConfirmDialog'

export function UnsavedChangesDialog({ onStay, onLeave }: {
  onStay: () => void
  onLeave: () => void
}): React.JSX.Element {
  return <ConfirmDialog title={unsavedChangesCopy.title} cancelLabel={unsavedChangesCopy.stay}
    confirmLabel={unsavedChangesCopy.leave} danger busy={false} onClose={onStay} onConfirm={onLeave}>
    <p>{unsavedChangesCopy.message}<br />{unsavedChangesCopy.detail}</p>
  </ConfirmDialog>
}
