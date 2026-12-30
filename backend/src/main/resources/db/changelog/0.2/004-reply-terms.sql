--liquibase formatted sql

--changeset employment:004-reply-terms
ALTER TABLE referral_reply
    ADD COLUMN start_date date,
    ADD COLUMN salary numeric(12,2),
    ADD COLUMN currency varchar(3),
    ADD COLUMN pay_period varchar(20),
    ADD CHECK (salary >= 0 AND num_nonnulls(salary, currency, pay_period) IN (0,3)),
    ADD CHECK (status = 'HIRED' OR (start_date IS NULL AND salary IS NULL));
