--liquibase formatted sql

--changeset employment:005-referral-inbox
CREATE TABLE referral_inbound (
    id uuid PRIMARY KEY,
    message_id varchar(512) UNIQUE NOT NULL,
    sender varchar(320) NOT NULL,
    received_at timestamptz NOT NULL,
    body text NOT NULL,
    reference uuid,
    multiple_cases boolean NOT NULL,
    referral_id uuid REFERENCES referral(id),
    side varchar(12) CHECK (side IN ('CANDIDATE', 'EMPLOYER')),
    reply_id uuid UNIQUE REFERENCES referral_reply(id),
    CHECK ((referral_id IS NULL) = (side IS NULL)),
    CHECK (reply_id IS NULL OR referral_id IS NOT NULL)
);

CREATE INDEX referral_inbound_case ON referral_inbound (referral_id);
CREATE INDEX referral_inbound_received ON referral_inbound (received_at DESC, id);
