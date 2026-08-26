package com.halerp.backend.customer.persistence;

import com.halerp.backend.customer.domain.Customer;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface CustomerRepository extends JpaRepository<Customer, UUID> {
    List<Customer> findAllByOrganizationIdOrderByNameAsc(UUID organizationId);
}
