package com.halerp.backend.onboarding.application;

import com.halerp.backend.audit.domain.*;
import com.halerp.backend.audit.persistence.AuditEventRepository;
import com.halerp.backend.organization.domain.*;
import com.halerp.backend.organization.persistence.*;
import com.halerp.backend.subscription.domain.OrganizationSubscription;
import com.halerp.backend.subscription.persistence.OrganizationSubscriptionRepository;
import com.halerp.backend.platform.application.PlatformCatalogService;
import com.halerp.backend.product.application.OfficialCatalogMaterializationService;
import com.halerp.backend.subscription.persistence.SubscriptionEventRepository;
import com.halerp.backend.subscription.domain.SubscriptionEvent;
import org.springframework.beans.factory.annotation.Value;
import com.halerp.backend.user.application.UserService;
import com.halerp.backend.user.domain.*;
import com.halerp.backend.user.persistence.*;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;

@Service
public class PilotProvisioningService {
    private final OrganizationRepository organizations; private final CompanyRepository companies;
    private final BranchRepository branches; private final AppUserRepository users;
    private final UserBranchAccessRepository accesses; private final AuditEventRepository audits;
    private final OrganizationSubscriptionRepository subscriptions; private final PasswordEncoder passwordEncoder;
    private final PlatformCatalogService catalog; private final SubscriptionEventRepository subscriptionEvents;
    private final OfficialCatalogMaterializationService officialCatalogMaterialization;
    @Value("${halerp.provisioning.subscription-product-id:}") private String subscriptionProductId;
    public PilotProvisioningService(OrganizationRepository organizations,CompanyRepository companies,
            BranchRepository branches,AppUserRepository users,UserBranchAccessRepository accesses,
            AuditEventRepository audits,OrganizationSubscriptionRepository subscriptions,PasswordEncoder passwordEncoder,
            PlatformCatalogService catalog,SubscriptionEventRepository subscriptionEvents,
            OfficialCatalogMaterializationService officialCatalogMaterialization){this.organizations=organizations;this.companies=companies;
        this.branches=branches;this.users=users;this.accesses=accesses;this.audits=audits;this.subscriptions=subscriptions;this.passwordEncoder=passwordEncoder;
        this.catalog=catalog;this.subscriptionEvents=subscriptionEvents;this.officialCatalogMaterialization=officialCatalogMaterialization;}

    @Transactional
    public ProvisioningResult provision(ProvisioningCommand c){
        validate(c);String orgCode=code(c.organizationCode()),branchCode=code(c.branchCode()),username=UserService.normalize(c.adminUsername());
        Optional<Organization> existing=organizations.findByCodeForUpdate(orgCode);
        if(existing.isPresent())return verifyRetry(existing.get(),c,branchCode,username);
        if(subscriptionProductId==null||subscriptionProductId.isBlank())throw new IllegalStateException("Pilot provisioning requires an active catalog subscription-product-id");
        var assignment=catalog.assign(UUID.fromString(subscriptionProductId));
        Organization organization=organizations.saveAndFlush(new Organization(c.organizationName().trim(),orgCode));
        Company company=companies.saveAndFlush(new Company(organization,c.companyName().trim(),text(c.companyLegalName()),text(c.companyTaxNumber()),text(c.companyTaxOffice()),text(c.companyPhone()),text(c.companyEmail())));
        Branch branch=branches.saveAndFlush(new Branch(company,c.branchName().trim(),branchCode,c.branchCity().trim(),text(c.branchDistrict()),text(c.branchAddress()),text(c.branchPhone())));
        UserService.validatePassword(c.adminPassword());
        AppUser admin=users.saveAndFlush(new AppUser(organization,username,text(c.adminEmail()),passwordEncoder.encode(c.adminPassword()),c.adminFirstName().trim(),c.adminLastName().trim(),Set.of(UserRole.ORG_ADMIN)));
        accesses.saveAndFlush(new UserBranchAccess(admin,branch));
        officialCatalogMaterialization.materialize(organization.getId());
        Instant now=Instant.now();var subscription=subscriptions.saveAndFlush(new OrganizationSubscription(organization,assignment.product(),assignment.price(),now,now));
        subscriptionEvents.save(new SubscriptionEvent(subscription,"CREATED",null,now,null));
        audits.save(new AuditEvent(organization,branch,admin,AuditEntityType.ORGANIZATION,organization.getId(),AuditAction.PROVISION,now,Map.of("code",orgCode,"type","PILOT_PROVISIONING")));
        return new ProvisioningResult(organization.getId(),company.getId(),branch.getId(),admin.getId(),false);
    }
    private ProvisioningResult verifyRetry(Organization org,ProvisioningCommand c,String branchCode,String username){
        Optional<Company> company=companies.findByOrganizationIdAndName(org.getId(),c.companyName().trim());
        Optional<Branch> branch=company.flatMap(x->branches.findByCompanyIdAndCode(x.getId(),branchCode));
        Optional<AppUser> admin=users.findByOrganizationIdAndUsername(org.getId(),username);
        boolean exact=org.getName().equals(c.organizationName().trim())&&company.isPresent()&&branch.isPresent()&&admin.isPresent()
                &&admin.get().getRoles().contains(UserRole.ORG_ADMIN)&&accesses.existsByUserIdAndBranchId(admin.get().getId(),branch.get().getId())
                &&subscriptions.existsByOrganizationId(org.getId());
        if(!exact)throw new IllegalStateException("Organization code already exists with different or incomplete provisioning identity");
        return new ProvisioningResult(org.getId(),company.get().getId(),branch.get().getId(),admin.get().getId(),true);
    }
    private static void validate(ProvisioningCommand c){
        if(c==null)throw new IllegalStateException("Pilot provisioning configuration is missing");
        required(c.organizationName(),"organization name",150);required(c.organizationCode(),"organization code",50);
        required(c.companyName(),"company name",150);required(c.branchName(),"branch name",150);required(c.branchCode(),"branch code",50);required(c.branchCity(),"branch city",100);
        required(c.adminUsername(),"administrator username",100);required(c.adminPassword(),"administrator password",255);required(c.adminFirstName(),"administrator first name",100);required(c.adminLastName(),"administrator last name",100);
    }
    private static void required(String v,String field,int max){if(v==null||v.isBlank()||v.trim().length()>max)throw new IllegalStateException("Pilot provisioning "+field+" is missing or invalid");}
    private static String code(String v){return v.trim().toUpperCase(Locale.ROOT);}private static String text(String v){return v==null||v.isBlank()?null:v.trim();}
    public record ProvisioningCommand(String organizationName,String organizationCode,String companyName,String companyLegalName,
            String companyTaxNumber,String companyTaxOffice,String companyPhone,String companyEmail,String branchName,String branchCode,
            String branchCity,String branchDistrict,String branchAddress,String branchPhone,String adminUsername,String adminPassword,
            String adminFirstName,String adminLastName,String adminEmail){}
    public record ProvisioningResult(UUID organizationId,UUID companyId,UUID branchId,UUID adminUserId,boolean alreadyProvisioned){}
}
