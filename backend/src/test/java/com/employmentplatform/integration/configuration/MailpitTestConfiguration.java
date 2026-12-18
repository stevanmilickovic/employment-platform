package com.employmentplatform.integration.configuration;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;

@TestConfiguration(proxyBeanMethods = false)
public class MailpitTestConfiguration {

    @Bean(initMethod = "start", destroyMethod = "stop")
    MailpitContainer mailpit() {
        return new MailpitContainer();
    }

    @Bean
    DynamicPropertyRegistrar mailProperties(MailpitContainer mailpit) {
        return properties -> {
            properties.add("spring.mail.host", mailpit::getHost);
            properties.add("spring.mail.port", () -> mailpit.getMappedPort(1025));
            properties.add("app.mail.from", () -> "agency@example.test");
        };
    }

    public static final class MailpitContainer extends GenericContainer<MailpitContainer> {

        private MailpitContainer() {
            super("axllent/mailpit:v1.27.8");
            withExposedPorts(1025, 8025);
            withEnv("MP_SMTP_DISABLE_RDNS", "true");
            waitingFor(Wait.forHttp("/readyz").forPort(8025));
        }
    }
}
