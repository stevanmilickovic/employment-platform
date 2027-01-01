--liquibase formatted sql

--changeset employment:009-contracts
CREATE TABLE employer_contract (
    id uuid PRIMARY KEY,
    employer_id uuid NOT NULL REFERENCES employer,
    agent_id uuid NOT NULL REFERENCES user_account,
    sent_date date NOT NULL,
    due_date date CHECK (due_date >= sent_date),
    returned_date date CHECK (returned_date >= sent_date),
    terms varchar(5000) NOT NULL,
    created_at timestamptz NOT NULL DEFAULT now()
);
CREATE INDEX employer_contract_history ON employer_contract (employer_id, created_at DESC);
