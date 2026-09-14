import { StatusBadge } from '../../../shared/StatusBadge'

export function UserStatusBadge({ active }: { active: boolean }): React.JSX.Element {
  return <StatusBadge tone={active ? 'active' : 'inactive'}>{active ? 'Aktif' : 'Pasif'}</StatusBadge>
}
