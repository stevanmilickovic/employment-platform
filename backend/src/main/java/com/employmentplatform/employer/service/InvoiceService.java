package com.employmentplatform.employer.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Currency;
import java.util.UUID;

import com.employmentplatform.employer.domain.Invoice;
import com.employmentplatform.employer.repository.EmployerRepository;
import com.employmentplatform.employer.repository.InvoiceRepository;
import com.employmentplatform.referral.domain.ReferralRecords.Outcome;
import com.employmentplatform.referral.repository.ReferralRepository;
import com.employmentplatform.shared.AdminOrder;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional(readOnly = true)
public class InvoiceService {
    private final InvoiceRepository invoices;
    private final EmployerRepository employers;
    private final ReferralRepository referrals;

    public InvoiceService(InvoiceRepository invoices, EmployerRepository employers, ReferralRepository referrals) {
        this.invoices = invoices;
        this.employers = employers;
        this.referrals = referrals;
    }

    public Invoice.Page search(UUID employer, Boolean paid, AdminOrder sort, int page, int size) {
        var rows = invoices.search(employer, paid, sort, size + 1, (long) page * size);
        return new Invoice.Page(rows.stream().limit(size).toList(), rows.size() > size, invoices.outstanding(employer));
    }

    @Transactional
    public UUID save(UUID id, UUID employer, UUID referral, String number, LocalDate issued, BigDecimal amount,
                     Currency currency, LocalDate paid) {
        if (paid != null && paid.isBefore(issued)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Payment precedes invoice");
        }
        if (currency.getDefaultFractionDigits() < 0 || amount.stripTrailingZeros().scale() > currency.getDefaultFractionDigits()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid currency precision");
        }
        if (!employers.existsById(employer)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Employer not found");
        }
        if (referral != null && referrals.lock(referral).filter(record -> record.employerId().equals(employer)
                && record.outcome() == Outcome.HIRE_CONFIRMED).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Choose a confirmed placement for this employer");
        }
        var invoice = new Invoice(id == null ? UUID.randomUUID() : id, employer, null, referral, null,
                number.strip(), issued, amount, currency.getCurrencyCode(), paid);
        try {
            if (id == null) {
                invoices.insert(invoice);
            } else if (!invoices.update(invoice)) {
                throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Invoice not found for employer");
            }
        } catch (DuplicateKeyException duplicate) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Invoice number already recorded for employer", duplicate);
        }
        return invoice.id();
    }
}
