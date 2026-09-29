package com.halerp.backend.onboarding.application;

import com.halerp.backend.audit.application.AuditService;
import com.halerp.backend.audit.domain.*;
import com.halerp.backend.customer.api.dto.CreateCustomerRequest;
import com.halerp.backend.customer.application.CustomerService;
import com.halerp.backend.customer.domain.CustomerType;
import com.halerp.backend.customer.persistence.CustomerRepository;
import com.halerp.backend.financial.application.FinancialLedgerService;
import com.halerp.backend.financial.domain.*;
import com.halerp.backend.inventory.domain.*;
import com.halerp.backend.inventory.persistence.*;
import com.halerp.backend.onboarding.domain.*;
import com.halerp.backend.onboarding.persistence.*;
import com.halerp.backend.organization.persistence.BranchRepository;
import com.halerp.backend.producer.api.dto.CreateProducerRequest;
import com.halerp.backend.producer.application.ProducerService;
import com.halerp.backend.producer.domain.ProducerType;
import com.halerp.backend.producer.persistence.ProducerRepository;
import com.halerp.backend.product.api.dto.CreateProductRequest;
import com.halerp.backend.product.application.ProductService;
import com.halerp.backend.product.persistence.ProductRepository;
import com.halerp.backend.shared.domain.UnitOfMeasure;
import com.halerp.backend.shared.security.CurrentUser;
import com.halerp.backend.user.domain.AppUser;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.*;

import java.math.BigDecimal;
import java.time.*;
import java.util.*;

@Service
public class ImportChunkService {
    private static final Set<ImportRowResult> PENDING=Set.of(ImportRowResult.VALID,ImportRowResult.MATCHED_EXISTING,ImportRowResult.SKIPPED);
    private final ImportBatchRepository batches; private final ImportRowRepository rows;
    private final ImportRowValidator validator; private final CustomerService customerService;
    private final ProducerService producerService; private final ProductService productService;
    private final CustomerRepository customers; private final ProducerRepository producers; private final ProductRepository products;
    private final BranchRepository branches; private final FinancialLedgerService ledger;
    private final OpeningInventoryRecordRepository openings; private final LotRepository lots;
    private final InventoryMovementRepository movements;
    private final CurrentUser current; private final EntityManager entityManager; private final AuditService audit;

    public ImportChunkService(ImportBatchRepository batches,ImportRowRepository rows,ImportRowValidator validator,
            CustomerService customerService,ProducerService producerService,ProductService productService,
            CustomerRepository customers,ProducerRepository producers,ProductRepository products,BranchRepository branches,
            FinancialLedgerService ledger,OpeningInventoryRecordRepository openings,LotRepository lots,
            InventoryMovementRepository movements,CurrentUser current,
            EntityManager entityManager,AuditService audit){
        this.batches=batches;this.rows=rows;this.validator=validator;this.customerService=customerService;
        this.producerService=producerService;this.productService=productService;this.customers=customers;this.producers=producers;
        this.products=products;this.branches=branches;this.ledger=ledger;this.openings=openings;this.lots=lots;
        this.movements=movements;this.current=current;this.entityManager=entityManager;this.audit=audit;
    }

    @Transactional(propagation=Propagation.REQUIRES_NEW)
    public int processNext(UUID batchId){
        ImportBatch batch=batches.findOwnedForUpdate(batchId,current.organizationId()).orElseThrow(()->new OnboardingImportException("İçe aktarma paketi bulunamadı."));
        if(batch.getStatus()==ImportBatchStatus.COMPLETED)return 0;
        if(batch.getStatus()!=ImportBatchStatus.IMPORTING)throw new OnboardingImportException("Paket içe aktarma durumunda değil.");
        List<ImportRow> chunk=rows.findTop100ByBatchIdAndImportedAtIsNullAndResultInOrderByRowNumberAsc(batchId,PENDING);
        for(ImportRow row:chunk)process(batch,row);
        rows.saveAllAndFlush(chunk);
        int imported=Math.toIntExact(rows.countByBatchIdAndResult(batchId,ImportRowResult.IMPORTED));
        int skipped=Math.toIntExact(rows.countByBatchIdAndResultIn(batchId,List.of(ImportRowResult.SKIPPED,ImportRowResult.MATCHED_EXISTING)));
        batch.progress(imported,skipped);batches.saveAndFlush(batch);
        return chunk.size();
    }

