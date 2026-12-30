--liquibase formatted sql

--changeset employment:003-shared-application-message
ALTER TABLE referral ADD COLUMN shared_message varchar(10000);
