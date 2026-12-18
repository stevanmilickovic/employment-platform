--liquibase formatted sql

--changeset employment-platform:0.1-010
CREATE TABLE referral_portal (
    id UUID PRIMARY KEY,
    side VARCHAR(12) NOT NULL CHECK (side IN ('CANDIDATE', 'EMPLOYER')),
    owner_id UUID NOT NULL,
    email VARCHAR(254) NOT NULL,
    token VARCHAR(64) NOT NULL UNIQUE,
    UNIQUE (side, owner_id, email)
);

CREATE TABLE referral (
    id UUID PRIMARY KEY,
    candidate_id UUID NOT NULL REFERENCES candidate (id),
    application_id UUID NOT NULL REFERENCES job_application (id),
    listing_id UUID NOT NULL REFERENCES job_listing (id),
    employer_id UUID NOT NULL REFERENCES employer (id),
    contact_id UUID NOT NULL REFERENCES employer_contact (id),
    candidate_name VARCHAR(200) NOT NULL,
    listing_title VARCHAR(200) NOT NULL,
    employer_name VARCHAR(200) NOT NULL,
    recipient_name VARCHAR(200) NOT NULL,
    candidate_email VARCHAR(254) NOT NULL,
    recipient_email VARCHAR(254) NOT NULL,
    shared_email VARCHAR(254),
    shared_phone VARCHAR(50),
    shared_summary VARCHAR(10000),
    agent_id UUID NOT NULL REFERENCES user_account (id),
    sent_by UUID REFERENCES user_account (id),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now(),
    sent_at TIMESTAMP WITH TIME ZONE,
    employer_portal_id UUID REFERENCES referral_portal (id),
    candidate_portal_id UUID REFERENCES referral_portal (id),
    outcome VARCHAR(32) NOT NULL DEFAULT 'OPEN',
    next_action VARCHAR(2000),
    confirmation_date DATE,
    start_date DATE,
    salary NUMERIC(12, 2),
    currency VARCHAR(3),
    pay_period VARCHAR(16)
);

CREATE INDEX referral_candidate_listing_idx ON referral (candidate_id, listing_id);
CREATE INDEX referral_employer_idx ON referral (employer_id, created_at DESC);
CREATE INDEX referral_agent_idx ON referral (agent_id, created_at DESC);
CREATE INDEX referral_employer_portal_idx ON referral (employer_portal_id);
CREATE INDEX referral_candidate_portal_idx ON referral (candidate_portal_id);

CREATE TABLE referral_reply (
    id UUID PRIMARY KEY,
    referral_id UUID NOT NULL REFERENCES referral (id),
    side VARCHAR(12) NOT NULL,
    status VARCHAR(32) NOT NULL,
    source VARCHAR(20) NOT NULL,
    note VARCHAR(3000),
    recorded_by UUID REFERENCES user_account (id),
    recorded_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now()
);

CREATE INDEX referral_reply_latest_idx ON referral_reply (referral_id, side, recorded_at DESC, id);

CREATE TABLE referral_event (
    id UUID PRIMARY KEY,
    referral_id UUID NOT NULL REFERENCES referral (id),
    kind VARCHAR(32) NOT NULL,
    staff_id UUID NOT NULL REFERENCES user_account (id),
    note VARCHAR(10000),
    outcome VARCHAR(32),
    next_action VARCHAR(2000),
    confirmation_date DATE,
    start_date DATE,
    salary NUMERIC(12, 2),
    currency VARCHAR(3),
    pay_period VARCHAR(16),
    recorded_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now()
);

CREATE INDEX referral_event_history_idx ON referral_event (referral_id, recorded_at, id);

CREATE TABLE referral_email (
    id UUID PRIMARY KEY,
    referral_id UUID NOT NULL REFERENCES referral (id),
    portal_id UUID NOT NULL REFERENCES referral_portal (id),
    kind VARCHAR(24) NOT NULL,
    status VARCHAR(16) NOT NULL DEFAULT 'PENDING',
    requested_by UUID NOT NULL REFERENCES user_account (id),
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now()
);

CREATE UNIQUE INDEX referral_initial_email_idx ON referral_email (referral_id, kind)
    WHERE kind IN ('DOCUMENTS', 'CANDIDATE_LINK');
CREATE INDEX referral_email_history_idx ON referral_email (referral_id, created_at, id);

CREATE TABLE referral_email_attempt (
    id UUID PRIMARY KEY,
    email_id UUID NOT NULL REFERENCES referral_email (id),
    status VARCHAR(16) NOT NULL,
    staff_id UUID NOT NULL REFERENCES user_account (id),
    attempted_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now()
);
