package com.employmentplatform.matching.repository;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import com.employmentplatform.matching.domain.MatchRecords.Recommendation;
import com.employmentplatform.matching.domain.MatchRecords.Requirements;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class MatchingRepository {

    private static final String RECOMMENDATIONS = """
            WITH eligible_pairs AS (
                SELECT listing.id AS listing_id, listing.title AS listing_title, employer.name AS employer_name, listing.position_id,
                       role_fit.reason AS position_result, position.name AS position_name, candidate.id AS candidate_id, candidate.name AS candidate_name,
                       listing.location_id, city.parent_id AS country_id, employer.workplace_type_id,
                       listing.maximum_pay, listing.currency, listing.pay_period, listing.start_date,
                       rules.weekly_hours, rules.weekly_days_off, rules.minimum_experience,
                       rules.required_languages, rules.required_skills, profile.answers
                FROM job_listing listing
                JOIN employer ON employer.id = listing.employer_id
                JOIN catalog_entry position ON position.id = listing.position_id
                LEFT JOIN catalog_entry city ON city.id = listing.location_id
                LEFT JOIN listing_match_requirements rules ON rules.listing_id = listing.id
                CROSS JOIN candidate
                CROSS JOIN LATERAL (
                    SELECT coalesce(jsonb_object_agg(question.field_key, answer.answer), '{}'::jsonb) AS answers
                    FROM candidate_approved_answer answer
                    JOIN questionnaire_question question ON question.id = answer.question_id
                    WHERE answer.candidate_id = candidate.id AND question.field_key IS NOT NULL
                        AND answer.answer IS NOT NULL
                ) profile
                JOIN LATERAL (
                    SELECT CASE WHEN possible.id = listing.position_id THEN 'POSITION_MATCH'
                                ELSE 'POSITION_RELATED' END AS reason
                    FROM (
                        SELECT listing.position_id AS id
                        UNION ALL
                        SELECT link.source_id FROM related_position link
                        JOIN catalog_entry source ON source.id = link.source_id
                        WHERE link.target_id = listing.position_id AND NOT source.retired AND NOT position.retired
                    ) possible
                    WHERE (
                      jsonb_exists(profile.answers->'positions', possible.id::text)
                      OR EXISTS (
                          SELECT 1 FROM job_application application
                          WHERE application.candidate_id = candidate.id AND application.status = 'APPROVED'
                            AND (application.submitted_position_id = possible.id OR EXISTS (
                                SELECT 1 FROM application_position preferred
                                WHERE preferred.application_id = application.id
                                  AND preferred.position_id = possible.id))
                      )
                  )
                    ORDER BY possible.id = listing.position_id DESC LIMIT 1
                ) role_fit ON true
                WHERE (CAST(:candidateId AS uuid) IS NULL OR candidate.id = :candidateId)
                  AND (CAST(:listingId AS uuid) IS NULL OR listing.id = :listingId)
                  AND listing.status = 'PUBLISHED' AND NOT listing.filled AND NOT employer.archived
                  AND (listing.application_deadline IS NULL OR listing.application_deadline > now())
                  AND EXISTS (SELECT 1 FROM candidate_questionnaire form
                              WHERE form.candidate_id = candidate.id AND form.status = 'APPROVED')
                  AND NOT EXISTS (
                      SELECT 1 FROM questionnaire_question question
                      JOIN questionnaire_section section ON section.id = question.section_id
                      JOIN LATERAL (
                          SELECT required FROM questionnaire_question_version
                          WHERE question_id = question.id ORDER BY version DESC LIMIT 1
                      ) version ON true
                      WHERE question.active AND section.active
                        AND (section.position_id = listing.position_id OR (section.position_id IS NULL AND version.required))
                        AND NOT EXISTS (
                            SELECT 1 FROM candidate_approved_answer answer
                            WHERE answer.candidate_id = candidate.id AND answer.question_id = question.id
                              AND (NOT version.required OR answer.answer IS NOT NULL))
                  )
            ), comparisons AS (
                SELECT *,
                    CASE WHEN NOT jsonb_exists(answers, 'locations') THEN NULL
                         WHEN location_id IS NULL THEN 'LOCATION_UNKNOWN'
                         WHEN jsonb_exists(answers->'locations', location_id::text)
                           OR jsonb_exists(answers->'locations', country_id::text) THEN 'LOCATION_MATCH'
                         ELSE 'LOCATION_MISMATCH' END AS location_result,
                    CASE WHEN NOT jsonb_exists(answers, 'workplace_types') THEN NULL
                         WHEN workplace_type_id IS NULL THEN 'WORKPLACE_TYPE_UNKNOWN'
                         WHEN jsonb_exists(answers->'workplace_types', workplace_type_id::text) THEN 'WORKPLACE_TYPE_MATCH'
                         ELSE 'WORKPLACE_TYPE_MISMATCH' END AS workplace_result,
                    CASE WHEN NOT jsonb_exists(answers, 'minimum_pay')
                           THEN CASE WHEN jsonb_exists(answers, 'pay') THEN 'PAY_UNKNOWN' END
                         WHEN maximum_pay IS NULL OR currency IS DISTINCT FROM answers->'pay_currency'->>0
                            OR pay_period IS DISTINCT FROM answers->'pay_period'->>0
                            OR NOT jsonb_exists(answers, 'pay_currency') OR NOT jsonb_exists(answers, 'pay_period')
                           THEN 'PAY_UNKNOWN'
                         WHEN maximum_pay >= (answers->'minimum_pay'->>0)::numeric THEN 'PAY_MATCH'
                         ELSE 'PAY_BELOW_MINIMUM' END AS pay_result,
                    CASE WHEN NOT jsonb_exists(answers, 'maximum_weekly_hours')
                           THEN CASE WHEN jsonb_exists(answers, 'schedule') THEN 'HOURS_UNKNOWN' END
                         WHEN weekly_hours IS NULL THEN 'HOURS_UNKNOWN'
                         WHEN weekly_hours <= (answers->'maximum_weekly_hours'->>0)::integer THEN 'HOURS_MATCH'
                         ELSE 'HOURS_MISMATCH' END AS hours_result,
                    CASE WHEN NOT jsonb_exists(answers, 'minimum_weekly_days_off') THEN NULL
                         WHEN weekly_days_off IS NULL THEN 'DAYS_OFF_UNKNOWN'
                         WHEN weekly_days_off >= (answers->'minimum_weekly_days_off'->>0)::integer THEN 'DAYS_OFF_MATCH'
                         ELSE 'DAYS_OFF_MISMATCH' END AS days_result,
                    CASE WHEN start_date IS NULL THEN NULL
                         WHEN answers->'availability'->>0 IS NULL OR answers->'availability'->>0 = 'unsure'
                           THEN 'AVAILABILITY_UNKNOWN'
                         WHEN answers->'availability'->>0 <= start_date::text THEN 'AVAILABILITY_MATCH'
                         ELSE 'AVAILABILITY_LATE' END AS availability_result,
                    CASE WHEN minimum_experience IS NULL OR minimum_experience = 0 THEN NULL
                         WHEN answers->'experience'->>0 IS NULL THEN 'EXPERIENCE_UNKNOWN'
                         WHEN (answers->'experience'->>0)::integer >= minimum_experience THEN 'EXPERIENCE_MATCH'
                         ELSE 'EXPERIENCE_BELOW_MINIMUM' END AS experience_result,
                    CASE WHEN required_languages IS NULL OR required_languages = '[]'::jsonb THEN NULL
                         WHEN NOT jsonb_exists(answers, 'languages') THEN 'LANGUAGES_UNKNOWN'
                         WHEN answers->'languages' @> required_languages THEN 'LANGUAGES_MATCH'
                         ELSE 'LANGUAGES_MISMATCH' END AS language_result,
                    CASE WHEN required_skills IS NULL OR required_skills = '[]'::jsonb THEN NULL
                         WHEN NOT jsonb_exists(answers, 'skills') THEN 'SKILLS_UNKNOWN'
                         WHEN answers->'skills' @> required_skills THEN 'SKILLS_MATCH'
                         ELSE 'SKILLS_MISMATCH' END AS skill_result
                FROM eligible_pairs
            ), qualified AS (
                SELECT *, array_remove(ARRAY[position_result, location_result, workplace_result, pay_result,
                    hours_result, days_result, availability_result, experience_result, language_result, skill_result],
                    NULL) AS reasons
                FROM comparisons
                WHERE pay_result IS DISTINCT FROM 'PAY_BELOW_MINIMUM'
                  AND experience_result IS DISTINCT FROM 'EXPERIENCE_BELOW_MINIMUM'
                  AND language_result IS DISTINCT FROM 'LANGUAGES_MISMATCH'
                  AND skill_result IS DISTINCT FROM 'SKILLS_MISMATCH'
                  AND (location_result IS DISTINCT FROM 'LOCATION_MISMATCH'
                       OR answers->'location_required'->>0 IS DISTINCT FROM 'true')
                  AND (hours_result IS DISTINCT FROM 'HOURS_MISMATCH'
                       OR answers->'hours_required'->>0 IS DISTINCT FROM 'true')
                  AND (days_result IS DISTINCT FROM 'DAYS_OFF_MISMATCH'
                       OR answers->'days_off_required'->>0 IS DISTINCT FROM 'true')
            )
            SELECT listing_id, listing_title, employer_name, candidate_id, candidate_name, position_id, position_name, reasons,
                   (SELECT count(*) FROM unnest(reasons) AS reason WHERE reason LIKE '%!_MATCH' ESCAPE '!') AS score,
                   EXISTS (SELECT 1 FROM unnest(reasons) AS reason WHERE reason NOT LIKE '%!_MATCH' ESCAPE '!') AS needs_review
            FROM qualified
            ORDER BY needs_review, score DESC, candidate_id, listing_id
            LIMIT :limit OFFSET :offset
            """;

    private final JdbcClient jdbc;

    public MatchingRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public List<Recommendation> search(UUID candidateId, UUID listingId, int limit, long offset) {
        return jdbc.sql(RECOMMENDATIONS).param("candidateId", candidateId).param("listingId", listingId)
                .param("limit", limit).param("offset", offset).query((rs, row) -> new Recommendation(
                        rs.getObject("listing_id", UUID.class), rs.getString("listing_title"), rs.getString("employer_name"),
                        rs.getObject("candidate_id", UUID.class), rs.getString("candidate_name"),
                        rs.getObject("position_id", UUID.class), rs.getString("position_name"),
                        rs.getBoolean("needs_review"), rs.getInt("score"),
                        Arrays.asList((String[]) rs.getArray("reasons").getArray()))).list();
    }

    public Requirements requirements(UUID listingId) {
        return jdbc.sql("""
                SELECT weekly_hours, weekly_days_off, minimum_experience,
                    required_languages::text AS required_languages, required_skills::text AS required_skills
                FROM listing_match_requirements WHERE listing_id = ?
                """).param(listingId).query(Requirements.class)
                .optional().orElseGet(() -> new Requirements(null, null, null, "[]", "[]"));
    }

    public void saveRequirements(UUID listingId, Integer hours, Integer daysOff, Integer experience,
                                 String languages, String skills) {
        jdbc.sql("""
                INSERT INTO listing_match_requirements (listing_id, weekly_hours, weekly_days_off, minimum_experience,
                    required_languages, required_skills)
                VALUES (?, ?, ?, ?, CAST(? AS jsonb), CAST(? AS jsonb))
                ON CONFLICT (listing_id) DO UPDATE SET weekly_hours = excluded.weekly_hours,
                    weekly_days_off = excluded.weekly_days_off, minimum_experience = excluded.minimum_experience,
                    required_languages = excluded.required_languages, required_skills = excluded.required_skills
                """).params(listingId, hours, daysOff, experience, languages, skills).update();
    }
}
