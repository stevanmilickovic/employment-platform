package com.employmentplatform.account.security;

import java.util.Optional;

import com.employmentplatform.account.domain.AccountRole;
import com.employmentplatform.account.domain.UserAccount;
import com.employmentplatform.account.repository.UserAccountRepository;
import jakarta.servlet.FilterChain;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.User;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class EnabledAccountFilterTest {

    private static final String EMAIL = "admin@example.org";

    private final UserAccountRepository accounts = mock(UserAccountRepository.class);
    private final FilterChain chain = mock(FilterChain.class);
    private final EnabledAccountFilter filter = new EnabledAccountFilter(accounts);
    private final MockHttpServletRequest request = new MockHttpServletRequest();
    private final MockHttpServletResponse response = new MockHttpServletResponse();

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void givenDisabledAccount_whenSessionIsReused_thenInvalidatesSessionAndDeniesRequest() throws Exception {
        authenticate();
        request.getSession();
        UserAccount account = new UserAccount(EMAIL, "hash", AccountRole.ADMIN);
        account.disable();
        when(accounts.findByEmail(EMAIL)).thenReturn(Optional.of(account));

        filter.doFilter(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(401);
        assertThat(request.getSession(false)).isNull();
        assertThat(SecurityContextHolder.getContext().getAuthentication()).isNull();
        verifyNoInteractions(chain);
    }

    @Test
    void givenAnonymousRequest_whenFiltering_thenContinuesWithoutLookingUpAccount() throws Exception {
        filter.doFilter(request, response, chain);

        verify(chain).doFilter(request, response);
        verifyNoInteractions(accounts);
    }

    private void authenticate() {
        var principal = User.withUsername(EMAIL).password("hash").roles("ADMIN").build();
        SecurityContextHolder.getContext().setAuthentication(
                UsernamePasswordAuthenticationToken.authenticated(principal, null, principal.getAuthorities()));
    }
}
