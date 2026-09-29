-- Preserve all digits once the server-generated subscription order counter exceeds six places.
-- Existing references and sequence state are intentionally unchanged.
CREATE OR REPLACE FUNCTION assign_and_protect_subscription_order_reference() RETURNS TRIGGER LANGUAGE plpgsql AS $$
DECLARE
    reference_counter BIGINT;
    reference_digits TEXT;
BEGIN
    IF TG_OP = 'INSERT' THEN
        IF NEW.order_reference IS NOT NULL THEN
            RAISE EXCEPTION 'Order reference is server generated';
        END IF;
        reference_counter := nextval('subscription_order_reference_seq');
        reference_digits := reference_counter::text;
        NEW.order_reference := 'HAL-SIP-' || lpad(reference_digits, greatest(6, length(reference_digits)), '0');
    ELSIF NEW.order_reference IS DISTINCT FROM OLD.order_reference THEN
        RAISE EXCEPTION 'Order reference is immutable';
    END IF;
    RETURN NEW;
END; $$;
