package com.halerp.backend.product.api;
import com.halerp.backend.product.api.dto.ProductResponse;import com.halerp.backend.product.application.*;import org.springframework.core.io.Resource;import org.springframework.http.*;import org.springframework.security.access.prepost.PreAuthorize;import org.springframework.web.bind.annotation.*;import org.springframework.web.multipart.MultipartFile;import java.time.Duration;import java.util.UUID;
@RestController @RequestMapping("/api/products/{id}/image")
public class ProductMediaController{private final ProductMediaService media;public ProductMediaController(ProductMediaService media){this.media=media;}
 @GetMapping @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER','SALES','RECEIVING') and @accessControl.product(#id)") public ResponseEntity<Resource> get(@PathVariable UUID id){var image=media.read(id);return ResponseEntity.ok().contentType(image.contentType()).contentLength(image.size()).cacheControl(CacheControl.maxAge(Duration.ofHours(1)).cachePrivate()).body(image.resource());}
 @PutMapping(consumes=MediaType.MULTIPART_FORM_DATA_VALUE) @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER') and @accessControl.product(#id)") public ProductResponse replace(@PathVariable UUID id,@RequestPart("file")MultipartFile file){return media.replace(id,file);}
 @DeleteMapping @PreAuthorize("hasAnyRole('ORG_ADMIN','MANAGER') and @accessControl.product(#id)") public ProductResponse remove(@PathVariable UUID id){return media.remove(id);}
}