    private void process(ImportBatch batch,ImportRow row){
        if(row.getDecision()==ImportDecision.SKIP||row.getResult()==ImportRowResult.SKIPPED){row.skipped(row.getMatchedEntityId());return;}
        if(row.getDecision()==ImportDecision.MATCH_EXISTING){verifyMatch(batch,row);row.matched(row.getMatchedEntityId());return;}
        Map<String,String>d=row.getNormalizedData();UUID org=current.organizationId();
        UUID imported=switch(batch.getImportType()){
            case CUSTOMER->customerService.create(org,new CreateCustomerRequest(CustomerType.valueOf(d.get("type")),required(d,"name"),value(d,"national_id"),value(d,"tax_number"),value(d,"tax_office"),value(d,"phone"),value(d,"email"),value(d,"city"),value(d,"district"),value(d,"address"))).id();
            case PRODUCER->producerService.create(org,new CreateProducerRequest(ProducerType.valueOf(d.get("type")),required(d,"name"),value(d,"national_id"),value(d,"tax_number"),value(d,"tax_office"),value(d,"phone"),value(d,"email"),value(d,"city"),value(d,"district"),value(d,"address"))).id();
            case PRODUCT->productService.create(org,new CreateProductRequest(required(d,"code"),required(d,"name"),value(d,"category"),value(d,"variety"),value(d,"grade"),UnitOfMeasure.valueOf(d.get("unit")))).id();
            case CUSTOMER_OPENING_BALANCE->financial(batch,row,true);
            case PRODUCER_OPENING_BALANCE->financial(batch,row,false);
            case OPENING_INVENTORY->inventory(batch,row);
        };row.imported(imported);
    }
    private void verifyMatch(ImportBatch batch,ImportRow row){
        UUID id=row.getMatchedEntityId(),org=current.organizationId();boolean owned=switch(batch.getImportType()){
            case CUSTOMER->customers.findById(id).map(x->x.getOrganization().getId().equals(org)).orElse(false);
            case PRODUCER->producers.findById(id).map(x->x.getOrganization().getId().equals(org)).orElse(false);
            case PRODUCT->products.findById(id).map(x->x.getOrganization().getId().equals(org)).orElse(false);
            default->false;
        };if(!owned)throw new OnboardingImportException("Eşleşen kayıt artık kullanılamıyor.");
    }
    private UUID financial(ImportBatch batch,ImportRow row,boolean customer){
        Map<String,String>d=row.getNormalizedData();var validation=validator.validate(current.organizationId(),batch.getImportType(),d);
        if(validation.result()!=ImportRowResult.VALID||validation.matchedId()==null)throw new OnboardingImportException(validation.message());
        BigDecimal amount=ImportRowValidator.money(d.get("amount"),false); FinancialMovementType type=customer?FinancialMovementType.CUSTOMER_OPENING_BALANCE:FinancialMovementType.PRODUCER_OPENING_BALANCE;
        FinancialMovement movement=ledger.recordMovement(current.organizationId(),customer?FinancialPartyType.CUSTOMER:FinancialPartyType.PRODUCER,
                validation.matchedId(),type,amount,batch.getAdoptionDate(),"IMPORT_ROW",row.getId(),required(d,"reason"));
        audit.record(current.organizationId(),null,AuditEntityType.FINANCIAL_MOVEMENT,movement.getId(),AuditAction.IMPORT,
                Map.of("batchId",batch.getId(),"importType",batch.getImportType(),"amount",amount,"adoptionDate",batch.getAdoptionDate().toString()));
        return movement.getId();
    }
    private UUID inventory(ImportBatch batch,ImportRow row){
        Map<String,String>d=row.getNormalizedData();var validation=validator.validate(current.organizationId(),ImportType.OPENING_INVENTORY,d);
        if(validation.result()!=ImportRowResult.VALID)throw new OnboardingImportException(validation.message());
        var branchMatches=branches.findAllByCompanyOrganizationIdAndCodeIn(current.organizationId(),List.of(required(d,"branch_code")));
        if(branchMatches.size()!=1)throw new OnboardingImportException("Şube kodu artık tekil değil.");var branch=branchMatches.getFirst();
        var product=products.findByOrganizationIdAndCode(current.organizationId(),required(d,"product_code")).orElseThrow(()->new OnboardingImportException("Ürün bulunamadı."));
        BigDecimal quantity=ImportRowValidator.number(d.get("quantity"),3);String rawCost=value(d,"unit_cost");BigDecimal cost=rawCost==null?null:ImportRowValidator.money(rawCost,true).setScale(4);
        AppUser actor=entityManager.getReference(AppUser.class,current.userId());OpeningInventoryRecord opening=openings.saveAndFlush(new OpeningInventoryRecord(row,current.organization(),branch,product,quantity,UnitOfMeasure.valueOf(d.get("unit")),cost,batch.getAdoptionDate(),required(d,"reason"),actor));
        Instant occurred=batch.getAdoptionDate().atStartOfDay(ZoneId.of("Europe/Istanbul")).toInstant();
        Lot lot=lots.saveAndFlush(new Lot(opening,null,occurred));movements.saveAndFlush(new InventoryMovement(lot,InventoryMovementType.OPENING_INVENTORY,quantity,"OPENING_INVENTORY",opening.getId(),occurred));
        audit.record(current.organizationId(),branch.getId(),AuditEntityType.OPENING_INVENTORY,opening.getId(),AuditAction.IMPORT,
                Map.of("batchId",batch.getId(),"importType",batch.getImportType(),"quantity",quantity,"unit",opening.getUnit(),"knownCost",cost!=null,"adoptionDate",batch.getAdoptionDate().toString(),"code",product.getCode()));
        return opening.getId();
    }
    private static String required(Map<String,String>d,String key){String v=value(d,key);if(v==null)throw new OnboardingImportException(key+" zorunludur.");return v;}
    private static String value(Map<String,String>d,String key){return ImportRowValidator.empty(d.get(key));}
}
