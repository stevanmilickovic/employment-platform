package com.employmentplatform.employer.controller;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Currency;
import java.util.UUID;

import com.employmentplatform.employer.domain.Invoice;
import com.employmentplatform.employer.service.InvoiceService;
import com.employmentplatform.shared.AdminOrder;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/invoices")
public class InvoiceResource {
    private final InvoiceService invoices;

    public InvoiceResource(InvoiceService invoices) {
        this.invoices = invoices;
    }

    @GetMapping
    public Invoice.Page search(@RequestParam(required = false) UUID employerId,
                                @RequestParam(required = false) Boolean paid,
                                @RequestParam(defaultValue = "NEWEST") AdminOrder sort,
                                @RequestParam(defaultValue = "0") @Min(0) int page,
                                @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return invoices.search(employerId, paid, sort, page, size);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Saved create(@Valid @RequestBody Input input) {
        return save(null, input);
    }

    @PutMapping("/{id}")
    public Saved update(@PathVariable UUID id, @Valid @RequestBody Input input) {
        return save(id, input);
    }

    private Saved save(UUID id, Input input) {
        return new Saved(invoices.save(id, input.employerId(), input.referralId(), input.number(), input.issuedOn(),
                input.amount(), input.currency(), input.paidOn()));
    }

    public record Input(@NotNull UUID employerId, UUID referralId, @NotBlank @Size(max = 80) String number,
                        @NotNull @PastOrPresent LocalDate issuedOn, @NotNull @Positive @Digits(integer = 12, fraction = 2) BigDecimal amount,
                        @NotNull Currency currency, @PastOrPresent LocalDate paidOn) {}

    public record Saved(UUID id) {}
}
