--liquibase formatted sql

--changeset employment-platform:0.1-002
CREATE TABLE employer (
    id UUID PRIMARY KEY,
    name VARCHAR(200) NOT NULL,
    workplace_type VARCHAR(100),
    city VARCHAR(100),
    country VARCHAR(100),
    archived BOOLEAN NOT NULL DEFAULT FALSE,
    default_contact_id UUID
);

CREATE TABLE employer_contact (
    id UUID PRIMARY KEY,
    employer_id UUID NOT NULL REFERENCES employer (id),
    name VARCHAR(200) NOT NULL,
    email VARCHAR(254),
    phone VARCHAR(50),
    CONSTRAINT employer_contact_has_channel CHECK (email IS NOT NULL OR phone IS NOT NULL),
    CONSTRAINT employer_contact_owner_key UNIQUE (employer_id, id)
);

ALTER TABLE employer ADD CONSTRAINT employer_default_contact_owner_fk
    FOREIGN KEY (id, default_contact_id) REFERENCES employer_contact (employer_id, id);
