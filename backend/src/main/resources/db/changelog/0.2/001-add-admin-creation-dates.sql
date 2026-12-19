--liquibase formatted sql

--changeset employment-platform:0.2-001
ALTER TABLE employer ADD COLUMN created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now();
ALTER TABLE catalog_entry ADD COLUMN created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now();
ALTER TABLE candidate ADD COLUMN created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now();
ALTER TABLE questionnaire_section ADD COLUMN created_at TIMESTAMP WITH TIME ZONE NOT NULL DEFAULT now();

UPDATE candidate c
SET created_at = first_application.submitted_at
FROM (SELECT candidate_id, min(submitted_at) AS submitted_at
      FROM job_application WHERE candidate_id IS NOT NULL GROUP BY candidate_id) first_application
WHERE c.id = first_application.candidate_id;
