package com.employmentplatform.application.controller;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

import com.employmentplatform.application.service.ApplicationEmailService;
import com.employmentplatform.application.service.ApplicationService;
import com.employmentplatform.application.service.CvValidator;
import com.employmentplatform.catalog.domain.CatalogKind;
import com.employmentplatform.catalog.service.CatalogService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/applications")
public class PublicApplicationResource {

    private final ApplicationService applications;
    private final ApplicationEmailService emails;
    private final CvValidator cvs;
    private final CatalogService catalogs;

    public PublicApplicationResource(ApplicationService applications, ApplicationEmailService emails,
                                     CvValidator cvs, CatalogService catalogs) {
        this.applications = applications;
        this.emails = emails;
        this.cvs = cvs;
        this.catalogs = catalogs;
    }

    @GetMapping("/positions")
    public PositionResults positions(@RequestParam(defaultValue = "") @Size(max = 100) String q,
                                     @RequestParam(defaultValue = "0") @Min(0) @Max(20_000_000) int page,
                                     @RequestParam(defaultValue = "20") @Min(1) @Max(50) int size) {
        var results = catalogs.search(CatalogKind.JOB_POSITION, q, null, false,
                PageRequest.of(page, size, Sort.by("name", "id")));
        return new PositionResults(results.stream().map(entry -> new Position(entry.id(), entry.name())).toList(),
                results.hasNext());
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    public Accepted submit(@Valid @RequestPart("application") Intake request, @RequestPart("cv") MultipartFile file)
            throws IOException {
        var submission = applications.submit(request.listingId(), request.preferredPositionIds(), request.name(),
                request.email(), request.phone(), request.coverMessage(), cvs.validate(file));
        emails.send(submission.id(), submission.receiptId());
        return new Accepted(submission.id());
    }

    @PostMapping("/confirm")
    public Accepted confirm(@Valid @RequestBody Confirmation request) {
        var submission = applications.confirm(request.token());
        if (submission.receiptId() != null) {
            emails.send(submission.id(), submission.receiptId());
        }
        return new Accepted(submission.id());
    }

    public record Confirmation(@NotBlank @Size(max = 100) String token) {
    }

    public record Intake(UUID listingId, @Size(max = 20) List<@NotNull UUID> preferredPositionIds,
                         @NotBlank @Size(max = 200) String name, @NotBlank @Email @Size(max = 254) String email,
                         @Size(max = 50) String phone, @Size(max = 10000) String coverMessage) {
    }

    public record Position(UUID id, String name) {
    }

    public record PositionResults(List<Position> content, boolean hasNext) {
    }

    public record Accepted(UUID id) {
    }
}
