package com.employmentplatform.referral.controller;

import java.math.BigDecimal;
import java.security.Principal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Currency;
import java.util.UUID;

import com.employmentplatform.listing.domain.PayPeriod;
import com.employmentplatform.referral.domain.ReferralRecords.CaseUpdate;
import com.employmentplatform.referral.domain.ReferralRecords.Detail;
import com.employmentplatform.referral.domain.ReferralRecords.Inbound;
import com.employmentplatform.referral.domain.ReferralRecords.Inbox;
import com.employmentplatform.referral.domain.ReferralRecords.IncomingMail;
import com.employmentplatform.referral.domain.ReferralRecords.Outcome;
import com.employmentplatform.referral.domain.ReferralRecords.QueuePage;
import com.employmentplatform.referral.domain.ReferralRecords.ReplyStatus;
import com.employmentplatform.referral.domain.ReferralRecords.Side;
import com.employmentplatform.referral.domain.ReferralRecords.Source;
import com.employmentplatform.referral.domain.ReferralRecords.Terms;
import com.employmentplatform.referral.service.ReferralDelivery;
import com.employmentplatform.referral.service.ReferralService;
import com.employmentplatform.shared.AdminOrder;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/referrals")
public class AdminReferralResource {

    private final ReferralService referrals;
    private final ReferralDelivery delivery;

    public AdminReferralResource(ReferralService referrals, ReferralDelivery delivery) {
        this.referrals = referrals;
        this.delivery = delivery;
    }

    @GetMapping
    public QueuePage search(@RequestParam(defaultValue = "") @Size(max = 200) String q,
                            @RequestParam(required = false) UUID agentId, @RequestParam(required = false) UUID employerId,
                            @RequestParam(required = false) UUID candidateId, @RequestParam(required = false) Outcome outcome,
                            @RequestParam(required = false) Boolean attention,
                            @RequestParam(required = false) @Pattern(regexp = "DRAFT|PENDING|SENT|FAILED") String deliveryStatus,
                            @RequestParam(defaultValue = "NEWEST") AdminOrder sort,
                                @RequestParam(defaultValue = "0") @Min(0) int page,
                            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return referrals.search(q, agentId, employerId, candidateId, outcome, attention, deliveryStatus, sort, page, size);
    }

    @PostMapping("/inbound")
    public Inbound receive(@Valid @RequestBody MailInput input) {
        return referrals.receive(new IncomingMail(input.messageId().strip(), input.sender(), input.receivedAt(),
                input.body(), input.reference(), input.multipleCases()));
    }

    @GetMapping("/inbound")
    public Inbox inbox(@RequestParam(defaultValue = "") @Size(max = 512) String q,
                       @RequestParam(required = false) Boolean resolved,
                       @RequestParam(defaultValue = "NEWEST") AdminOrder sort,
                       @RequestParam(defaultValue = "0") @Min(0) int page,
                       @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return referrals.inbox(q, resolved, sort, page, size);
    }

    @PostMapping("/inbound/{messageId}/resolve")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void resolve(@PathVariable UUID messageId, @Valid @RequestBody Assignment input, Principal staff) {
        referrals.resolve(messageId, input.referralId(), input.side(), input.status(), input.note(), input.terms(), staff.getName());
    }

    public record MailInput(@NotBlank @Size(max = 512) String messageId, @NotBlank @Email @Size(max = 320) String sender,
                            @NotNull OffsetDateTime receivedAt, @NotBlank @Size(max = 100000) String body,
                            UUID reference, boolean multipleCases) {
    }

    public record Assignment(@NotNull UUID referralId, @NotNull Side side, @NotNull ReplyStatus status,
                             @Size(max = 3000) String note, @Valid Terms terms) {
    }

    @GetMapping("/{id}")
    public Detail detail(@PathVariable UUID id) {
        return referrals.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public Detail prepare(@Valid @RequestBody Prepare request, Principal staff) {
        UUID id = referrals.prepare(request.applicationId(), request.listingId(), request.contactId(), request.agentId(),
                Boolean.TRUE.equals(request.shareEmail()), Boolean.TRUE.equals(request.sharePhone()), request.summary(),
                Boolean.TRUE.equals(request.allowRepeat()), Boolean.TRUE.equals(request.shareMessage()),
                request.requestId(), staff.getName());
        return referrals.get(id);
    }

    @PostMapping("/{id}/send")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void send(@PathVariable UUID id, Principal staff) {
        sendEmail(id, referrals.confirm(id, staff.getName()), staff.getName());
    }

    @PostMapping("/{id}/emails/{emailId}/retry")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void retry(@PathVariable UUID id, @PathVariable UUID emailId, Principal staff) {
        sendEmail(id, emailId, staff.getName());
    }

    @PostMapping("/{id}/reminders/{side}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remind(@PathVariable UUID id, @PathVariable Side side, Principal staff) {
        sendEmail(id, referrals.reminder(id, side, staff.getName()), staff.getName());
    }

    @PostMapping("/{id}/links/{side}/replace")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void replaceLink(@PathVariable UUID id, @PathVariable Side side, Principal staff) {
        sendEmail(id, referrals.replaceLink(id, side, staff.getName()), staff.getName());
    }

    @PostMapping("/{id}/replies")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reply(@PathVariable UUID id, @Valid @RequestBody StaffReply reply, Principal staff) {
        referrals.recordReply(id, reply.side(), reply.status(), reply.source(), reply.note(), reply.terms(), staff.getName());
    }

    @PostMapping("/{id}/notes")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void note(@PathVariable UUID id, @Valid @RequestBody Note note, Principal staff) {
        referrals.note(id, note.text(), staff.getName());
    }

    @PutMapping("/{id}/case")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void update(@PathVariable UUID id, @Valid @RequestBody Update input, Principal staff) {
        referrals.update(id, new CaseUpdate(input.agentId(), input.outcome(), input.nextAction(), input.reason(),
                input.confirmationDate(), input.startDate(), input.salary(),
                input.currency() == null ? null : input.currency().getCurrencyCode(), input.payPeriod()), staff.getName());
    }

    private void sendEmail(UUID id, UUID emailId, String username) {
        UUID staffId = referrals.staff(username);
        delivery.send(id, emailId, staffId).ifPresent(candidateEmail -> delivery.send(id, candidateEmail, staffId));
    }

    public record Prepare(@NotNull UUID applicationId, @NotNull UUID listingId, UUID contactId, UUID agentId,
                          Boolean shareEmail, Boolean sharePhone, @Size(max = 10000) String summary, Boolean allowRepeat,
                          Boolean shareMessage, UUID requestId) {
    }

    public record StaffReply(@NotNull Side side, @NotNull ReplyStatus status, @NotNull Source source,
                             @Size(max = 3000) String note, @Valid Terms terms) {
    }

    public record Note(@NotBlank @Size(max = 10000) String text) {
    }

    public record Update(@NotNull UUID agentId, @NotNull Outcome outcome, @Size(max = 2000) String nextAction,
                         @Size(max = 10000) String reason, LocalDate confirmationDate, LocalDate startDate,
                         @PositiveOrZero @Digits(integer = 10, fraction = 2) BigDecimal salary,
                         Currency currency, PayPeriod payPeriod) {
    }
}
