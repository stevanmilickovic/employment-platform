--liquibase formatted sql

--changeset employment-platform:0.1-006
CREATE TABLE candidate (
    id UUID PRIMARY KEY,
    name VARCHAR(200) NOT NULL,
    email VARCHAR(254) NOT NULL,
    normalized_phone VARCHAR(50)
);

CREATE TABLE job_application (
    id UUID PRIMARY KEY,
    listing_id UUID REFERENCES job_listing (id),
    submitted_position VARCHAR(100),
    submitted_listing_title VARCHAR(200),
    submitted_employer_name VARCHAR(200),
    candidate_id UUID REFERENCES candidate (id),
    name VARCHAR(200) NOT NULL,
    email VARCHAR(254) NOT NULL,
    phone VARCHAR(50),
    normalized_phone VARCHAR(50),
    cover_message VARCHAR(10000),
    status VARCHAR(32) NOT NULL,
    submitted_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now()
);

CREATE INDEX job_application_review_idx ON job_application (submitted_at DESC, id);
CREATE INDEX job_application_listing_idx ON job_application (listing_id);
CREATE INDEX job_application_email_idx ON job_application (email);
CREATE INDEX job_application_phone_idx ON job_application (normalized_phone);
CREATE INDEX candidate_email_idx ON candidate (email);
CREATE INDEX candidate_phone_idx ON candidate (normalized_phone);

CREATE TABLE application_position (
    application_id UUID NOT NULL REFERENCES job_application (id),
    position_id UUID NOT NULL REFERENCES catalog_entry (id),
    PRIMARY KEY (application_id, position_id)
);

CREATE TABLE application_cv (
    application_id UUID PRIMARY KEY REFERENCES job_application (id),
    filename VARCHAR(255) NOT NULL,
    content BYTEA NOT NULL
);

CREATE TABLE application_review (
    id UUID PRIMARY KEY,
    application_id UUID NOT NULL REFERENCES job_application (id),
    reviewer_id UUID NOT NULL REFERENCES user_account (id),
    status VARCHAR(32),
    note VARCHAR(10000),
    recorded_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now()
);

CREATE INDEX application_review_application_idx ON application_review (application_id, recorded_at);

CREATE TABLE application_email (
    id UUID PRIMARY KEY,
    application_id UUID NOT NULL REFERENCES job_application (id),
    subject VARCHAR(200) NOT NULL,
    body TEXT NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    attempted_at TIMESTAMP WITH TIME ZONE
);

CREATE INDEX application_email_application_idx ON application_email (application_id);
