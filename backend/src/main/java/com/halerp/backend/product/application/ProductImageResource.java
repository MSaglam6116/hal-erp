package com.halerp.backend.product.application;
import org.springframework.core.io.Resource;import org.springframework.http.MediaType;
public record ProductImageResource(Resource resource,MediaType contentType,long size){}
