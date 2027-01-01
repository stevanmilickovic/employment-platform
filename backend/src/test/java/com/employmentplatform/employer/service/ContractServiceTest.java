package com.employmentplatform.employer.service;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

import com.employmentplatform.account.domain.AccountRole;
import com.employmentplatform.account.domain.UserAccount;
import com.employmentplatform.account.repository.UserAccountRepository;
import com.employmentplatform.employer.repository.ContractRepository;
import com.employmentplatform.employer.repository.EmployerRepository;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.Mockito.*;

class ContractServiceTest {
    private final ContractRepository contracts = mock(ContractRepository.class);
    private final UserAccountRepository accounts = mock(UserAccountRepository.class);
    private final EmployerRepository employers = mock(EmployerRepository.class);
    private final ContractService service = new ContractService(contracts, employers, accounts);
    private final UUID employer = UUID.randomUUID();
    private final UserAccount agent = new UserAccount("agent@example.org", "unused", AccountRole.ADMIN);
    private final LocalDate sent = LocalDate.of(2026, 5, 1);

    @Test
    void rejectsReturnOrDeadlineBeforeDispatch() {
        assertThatThrownBy(() -> service.save(null, employer, agent.getId(), sent, null, sent.minusDays(1), "Terms"))
                .isInstanceOf(ResponseStatusException.class);
        assertThatThrownBy(() -> service.save(null, employer, agent.getId(), sent, sent.minusDays(1), null, "Terms"))
                .isInstanceOf(ResponseStatusException.class);
        verifyNoInteractions(contracts);
    }

    @Test
    void recordsSignedReturnAndCreatesASeparateRenewal() {
        when(employers.existsById(employer)).thenReturn(true);
        when(accounts.findById(agent.getId())).thenReturn(Optional.of(agent));
        var original = UUID.randomUUID();
        var renewal = UUID.randomUUID();
        when(contracts.update(original, employer, agent.getId(), sent, null, sent, "Original")).thenReturn(true);
        when(contracts.create(employer, agent.getId(), sent.plusMonths(1), null, null, "New")).thenReturn(renewal);
        assertThat(service.save(original, employer, agent.getId(), sent, null, sent, "Original")).isEqualTo(original);
        assertThat(service.save(null, employer, agent.getId(), sent.plusMonths(1), null, null, "New")).isEqualTo(renewal);
    }
}
