package com.employmentplatform.employer;

import java.util.Map;
import java.util.UUID;

import com.employmentplatform.integration.support.PlatformWebITSupport;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

class EmployerPersistenceIT extends PlatformWebITSupport {

    @Test
    void givenEmployerContacts_whenSelectingDefaultAndArchiving_thenOwnershipAndHistoryArePreserved() {
        var admin = admin();
        String employer = employer(admin);
        String otherEmployer = employer(admin);
        String path = EMPLOYERS + "/" + employer;
        String first = id(admin.post(path + "/contacts", Map.of("name", "First", "email", email("first")), 201));
        String second = id(admin.post(path + "/contacts", Map.of("name", "Second", "email", email("second")), 201));
        String foreign = id(admin.post(EMPLOYERS + "/" + otherEmployer + "/contacts",
                Map.of("name", "Other", "email", email("foreign")), 201));

        assertThat(admin.get(path).required("defaultContactId").asString()).isEqualTo(first);
        admin.put(path + "/default-contact/" + second, Map.of(), 204);
        admin.put(path + "/default-contact/" + foreign, Map.of(), 404);
        assertThatExceptionOfType(DataIntegrityViolationException.class).isThrownBy(() ->
                jdbc.sql("UPDATE employer SET default_contact_id = ? WHERE id = ?")
                        .params(UUID.fromString(foreign), UUID.fromString(employer)).update());
        assertThat(admin.get(path).required("defaultContactId").asString()).isEqualTo(second);

        admin.post(path + "/archive", Map.of(), 204);
        assertThat(admin.get(path).required("archived").asBoolean()).isTrue();
        assertThat(entries(admin.get(path + "/contacts"))).extracting(EmployerPersistenceIT::id)
                .containsExactlyInAnyOrder(first, second);
    }
}
