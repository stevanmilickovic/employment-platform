package com.employmentplatform.account.service;

import java.util.Optional;

import com.employmentplatform.account.domain.AccountRole;
import com.employmentplatform.account.domain.UserAccount;
import com.employmentplatform.account.repository.UserAccountRepository;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AccountServiceTest {

    private static final String EMAIL = "admin@example.org";
    private static final String PASSWORD = "example-password";

    @Mock
    private UserAccountRepository repository;
    @Mock
    private JdbcTemplate jdbc;
    @Mock
    private PasswordEncoder encoder;

    private ValidatorFactory validatorFactory;
    private AccountService accounts;

    @BeforeEach
    void setUp() {
        validatorFactory = Validation.buildDefaultValidatorFactory();
        accounts = new AccountService(repository, jdbc, encoder, validatorFactory.getValidator());
    }

    @AfterEach
    void closeValidatorFactory() {
        validatorFactory.close();
    }

    @Test
    void givenValidCredentials_whenCreatingAdmin_thenStoresNormalizedEmailAndHash() {
        when(encoder.encode(PASSWORD)).thenReturn("encoded-password");
        when(repository.save(any(UserAccount.class))).thenAnswer(invocation -> invocation.getArgument(0));

        UserAccount account = accounts.createAdmin(" Admin@Example.org ", PASSWORD);

        assertThat(account.getEmail()).isEqualTo(EMAIL);
        assertThat(account.getPasswordHash()).isEqualTo("encoded-password");
        assertThat(account.getRole()).isEqualTo(AccountRole.ADMIN);
        assertThat(account.isEnabled()).isTrue();
    }

    @Test
    void givenPasswordExceedsByteLimit_whenCreatingAdmin_thenRejectsCredentials() {
        assertThatExceptionOfType(ResponseStatusException.class)
                .isThrownBy(() -> accounts.createAdmin(EMAIL, "é".repeat(37)))
                .matches(error -> error.getStatusCode() == HttpStatus.BAD_REQUEST);
        verifyNoInteractions(repository, encoder);
    }

    @Test
    void givenDuplicateNormalizedEmail_whenCreatingAdmin_thenRejectsDuplicate() {
        when(repository.findByEmail(EMAIL)).thenReturn(Optional.of(admin()));

        assertThatExceptionOfType(ResponseStatusException.class)
                .isThrownBy(() -> accounts.createAdmin(" ADMIN@example.org ", PASSWORD))
                .matches(error -> error.getStatusCode() == HttpStatus.CONFLICT);
        verifyNoInteractions(encoder);
    }

    @Test
    void givenAnExistingAccount_whenBootstrapping_thenRejectsBootstrap() {
        when(repository.count()).thenReturn(1L);

        assertThatExceptionOfType(ResponseStatusException.class)
                .isThrownBy(() -> accounts.bootstrapFirstAdmin(EMAIL, PASSWORD))
                .matches(error -> error.getStatusCode() == HttpStatus.CONFLICT);
        verifyNoInteractions(encoder);
    }

    @Test
    void givenOneEnabledAdmin_whenDisabling_thenKeepsAccountEnabled() {
        UserAccount account = admin();
        when(repository.findById(account.getId())).thenReturn(Optional.of(account));
        when(repository.countByRoleAndEnabledTrue(AccountRole.ADMIN)).thenReturn(1L);

        assertThatExceptionOfType(ResponseStatusException.class)
                .isThrownBy(() -> accounts.disableAdmin(account.getId()))
                .matches(error -> error.getStatusCode() == HttpStatus.CONFLICT);
        assertThat(account.isEnabled()).isTrue();
    }

    @Test
    void givenAnotherEnabledAdmin_whenDisabling_thenDisablesRequestedAccount() {
        UserAccount account = admin();
        when(repository.findById(account.getId())).thenReturn(Optional.of(account));
        when(repository.countByRoleAndEnabledTrue(AccountRole.ADMIN)).thenReturn(2L);

        accounts.disableAdmin(account.getId());

        assertThat(account.isEnabled()).isFalse();
    }

    private UserAccount admin() {
        return new UserAccount(EMAIL, "encoded-password", AccountRole.ADMIN);
    }
}
