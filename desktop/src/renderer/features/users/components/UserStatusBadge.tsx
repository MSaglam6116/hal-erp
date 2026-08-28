export function UserStatusBadge({ active }: { active: boolean }): React.JSX.Element {
  return <span className={`status-badge ${active ? 'status-active' : 'status-inactive'}`}>{active ? 'Aktif' : 'Pasif'}</span>
}
