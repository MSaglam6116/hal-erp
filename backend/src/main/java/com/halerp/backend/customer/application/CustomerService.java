package com.halerp.backend.customer.application;

import com.halerp.backend.customer.api.dto.*;
import com.halerp.backend.customer.domain.Customer;
import com.halerp.backend.customer.persistence.CustomerRepository;
import com.halerp.backend.organization.application.OrganizationNotFoundException;
import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.organization.persistence.OrganizationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class CustomerService {
    private final CustomerRepository customerRepository;
    private final OrganizationRepository organizationRepository;
    public CustomerService(CustomerRepository customerRepository, OrganizationRepository organizationRepository) {
        this.customerRepository = customerRepository;
        this.organizationRepository = organizationRepository;
    }
    @Transactional
    public CustomerResponse create(UUID organizationId, CreateCustomerRequest request) {
        Organization organization = organizationRepository.findById(organizationId)
                .orElseThrow(() -> new OrganizationNotFoundException(organizationId));
        Customer customer = new Customer(organization, request.customerType(), request.name().trim(),
                trimToNull(request.nationalId()), trimToNull(request.taxNumber()), trimToNull(request.taxOffice()),
                trimToNull(request.phone()), trimToNull(request.email()), trimToNull(request.city()),
                trimToNull(request.district()), trimToNull(request.address()));
        return toResponse(customerRepository.save(customer));
    }
    @Transactional(readOnly = true)
    public List<CustomerResponse> findByOrganization(UUID organizationId) {
        if (!organizationRepository.existsById(organizationId)) throw new OrganizationNotFoundException(organizationId);
        return customerRepository.findAllByOrganizationIdOrderByNameAsc(organizationId).stream()
                .map(CustomerService::toResponse).toList();
    }
    @Transactional(readOnly = true)
    public CustomerResponse findById(UUID id) { return toResponse(getCustomer(id)); }
    @Transactional
    public CustomerResponse updateActive(UUID id, boolean active) {
        Customer customer = getCustomer(id);
        customer.setActive(active);
        return toResponse(customerRepository.saveAndFlush(customer));
    }
    private Customer getCustomer(UUID id) {
        return customerRepository.findById(id).orElseThrow(() -> new CustomerNotFoundException(id));
    }
    private static String trimToNull(String value) { return value == null || value.isBlank() ? null : value.trim(); }
    private static CustomerResponse toResponse(Customer customer) {
        return new CustomerResponse(customer.getId(), customer.getOrganization().getId(), customer.getCustomerType(),
                customer.getName(), customer.getNationalId(), customer.getTaxNumber(), customer.getTaxOffice(),
                customer.getPhone(), customer.getEmail(), customer.getCity(), customer.getDistrict(),
                customer.getAddress(), customer.isActive(), customer.getCreatedAt(), customer.getUpdatedAt());
    }
}
