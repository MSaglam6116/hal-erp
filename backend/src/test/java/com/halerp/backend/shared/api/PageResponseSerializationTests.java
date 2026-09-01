package com.halerp.backend.shared.api;

import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PageResponseSerializationTests {
    private final ObjectMapper objectMapper = JsonMapper.builder().build();

    @Test
    void serializesStableFrontendCompatiblePageShape() throws Exception {
        var source = new PageImpl<>(List.of("first", "second"), PageRequest.of(2, 5), 12);

        var json = objectMapper.readTree(objectMapper.writeValueAsBytes(PageResponse.from(source)));

        assertThat(json.get("content").get(0).stringValue()).isEqualTo("first");
        assertThat(json.get("content").get(1).stringValue()).isEqualTo("second");
        assertThat(json.get("number").asInt()).isEqualTo(2);
        assertThat(json.get("size").asInt()).isEqualTo(5);
        assertThat(json.get("totalElements").asLong()).isEqualTo(12);
        assertThat(json.get("totalPages").asInt()).isEqualTo(3);
        assertThat(json.get("first").asBoolean()).isFalse();
        assertThat(json.get("last").asBoolean()).isTrue();
        assertThat(json.has("pageable")).isFalse();
        assertThat(json.has("sort")).isFalse();
    }
}
