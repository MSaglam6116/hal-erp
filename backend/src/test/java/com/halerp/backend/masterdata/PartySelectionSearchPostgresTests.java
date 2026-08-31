package com.halerp.backend.masterdata;

import com.halerp.backend.BackendApplication;
import com.halerp.backend.customer.domain.Customer;
import com.halerp.backend.customer.domain.CustomerType;
import com.halerp.backend.customer.persistence.CustomerRepository;
import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.organization.persistence.OrganizationRepository;
import com.halerp.backend.producer.domain.Producer;
import com.halerp.backend.producer.domain.ProducerType;
import com.halerp.backend.producer.persistence.ProducerRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(classes = BackendApplication.class)
@Transactional
class PartySelectionSearchPostgresTests {
    @Autowired OrganizationRepository organizations;
    @Autowired CustomerRepository customers;
    @Autowired ProducerRepository producers;

    @Test
    void customerSearchFiltersActiveTenantMatchesAndKeepsDeterministicOrder() {
        Organization first = organization("CUS-A"), second = organization("CUS-B");
        Customer beta = customer(first, "Beta Müşteri", null, "555200", true);
        Customer alfa = customer(first, "Alfa Müşteri", "11111111111", "555100", true);
        customer(first, "Pasif Müşteri", null, "555300", false);
        customer(second, "Alfa Müşteri", "11111111111", "555100", true);
        customers.flush();

        assertThat(customers.searchForSelection(first.getId(), "", true, PageRequest.of(0, 1)))
                .extracting(Customer::getId).containsExactly(alfa.getId());
        assertThat(customers.searchForSelection(first.getId(), "5552", true, PageRequest.of(0, 20)))
                .extracting(Customer::getId).containsExactly(beta.getId());
        assertThat(customers.searchForSelection(first.getId(), "11111111111", true, PageRequest.of(0, 20)))
                .extracting(Customer::getId).containsExactly(alfa.getId());
    }

    @Test
    void producerSearchFiltersActiveTenantAndSupportsPhoneLookup() {
        Organization first = organization("PRO-A"), second = organization("PRO-B");
        Producer selected = producer(first, "Çiftçi Ali", "22222222222", "0532123", true);
        producer(first, "Pasif Ali", null, "0532124", false);
        producer(second, "Çiftçi Ali", "22222222222", "0532123", true);
        producers.flush();

        assertThat(producers.searchForSelection(first.getId(), "ali", true, PageRequest.of(0, 20)))
                .extracting(Producer::getId).containsExactly(selected.getId());
        assertThat(producers.searchForSelection(first.getId(), "0532123", true, PageRequest.of(0, 20)))
                .extracting(Producer::getId).containsExactly(selected.getId());
    }

    private Organization organization(String prefix) {
        return organizations.save(new Organization(prefix, prefix + "-" + UUID.randomUUID()));
    }
    private Customer customer(Organization organization, String name, String nationalId, String phone, boolean active) {
        Customer customer = new Customer(organization, CustomerType.COMPANY, name, nationalId, null, null, phone, null, null, null, null);
        customer.setActive(active); return customers.save(customer);
    }
    private Producer producer(Organization organization, String name, String nationalId, String phone, boolean active) {
        Producer producer = new Producer(organization, ProducerType.INDIVIDUAL, name, nationalId, null, null, phone, null, null, null, null);
        producer.setActive(active); return producers.save(producer);
    }
}
