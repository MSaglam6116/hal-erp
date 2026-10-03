package com.halerp.backend.customer.application;

import com.halerp.backend.shared.validation.InputRules;

import com.halerp.backend.customer.api.dto.*;
import com.halerp.backend.customer.domain.Customer;
import com.halerp.backend.customer.persistence.CustomerRepository;
import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.audit.domain.AuditAction;
import com.halerp.backend.audit.domain.AuditEntityType;
import com.halerp.backend.organization.application.OrganizationNotFoundException;
import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.organization.persistence.OrganizationRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.access.AccessDeniedException;
import com.halerp.backend.shared.security.CurrentUser;

import java.util.List;
import java.util.UUID;
import java.util.*;
import org.springframework.data.domain.PageRequest;

@Service
public class CustomerService {
    private final CustomerRepository customerRepository;
    private final OrganizationRepository organizationRepository;
    private final CurrentUser currentUser;
    private final AuditService auditService;
    private final CustomerRiskService riskService;
    public CustomerService(CustomerRepository customerRepository, OrganizationRepository organizationRepository,
                           CurrentUser currentUser, AuditService auditService,CustomerRiskService riskService) {
        this.customerRepository = customerRepository;
        this.organizationRepository = organizationRepository;
        this.currentUser = currentUser; this.auditService = auditService;this.riskService=riskService;
    }
    @Transactional
    public CustomerResponse create(UUID organizationId, CreateCustomerRequest request) {
        requireCurrentOrganization(organizationId);
        Organization organization = organizationRepository.findById(organizationId)
                .orElseThrow(() -> new OrganizationNotFoundException(organizationId));
        Customer customer = new Customer(organization, request.customerType(), request.name().trim(),
                trimToNull(request.nationalId()), trimToNull(request.taxNumber()), trimToNull(request.taxOffice()),
                InputRules.normalizePhone(request.phone()), InputRules.normalizeEmail(request.email()), trimToNull(request.city()),
                trimToNull(request.district()), trimToNull(request.address()));
        customer = customerRepository.saveAndFlush(customer);
        auditService.record(organizationId, null, AuditEntityType.CUSTOMER, customer.getId(),
                AuditAction.CREATE, Map.of("businessNumber", customer.getBusinessNumber(), "entityLabel", customer.getName()));
        return toResponse(customer);
    }
    @Transactional(readOnly = true)
    public List<CustomerResponse> findByOrganization(UUID organizationId) {
        if (!organizationRepository.existsById(organizationId)) throw new OrganizationNotFoundException(organizationId);
        List<Customer> rows=customerRepository.findAllByOrganizationIdOrderByNameAsc(organizationId);Map<UUID,CustomerRiskResponse> risks=riskMap(rows.stream().map(Customer::getId).toList());return rows.stream().map(c->toResponse(c,risks.getOrDefault(c.getId(),CustomerRiskService.normal()))).toList();
    }
    @Transactional(readOnly = true)
    public List<CustomerResponse> searchForSelection(UUID organizationId, String query, Boolean active, int limit) {
        requireCurrentOrganization(organizationId);
        if (!organizationRepository.existsById(organizationId)) throw new OrganizationNotFoundException(organizationId);
        String term = boundedQuery(query);
        List<Customer> rows = customerRepository.searchForSelection(organizationId, term, active,
                PageRequest.of(0, Math.min(50, Math.max(1, limit))));
        Map<UUID, CustomerRiskResponse> risks = riskMap(rows.stream().map(Customer::getId).toList());
        return rows.stream().map(customer -> toResponse(customer,
                risks.getOrDefault(customer.getId(), CustomerRiskService.normal()))).toList();
    }
    @Transactional(readOnly = true)
    public CustomerResponse findById(UUID id) { Customer c=getCustomer(id);return toResponse(c,riskMap(List.of(id)).getOrDefault(id,CustomerRiskService.normal())); }
    public CustomerRiskResponse updateRisk(UUID id,UpdateCustomerRiskRequest request){return riskService.update(id,request);}
    @Transactional
    public CustomerResponse updateActive(UUID id, boolean active) {
        Customer customer = customerRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new CustomerNotFoundException(id));
        requireCurrentOrganization(customer.getOrganization().getId());
        if (customer.isActive() == active) return toResponse(customer);
        boolean before = customer.isActive();
        customer.setActive(active);
        customerRepository.saveAndFlush(customer);
        auditService.record(customer.getOrganization().getId(), null, AuditEntityType.CUSTOMER, id,
                active ? AuditAction.ACTIVATE : AuditAction.DEACTIVATE,
                Map.of("fromActive", before, "toActive", active));
        return toResponse(customer);
    }
    @Transactional
    public CustomerResponse update(UUID id, UpdateCustomerRequest request) {
        Customer customer = customerRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new CustomerNotFoundException(id));
        requireCurrentOrganization(customer.getOrganization().getId());
        String name = request.name().trim();
        String taxOffice = trimToNull(request.taxOffice()); String phone = InputRules.normalizePhone(request.phone());
        String email = normalizeEmail(request.email()); String city = trimToNull(request.city());
        String district = trimToNull(request.district()); String address = trimToNull(request.address());
        List<String> changed = new ArrayList<>();
        changed(changed, "name", customer.getName(), name); changed(changed, "taxOffice", customer.getTaxOffice(), taxOffice);
        changed(changed, "phone", customer.getPhone(), phone); changed(changed, "email", customer.getEmail(), email);
        changed(changed, "city", customer.getCity(), city); changed(changed, "district", customer.getDistrict(), district);
        changed(changed, "address", customer.getAddress(), address);
        if (changed.isEmpty()) return toResponse(customer);
        customer.updateDetails(name, taxOffice, phone, email, city, district, address);
        customerRepository.saveAndFlush(customer);
        auditService.record(customer.getOrganization().getId(), null, AuditEntityType.CUSTOMER,
                customer.getId(), AuditAction.UPDATE, Map.of("changedFields", changed));
        return toResponse(customer);
    }
    private Customer getCustomer(UUID id) {
        return customerRepository.findById(id).orElseThrow(() -> new CustomerNotFoundException(id));
    }
    private static String trimToNull(String value) { return value == null || value.isBlank() ? null : value.trim(); }
    private static String normalizeEmail(String value) { String email = trimToNull(value); return email == null ? null : email.toLowerCase(Locale.ROOT); }
    private static String boundedQuery(String value) { String term = value == null ? "" : value.trim(); return term.substring(0, Math.min(100, term.length())); }
    private void requireCurrentOrganization(UUID organizationId) { if (!currentUser.organizationId().equals(organizationId)) throw new AccessDeniedException("Access denied"); }
    private static void changed(List<String> fields, String field, Object before, Object after) { if (!Objects.equals(before, after)) fields.add(field); }
    private Map<UUID,CustomerRiskResponse> riskMap(Collection<UUID> ids){Map<UUID,CustomerRiskResponse> result=riskService.responses(ids);return result==null?Map.of():result;}
    private CustomerResponse toResponse(Customer customer) {return toResponse(customer,riskMap(List.of(customer.getId())).getOrDefault(customer.getId(),CustomerRiskService.normal()));}
    private static CustomerResponse toResponse(Customer customer,CustomerRiskResponse risk) {
        return new CustomerResponse(customer.getId(), customer.getBusinessNumber(), customer.getOrganization().getId(), customer.getCustomerType(),
                customer.getName(), customer.getNationalId(), customer.getTaxNumber(), customer.getTaxOffice(),
                customer.getPhone(), customer.getEmail(), customer.getCity(), customer.getDistrict(),
                customer.getAddress(), customer.isActive(), customer.getCreatedAt(), customer.getUpdatedAt(),risk);
    }
}
