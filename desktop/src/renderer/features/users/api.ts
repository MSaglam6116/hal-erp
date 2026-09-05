import { apiRequest } from '../../api/client'
import type { CreateUserRequest, UpdateUserAccessRequest, UpdateUserProfileRequest, UserResponse } from './types'

export const usersApi = {
  list: () => apiRequest<UserResponse[]>('/api/users'),
  get: (id: string) => apiRequest<UserResponse>(`/api/users/${id}`),
  create: (payload: CreateUserRequest) => apiRequest<UserResponse>('/api/users', {
    method: 'POST', body: JSON.stringify(payload)
  }),
  setActive: (id: string, active: boolean) => apiRequest<UserResponse>(`/api/users/${id}/active`, {
    method: 'PATCH', body: JSON.stringify({ active })
  }),
  updateAccess: (id: string, payload: UpdateUserAccessRequest) => apiRequest<UserResponse>(`/api/users/${id}/access`, {
    method: 'PUT', body: JSON.stringify(payload)
  }),
  updateProfile: (id: string, payload: UpdateUserProfileRequest) => apiRequest<UserResponse>(`/api/users/${id}/profile`, {
    method: 'PUT', body: JSON.stringify(payload)
  }),
  resetPassword: (id: string, newPassword: string) => apiRequest<void>(`/api/users/${id}/reset-password`, {
    method: 'POST', body: JSON.stringify({ newPassword })
  })
}
