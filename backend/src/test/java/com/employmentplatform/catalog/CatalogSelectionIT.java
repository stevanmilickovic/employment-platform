package com.employmentplatform.catalog;

import java.util.Map;

import com.employmentplatform.integration.support.PlatformWebITSupport;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CatalogSelectionIT extends PlatformWebITSupport {

    @Test
    void givenCatalogRecords_whenRenamedAndRetired_thenPublicListingKeepsTheStablePosition() {
        var admin = admin();
        var visitor = session();
        String country = catalogId(admin, "COUNTRY", "crna", "Crna Gora");
        String anotherCountry = catalogId(admin, "COUNTRY", "hrvatska", "Hrvatska");
        assertThat(entries(admin.get("/api/admin/catalogs/CITY?q=bud&parentId=" + country).required("content")))
                .extracting(entry -> entry.required("name").asString()).containsExactly("Budva");
        assertThat(admin.get("/api/admin/catalogs/CITY?q=bud&parentId=" + anotherCountry).required("content").isEmpty()).isTrue();
        assertThat(catalogId(admin, "JOB_POSITION", "sanker", "Šanker")).isNotBlank();

        String initialName = "Žetelac " + suffix;
        String position = id(admin.post("/api/admin/catalogs/JOB_POSITION", Map.of("name", initialName), 201));
        String listing = listing(admin, employer(admin), position, "Seasonal", Map.of());
        admin.post(LISTINGS + "/" + listing + "/publish", Map.of(), 204);
        String renamed = "Žetelac novi " + suffix;
        admin.put("/api/admin/catalogs/JOB_POSITION/" + position, Map.of("name", renamed, "retired", true), 200);
        var persisted = visitor.get("/api/jobs/" + listing).required("position");
        assertThat(id(persisted)).isEqualTo(position);
        assertThat(persisted.required("name").asString()).isEqualTo(renamed);
        assertThat(admin.get("/api/admin/catalogs/JOB_POSITION?q=" + suffix).required("content").isEmpty()).isTrue();
        assertThat(entries(admin.get("/api/admin/catalogs/JOB_POSITION?includeRetired=true&q=" + suffix)
                .required("content"))).extracting(CatalogSelectionIT::id).containsExactly(position);
    }
}
