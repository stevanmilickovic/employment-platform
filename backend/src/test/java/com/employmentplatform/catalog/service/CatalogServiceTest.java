package com.employmentplatform.catalog.service;

import java.util.Optional;
import java.util.Set;
import java.util.List;
import java.util.UUID;

import com.employmentplatform.catalog.domain.CatalogEntry;
import com.employmentplatform.catalog.domain.CatalogKind;
import com.employmentplatform.catalog.repository.CatalogRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CatalogServiceTest {

    @Mock
    private CatalogRepository entries;

    @InjectMocks
    private CatalogService catalogs;

    @Test
    void positionsCanRecommendAnotherRoleWithoutImplyingTheReverse() {
        var source = new CatalogEntry(CatalogKind.JOB_POSITION, "Cook", null);
        var target = new CatalogEntry(CatalogKind.JOB_POSITION, "Assistant", null);
        when(entries.findForUpdate(source.getId(), source.getKind())).thenReturn(Optional.of(source));
        when(entries.findAllById(List.of(target.getId()))).thenReturn(List.of(target));
        when(entries.saveAndFlush(source)).thenReturn(source);
        catalogs.update(source.getKind(), source.getId(), source.getName(), false, Set.of(target.getId()));
        org.assertj.core.api.Assertions.assertThat(source.getRelatedPositions()).containsExactly(target.getId());
        org.assertj.core.api.Assertions.assertThat(target.getRelatedPositions()).isEmpty();
        assertThatExceptionOfType(ResponseStatusException.class).isThrownBy(() ->
                catalogs.update(source.getKind(), source.getId(), source.getName(), false, Set.of(source.getId())));
    }

    @Test
    void givenCityWithoutCountry_whenCreating_thenRejectsIt() {
        assertThatExceptionOfType(ResponseStatusException.class)
                .isThrownBy(() -> catalogs.create(CatalogKind.CITY, "Budva", null))
                .matches(error -> error.getStatusCode() == HttpStatus.BAD_REQUEST);
        verifyNoInteractions(entries);
    }

    @Test
    void givenCityInRetiredCountry_whenSelecting_thenRejectsNewSelection() {
        CatalogEntry country = new CatalogEntry(CatalogKind.COUNTRY, "Crna Gora", null);
        CatalogEntry city = new CatalogEntry(CatalogKind.CITY, "Budva", country);
        country.setRetired(true);
        when(entries.findById(city.getId())).thenReturn(Optional.of(city));

        assertThatExceptionOfType(ResponseStatusException.class)
                .isThrownBy(() -> catalogs.select(city.getId(), null, CatalogKind.CITY))
                .matches(error -> error.getStatusCode() == HttpStatus.CONFLICT);
    }

    @Test
    void givenRetiredPositionAlreadySelected_whenKeepingIt_thenPreservesReference() {
        CatalogEntry position = new CatalogEntry(CatalogKind.JOB_POSITION, "Kuvar", null);
        position.setRetired(true);
        UUID id = position.getId();
        when(entries.findById(id)).thenReturn(Optional.of(position));

        assertThat(catalogs.select(id, id, CatalogKind.JOB_POSITION)).isSameAs(position);
    }

    @Test
    void givenLanguageId_whenSelectingEmployerLocation_thenRejectsWrongCatalog() {
        CatalogEntry language = new CatalogEntry(CatalogKind.LANGUAGE, "Engleski", null);
        when(entries.findById(language.getId())).thenReturn(Optional.of(language));

        assertThatExceptionOfType(ResponseStatusException.class)
                .isThrownBy(() -> catalogs.selectEmployerLocation(language.getId(), null))
                .matches(error -> error.getStatusCode() == HttpStatus.NOT_FOUND);
    }
}
