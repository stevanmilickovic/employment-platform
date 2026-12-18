--liquibase formatted sql

--changeset employment-platform:0.1-005
ALTER TABLE job_position RENAME TO catalog_entry;
DROP INDEX job_position_name_key;

ALTER TABLE catalog_entry
    ADD COLUMN kind VARCHAR(24) NOT NULL DEFAULT 'JOB_POSITION',
    ADD COLUMN retired BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN parent_id UUID REFERENCES catalog_entry (id),
    ADD CONSTRAINT catalog_entry_kind_check
        CHECK (kind IN ('JOB_POSITION', 'WORKPLACE_TYPE', 'COUNTRY', 'CITY', 'LANGUAGE', 'SKILL')),
    ADD CONSTRAINT catalog_entry_parent_check CHECK ((kind = 'CITY') = (parent_id IS NOT NULL));

ALTER TABLE catalog_entry ALTER COLUMN kind DROP DEFAULT;

CREATE UNIQUE INDEX catalog_entry_name_key ON catalog_entry (kind, lower(name)) WHERE parent_id IS NULL;
CREATE UNIQUE INDEX catalog_entry_city_name_key ON catalog_entry (parent_id, lower(name)) WHERE parent_id IS NOT NULL;

INSERT INTO catalog_entry (id, kind, name)
SELECT gen_random_uuid(), seed.kind, seed.name
FROM (VALUES
    ('JOB_POSITION', 'Konobar'), ('JOB_POSITION', 'Pomoćni konobar'), ('JOB_POSITION', 'Šanker'),
    ('JOB_POSITION', 'Pomoćni šanker'), ('JOB_POSITION', 'Kuvar'), ('JOB_POSITION', 'Pomoćni kuvar'),
    ('JOB_POSITION', 'Šef kuhinje'), ('JOB_POSITION', 'Pomoćni radnik u kuhinji'), ('JOB_POSITION', 'Pranje suđa'),
    ('JOB_POSITION', 'Roštilj majstor'), ('JOB_POSITION', 'Pica majstor'), ('JOB_POSITION', 'Sushi majstor'),
    ('JOB_POSITION', 'Sobarica'), ('JOB_POSITION', 'Higijeničarka'), ('JOB_POSITION', 'Recepcioner'),
    ('JOB_POSITION', 'Hostesa'), ('JOB_POSITION', 'Menadžer'), ('JOB_POSITION', 'Plažni radnik'),
    ('JOB_POSITION', 'Spasilac'), ('JOB_POSITION', 'Vozač'), ('JOB_POSITION', 'Domar'),
    ('JOB_POSITION', 'Bellboy'), ('JOB_POSITION', 'Spa terapeut'),
    ('WORKPLACE_TYPE', 'Hotel'), ('WORKPLACE_TYPE', 'Restoran'), ('WORKPLACE_TYPE', 'Beach bar'),
    ('WORKPLACE_TYPE', 'Drugo'),
    ('COUNTRY', 'Crna Gora'), ('COUNTRY', 'Hrvatska'),
    ('LANGUAGE', 'Engleski'), ('LANGUAGE', 'Njemački'), ('LANGUAGE', 'Ruski'), ('LANGUAGE', 'Italijanski'),
    ('LANGUAGE', 'Francuski'), ('LANGUAGE', 'Španski'), ('LANGUAGE', 'Rumunski'), ('LANGUAGE', 'Albanski'),
    ('LANGUAGE', 'Bugarski'), ('LANGUAGE', 'Turski'),
    ('SKILL', 'Latte art'), ('SKILL', 'Priprema koktela'), ('SKILL', 'Poznavanje vina'),
    ('SKILL', 'Priprema ribe i morskih plodova'), ('SKILL', 'Rad na roštilju'),
    ('SKILL', 'Priprema tijesta za picu'), ('SKILL', 'Rad s peći za picu')
) AS seed(kind, name)
ON CONFLICT DO NOTHING;

INSERT INTO catalog_entry (id, kind, name, parent_id)
SELECT gen_random_uuid(), 'CITY', seed.city, country.id
FROM (VALUES
    ('Crna Gora', 'Budva'), ('Crna Gora', 'Tivat'), ('Crna Gora', 'Herceg Novi'),
    ('Crna Gora', 'Kotor'), ('Crna Gora', 'Perast'), ('Crna Gora', 'Risan'),
    ('Crna Gora', 'Ulcinj'), ('Crna Gora', 'Sutomore'),
    ('Hrvatska', 'Hvar'), ('Hrvatska', 'Korčula'), ('Hrvatska', 'Stari Grad'),
    ('Hrvatska', 'Primošten'), ('Hrvatska', 'Split'), ('Hrvatska', 'Zadar')
) AS seed(country, city)
JOIN catalog_entry country ON country.kind = 'COUNTRY' AND country.name = seed.country;

ALTER TABLE employer ADD COLUMN workplace_type_id UUID REFERENCES catalog_entry (id),
    ADD COLUMN location_id UUID REFERENCES catalog_entry (id);
ALTER TABLE job_listing ADD COLUMN location_id UUID REFERENCES catalog_entry (id);

UPDATE employer e SET workplace_type_id = kind.id
FROM catalog_entry kind
WHERE kind.kind = 'WORKPLACE_TYPE' AND lower(trim(e.workplace_type)) = lower(kind.name);

UPDATE employer e SET location_id = city.id
FROM catalog_entry city JOIN catalog_entry country ON country.id = city.parent_id
WHERE lower(trim(e.city)) = lower(city.name) AND lower(trim(e.country)) = lower(country.name);

UPDATE employer e SET location_id = country.id
FROM catalog_entry country
WHERE country.kind = 'COUNTRY' AND nullif(trim(e.city), '') IS NULL
    AND lower(trim(e.country)) = lower(country.name);

UPDATE job_listing listing SET location_id = city.id
FROM catalog_entry city JOIN catalog_entry country ON country.id = city.parent_id
WHERE lower(trim(listing.city)) = lower(city.name) AND lower(trim(listing.country)) = lower(country.name);
