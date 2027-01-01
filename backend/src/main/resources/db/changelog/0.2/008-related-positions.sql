--liquibase formatted sql

--changeset employment:008-related-positions
CREATE TABLE related_position (
    source_id uuid NOT NULL REFERENCES catalog_entry,
    target_id uuid NOT NULL REFERENCES catalog_entry,
    PRIMARY KEY (source_id, target_id),
    CHECK (source_id <> target_id)
);
CREATE INDEX related_position_target ON related_position(target_id);
