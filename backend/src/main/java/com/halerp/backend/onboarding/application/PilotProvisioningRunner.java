package com.halerp.backend.onboarding.application;

import org.slf4j.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.*;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

@Component
@ConditionalOnProperty(name="halerp.provisioning.enabled",havingValue="true")
public class PilotProvisioningRunner implements ApplicationRunner {
    private static final Logger log=LoggerFactory.getLogger(PilotProvisioningRunner.class);
    private final PilotProvisioningService service;private final PilotProvisioningService.ProvisioningCommand command;
    public PilotProvisioningRunner(PilotProvisioningService service,
      @Value("${halerp.provisioning.organization-name:}")String orgName,@Value("${halerp.provisioning.organization-code:}")String orgCode,
      @Value("${halerp.provisioning.company-name:}")String companyName,@Value("${halerp.provisioning.company-legal-name:}")String legal,
      @Value("${halerp.provisioning.company-tax-number:}")String companyTax,@Value("${halerp.provisioning.company-tax-office:}")String taxOffice,
      @Value("${halerp.provisioning.company-phone:}")String companyPhone,@Value("${halerp.provisioning.company-email:}")String companyEmail,
      @Value("${halerp.provisioning.branch-name:}")String branchName,@Value("${halerp.provisioning.branch-code:}")String branchCode,
      @Value("${halerp.provisioning.branch-city:}")String city,@Value("${halerp.provisioning.branch-district:}")String district,
      @Value("${halerp.provisioning.branch-address:}")String address,@Value("${halerp.provisioning.branch-phone:}")String branchPhone,
      @Value("${halerp.provisioning.admin-username:}")String username,@Value("${halerp.provisioning.admin-password:}")String password,
      @Value("${halerp.provisioning.admin-first-name:}")String firstName,@Value("${halerp.provisioning.admin-last-name:}")String lastName,
      @Value("${halerp.provisioning.admin-email:}")String adminEmail){this.service=service;this.command=new PilotProvisioningService.ProvisioningCommand(orgName,orgCode,companyName,legal,companyTax,taxOffice,companyPhone,companyEmail,branchName,branchCode,city,district,address,branchPhone,username,password,firstName,lastName,adminEmail);}
    @Override public void run(ApplicationArguments args){var result=service.provision(command);log.info("Pilot provisioning {} for organizationId={}, companyId={}, branchId={}, adminUserId={}",result.alreadyProvisioned()?"already complete":"completed",result.organizationId(),result.companyId(),result.branchId(),result.adminUserId());}
}
