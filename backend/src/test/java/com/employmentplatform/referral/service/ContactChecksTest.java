package com.employmentplatform.referral.service;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import com.employmentplatform.referral.repository.ReferralRepository;
import com.employmentplatform.referral.repository.ReferralRepository.PendingCheck;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.mockito.Mockito.*;

class ContactChecksTest {
    private final ReferralRepository repository = mock(ReferralRepository.class);
    private final ReferralDelivery delivery = mock(ReferralDelivery.class);

    @Test
    void queuesUsingConfiguredDelayAndProcessesEachCaseIndependently() {
        var checks = new ContactChecks(repository, delivery, Duration.ofSeconds(5));
        var pending = List.of(check(), check(), check());
        when(repository.pendingChecks()).thenReturn(pending);
        Instant earliest = Instant.now().minusSeconds(5);
        checks.run();
        var cutoff = ArgumentCaptor.forClass(Instant.class);
        verify(repository).queueDueChecks(cutoff.capture());
        assertThat(cutoff.getValue()).isBetween(earliest, Instant.now().minusSeconds(5));
        pending.forEach(item -> verify(delivery).send(item.referralId(), item.id(), null));
        assertThatIllegalArgumentException().isThrownBy(() -> new ContactChecks(repository, delivery, Duration.ZERO));
    }

    private PendingCheck check() {
        return new PendingCheck(UUID.randomUUID(), UUID.randomUUID());
    }
}
