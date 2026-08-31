import { useEffect, useState } from 'react'
import { productCatalogApi } from './catalog'

export function ProductThumbnail({imageUrl,name,size='small'}:{imageUrl:string|null;name:string;size?:'small'|'large'}):React.JSX.Element{
 const [source,setSource]=useState<string|null>(null)
 useEffect(()=>{let active=true,objectUrl:string|null=null;if(!imageUrl){setSource(null);return}void productCatalogApi.image(imageUrl).then(blob=>{if(!active)return;objectUrl=URL.createObjectURL(blob);setSource(objectUrl)}).catch(()=>{if(active)setSource(null)});return()=>{active=false;if(objectUrl)URL.revokeObjectURL(objectUrl)}},[imageUrl])
 return <div className={`product-thumbnail ${size}`} aria-label={`${name} görseli`}>{source?<img src={source} alt=""/>:<span aria-hidden="true">Ü</span>}</div>
}
