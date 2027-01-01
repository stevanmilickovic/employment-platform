package com.employmentplatform.referral.service;

import java.time.Duration;
import java.time.Instant;

import com.employmentplatform.referral.repository.ReferralRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@EnableScheduling
@ConditionalOnProperty(name = "app.checks.enabled", havingValue = "true")
public class ContactChecks {
    private static final Logger log = LoggerFactory.getLogger(ContactChecks.class);
    private final ReferralRepository referrals;
    private final ReferralDelivery delivery;
    private final Duration delay;

    public ContactChecks(ReferralRepository referrals, ReferralDelivery delivery,
                         @Value("${app.checks.delay:7d}") Duration delay) {
        if (delay.isNegative() || delay.isZero()) {
            throw new IllegalArgumentException("Contact check delay must be positive");
        }
        this.referrals = referrals;
        this.delivery = delivery;
        this.delay = delay;
    }

    @Scheduled(fixedDelayString = "PT1M")
    public void run() {
        referrals.queueDueChecks(Instant.now().minus(delay));
        for (var check : referrals.pendingChecks()) {
            try {
                delivery.send(check.referralId(), check.id(), null);
            } catch (RuntimeException failure) {
                log.error("Could not process contact check {}", check.id(), failure);
            }
        }
    }
}
