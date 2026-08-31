package com.halerp.backend.product.api.dto;
import org.springframework.data.domain.Page;import java.util.List;
public record ProductCatalogOptionPageResponse(List<ProductCatalogOptionResponse> content,int number,int size,long totalElements,int totalPages,boolean first,boolean last){public static ProductCatalogOptionPageResponse from(Page<ProductCatalogOptionResponse> page){return new ProductCatalogOptionPageResponse(page.getContent(),page.getNumber(),page.getSize(),page.getTotalElements(),page.getTotalPages(),page.isFirst(),page.isLast());}}
