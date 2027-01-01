package com.employmentplatform.employer.repository;

import java.util.List;
import java.util.UUID;

import com.employmentplatform.employer.domain.Invoice;
import com.employmentplatform.shared.AdminOrder;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class InvoiceRepository {
    private final JdbcClient jdbc;

    public InvoiceRepository(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    public List<Invoice> search(UUID employer, Boolean paid, AdminOrder sort, int limit, long offset) {
        return jdbc.sql("""
                SELECT i.*, e.name AS employer_name, r.candidate_name FROM agency_invoice i
                JOIN employer e ON e.id = i.employer_id LEFT JOIN referral r ON r.id = i.referral_id
                WHERE (CAST(:employer AS uuid) IS NULL OR i.employer_id = :employer)
                  AND (CAST(:paid AS boolean) IS NULL OR (i.paid_on IS NOT NULL) = :paid)
                ORDER BY %s LIMIT :limit OFFSET :offset
                """.formatted(sort.sql("i.created_at", "e.name", "i.id")))
                .param("employer", employer).param("paid", paid).param("limit", limit).param("offset", offset)
                .query(Invoice.class).list();
    }

    public List<Invoice.Balance> outstanding(UUID employer) {
        return jdbc.sql("""
                SELECT currency, sum(amount)::text AS total FROM agency_invoice
                WHERE paid_on IS NULL AND (CAST(:employer AS uuid) IS NULL OR employer_id = :employer)
                GROUP BY currency ORDER BY currency
                """).param("employer", employer).query(Invoice.Balance.class).list();
    }

    public void insert(Invoice invoice) {
        jdbc.sql("""
                INSERT INTO agency_invoice (id, employer_id, referral_id, number, issued_on, amount, currency, paid_on)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """).params(invoice.id(), invoice.employerId(), invoice.referralId(), invoice.number(), invoice.issuedOn(),
                invoice.amount(), invoice.currency(), invoice.paidOn()).update();
    }

    public boolean update(Invoice invoice) {
        return jdbc.sql("""
                UPDATE agency_invoice SET referral_id = ?, number = ?, issued_on = ?, amount = ?, currency = ?, paid_on = ?
                WHERE id = ? AND employer_id = ?
                """).params(invoice.referralId(), invoice.number(), invoice.issuedOn(), invoice.amount(), invoice.currency(),
                invoice.paidOn(), invoice.id(), invoice.employerId()).update() == 1;
    }
}
