package com.employmentplatform.catalog.repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.employmentplatform.catalog.domain.CatalogEntry;
import com.employmentplatform.catalog.domain.CatalogKind;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CatalogRepository extends JpaRepository<CatalogEntry, UUID> {

    @EntityGraph(attributePaths = "parent")
    @Query("""
            select entry from CatalogEntry entry left join entry.parent parent
            where (:kind is null or entry.kind = :kind)
              and (:includeRetired = true or (entry.retired = false and (parent is null or parent.retired = false)))
              and (parent.id is not distinct from coalesce(:parentId, parent.id))
              and (:name = '' or locate(
                  lower(function('translate', :name, 'čćšžđČĆŠŽĐ', 'ccszdCCSZD')),
                  lower(function('translate', entry.name, 'čćšžđČĆŠŽĐ', 'ccszdCCSZD'))
              ) > 0)
            """)
    Slice<CatalogEntry> search(@Param("kind") CatalogKind kind, @Param("name") String name,
                               @Param("parentId") UUID parentId, @Param("includeRetired") boolean includeRetired,
                               Pageable page);

    @EntityGraph(attributePaths = "parent")
    List<CatalogEntry> findByIdIn(Collection<UUID> ids);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select entry from CatalogEntry entry where entry.id = :id and entry.kind = :kind")
    Optional<CatalogEntry> findForUpdate(@Param("id") UUID id, @Param("kind") CatalogKind kind);
}
