package com.halerp.backend.search;

import com.halerp.backend.BackendApplication;
import com.halerp.backend.customer.domain.Customer;
import com.halerp.backend.customer.domain.CustomerType;
import com.halerp.backend.customer.persistence.CustomerRepository;
import com.halerp.backend.organization.domain.Branch;
import com.halerp.backend.organization.domain.Company;
import com.halerp.backend.organization.domain.Organization;
import com.halerp.backend.organization.persistence.BranchRepository;
import com.halerp.backend.organization.persistence.CompanyRepository;
import com.halerp.backend.organization.persistence.OrganizationRepository;
import com.halerp.backend.producer.domain.Producer;
import com.halerp.backend.producer.domain.ProducerType;
import com.halerp.backend.producer.persistence.ProducerRepository;
import com.halerp.backend.receiving.api.dto.GoodsReceiptResponse;
import com.halerp.backend.receiving.application.GoodsReceiptService;
import com.halerp.backend.receiving.domain.GoodsReceipt;
import com.halerp.backend.receiving.domain.GoodsReceiptStatus;
import com.halerp.backend.receiving.persistence.GoodsReceiptRepository;
import com.halerp.backend.sale.api.dto.SaleResponse;
import com.halerp.backend.sale.application.SaleService;
import com.halerp.backend.sale.domain.Sale;
import com.halerp.backend.sale.domain.SaleStatus;
import com.halerp.backend.sale.persistence.SaleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(classes = BackendApplication.class)
@Transactional
class OperationalListSearchPostgresTests {
    @Autowired OrganizationRepository organizations;
    @Autowired CompanyRepository companies;
    @Autowired BranchRepository branches;
    @Autowired CustomerRepository customers;
    @Autowired ProducerRepository producers;
    @Autowired SaleRepository sales;
    @Autowired GoodsReceiptRepository receipts;
    @Autowired SaleService saleService;
    @Autowired GoodsReceiptService receiptService;

    private Branch branch;
    private Customer targetCustomer;
    private Producer targetProducer;

    @BeforeEach
    void setUp() {
        Organization organization = organizations.save(
                new Organization("Operational search QA", "SEARCH-" + UUID.randomUUID()));
        Company company = companies.save(new Company(
                organization, "Search company", null, null, null, null, null));
        branch = branches.save(new Branch(company, "Search branch", "SEARCH", "İstanbul", null, null, null));
        Branch otherBranch = branches.save(new Branch(company, "Other branch", "OTHER", "İstanbul", null, null, null));

        targetCustomer = customers.save(new Customer(organization, CustomerType.COMPANY, "Alpha Customer",
                null, null, null, null, null, null, null, null));
        Customer otherCustomer = customers.save(new Customer(organization, CustomerType.COMPANY, "Beta Customer",
                null, null, null, null, null, null, null, null));
        targetProducer = producers.save(new Producer(organization, ProducerType.COMPANY, "Alpha Producer",
                null, null, null, null, null, null, null, null));
        Producer otherProducer = producers.save(new Producer(organization, ProducerType.COMPANY, "Beta Producer",
                null, null, null, null, null, null, null, null));

        sales.save(new Sale(organization, company, branch, targetCustomer, "SaT-QA-Alpha",
                LocalDate.of(2026, 2, 15), null, new BigDecimal("100.00"), new BigDecimal("100.00")));
        Sale olderSale = new Sale(organization, company, branch, otherCustomer, "SAT-QA-BETA",
                LocalDate.of(2026, 2, 10), null, new BigDecimal("50.00"), new BigDecimal("50.00"));
        olderSale.cancel();
        sales.save(olderSale);
        sales.save(new Sale(organization, company, otherBranch, targetCustomer, "SaT-QA-Alpha-Other",
                LocalDate.of(2026, 2, 20), null, new BigDecimal("80.00"), new BigDecimal("80.00")));

        receipts.save(new GoodsReceipt(organization, company, branch, targetProducer, "Mk-QA-Alpha",
                LocalDate.of(2026, 2, 15), null));
        GoodsReceipt olderReceipt = new GoodsReceipt(organization, company, branch, otherProducer, "MK-QA-BETA",
                LocalDate.of(2026, 2, 10), null);
        olderReceipt.cancel();
        receipts.save(olderReceipt);
        receipts.save(new GoodsReceipt(organization, company, otherBranch, targetProducer, "Mk-QA-Alpha-Other",
                LocalDate.of(2026, 2, 20), null));
        receipts.flush();
    }

    @Test
    void saleSearchSupportsNullBlankCaseInsensitiveAndCombinedFiltersOnPostgres() {
        assertThat(saleNumbers(null)).containsExactly("SaT-QA-Alpha", "SAT-QA-BETA");
        assertThat(saleNumbers("   ")).containsExactly("SaT-QA-Alpha", "SAT-QA-BETA");
        assertThat(saleNumbers("QA-Alpha")).containsExactly("SaT-QA-Alpha");
        assertThat(saleNumbers("missing")).isEmpty();
        assertThat(saleNumbers("sat-qa-alpha")).containsExactly("SaT-QA-Alpha");

        assertThat(saleService.search(branch.getId(), SaleStatus.DRAFT,
                LocalDate.of(2026, 2, 14), LocalDate.of(2026, 2, 16), " alpha ",
                targetCustomer.getId(), 0, 5).getContent())
                .extracting(SaleResponse::saleNumber)
                .containsExactly("SaT-QA-Alpha");
    }

    @Test
    void goodsReceiptSearchSupportsNullBlankCaseInsensitiveAndCombinedFiltersOnPostgres() {
        assertThat(receiptNumbers(null)).containsExactly("Mk-QA-Alpha", "MK-QA-BETA");
        assertThat(receiptNumbers("   ")).containsExactly("Mk-QA-Alpha", "MK-QA-BETA");
        assertThat(receiptNumbers("QA-Alpha")).containsExactly("Mk-QA-Alpha");
        assertThat(receiptNumbers("missing")).isEmpty();
        assertThat(receiptNumbers("mk-qa-alpha")).containsExactly("Mk-QA-Alpha");

        assertThat(receiptService.search(branch.getId(), GoodsReceiptStatus.DRAFT,
                LocalDate.of(2026, 2, 14), LocalDate.of(2026, 2, 16), " alpha ",
                targetProducer.getId(), 0, 5).getContent())
                .extracting(GoodsReceiptResponse::receiptNumber)
                .containsExactly("Mk-QA-Alpha");
    }

    private java.util.List<String> saleNumbers(String number) {
        return saleService.search(branch.getId(), null, null, null, number, null, 0, 25)
                .getContent().stream().map(SaleResponse::saleNumber).toList();
    }

    private java.util.List<String> receiptNumbers(String number) {
        return receiptService.search(branch.getId(), null, null, null, number, null, 0, 25)
                .getContent().stream().map(GoodsReceiptResponse::receiptNumber).toList();
    }
}
