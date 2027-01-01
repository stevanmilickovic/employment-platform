package com.employmentplatform.employer.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Currency;
import java.util.UUID;

import com.employmentplatform.employer.domain.Invoice;
import com.employmentplatform.employer.repository.EmployerRepository;
import com.employmentplatform.employer.repository.InvoiceRepository;
import com.employmentplatform.referral.repository.ReferralRepository;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.web.server.ResponseStatusException;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class InvoiceServiceTest {
    private final InvoiceRepository invoices = mock(InvoiceRepository.class);
    private final EmployerRepository employers = mock(EmployerRepository.class);
    private final InvoiceService service = new InvoiceService(invoices, employers, mock(ReferralRepository.class));
    private final UUID employer = UUID.randomUUID();
    private final LocalDate issued = LocalDate.of(2026, 3, 21);
    private final BigDecimal fee = new BigDecimal("125.37");
    private final Currency euro = Currency.getInstance("EUR");

    @Test
    void retainsExactFeeAndRejectsDuplicateNumber() {
        when(employers.existsById(employer)).thenReturn(true);
        UUID id = service.save(null, employer, null, " 24 ", issued, fee, euro, null);
        verify(invoices).insert(new Invoice(id, employer, null, null, null, "24", issued, fee, "EUR", null));
        doThrow(new DuplicateKeyException("duplicate")).when(invoices).insert(any());
        assertThatExceptionOfType(ResponseStatusException.class)
                .isThrownBy(() -> service.save(null, employer, null, "24", issued, fee, euro, null))
                .matches(error -> error.getStatusCode().value() == 409);
    }

    @Test
    void rejectsEarlyPaymentInvalidPrecisionAndUnknownPlacement() {
        when(employers.existsById(employer)).thenReturn(true);
        assertThatThrownBy(() -> service.save(null, employer, null, "24", issued, fee, euro, issued.minusDays(1)))
                .isInstanceOf(ResponseStatusException.class);
        assertThatThrownBy(() -> service.save(null, employer, null, "24", issued, fee, Currency.getInstance("JPY"), null))
                .isInstanceOf(ResponseStatusException.class);
        assertThatThrownBy(() -> service.save(null, employer, UUID.randomUUID(), "24", issued, fee, euro, null))
                .isInstanceOf(ResponseStatusException.class);
        verifyNoInteractions(invoices);
    }
}
