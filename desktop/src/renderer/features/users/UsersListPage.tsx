import { RefreshButton } from '../../shared/RefreshButton'
import { useCallback, useEffect, useMemo, useState } from 'react'
import { Link, Navigate } from 'react-router-dom'
import { useAuth } from '../../auth/AuthContext'
import { formatDateTime } from '../../shared/format'
import { usersApi } from './api'
import { BranchAccessList } from './components/BranchAccessList'
import { RoleBadge } from './components/RoleBadge'
import { UserStatusBadge } from './components/UserStatusBadge'
import { userError } from './shared'
import type { UserResponse } from './types'
import { useRememberedState } from '../../shared/rememberedState'

type ActiveFilter = 'all' | 'active' | 'inactive'
export function UsersListPage(): React.JSX.Element {
  const { currentUser } = useAuth()
  const [users, setUsers] = useState<UserResponse[]>([])
  const [search, setSearch] = useRememberedState('users.search', '')
  const [filter, setFilter] = useRememberedState<ActiveFilter>('users.filter', 'all')
  const [loading, setLoading] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const allowed = currentUser?.roles.includes('ORG_ADMIN') ?? false
  const load = useCallback(async () => { setLoading(true); setError(null); try { setUsers(await usersApi.list()) } catch (caught) { setError(userError(caught, 'Kullanıcılar yüklenemedi.')) } finally { setLoading(false) } }, [])
  useEffect(() => { if (allowed) void load() }, [allowed, load])
  const filtered = useMemo(() => { const term = search.trim().toLocaleLowerCase('tr-TR'); return users.filter(user => {
    const matchesTerm = !term || `${user.username} ${user.firstName} ${user.lastName} ${user.email ?? ''}`.toLocaleLowerCase('tr-TR').includes(term)
    return matchesTerm && (filter === 'all' || user.active === (filter === 'active'))
  }) }, [users, search, filter])
  if (!allowed) return <Navigate to="/app" replace />
  return <div className="feature-page"><header className="page-header"><div><p className="eyebrow">Yönetim</p><div className="title-row"><h1>Kullanıcılar</h1><RefreshButton onClick={() => void load()} loading={loading} /></div><p>Organizasyon kullanıcıları, rolleri ve operasyonel şube erişimleri.</p></div><div className="toolbar-actions"><Link className="primary-link" to="/app/users/new">Yeni Kullanıcı</Link></div></header>
    <div className="organization-notice">Kullanıcı yönetimi mevcut organizasyonla sınırlıdır. Yetkiler ve şube erişimleri kaydetme sırasında doğrulanır.</div>
    <section className="user-list-toolbar"><label className="search-field"><span>Kullanıcı ara</span><input type="search" value={search} onChange={event => setSearch(event.target.value)} placeholder="Kullanıcı adı, ad soyad veya e-posta" /></label><label className="filter-field"><span>Durum</span><select value={filter} onChange={event => setFilter(event.target.value as ActiveFilter)}><option value="all">Tümü</option><option value="active">Aktif</option><option value="inactive">Pasif</option></select></label></section>
    {error && <div className="page-error" role="alert">{error}</div>}<section className="table-card table-scroll">{loading ? <div className="loading-state">Kullanıcılar yükleniyor…</div> : filtered.length === 0 ? <div className="empty-state"><strong>{users.length ? 'Filtreyle eşleşen kullanıcı yok.' : 'Henüz kullanıcı yok.'}</strong><p>{users.length ? 'Arama veya durum filtresini değiştirin.' : 'İlk kullanıcıyı oluşturabilirsiniz.'}</p></div> : <table className="data-table"><thead><tr><th>Kullanıcı Adı</th><th>Ad Soyad</th><th>E-posta</th><th>Roller</th><th>Şubeler</th><th>Durum</th><th>Oluşturma</th><th></th></tr></thead><tbody>{filtered.map(user => <tr key={user.id}><td><strong>{user.username}</strong>{user.id === currentUser?.id && <small className="self-label">Bu sizsiniz</small>}</td><td>{user.firstName} {user.lastName}</td><td>{user.email || '—'}</td><td><div className="access-chips compact-chips">{user.roles.map(role => <RoleBadge role={role} key={role} />)}</div></td><td><BranchAccessList branches={user.accessibleBranches} compact /></td><td><UserStatusBadge active={user.active} /></td><td>{formatDateTime(user.createdAt)}</td><td><Link className="table-link" to={`/app/users/${user.id}`}>Detay</Link></td></tr>)}</tbody></table>}</section></div>
}
