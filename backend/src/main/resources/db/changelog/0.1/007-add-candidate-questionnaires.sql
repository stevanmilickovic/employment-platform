--liquibase formatted sql

--changeset employment-platform:0.1-007
CREATE TABLE applicant_account (
    email VARCHAR(254) PRIMARY KEY,
    candidate_id UUID NOT NULL REFERENCES candidate (id),
    verified_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now()
);

CREATE TABLE application_confirmation (
    token_hash CHAR(64) PRIMARY KEY,
    application_id UUID NOT NULL UNIQUE REFERENCES job_application (id),
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL,
    confirmed_at TIMESTAMP WITH TIME ZONE
);

ALTER TABLE job_application ADD COLUMN submitted_position_id UUID REFERENCES catalog_entry (id);

UPDATE job_application a SET submitted_position_id = position.id
FROM catalog_entry position
WHERE position.kind = 'JOB_POSITION' AND lower(position.name) = lower(a.submitted_position);

CREATE TABLE questionnaire_section (
    id UUID PRIMARY KEY,
    position_id UUID REFERENCES catalog_entry (id),
    title_en VARCHAR(200) NOT NULL,
    title_sr VARCHAR(200) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE
);

CREATE TABLE questionnaire_question (
    id UUID PRIMARY KEY,
    section_id UUID NOT NULL REFERENCES questionnaire_section (id),
    field_key VARCHAR(40) UNIQUE,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    sort_order INTEGER NOT NULL
);

CREATE TABLE questionnaire_question_version (
    id UUID PRIMARY KEY,
    question_id UUID NOT NULL REFERENCES questionnaire_question (id),
    version INTEGER NOT NULL,
    label_en VARCHAR(500) NOT NULL,
    label_sr VARCHAR(500) NOT NULL,
    kind VARCHAR(24) NOT NULL,
    required BOOLEAN NOT NULL,
    UNIQUE (question_id, version)
);

CREATE TABLE candidate_questionnaire (
    id UUID PRIMARY KEY,
    candidate_id UUID NOT NULL REFERENCES candidate (id),
    application_id UUID NOT NULL REFERENCES job_application (id),
    status VARCHAR(24) NOT NULL,
    created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now(),
    submitted_at TIMESTAMP WITH TIME ZONE,
    reviewed_at TIMESTAMP WITH TIME ZONE,
    reviewer_id UUID REFERENCES user_account (id)
);

CREATE UNIQUE INDEX candidate_questionnaire_active_idx ON candidate_questionnaire(candidate_id)
    WHERE status IN ('OPEN', 'SUBMITTED');

CREATE TABLE candidate_questionnaire_item (
    questionnaire_id UUID NOT NULL REFERENCES candidate_questionnaire (id),
    question_id UUID NOT NULL REFERENCES questionnaire_question (id),
    version_id UUID NOT NULL REFERENCES questionnaire_question_version (id),
    section_id UUID NOT NULL REFERENCES questionnaire_section (id),
    section_title_en VARCHAR(200) NOT NULL,
    section_title_sr VARCHAR(200) NOT NULL,
    sort_order INTEGER NOT NULL,
    answer JSONB,
    PRIMARY KEY (questionnaire_id, question_id)
);

CREATE TABLE candidate_approved_answer (
    candidate_id UUID NOT NULL REFERENCES candidate (id),
    question_id UUID NOT NULL REFERENCES questionnaire_question (id),
    version_id UUID NOT NULL REFERENCES questionnaire_question_version (id),
    answer JSONB,
    approved_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now(),
    PRIMARY KEY (candidate_id, question_id)
);

CREATE TABLE candidate_questionnaire_access (
    token_hash CHAR(64) PRIMARY KEY,
    candidate_id UUID NOT NULL REFERENCES candidate (id),
    expires_at TIMESTAMP WITH TIME ZONE NOT NULL
);

--changeset employment-platform:0.1-008
INSERT INTO questionnaire_section (id, position_id, title_en, title_sr)
VALUES ('00000000-0000-0000-0000-000000000601', NULL, 'General profile', 'Opšti profil');

