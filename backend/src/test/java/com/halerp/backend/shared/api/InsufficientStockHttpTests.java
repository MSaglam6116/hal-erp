package com.halerp.backend.shared.api;

import com.halerp.backend.product.domain.*;
import com.halerp.backend.sale.api.SaleController;
import com.halerp.backend.sale.application.*;
import com.halerp.backend.shared.application.CreateSubmissionService;
import com.halerp.backend.shared.domain.UnitOfMeasure;
import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import java.util.UUID;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;
import static org.springframework.test.web.servlet.setup.MockMvcBuilders.standaloneSetup;

class InsufficientStockHttpTests {
    @Test void stockConflictHasTurkishLabelAndExactStructuredQuantitiesWithoutProductUuid() throws Exception {
        UUID productId = UUID.randomUUID(), saleId = UUID.randomUUID();
        Product product = mock(Product.class);
        OfficialProductVariant variant = mock(OfficialProductVariant.class);
        OfficialProduct official = mock(OfficialProduct.class);
        when(product.getId()).thenReturn(productId);
        when(product.getCode()).thenReturn("INTERNAL-CODE");
        when(product.getOfficialVariant()).thenReturn(variant);
        when(variant.getProduct()).thenReturn(official);
        when(official.getName()).thenReturn("DOMATES");
        when(variant.getName()).thenReturn("CHERRY");
        when(variant.displayName()).thenReturn("DOMATES · CHERRY");
        var failure = new InsufficientStockException(product, UnitOfMeasure.KG, new BigDecimal("999.000"), new BigDecimal("100.000"));
        SaleService sales = mock(SaleService.class);
        when(sales.complete(saleId)).thenThrow(failure);
        var mvc = standaloneSetup(new SaleController(sales, mock(CreateSubmissionService.class)))
                .setControllerAdvice(new GlobalExceptionHandler()).build();
        var body = mvc.perform(post("/api/sales/" + saleId + "/complete"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("INSUFFICIENT_STOCK"))
                .andExpect(jsonPath("$.error").value("Yetersiz stok"))
                .andExpect(jsonPath("$.details.productLabel").value("DOMATES · CHERRY"))
                .andExpect(jsonPath("$.details.requested").value("999.000"))
                .andExpect(jsonPath("$.details.available").value("100.000"))
                .andExpect(jsonPath("$.details.unit").value("KG"))
                .andReturn().getResponse().getContentAsString();
        assertThat(body).doesNotContain(productId.toString(), "INTERNAL-CODE", "Insufficient stock");
        assertThat(failure.userMessage()).contains("Talep edilen: 999 KG", "Kullanılabilir: 100 KG");
        assertThat(failure.getMessage()).contains(productId.toString());
    }
}
