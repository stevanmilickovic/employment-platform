package com.employmentplatform.employer.dto;

import java.util.UUID;

public record EmployerResponse(UUID id, String name, String workplaceType, String city, String country,
                               boolean archived, UUID defaultContactId, String websiteUrl, String internalNotes,
                               UUID workplaceTypeId, UUID locationId) {
}