WITH seed(field_key, ordinal, en, sr, kind, required) AS (VALUES
    ('positions', 1, 'Which positions are you interested in?', 'Za koje pozicije ste zainteresovani?', 'POSITIONS', false),
    ('locations', 2, 'Where would you like to work?', 'Gde biste želeli da radite?', 'LOCATIONS', false),
    ('availability', 3, 'When can you start? Select a date or choose unsure.', 'Kada možete da počnete da radite? Izaberite datum ili označite da niste sigurni.', 'AVAILABILITY', true),
    ('experience', 4, 'How many years of relevant experience do you have?', 'Koliko godina relevantnog radnog iskustva imate?', 'NUMBER', true),
    ('work_history', 5, 'Tell us about your previous roles and responsibilities.', 'Opišite svoje prethodne poslove i zaduženja.', 'TEXT', false),
    ('education', 6, 'What education, qualifications, or certificates do you have?', 'Koje obrazovanje, kvalifikacije ili sertifikate imate?', 'TEXT', false),
    ('languages', 7, 'Which languages do you speak?', 'Koje jezike govorite?', 'LANGUAGES', false),
    ('language_levels', 8, 'How well do you speak each language?', 'Koliko dobro govorite svaki od navedenih jezika?', 'TEXT', false),
    ('schedule', 9, 'What hours, shifts, and days off suit you?', 'Koje radno vreme, smene i slobodni dani vam odgovaraju?', 'TEXT', false),
    ('pay', 10, 'What pay do you expect? Include currency and pay period.', 'Koliku zaradu očekujete? Navedite valutu i period isplate.', 'TEXT', false),
    ('relocation', 11, 'Are you willing to travel or relocate for work?', 'Da li ste spremni da putujete ili se preselite zbog posla?', 'BOOLEAN', false)
), questions AS (
    INSERT INTO questionnaire_question (id, section_id, field_key, sort_order)
    SELECT gen_random_uuid(), '00000000-0000-0000-0000-000000000601', field_key, ordinal FROM seed
    RETURNING id, field_key
)
INSERT INTO questionnaire_question_version (id, question_id, version, label_en, label_sr, kind, required)
SELECT gen_random_uuid(), questions.id, 1, seed.en, seed.sr, seed.kind, seed.required
FROM questions JOIN seed USING (field_key);

WITH seed(position_name, en, sr) AS (VALUES
    ('Konobar','Waiter','Konobar'), ('Šanker','Bartender','Šanker'), ('Kuvar','Cook','Kuvar'),
    ('Roštilj majstor','Grill cook','Roštilj majstor'), ('Pica majstor','Pizza cook','Pica majstor'),
    ('Recepcioner','Receptionist','Recepcioner')
)
INSERT INTO questionnaire_section (id, position_id, title_en, title_sr)
SELECT gen_random_uuid(), entry.id, seed.en, seed.sr
FROM seed JOIN catalog_entry entry ON entry.kind = 'JOB_POSITION' AND lower(entry.name) = lower(seed.position_name);

WITH seed(position_name, ordinal, en, sr) AS (VALUES
    ('Konobar', 1, 'What experience do you have serving food?', 'Kakvo iskustvo imate u posluživanju hrane?'),
    ('Konobar', 2, 'How familiar are you with wines and wine service?', 'Koliko poznajete vina i posluživanje vina?'),
    ('Konobar', 3, 'What experience do you have serving fish?', 'Kakvo iskustvo imate u posluživanju ribe?'),
    ('Šanker', 1, 'What drinks can you prepare?', 'Koja pića umete da pripremate?'),
    ('Šanker', 2, 'What experience do you have with latte art?', 'Kakvo iskustvo imate sa latte art tehnikom?'),
    ('Šanker', 3, 'Which cocktails can you make?', 'Koje koktele umete da pripremate?'),
    ('Kuvar', 1, 'What experience do you have preparing seafood?', 'Kakvo iskustvo imate u pripremi ribe i morskih plodova?'),
    ('Kuvar', 2, 'What dishes can you prepare in a pan?', 'Koja jela umete da pripremate u tiganju?'),
    ('Kuvar', 3, 'What dishes can you prepare on a grill?', 'Koja jela umete da pripremate na roštilju?'),
    ('Roštilj majstor', 1, 'Which grill types have you used?', 'Sa kojim vrstama roštilja ste radili?'),
    ('Roštilj majstor', 2, 'What do you typically prepare on a grill?', 'Šta najčešće pripremate na roštilju?'),
    ('Roštilj majstor', 3, 'What experience do you have grilling seafood?', 'Kakvo iskustvo imate u pripremi ribe i morskih plodova na roštilju?'),
    ('Pica majstor', 1, 'Which pizza styles can you prepare?', 'Koje stilove pice umete da pripremate?'),
    ('Pica majstor', 2, 'Which pizza ovens have you used?', 'Sa kojim vrstama peći za picu ste radili?'),
    ('Pica majstor', 3, 'How do you prepare pizza dough?', 'Kako pripremate testo za picu?'),
    ('Recepcioner', 1, 'What experience do you have at reception?', 'Kakvo iskustvo imate u radu na recepciji?'),
    ('Recepcioner', 2, 'Which reservation or reception systems have you used?', 'Koje sisteme za rezervacije ili recepciju ste koristili?')
), questions AS (
    INSERT INTO questionnaire_question (id, section_id, sort_order)
    SELECT gen_random_uuid(), section.id, seed.ordinal FROM seed
    JOIN catalog_entry entry ON entry.kind = 'JOB_POSITION' AND lower(entry.name) = lower(seed.position_name)
    JOIN questionnaire_section section ON section.position_id = entry.id
    RETURNING id, section_id, sort_order
)
INSERT INTO questionnaire_question_version (id, question_id, version, label_en, label_sr, kind, required)
SELECT gen_random_uuid(), questions.id, 1, seed.en, seed.sr, 'TEXT', false
FROM questions JOIN questionnaire_section section ON section.id = questions.section_id
JOIN catalog_entry entry ON entry.id = section.position_id
JOIN seed ON lower(seed.position_name) = lower(entry.name) AND seed.ordinal = questions.sort_order;
