--liquibase formatted sql

--changeset employment:007-availability
ALTER TABLE candidate ADD COLUMN available boolean,
                      ADD COLUMN availability_confirmed_at timestamptz;
