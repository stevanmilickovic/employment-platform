package com.employmentplatform.referral.controller;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

import com.employmentplatform.referral.domain.ReferralRecords.PortalPage;
import com.employmentplatform.referral.domain.ReferralRecords.ReplyStatus;
import com.employmentplatform.referral.domain.ReferralRecords.Terms;
import com.employmentplatform.referral.service.ReferralService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/referrals")
public class ReferralPortalResource {

    private final ReferralService referrals;

    public ReferralPortalResource(ReferralService referrals) {
        this.referrals = referrals;
    }

    @GetMapping
    public ResponseEntity<PortalPage> list(@RequestHeader("X-Referral-Token") String token,
                                          @RequestParam(defaultValue = "0") @Min(0) int page,
                                          @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(referrals.portalCases(token, size, (long) page * size));
    }

    @GetMapping("/{id}/cv")
    public ResponseEntity<byte[]> cv(@PathVariable UUID id, @RequestHeader("X-Referral-Token") String token) {
        var cv = referrals.portalCv(token, id);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).contentType(MediaType.APPLICATION_OCTET_STREAM)
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment().filename(cv.filename(), StandardCharsets.UTF_8).build().toString())
                .body(cv.content());
    }

    @PostMapping("/availability")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void availability(@RequestHeader("X-Referral-Token") String token, @Valid @RequestBody Availability input) {
        referrals.confirmAvailability(token, input.available());
    }

    public record Availability(@NotNull Boolean available) {}

    @PostMapping("/{id}/replies")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void reply(@PathVariable UUID id, @RequestHeader("X-Referral-Token") String token,
                      @Valid @RequestBody Reply reply) {
        referrals.portalReply(token, id, reply.status(), reply.note(), reply.terms());
    }

    public record Reply(@NotNull ReplyStatus status, @Size(max = 3000) String note, @Valid Terms terms) {
    }
}
