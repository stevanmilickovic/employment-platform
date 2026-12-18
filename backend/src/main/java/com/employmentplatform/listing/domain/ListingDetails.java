package com.employmentplatform.listing.domain;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Currency;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

@Embeddable
public record ListingDetails(
        @NotBlank @Size(max = 200) @Column(nullable = false, length = 200) String title,
        @NotBlank @Size(max = 10000) @Column(nullable = false, length = 10000) String description,
        @Size(max = 100) @Column(nullable = false, length = 100) String city,
        @Size(max = 100) @Column(nullable = false, length = 100) String country,
        @Positive @Column(nullable = false) int headcount,
        @Size(max = 1000) @Column(length = 1000) String applicationInstructions,
        Instant applicationDeadline,
        LocalDate startDate,
        LocalDate endDate,
        @PositiveOrZero @Digits(integer = 10, fraction = 2) @Column(precision = 12, scale = 2) BigDecimal minimumPay,
        @PositiveOrZero @Digits(integer = 10, fraction = 2) @Column(precision = 12, scale = 2) BigDecimal maximumPay,
        @Column(length = 3) Currency currency,
        @Enumerated(EnumType.STRING) @Column(length = 16) PayPeriod payPeriod,
        @Size(max = 200) @Column(length = 200) String workingHours,
        @Size(max = 200) @Column(length = 200) String daysOff,
        @Size(max = 200) @Column(length = 200) String meals,
        @Size(max = 200) @Column(length = 200) String accommodation) {

    public ListingDetails withLocation(String city, String country) {
        return new ListingDetails(title, description, city, country, headcount, applicationInstructions,
                applicationDeadline, startDate, endDate, minimumPay, maximumPay, currency, payPeriod,
                workingHours, daysOff, meals, accommodation);
    }

    public boolean hasDeadlinePassed(Instant now) {
        return applicationDeadline != null && !applicationDeadline.isAfter(now);
    }
}
