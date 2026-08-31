package com.halerp.backend.onboarding.application;

import com.halerp.backend.onboarding.domain.ImportType;
import org.junit.jupiter.api.Test;
import java.nio.charset.StandardCharsets;
import static org.assertj.core.api.Assertions.*;

class PilotCsvParserTests {
    @Test void parsesUtf8TurkishCharactersQuotedDelimiterAndBlankRows(){
        String csv="type;name;national_id;tax_number;email\r\nINDIVIDUAL;\"Çağrı; Üzüm\";12345678901;;cagri@example.com\r\n;;;;\r\n";
        var parsed=PilotCsvParser.parse(ImportType.CUSTOMER,csv.getBytes(StandardCharsets.UTF_8));
        assertThat(parsed.rows()).hasSize(1);assertThat(parsed.rows().getFirst().data().get("name")).isEqualTo("Çağrı; Üzüm");
    }
    @Test void rejectsMalformedCsvDuplicateAndUnsupportedHeaders(){
        assertThatThrownBy(()->parse(ImportType.PRODUCT,"code;name;unit\n\"P1;x;KG" )).hasMessageContaining("Kapanmamış");
        assertThatThrownBy(()->parse(ImportType.PRODUCT,"code;name;code;unit\nP1;x;P1;KG")).hasMessageContaining("tekrarlı");
        assertThatThrownBy(()->parse(ImportType.PRODUCT,"code;name;unit;script\nP1;x;KG;x")).hasMessageContaining("Desteklenmeyen");
    }
    @Test void requiresHeadersAndBoundsRowsAndBytes(){
        assertThatThrownBy(()->parse(ImportType.PRODUCT,"code;name\nP1;x")).hasMessageContaining("Zorunlu");
        byte[] oversized=new byte[PilotCsvParser.MAX_BYTES+1];assertThatThrownBy(()->PilotCsvParser.parse(ImportType.PRODUCT,oversized)).hasMessageContaining("2 MB");
        StringBuilder rows=new StringBuilder("code;name;unit\n");for(int i=0;i<=PilotCsvParser.MAX_ROWS;i++)rows.append("P").append(i).append(";Ürün;KG\n");
        assertThatThrownBy(()->parse(ImportType.PRODUCT,rows.toString())).hasMessageContaining("10.000");
    }
    @Test void rejectsInvalidUtf8AndColumnCount(){
        assertThatThrownBy(()->PilotCsvParser.parse(ImportType.PRODUCT,new byte[]{(byte)0xc3,(byte)0x28})).hasMessageContaining("UTF-8");
        assertThatThrownBy(()->parse(ImportType.PRODUCT,"code;name;unit\nP1;Domates")).hasMessageContaining("sütun sayısı");
    }
    @Test void productTemplateRemainsBackwardCompatibleAndAcceptsOptionalCatalogFields(){
        var oldTemplate=parse(ImportType.PRODUCT,"code;name;category;unit\nP1;Domates;Sebze;KG");
        var catalogTemplate=parse(ImportType.PRODUCT,"code;name;category;variety;grade;unit\nP2;Domates;Sebze;Çeri;1. Sınıf;KG");
        assertThat(oldTemplate.rows().getFirst().data()).doesNotContainKeys("variety","grade");
        assertThat(catalogTemplate.rows().getFirst().data()).containsEntry("variety","Çeri").containsEntry("grade","1. Sınıf");
    }
    private static PilotCsvParser.ParsedCsv parse(ImportType type,String value){return PilotCsvParser.parse(type,value.getBytes(StandardCharsets.UTF_8));}
}
