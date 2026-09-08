package com.halerp.backend.treasury.application;

import com.halerp.backend.businessnumber.persistence.BusinessReferenceRepository;
import com.halerp.backend.businessnumber.persistence.BusinessReferenceRepository.Key;
import com.halerp.backend.treasury.api.dto.*;
import com.halerp.backend.treasury.domain.*;
import com.halerp.backend.treasury.persistence.*;
import com.halerp.backend.shared.api.PageResponse;
import org.springframework.data.domain.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

@Service
public class TreasuryQueryService {
    private final TreasuryAccountService accounts;
    private final TreasuryMovementRepository movements;
    private final BusinessReferenceRepository references;
    public TreasuryQueryService(TreasuryAccountService accounts, TreasuryMovementRepository movements,
                                BusinessReferenceRepository references) {
        this.accounts = accounts; this.movements = movements; this.references = references;
    }

    @Transactional(readOnly = true)
    public TreasuryStatementResponse statement(UUID id, LocalDate from, LocalDate to,
                                               TreasuryMovementType type, int page, int size) {
        if (from != null && to != null && from.isAfter(to))
            throw new TreasuryRequestException("Başlangıç tarihi bitiş tarihinden sonra olamaz.");
        var account = accounts.get(id);
        var pageable = PageRequest.of(Math.max(page, 0), Math.min(Math.max(size, 1), 100),
                Sort.by(Sort.Order.desc("movementDate"), Sort.Order.desc("createdAt"), Sort.Order.desc("id")));
        BigDecimal opening = (from == null ? BigDecimal.ZERO : movements.opening(id, from)).setScale(2);
        BigDecimal period = movements.period(id, from, to).setScale(2);
        var sourceRows = movements.statement(id, from, to, type, pageable);
        var labels = sourceRows.isEmpty() ? java.util.Map.<Key, String>of()
                : references.find(sourceRows.getContent().getFirst().getTreasuryAccount().getOrganization().getId(),
                sourceRows.stream().map(TreasuryMovement::getReferenceId).toList());
        var rows = sourceRows.map(m -> new TreasuryMovementResponse(m.getId(), m.getMovementDate(), m.getMovementType(),
                m.getAmount(), m.getReferenceType(), m.getReferenceId(), labels.get(new Key(m.getReferenceType().name(), m.getReferenceId())),
                m.getDescription(), m.getCreatedAt()));
        return new TreasuryStatementResponse(account, from, to, type, opening, period,
                opening.add(period).setScale(2), PageResponse.from(rows));
    }
}
