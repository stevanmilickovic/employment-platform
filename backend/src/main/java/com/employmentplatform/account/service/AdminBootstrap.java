package com.employmentplatform.account.service;

import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnNotWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

@Configuration(proxyBeanMethods = false)
@ConditionalOnNotWebApplication
@ConditionalOnProperty(name = "app.bootstrap-admin.enabled", havingValue = "true")
class AdminBootstrap {

    @Bean
    ApplicationRunner bootstrapAdmin(AccountService accounts, Environment environment) {
        return args -> accounts.bootstrapFirstAdmin(
                environment.getRequiredProperty("BOOTSTRAP_ADMIN_EMAIL"),
                environment.getRequiredProperty("BOOTSTRAP_ADMIN_PASSWORD"));
    }
}
