package com.halerp.backend.operational.persistence;
import com.halerp.backend.operational.domain.OperationalReminder;
import org.springframework.data.domain.*; import org.springframework.data.jpa.repository.*; import org.springframework.data.repository.query.Param;
import org.springframework.data.repository.Repository;
import java.util.UUID;
public interface OperationalNotificationRepository extends Repository<OperationalReminder,UUID> {
 @Query(value="""
  SELECT category,severity,title,message,source_type AS sourceType,source_id AS sourceId,occurred_at AS occurredAt FROM (
   SELECT CASE p.status WHEN 'BLOCKED' THEN 'CUSTOMER_BLOCKED' ELSE 'CUSTOMER_WARNING' END AS category,
    CASE p.status WHEN 'BLOCKED' THEN 'CRITICAL' ELSE 'WARNING' END AS severity,
    CASE p.status WHEN 'BLOCKED' THEN 'Bloke müşteri' ELSE 'Risk uyarılı müşteri' END AS title,
    c.name AS message,'CUSTOMER' AS source_type,c.id AS source_id,p.updated_at AS occurred_at
   FROM customer_risk_profiles p JOIN customers c ON c.id=p.customer_id
   WHERE :includeRisk AND p.organization_id=:organizationId AND p.status IN ('WARNING','BLOCKED')
    AND (p.valid_from IS NULL OR p.valid_from<=CAST(:businessDate AS date)) AND (p.valid_to IS NULL OR p.valid_to>=CAST(:businessDate AS date))
   UNION ALL
   SELECT 'OVERDUE_REMINDER','WARNING','Gecikmiş hatırlatma',r.title,'REMINDER',r.id,r.due_at
   FROM operational_reminders r WHERE r.organization_id=:organizationId AND r.assigned_to_user_id=:userId
    AND (:organizationAdmin OR r.branch_id IS NULL OR EXISTS (SELECT 1 FROM user_branch_access uba WHERE uba.user_id=:userId AND uba.branch_id=r.branch_id))
    AND r.status='OPEN' AND r.due_at<CURRENT_TIMESTAMP
  ) n WHERE (CAST(:category AS text) IS NULL OR n.category=CAST(:category AS text))
    AND (CAST(:severity AS text) IS NULL OR n.severity=CAST(:severity AS text))
  ORDER BY CASE n.severity WHEN 'CRITICAL' THEN 0 WHEN 'WARNING' THEN 1 ELSE 2 END,n.occurred_at DESC,n.source_id
  """,countQuery="""
  SELECT count(*) FROM (
   SELECT CASE p.status WHEN 'BLOCKED' THEN 'CUSTOMER_BLOCKED' ELSE 'CUSTOMER_WARNING' END category,
    CASE p.status WHEN 'BLOCKED' THEN 'CRITICAL' ELSE 'WARNING' END severity
   FROM customer_risk_profiles p WHERE :includeRisk AND p.organization_id=:organizationId AND p.status IN ('WARNING','BLOCKED')
    AND (p.valid_from IS NULL OR p.valid_from<=CAST(:businessDate AS date)) AND (p.valid_to IS NULL OR p.valid_to>=CAST(:businessDate AS date))
   UNION ALL
   SELECT 'OVERDUE_REMINDER','WARNING' FROM operational_reminders r WHERE r.organization_id=:organizationId
    AND (:organizationAdmin OR r.branch_id IS NULL OR EXISTS (SELECT 1 FROM user_branch_access uba WHERE uba.user_id=:userId AND uba.branch_id=r.branch_id))
    AND r.assigned_to_user_id=:userId AND r.status='OPEN' AND r.due_at<CURRENT_TIMESTAMP
  ) n WHERE (CAST(:category AS text) IS NULL OR n.category=CAST(:category AS text))
    AND (CAST(:severity AS text) IS NULL OR n.severity=CAST(:severity AS text))
  """,nativeQuery=true)
 Page<OperationalNotificationProjection> find(@Param("organizationId")UUID organizationId,@Param("userId")UUID userId,@Param("includeRisk")boolean includeRisk,@Param("organizationAdmin")boolean organizationAdmin,@Param("category")String category,@Param("severity")String severity,@Param("businessDate")java.time.LocalDate businessDate,Pageable pageable);
}
