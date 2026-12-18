package com.employmentplatform.listing;

import java.util.List;
import java.util.Map;
import java.util.UUID;

import com.employmentplatform.integration.support.PlatformWebITSupport;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ListingVisibilityIT extends PlatformWebITSupport {

    @Test
    void givenPublishedListings_whenClosedExpiredOrEmployerArchived_thenOnlyEligibleListingsRemainPublic() {
        var admin = admin();
        var visitor = session();
        visitor.csrf();
        String position = catalogId(admin, "JOB_POSITION", "kuvar", "Kuvar");
        String employer = employer(admin);
        String closed = listing(admin, employer, position, "Closed", Map.of());
        String expired = listing(admin, employer, position, "Expired", Map.of());
        String filled = listing(admin, employer, position, "Filled", Map.of());
        String archivedEmployer = employer(admin);
        String archived = listing(admin, archivedEmployer, position, "Archived", Map.of());
        for (String listing : List.of(closed, expired, filled, archived)) {
            visitor.get("/api/jobs/" + listing, Map.of(), 404);
            admin.post(LISTINGS + "/" + listing + "/publish", Map.of(), 204);
            assertThat(visitor.get("/api/jobs/" + listing).required("acceptingApplications").asBoolean()).isTrue();
        }

        admin.post(LISTINGS + "/" + closed + "/close", Map.of(), 204);
        jdbc.sql("UPDATE job_listing SET application_deadline = now() - interval '1 second' WHERE id = ?")
                .param(UUID.fromString(expired)).update();
        admin.post(EMPLOYERS + "/" + archivedEmployer + "/archive", Map.of(), 204);
        admin.put(LISTINGS + "/" + filled + "/filled", Map.of("filled", true), 204);

        for (String hidden : List.of(closed, expired, archived)) {
            visitor.get("/api/jobs/" + hidden, Map.of(), 404);
            assertThat(id(admin.get(LISTINGS + "/" + hidden))).isEqualTo(hidden);
        }
        assertThat(entries(visitor.get("/api/jobs?size=100").required("content"))).extracting(ListingVisibilityIT::id)
                .contains(filled).doesNotContain(closed, expired, archived);
        assertThat(visitor.get("/api/jobs/" + filled).required("acceptingApplications").asBoolean()).isFalse();
        visitor.upload(Map.of("name", "Applicant", "email", email("filled"), "listingId", filled), 409);
        admin.post(LISTINGS + "/" + archived + "/publish", Map.of(), 409);
    }
}
