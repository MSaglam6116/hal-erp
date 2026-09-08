package com.halerp.backend.businessnumber;

import com.halerp.backend.customer.api.dto.*;
import com.halerp.backend.producer.api.dto.*;
import com.halerp.backend.financial.api.dto.*;
import com.halerp.backend.inventory.api.dto.*;
import com.halerp.backend.receiving.api.dto.*;
import com.halerp.backend.sale.api.dto.*;
import com.halerp.backend.treasury.api.dto.CreateTreasuryTransferRequest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.databind.json.JsonMapper;
import java.lang.reflect.RecordComponent;
import java.util.Arrays;
import java.util.stream.Stream;
import static org.assertj.core.api.Assertions.*;

class ServerNumberedRequestJsonTests {
    private final JsonMapper mapper = JsonMapper.builder().findAndAddModules().build();
    static Stream<Class<?>> contracts() {
        return Stream.of(CreateSaleRequest.class, UpdateSaleRequest.class,
                CreateGoodsReceiptRequest.class, UpdateGoodsReceiptRequest.class,
                StockTransferRequest.class, CreateTreasuryTransferRequest.class, CreateStockAdjustmentRequest.class,
                CreateCustomerRequest.class, UpdateCustomerRequest.class, CreateProducerRequest.class, UpdateProducerRequest.class,
                CreateCustomerCollectionRequest.class, CreateProducerPaymentRequest.class);
    }

    @ParameterizedTest @MethodSource("contracts")
    void generatedNumberFieldsAreNotEditableRecordComponentsAndCannotBeSmuggledThroughJackson(Class<?> contract) {
        assertThat(Arrays.stream(contract.getRecordComponents()).map(RecordComponent::getName))
                .doesNotContain("businessNumber", "saleNumber", "receiptNumber", "lotNumber", "transferNumber");
        for (String field : new String[]{"businessNumber", "saleNumber", "receiptNumber", "lotNumber", "transferNumber"}) {
            assertThatThrownBy(() -> mapper.readValue("{\""+field+"\":\"STS-999999\"}", contract))
                    .as(contract.getSimpleName()+" rejects "+field)
                    .hasStackTraceContaining("İşlem numarası sunucu tarafından oluşturulur ve değiştirilemez.");
        }
    }

    @Test void externalCollectionAndPaymentReferencesRemainRecognizedInputFields() {
        var collection = mapper.readValue("{\"referenceNumber\":\"BANK-EXTERNAL-104\"}", CreateCustomerCollectionRequest.class);
        var payment = mapper.readValue("{\"referenceNumber\":\"RECEIPT-EXTERNAL-17\"}", CreateProducerPaymentRequest.class);
        assertThat(collection.referenceNumber()).isEqualTo("BANK-EXTERNAL-104");
        assertThat(payment.referenceNumber()).isEqualTo("RECEIPT-EXTERNAL-17");
    }

    @Test void internalTreasuryTransferReferenceIsNotAnExternalReference() {
        assertThat(Arrays.stream(CreateTreasuryTransferRequest.class.getRecordComponents()).map(RecordComponent::getName))
                .doesNotContain("referenceNumber");
        assertThatThrownBy(() -> mapper.readValue("{\"referenceNumber\":\"KTR-999999\"}", CreateTreasuryTransferRequest.class))
                .hasStackTraceContaining("İşlem numarası sunucu tarafından oluşturulur ve değiştirilemez.");
    }
}
