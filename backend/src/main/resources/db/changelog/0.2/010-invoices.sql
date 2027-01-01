--liquibase formatted sql

--changeset employment:010-invoices
CREATE TABLE agency_invoice (
    id uuid PRIMARY KEY,
    employer_id uuid NOT NULL REFERENCES employer,
    referral_id uuid REFERENCES referral,
    number varchar(80) NOT NULL,
    issued_on date NOT NULL,
    amount numeric(14,2) NOT NULL CHECK (amount > 0),
    currency varchar(3) NOT NULL,
    paid_on date CHECK (paid_on >= issued_on),
    created_at timestamptz NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX agency_invoice_number ON agency_invoice (employer_id, lower(number));
CREATE INDEX agency_invoice_unpaid ON agency_invoice (employer_id, currency) WHERE paid_on IS NULL;
