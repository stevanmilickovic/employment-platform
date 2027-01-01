package com.employmentplatform.employer.service;

import java.time.LocalDate;
import java.util.UUID;

import com.employmentplatform.account.repository.UserAccountRepository;
import com.employmentplatform.employer.domain.Contract;
import com.employmentplatform.employer.repository.ContractRepository;
import com.employmentplatform.employer.repository.EmployerRepository;
import com.employmentplatform.shared.AdminOrder;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
@Transactional(readOnly = true)
public class ContractService {
    private final ContractRepository contracts;
    private final EmployerRepository employers;
    private final UserAccountRepository accounts;

    public ContractService(ContractRepository contracts, EmployerRepository employers, UserAccountRepository accounts) {
        this.contracts = contracts;
        this.employers = employers;
        this.accounts = accounts;
    }

    public Contract.Page search(UUID employer, UUID agent, Contract.Status status, AdminOrder order, int page, int size) {
        var rows = contracts.search(employer, agent, status, order, size + 1, (long) page * size);
        return new Contract.Page(rows.stream().limit(size).toList(), rows.size() > size);
    }

    @Transactional
    public UUID save(UUID id, UUID employer, UUID agent, LocalDate sent, LocalDate due, LocalDate returned, String terms) {
        if ((due != null && due.isBefore(sent)) || (returned != null && returned.isBefore(sent))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The return and deadline cannot precede sending");
        }
        if (!employers.existsById(employer) || accounts.findById(agent).filter(account -> account.isEnabled()).isEmpty()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Employer or active agent not found");
        }
        if (id == null) {
            return contracts.create(employer, agent, sent, due, returned, terms.strip());
        }
        if (!contracts.update(id, employer, agent, sent, due, returned, terms.strip())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Contract not found for employer");
        }
        return id;
    }
}
