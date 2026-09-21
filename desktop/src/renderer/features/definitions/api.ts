import { apiRequest } from '../../api/client'
import type { BranchResponse, CloneCommercialRuleRequest, CommercialRuleOverlapResponse, CommercialRulePreviewRequest, CommercialRulePreviewResponse, CommercialRuleResponse, CompanyResponse, CreateBranchRequest, CreateCommercialRuleRequest, CreateCompanyRequest, CreateCustomerRequest, CreateProducerRequest, CreateProductRequest, CustomerResponse, ProducerResponse, ProductResponse, UpdateCustomerRequest, UpdateProducerRequest, UpdateProductRequest,UpdateCustomerRiskRequest,CustomerRiskResponse,PageResponse,ProductCatalogOption } from './types'

function active<T>(path: string, value: boolean): Promise<T> {
  return apiRequest<T>(path, { method: 'PATCH', body: JSON.stringify({ active: value }) })
}
export const definitionsApi = {
  listCustomers: (organizationId: string) => apiRequest<CustomerResponse[]>(`/api/organizations/${organizationId}/customers`),
  getCustomer: (id: string) => apiRequest<CustomerResponse>(`/api/customers/${id}`),
  createCustomer: (organizationId: string, body: CreateCustomerRequest, submissionKey?: string) => apiRequest<CustomerResponse>(`/api/organizations/${organizationId}/customers`, { method: 'POST', headers: submissionKey ? { 'Idempotency-Key': submissionKey } : undefined, body: JSON.stringify(body) }),
  updateCustomer: (id: string, body: UpdateCustomerRequest) => apiRequest<CustomerResponse>(`/api/customers/${id}`, { method: 'PUT', body: JSON.stringify(body) }),
  setCustomerActive: (id: string, value: boolean) => active<CustomerResponse>(`/api/customers/${id}/active`, value),
  updateCustomerRisk:(id:string,body:UpdateCustomerRiskRequest)=>apiRequest<CustomerRiskResponse>(`/api/customers/${id}/risk`,{method:'PUT',body:JSON.stringify(body)}),
  listProducers: (organizationId: string) => apiRequest<ProducerResponse[]>(`/api/organizations/${organizationId}/producers`),
  getProducer: (id: string) => apiRequest<ProducerResponse>(`/api/producers/${id}`),
  createProducer: (organizationId: string, body: CreateProducerRequest, submissionKey?: string) => apiRequest<ProducerResponse>(`/api/organizations/${organizationId}/producers`, { method: 'POST', headers: submissionKey ? { 'Idempotency-Key': submissionKey } : undefined, body: JSON.stringify(body) }),
  updateProducer: (id: string, body: UpdateProducerRequest) => apiRequest<ProducerResponse>(`/api/producers/${id}`, { method: 'PUT', body: JSON.stringify(body) }),
  setProducerActive: (id: string, value: boolean) => active<ProducerResponse>(`/api/producers/${id}/active`, value),
  listProducts: (organizationId: string) => apiRequest<ProductResponse[]>(`/api/organizations/${organizationId}/products`),
  searchProducts:(organizationId:string,query:string)=>apiRequest<PageResponse<ProductResponse>>(`/api/organizations/${organizationId}/products/search?${query}`),
  listProductOptions:(organizationId:string,type:'CATEGORY'|'VARIETY'|'GRADE',active?:boolean)=>apiRequest<PageResponse<ProductCatalogOption>>(`/api/organizations/${organizationId}/product-catalog-options?type=${type}${active===undefined?'':`&active=${active}`}&size=100`),
  getProduct: (id: string) => apiRequest<ProductResponse>(`/api/products/${id}`),
  createProduct: (organizationId: string, body: CreateProductRequest) => apiRequest<ProductResponse>(`/api/organizations/${organizationId}/products`, { method: 'POST', body: JSON.stringify(body) }),
  updateProduct: (id: string, body: UpdateProductRequest) => apiRequest<ProductResponse>(`/api/products/${id}`, { method: 'PUT', body: JSON.stringify(body) }),
  setProductActive: (id: string, value: boolean) => active<ProductResponse>(`/api/products/${id}/active`, value),
  uploadProductImage:(id:string,file:File)=>{const body=new FormData();body.append('file',file);return apiRequest<ProductResponse>(`/api/products/${id}/image`,{method:'PUT',body})},
  removeProductImage:(id:string)=>apiRequest<ProductResponse>(`/api/products/${id}/image`,{method:'DELETE'}),
  listRules: (organizationId: string) => apiRequest<CommercialRuleResponse[]>(`/api/organizations/${organizationId}/commercial-charge-definitions`),
  getRule: (id: string) => apiRequest<CommercialRuleResponse>(`/api/commercial-charge-definitions/${id}`),
  createRule: (organizationId: string, body: CreateCommercialRuleRequest) => apiRequest<CommercialRuleResponse>(`/api/organizations/${organizationId}/commercial-charge-definitions`, { method: 'POST', body: JSON.stringify(body) }),
  cloneRule: (id:string, body:CloneCommercialRuleRequest) => apiRequest<CommercialRuleResponse>(`/api/commercial-charge-definitions/${id}/clone`,{method:'POST',body:JSON.stringify(body)}),
  expireRule: (id:string, effectiveTo:string) => apiRequest<CommercialRuleResponse>(`/api/commercial-charge-definitions/${id}/effective-to`,{method:'PATCH',body:JSON.stringify({effectiveTo})}),
  ruleOverlaps: (id:string) => apiRequest<CommercialRuleOverlapResponse[]>(`/api/commercial-charge-definitions/${id}/overlaps`),
  previewRules: (organizationId:string, body:CommercialRulePreviewRequest) => apiRequest<CommercialRulePreviewResponse>(`/api/organizations/${organizationId}/commercial-charge-definitions/preview`,{method:'POST',body:JSON.stringify(body)}),
  setRuleActive: (id: string, value: boolean) => active<CommercialRuleResponse>(`/api/commercial-charge-definitions/${id}/active`, value),
  listCompanies: (organizationId:string) => apiRequest<CompanyResponse[]>(`/api/organizations/${organizationId}/companies`),
  getCompany: (id:string) => apiRequest<CompanyResponse>(`/api/companies/${id}`),
  createCompany: (organizationId:string, body:CreateCompanyRequest) => apiRequest<CompanyResponse>(`/api/organizations/${organizationId}/companies`,{method:'POST',body:JSON.stringify(body)}),
  setCompanyActive: (id:string,value:boolean) => active<CompanyResponse>(`/api/companies/${id}/active`,value),
  listBranches: (organizationId:string) => apiRequest<BranchResponse[]>(`/api/organizations/${organizationId}/branches`),
  listCompanyBranches: (companyId:string) => apiRequest<BranchResponse[]>(`/api/companies/${companyId}/branches`),
  getBranch: (id:string) => apiRequest<BranchResponse>(`/api/branches/${id}`),
  createBranch: (companyId:string,body:CreateBranchRequest) => apiRequest<BranchResponse>(`/api/companies/${companyId}/branches`,{method:'POST',body:JSON.stringify(body)}),
  setBranchActive: (id:string,value:boolean) => active<BranchResponse>(`/api/branches/${id}/active`,value),
  setBranchOperatingMode: (id:string,policy:'TRADER_ONLY'|'COMMISSION_AGENT_ONLY'|'MIXED',defaultMode:'TRADER'|'COMMISSION_AGENT') =>
    apiRequest<BranchResponse>(`/api/branches/${id}/operating-mode`,{method:'PATCH',body:JSON.stringify({policy,defaultMode})})
}
