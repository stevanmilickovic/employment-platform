package com.employmentplatform.employer.domain;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

public record Invoice(UUID id, UUID employerId, String employerName, UUID referralId, String candidateName,
                      String number, LocalDate issuedOn, BigDecimal amount, String currency, LocalDate paidOn) {
    public record Balance(String currency, String total) {}

    public record Page(List<Invoice> content, boolean hasNext, List<Balance> outstanding) {}
}
