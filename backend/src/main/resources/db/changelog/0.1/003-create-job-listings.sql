--liquibase formatted sql

--changeset employment-platform:0.1-003
CREATE TABLE job_position (
    id UUID PRIMARY KEY,
    name VARCHAR(100) NOT NULL
);

CREATE UNIQUE INDEX job_position_name_key ON job_position (lower(name));

CREATE TABLE job_listing (
    id UUID PRIMARY KEY,
    employer_id UUID NOT NULL REFERENCES employer (id),
    position_id UUID NOT NULL REFERENCES job_position (id),
    status VARCHAR(16) NOT NULL CHECK (status IN ('DRAFT', 'PUBLISHED', 'CLOSED')),
    title VARCHAR(200) NOT NULL,
    description VARCHAR(10000) NOT NULL,
    city VARCHAR(100) NOT NULL,
    country VARCHAR(100) NOT NULL,
    headcount INTEGER NOT NULL CHECK (headcount > 0),
    application_instructions VARCHAR(1000),
    application_deadline TIMESTAMP WITH TIME ZONE,
    start_date DATE,
    end_date DATE,
    minimum_pay NUMERIC(12, 2) CHECK (minimum_pay >= 0),
    maximum_pay NUMERIC(12, 2) CHECK (maximum_pay >= 0),
    currency VARCHAR(3),
    pay_period VARCHAR(16) CHECK (pay_period IN ('HOURLY', 'DAILY', 'WEEKLY', 'MONTHLY')),
    working_hours VARCHAR(200),
    days_off VARCHAR(200),
    meals VARCHAR(200),
    accommodation VARCHAR(200),
    filled BOOLEAN NOT NULL,
    show_employer_name BOOLEAN NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL,
    published_at TIMESTAMP WITH TIME ZONE,
    CHECK (start_date IS NULL OR end_date IS NULL OR start_date <= end_date),
    CHECK (minimum_pay IS NULL OR maximum_pay IS NULL OR minimum_pay <= maximum_pay),
    CHECK ((minimum_pay IS NULL AND maximum_pay IS NULL AND currency IS NULL AND pay_period IS NULL)
           OR ((minimum_pay IS NOT NULL OR maximum_pay IS NOT NULL) AND currency IS NOT NULL AND pay_period IS NOT NULL))
);

CREATE INDEX job_listing_employer_idx ON job_listing (employer_id);
CREATE INDEX job_listing_public_idx ON job_listing (published_at DESC, id) WHERE status = 'PUBLISHED';
