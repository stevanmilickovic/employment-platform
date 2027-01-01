package com.employmentplatform.employer.controller;

import java.time.LocalDate;
import java.util.UUID;

import com.employmentplatform.employer.domain.Contract;
import com.employmentplatform.employer.service.ContractService;
import com.employmentplatform.shared.AdminOrder;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/contracts")
public class ContractResource {
    private final ContractService contracts;

    public ContractResource(ContractService contracts) {
        this.contracts = contracts;
    }

    @GetMapping
    public Contract.Page search(@RequestParam(required = false) UUID employerId,
                                @RequestParam(required = false) UUID agentId,
                                @RequestParam(required = false) Contract.Status status,
                                @RequestParam(defaultValue = "NEWEST") AdminOrder sort,
                                @RequestParam(defaultValue = "0") @Min(0) int page,
                                @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return contracts.search(employerId, agentId, status, sort, page, size);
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
        return new Saved(contracts.save(id, input.employerId(), input.agentId(), input.sentDate(), input.dueDate(),
                input.returnedDate(), input.terms()));
    }

    public record Input(@NotNull UUID employerId, @NotNull UUID agentId, @NotNull @PastOrPresent LocalDate sentDate,
                        LocalDate dueDate, @PastOrPresent LocalDate returnedDate, @NotBlank @Size(max = 5000) String terms) {}

    public record Saved(UUID id) {}
}
