package com.halerp.backend.customer.persistence;
import com.halerp.backend.customer.domain.CustomerRiskProfile;
import org.springframework.data.jpa.repository.*;
import java.util.*;
public interface CustomerRiskProfileRepository extends JpaRepository<CustomerRiskProfile,UUID>{Optional<CustomerRiskProfile> findByCustomerId(UUID id);List<CustomerRiskProfile> findAllByCustomerIdIn(Collection<UUID> ids);}
