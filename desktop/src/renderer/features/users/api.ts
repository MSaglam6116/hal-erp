import { apiRequest } from '../../api/client'
import type { CreateUserRequest, UserResponse } from './types'

export const usersApi = {
  list: () => apiRequest<UserResponse[]>('/api/users'),
  get: (id: string) => apiRequest<UserResponse>(`/api/users/${id}`),
  create: (payload: CreateUserRequest) => apiRequest<UserResponse>('/api/users', {
    method: 'POST', body: JSON.stringify(payload)
  }),
  setActive: (id: string, active: boolean) => apiRequest<UserResponse>(`/api/users/${id}/active`, {
    method: 'PATCH', body: JSON.stringify({ active })
  })
}
