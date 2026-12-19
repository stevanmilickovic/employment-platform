package com.employmentplatform.employer.controller;

import java.net.URI;
import java.util.List;
import java.util.UUID;

import com.employmentplatform.employer.domain.Employer;
import com.employmentplatform.employer.dto.EmployerContactResponse;
import com.employmentplatform.employer.dto.EmployerResponse;
import com.employmentplatform.employer.mapper.EmployerMapper;
import com.employmentplatform.employer.service.EmployerService;
import com.employmentplatform.shared.AdminOrder;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.util.StringUtils;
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
@RequestMapping("/api/admin/employers")
public class EmployerResource {

    private static final Sort EMPLOYER_ORDER = Sort.by("name", "id");

    private final EmployerService employers;
    private final EmployerMapper mapper;

    public EmployerResource(EmployerService employers, EmployerMapper mapper) {
        this.employers = employers;
        this.mapper = mapper;
    }

    @GetMapping
    public EmployerPage search(@RequestParam(defaultValue = "") @Size(max = 200) String name,
                                    @RequestParam(defaultValue = "NEWEST") AdminOrder sort,
                               @RequestParam(defaultValue = "false") boolean archived,
                               @RequestParam(defaultValue = "0") @Min(0) @Max(20_000_000) int page,
                               @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return toPage(employers.search(name, archived, PageRequest.of(page, size, sort.by("createdAt", "name"))));
    }

    @GetMapping("/possible-duplicates")
    public EmployerPage possibleDuplicates(@RequestParam @NotBlank @Size(max = 200) String name,
                                           @RequestParam(defaultValue = "") @Size(max = 100) String city,
                                           @RequestParam(defaultValue = "") @Size(max = 100) String country,
                                           @RequestParam(defaultValue = "0") @Min(0) @Max(20_000_000) int page,
                                           @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return toPage(employers.possibleDuplicates(name.strip(), city.strip(), country.strip(),
                PageRequest.of(page, size, EMPLOYER_ORDER)));
    }

    @GetMapping("/{id}")
    public EmployerResponse get(@PathVariable UUID id) {
        return mapper.toResponse(employers.get(id));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public EmployerResponse create(@Valid @RequestBody EmployerRequest request) {
        return mapper.toResponse(employers.create(
                request.name(), request.workplaceType(), request.city(), request.country(), request.websiteUrl(),
                request.workplaceTypeId(), request.locationId()));
    }

    @PutMapping("/{id}")
    public EmployerResponse update(@PathVariable UUID id, @Valid @RequestBody EmployerRequest request) {
        return mapper.toResponse(employers.update(
                id, request.name(), request.workplaceType(), request.city(), request.country(), request.websiteUrl(),
                request.workplaceTypeId(), request.locationId()));
    }

    @PutMapping("/{id}/internal-notes")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void updateInternalNotes(@PathVariable UUID id, @Valid @RequestBody NotesRequest request) {
        employers.updateInternalNotes(id, stripToNull(request.notes()));
    }

    @PostMapping("/{id}/archive")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void archive(@PathVariable UUID id) {
        employers.archive(id);
    }

    @GetMapping("/{id}/contacts")
    public List<EmployerContactResponse> listContacts(@PathVariable UUID id) {
        return employers.listContacts(id).stream().map(mapper::toResponse).toList();
    }

    @PostMapping("/{id}/contacts")
    @ResponseStatus(HttpStatus.CREATED)
    public EmployerContactResponse addContact(@PathVariable UUID id, @Valid @RequestBody ContactRequest request) {
        return mapper.toResponse(employers.addContact(id, request.name(), request.email(), request.phone()));
    }

    @PutMapping("/{id}/contacts/{contactId}")
    public EmployerContactResponse updateContact(@PathVariable UUID id, @PathVariable UUID contactId,
                                                 @Valid @RequestBody ContactRequest request) {
        return mapper.toResponse(employers.updateContact(
                id, contactId, request.name(), request.email(), request.phone()));
    }

    @PutMapping("/{id}/default-contact/{contactId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void selectDefaultContact(@PathVariable UUID id, @PathVariable UUID contactId) {
        employers.selectDefaultContact(id, contactId);
    }

    private EmployerPage toPage(Page<Employer> page) {
        return new EmployerPage(page.map(mapper::toResponse).getContent(), page.getNumber(), page.getSize(),
                page.getTotalElements(), page.getTotalPages());
    }

    private static String stripToNull(String value) {
        return StringUtils.hasText(value) ? value.strip() : null;
    }

    public record EmployerRequest(@NotBlank @Size(max = 200) String name, @Size(max = 100) String workplaceType,
                                  @Size(max = 100) String city, @Size(max = 100) String country,
                                  @Size(max = 2048) String websiteUrl, UUID workplaceTypeId, UUID locationId) {

        public EmployerRequest {
            name = stripToNull(name);
            workplaceType = stripToNull(workplaceType);
            city = stripToNull(city);
            country = stripToNull(country);
            websiteUrl = stripToNull(websiteUrl);
        }

        @AssertTrue(message = "Website must be an absolute HTTP or HTTPS URL")
        public boolean isWebsiteUrlValid() {
            if (websiteUrl == null) {
                return true;
            }
            try {
                URI uri = URI.create(websiteUrl);
                return uri.getHost() != null && uri.getUserInfo() == null
                        && ("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme()));
            } catch (IllegalArgumentException exception) {
                return false;
            }
        }
    }

    public record NotesRequest(@Size(max = 10000) String notes) {
    }

    public record ContactRequest(@NotBlank @Size(max = 200) String name, @Email @Size(max = 254) String email,
                                 @Size(max = 50) String phone) {

        public ContactRequest {
            name = stripToNull(name);
            email = stripToNull(email);
            phone = stripToNull(phone);
        }
    }

    public record EmployerPage(List<EmployerResponse> content, int page, int size, long totalElements, int totalPages) {
    }
}
