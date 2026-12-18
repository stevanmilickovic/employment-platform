--liquibase formatted sql

--changeset employment-platform:0.1-004
ALTER TABLE employer
    ADD COLUMN website_url VARCHAR(2048),
    ADD COLUMN internal_notes VARCHAR(10000);

ALTER TABLE job_listing
    ADD COLUMN internal_notes VARCHAR(10000);
