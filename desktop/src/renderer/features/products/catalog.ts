import { apiBlob, apiRequest } from '../../api/client'

export type UnitOfMeasure='KG'|'PIECE'|'CRATE'|'BOX'|'BAG'|'BUNCH'
export type CatalogOptionType='CATEGORY'|'VARIETY'|'GRADE'
export interface CatalogProduct extends ProductOrigin {id:string;organizationId:string;code:string;name:string;displayName:string;categoryId:string|null;category:string|null;varietyId:string|null;variety:string|null;gradeId:string|null;grade:string|null;defaultUnit:UnitOfMeasure;active:boolean;imageUrl:string|null;imageUpdatedAt:string|null;createdAt:string;updatedAt:string}
export interface CatalogOption{id:string;organizationId:string;type:CatalogOptionType;name:string;active:boolean;createdAt:string;updatedAt:string}
export interface PageResponse<T>{content:T[];number:number;size:number;totalElements:number;totalPages:number;first:boolean;last:boolean}
export interface OfficialCatalogVariant { id:string; name:string; notificationUnit:string; organizationProductId:string|null; organizationProductName:string|null; active:boolean }
export interface OfficialCatalogProduct { id:string; name:string; source:'HKS_TEBLIG'; variants:OfficialCatalogVariant[] }
export interface ProductOrigin { source?:'CUSTOM'|'HKS_TEBLIG'; officialVariantId?:string|null; officialProductName?:string|null; officialVariantName?:string|null; notificationUnit?:string|null }
export const productCatalogApi={
 official:(organizationId:string,parameters:URLSearchParams)=>apiRequest<PageResponse<OfficialCatalogProduct>>(`/api/organizations/${organizationId}/official-products?${parameters}`),
 configureOfficial:(organizationId:string,variantId:string,active:boolean)=>apiRequest<CatalogProduct>(`/api/organizations/${organizationId}/official-products/variants/${variantId}/configuration`,{method:'PUT',body:JSON.stringify({active})}),
 search:(organizationId:string,parameters:URLSearchParams)=>apiRequest<PageResponse<CatalogProduct>>(`/api/organizations/${organizationId}/products/search?${parameters}`),
 get:(id:string)=>apiRequest<CatalogProduct>(`/api/products/${id}`),
 options:(organizationId:string,type:CatalogOptionType,active:boolean|undefined=true)=>apiRequest<PageResponse<CatalogOption>>(`/api/organizations/${organizationId}/product-catalog-options?type=${type}${active===undefined?'':`&active=${active}`}&size=100`),
 uploadImage:(id:string,file:File)=>{const body=new FormData();body.append('file',file);return apiRequest<CatalogProduct>(`/api/products/${id}/image`,{method:'PUT',body})},
 removeImage:(id:string)=>apiRequest<CatalogProduct>(`/api/products/${id}/image`,{method:'DELETE'}),
 image:(path:string)=>apiBlob(path)
}
