package com.employmentplatform.employer.repository;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import com.employmentplatform.employer.domain.Contract;
import com.employmentplatform.shared.AdminOrder;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class ContractRepository {
    private final JdbcClient jdbc;

    public ContractRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public List<Contract> search(UUID employer, UUID agent, Contract.Status status, AdminOrder order, int limit, long offset) {
        return jdbc.sql("""
                SELECT * FROM (
                    SELECT c.*, e.name AS employer_name, a.email AS agent_email,
                           c.returned_date IS NULL AND c.due_date IS NOT NULL
                             AND c.due_date < (now() AT TIME ZONE 'Europe/Podgorica')::date AS overdue
                    FROM employer_contract c JOIN employer e ON e.id = c.employer_id
                    JOIN user_account a ON a.id = c.agent_id
                    WHERE (CAST(:employer AS uuid) IS NULL OR c.employer_id = :employer)
                      AND (CAST(:agent AS uuid) IS NULL OR c.agent_id = :agent)
                ) contracts
                WHERE CAST(:status AS text) IS NULL OR (:status = 'OUTSTANDING' AND returned_date IS NULL)
                   OR (:status = 'OVERDUE' AND overdue) OR (:status = 'RETURNED' AND returned_date IS NOT NULL)
                ORDER BY %s LIMIT :limit OFFSET :offset
                """.formatted(order.sql("created_at", "employer_name", "id")))
                .param("employer", employer).param("agent", agent).param("status", status == null ? null : status.name())
                .param("limit", limit).param("offset", offset).query(Contract.class).list();
    }

    public UUID create(UUID employer, UUID agent, LocalDate sent, LocalDate due, LocalDate returned, String terms) {
        UUID id = UUID.randomUUID();
        jdbc.sql("""
                INSERT INTO employer_contract (id, employer_id, agent_id, sent_date, due_date, returned_date, terms)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """).params(id, employer, agent, sent, due, returned, terms).update();
        return id;
    }

    public boolean update(UUID id, UUID employer, UUID agent, LocalDate sent, LocalDate due, LocalDate returned, String terms) {
        return jdbc.sql("""
                UPDATE employer_contract SET agent_id = ?, sent_date = ?, due_date = ?, returned_date = ?, terms = ?
                WHERE id = ? AND employer_id = ?
                """).params(agent, sent, due, returned, terms, id, employer).update() == 1;
    }
}
