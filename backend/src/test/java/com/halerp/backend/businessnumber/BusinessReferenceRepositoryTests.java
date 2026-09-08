package com.halerp.backend.businessnumber;

import com.halerp.backend.businessnumber.persistence.BusinessReferenceRepository;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import java.util.*;
import java.util.stream.IntStream;
import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class BusinessReferenceRepositoryTests {
    @Test void noQueryForEmptyPageAndDeduplicatedQueriesAreBoundedAndTenantScoped() {
        var jdbc=mock(NamedParameterJdbcTemplate.class);
        var repository=new BusinessReferenceRepository(jdbc);
        UUID org=UUID.randomUUID();
        assertThat(repository.find(org,List.of())).isEmpty();
        verifyNoInteractions(jdbc);
        List<UUID> ids=new ArrayList<>(IntStream.range(0,205).mapToObj(i->UUID.randomUUID()).toList());
        ids.addAll(List.copyOf(ids));
        List<Integer> sizes=new ArrayList<>();
        doAnswer(call->{
            String sql=call.getArgument(0);Map<?,?> params=call.getArgument(1);
            assertThat(sql.split("organization_id=:org",-1)).hasSize(6);
            assertThat(params.get("org")).isEqualTo(org);
            sizes.add(((Collection<?>)params.get("ids")).size());
            return null;
        }).when(jdbc).query(anyString(),anyMap(),any(RowCallbackHandler.class));
        repository.find(org,ids);
        assertThat(sizes).containsExactly(100,100,5);
        verify(jdbc,times(3)).query(anyString(),anyMap(),any(RowCallbackHandler.class));
    }
}
