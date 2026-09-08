package com.halerp.backend.customer.persistence;

import com.halerp.backend.customer.domain.Customer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.Collection;
import org.springframework.data.domain.Pageable;

public interface CustomerRepository extends JpaRepository<Customer, UUID> {
    List<Customer> findAllByOrganizationIdOrderByNameAsc(UUID organizationId);
    Optional<Customer> findByOrganizationIdAndNationalId(UUID organizationId, String nationalId);
    Optional<Customer> findByOrganizationIdAndTaxNumber(UUID organizationId, String taxNumber);
    List<Customer> findAllByOrganizationIdAndNationalIdIn(UUID organizationId, Collection<String> nationalIds);
    List<Customer> findAllByOrganizationIdAndTaxNumberIn(UUID organizationId, Collection<String> taxNumbers);
    List<Customer> findAllByOrganizationIdAndNameIgnoreCase(UUID organizationId, String name);
    @Query("select customer from Customer customer where customer.organization.id=:organizationId and upper(customer.name) in :names")
    List<Customer> findAllByOrganizationIdAndUpperNameIn(@Param("organizationId") UUID organizationId,@Param("names") Collection<String> names);
    @Query("""
            select customer from Customer customer
            where customer.organization.id=:organizationId
              and (:active is null or customer.active=:active)
              and (:query='' or lower(customer.name) like lower(concat('%',:query,'%'))
                   or lower(customer.businessNumber) like lower(concat('%',:query,'%'))
                   or coalesce(customer.nationalId,'') like concat('%',:query,'%')
                   or coalesce(customer.taxNumber,'') like concat('%',:query,'%')
                   or coalesce(customer.phone,'') like concat('%',:query,'%'))
            order by customer.name asc, customer.id asc
            """)
    List<Customer> searchForSelection(@Param("organizationId") UUID organizationId,
                                      @Param("query") String query,
                                      @Param("active") Boolean active,
                                      Pageable pageable);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select customer from Customer customer where customer.id = :id")
    Optional<Customer> findByIdForUpdate(@Param("id") UUID id);
}
