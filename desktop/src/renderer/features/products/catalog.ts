import { apiBlob, apiRequest } from '../../api/client'

export type UnitOfMeasure='KG'|'PIECE'|'CRATE'|'BOX'|'BAG'
export type CatalogOptionType='CATEGORY'|'VARIETY'|'GRADE'
export interface CatalogProduct{id:string;organizationId:string;code:string;name:string;displayName:string;categoryId:string|null;category:string|null;varietyId:string|null;variety:string|null;gradeId:string|null;grade:string|null;defaultUnit:UnitOfMeasure;active:boolean;imageUrl:string|null;imageUpdatedAt:string|null;createdAt:string;updatedAt:string}
export interface CatalogOption{id:string;organizationId:string;type:CatalogOptionType;name:string;active:boolean;createdAt:string;updatedAt:string}
export interface PageResponse<T>{content:T[];number:number;size:number;totalElements:number;totalPages:number;first:boolean;last:boolean}
export const productCatalogApi={
 search:(organizationId:string,parameters:URLSearchParams)=>apiRequest<PageResponse<CatalogProduct>>(`/api/organizations/${organizationId}/products/search?${parameters}`),
 get:(id:string)=>apiRequest<CatalogProduct>(`/api/products/${id}`),
 options:(organizationId:string,type:CatalogOptionType,active:boolean|undefined=true)=>apiRequest<PageResponse<CatalogOption>>(`/api/organizations/${organizationId}/product-catalog-options?type=${type}${active===undefined?'':`&active=${active}`}&size=100`),
 uploadImage:(id:string,file:File)=>{const body=new FormData();body.append('file',file);return apiRequest<CatalogProduct>(`/api/products/${id}/image`,{method:'PUT',body})},
 removeImage:(id:string)=>apiRequest<CatalogProduct>(`/api/products/${id}/image`,{method:'DELETE'}),
 image:(path:string)=>apiBlob(path)
}
