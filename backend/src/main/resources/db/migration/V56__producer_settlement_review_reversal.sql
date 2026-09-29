-- Preserve NEEDS_REVIEW evidence when a confirmed producer settlement is compensated/reversed.
-- V50 required review evidence to be NULL for every status except NEEDS_REVIEW, which made the
-- supported NEEDS_REVIEW -> REVERSED transition fail at flush. REVERSED may legitimately carry the
-- paired review fields when it was reversed from review; DRAFT/CONFIRMED remain unable to carry them.
ALTER TABLE producer_consignment_settlements DROP CONSTRAINT ck_pcs_review;
ALTER TABLE producer_consignment_settlements ADD CONSTRAINT ck_pcs_review CHECK (
    (status = 'NEEDS_REVIEW' AND review_reason IS NOT NULL AND flagged_for_review_at IS NOT NULL)
    OR (status IN ('DRAFT', 'CONFIRMED') AND review_reason IS NULL AND flagged_for_review_at IS NULL)
    OR (status = 'REVERSED' AND (
        (review_reason IS NULL AND flagged_for_review_at IS NULL)
        OR (review_reason IS NOT NULL AND flagged_for_review_at IS NOT NULL)
    ))
);
