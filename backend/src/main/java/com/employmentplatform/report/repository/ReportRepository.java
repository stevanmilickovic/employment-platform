package com.employmentplatform.report.repository;

import java.time.ZoneId;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import com.employmentplatform.report.domain.RecruitmentReport.Entry;
import com.employmentplatform.report.domain.RecruitmentReport.Filter;
import com.employmentplatform.report.domain.RecruitmentReport.Metric;
import org.springframework.jdbc.core.RowCallbackHandler;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class ReportRepository {
    private static final ZoneId AGENCY = ZoneId.of("Europe/Podgorica");
    private static final String EVENTS = """
            WITH applications AS (
                SELECT a.* FROM job_application a LEFT JOIN job_listing j ON j.id = a.listing_id
                WHERE (CAST(:employer AS uuid) IS NULL OR j.employer_id = :employer)
                  AND (CAST(:position AS uuid) IS NULL OR a.submitted_position_id = :position OR EXISTS (
                      SELECT FROM application_position WHERE application_id = a.id AND position_id = :position))
            ), sent AS (
                SELECT r.*, c.status AS candidate_status, e.status AS employer_status,
                       coalesce(c.start_date <> e.start_date OR c.salary <> e.salary OR c.currency <> e.currency
                           OR c.pay_period <> e.pay_period, false) AS terms_differ
                FROM referral r JOIN job_listing j ON j.id = r.listing_id
                LEFT JOIN LATERAL (SELECT * FROM referral_reply WHERE referral_id = r.id AND side = 'CANDIDATE'
                                   ORDER BY recorded_at DESC, id DESC LIMIT 1) c ON true
                LEFT JOIN LATERAL (SELECT * FROM referral_reply WHERE referral_id = r.id AND side = 'EMPLOYER'
                                   ORDER BY recorded_at DESC, id DESC LIMIT 1) e ON true
                WHERE r.sent_at IS NOT NULL AND (CAST(:agent AS uuid) IS NULL OR r.agent_id = :agent)
                  AND (CAST(:employer AS uuid) IS NULL OR r.employer_id = :employer)
                  AND (CAST(:position AS uuid) IS NULL OR j.position_id = :position)
            ), events AS (
                SELECT 'APPLICATIONS' AS metric, a.id, a.name, a.submitted_at AS occurred_at
                FROM applications a WHERE CAST(:agent AS uuid) IS NULL OR EXISTS (
                    SELECT FROM application_review WHERE application_id = a.id AND reviewer_id = :agent)
                UNION ALL
                SELECT 'APPROVED_CANDIDATES', q.candidate_id, c.name, q.reviewed_at
                FROM candidate_questionnaire q JOIN applications a ON a.id = q.application_id
                JOIN candidate c ON c.id = q.candidate_id
                WHERE q.status = 'APPROVED' AND (CAST(:agent AS uuid) IS NULL OR q.reviewer_id = :agent)
                UNION ALL
                SELECT event.metric, s.id, s.candidate_name || ' · ' || s.employer_name || ' · ' || s.listing_title, event.at_time
                FROM sent s CROSS JOIN LATERAL (VALUES
                    ('SENT', s.sent_at),
                    ('REPLIES', CASE WHEN candidate_status IS NOT NULL OR employer_status IS NOT NULL THEN s.sent_at END),
                    ('WAITING', CASE WHEN (candidate_status IS NULL OR employer_status IS NULL)
                        AND outcome NOT IN ('HIRE_CONFIRMED','CLOSED_WITHOUT_PLACEMENT') THEN s.sent_at END),
                    ('NO_CONTACT', CASE WHEN candidate_status = 'NO_CONTACT' AND employer_status = 'NO_CONTACT' THEN s.sent_at END),
                    ('CONFLICTS', CASE WHEN candidate_status <> employer_status OR terms_differ THEN s.sent_at END),
                    ('HIRES', CASE WHEN outcome = 'HIRE_CONFIRMED' THEN confirmation_date::timestamp AT TIME ZONE 'Europe/Podgorica' END)
                ) event(metric, at_time)
            ), filtered AS (
                SELECT metric, id, name, max(occurred_at) AS occurred_at FROM events
                WHERE occurred_at IS NOT NULL AND (CAST(:start AS timestamptz) IS NULL OR occurred_at >= :start)
                  AND (CAST(:end AS timestamptz) IS NULL OR occurred_at < :end)
                GROUP BY metric, id, name
            )
            """;

    private final JdbcClient jdbc;

    public ReportRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    private JdbcClient.StatementSpec query(Filter filter, String sql) {
        return jdbc.sql(EVENTS + sql).param("agent", filter.agentId()).param("position", filter.positionId())
                .param("employer", filter.employerId())
                .param("start", filter.from() == null ? null : filter.from().atStartOfDay(AGENCY).toOffsetDateTime())
                .param("end", filter.to() == null ? null : filter.to().plusDays(1).atStartOfDay(AGENCY).toOffsetDateTime());
    }

    public Map<Metric, Long> counts(Filter filter) {
        var totals = new EnumMap<Metric, Long>(Metric.class);
        query(filter, "SELECT metric, count(*) FROM filtered GROUP BY metric")
                .query((RowCallbackHandler) rs ->
                        totals.put(Metric.valueOf(rs.getString(1)), rs.getLong(2)));
        return totals;
    }

    public List<Entry> entries(Filter filter, Metric metric, int limit, long offset) {
        return query(filter, """
                SELECT id, name, occurred_at FROM filtered WHERE metric = :metric
                ORDER BY occurred_at DESC, id LIMIT :limit OFFSET :offset
                """).param("metric", metric.name()).param("limit", limit).param("offset", offset).query(Entry.class).list();
    }
}
