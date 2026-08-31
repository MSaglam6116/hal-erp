package com.halerp.backend.product.api.dto;
import org.springframework.data.domain.Page;
import java.util.List;
public record ProductPageResponse(List<ProductResponse> content,int number,int size,long totalElements,int totalPages,boolean first,boolean last){public static ProductPageResponse from(Page<ProductResponse> page){return new ProductPageResponse(page.getContent(),page.getNumber(),page.getSize(),page.getTotalElements(),page.getTotalPages(),page.isFirst(),page.isLast());}}
