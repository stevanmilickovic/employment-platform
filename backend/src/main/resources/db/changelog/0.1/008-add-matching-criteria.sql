--liquibase formatted sql

--changeset employment-platform:0.1-009
CREATE TABLE listing_match_requirements (
    listing_id UUID PRIMARY KEY REFERENCES job_listing (id),
    weekly_hours INTEGER CHECK (weekly_hours BETWEEN 1 AND 168),
    weekly_days_off INTEGER CHECK (weekly_days_off BETWEEN 0 AND 7),
    minimum_experience INTEGER CHECK (minimum_experience BETWEEN 0 AND 999),
    required_languages JSONB NOT NULL,
    required_skills JSONB NOT NULL
);

CREATE INDEX job_application_approved_candidate_idx ON job_application (candidate_id) WHERE status = 'APPROVED';
CREATE INDEX candidate_questionnaire_approved_candidate_idx ON candidate_questionnaire (candidate_id)
    WHERE status = 'APPROVED';

WITH seed(field_key, ordinal, en, sr, kind) AS (VALUES
    ('location_required', 20, 'Is your preferred location required?', 'Da li je željena lokacija uslov?', 'BOOLEAN'),
    ('workplace_types', 21, 'Which workplace types do you prefer?', 'Koje vrste radnog mesta preferirate?', 'WORKPLACE_TYPES'),
    ('skills', 22, 'Which of these skills do you have?', 'Koje od ovih veština posedujete?', 'SKILLS'),
    ('minimum_pay', 23, 'What is the minimum pay you would accept?', 'Koja je najniža zarada koju biste prihvatili?', 'PAY_AMOUNT'),
    ('pay_currency', 24, 'What currency is your minimum pay in?', 'U kojoj valuti je vaša minimalna zarada?', 'CURRENCY'),
    ('pay_period', 25, 'What period does your minimum pay cover?', 'Na koji period se odnosi vaša minimalna zarada?', 'PAY_PERIOD'),
    ('maximum_weekly_hours', 26, 'What is your maximum preferred weekly working time, in hours?', 'Koliko sati nedeljno najviše želite da radite?', 'WEEKLY_HOURS'),
    ('hours_required', 27, 'Is your weekly hours limit required?', 'Da li je maksimalan broj radnih sati uslov?', 'BOOLEAN'),
    ('minimum_weekly_days_off', 28, 'How many days off per week do you prefer at minimum?', 'Koliko slobodnih dana nedeljno najmanje želite?', 'WEEKLY_DAYS_OFF'),
    ('days_off_required', 29, 'Is your minimum number of days off required?', 'Da li je minimalan broj slobodnih dana uslov?', 'BOOLEAN')
), questions AS (
    INSERT INTO questionnaire_question (id, section_id, field_key, sort_order)
    SELECT gen_random_uuid(), '00000000-0000-0000-0000-000000000601', field_key, ordinal FROM seed
    RETURNING id, field_key
)
INSERT INTO questionnaire_question_version (id, question_id, version, label_en, label_sr, kind, required)
SELECT gen_random_uuid(), questions.id, 1, seed.en, seed.sr, seed.kind, false
FROM questions JOIN seed USING (field_key);
