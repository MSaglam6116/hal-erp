import { apiRequest } from '../../api/client'
import type { CommercialRuleResponse, CreateCommercialRuleRequest, CreateCustomerRequest, CreateProducerRequest, CreateProductRequest, CustomerResponse, ProducerResponse, ProductResponse } from './types'

function active<T>(path: string, value: boolean): Promise<T> {
  return apiRequest<T>(path, { method: 'PATCH', body: JSON.stringify({ active: value }) })
}
export const definitionsApi = {
  listCustomers: (organizationId: string) => apiRequest<CustomerResponse[]>(`/api/organizations/${organizationId}/customers`),
  getCustomer: (id: string) => apiRequest<CustomerResponse>(`/api/customers/${id}`),
  createCustomer: (organizationId: string, body: CreateCustomerRequest) => apiRequest<CustomerResponse>(`/api/organizations/${organizationId}/customers`, { method: 'POST', body: JSON.stringify(body) }),
  setCustomerActive: (id: string, value: boolean) => active<CustomerResponse>(`/api/customers/${id}/active`, value),
  listProducers: (organizationId: string) => apiRequest<ProducerResponse[]>(`/api/organizations/${organizationId}/producers`),
  getProducer: (id: string) => apiRequest<ProducerResponse>(`/api/producers/${id}`),
  createProducer: (organizationId: string, body: CreateProducerRequest) => apiRequest<ProducerResponse>(`/api/organizations/${organizationId}/producers`, { method: 'POST', body: JSON.stringify(body) }),
  setProducerActive: (id: string, value: boolean) => active<ProducerResponse>(`/api/producers/${id}/active`, value),
  listProducts: (organizationId: string) => apiRequest<ProductResponse[]>(`/api/organizations/${organizationId}/products`),
  getProduct: (id: string) => apiRequest<ProductResponse>(`/api/products/${id}`),
  createProduct: (organizationId: string, body: CreateProductRequest) => apiRequest<ProductResponse>(`/api/organizations/${organizationId}/products`, { method: 'POST', body: JSON.stringify(body) }),
  setProductActive: (id: string, value: boolean) => active<ProductResponse>(`/api/products/${id}/active`, value),
  listRules: (organizationId: string) => apiRequest<CommercialRuleResponse[]>(`/api/organizations/${organizationId}/commercial-charge-definitions`),
  getRule: (id: string) => apiRequest<CommercialRuleResponse>(`/api/commercial-charge-definitions/${id}`),
  createRule: (organizationId: string, body: CreateCommercialRuleRequest) => apiRequest<CommercialRuleResponse>(`/api/organizations/${organizationId}/commercial-charge-definitions`, { method: 'POST', body: JSON.stringify(body) }),
  setRuleActive: (id: string, value: boolean) => active<CommercialRuleResponse>(`/api/commercial-charge-definitions/${id}/active`, value)
}
