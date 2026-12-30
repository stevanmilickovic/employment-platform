--liquibase formatted sql

--changeset employment:002-questionnaire-feedback
ALTER TABLE candidate_questionnaire ADD COLUMN feedback text;
