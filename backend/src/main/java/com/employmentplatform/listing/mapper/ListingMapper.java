package com.employmentplatform.listing.mapper;

import com.employmentplatform.listing.domain.JobListing;
import com.employmentplatform.listing.domain.JobPosition;
import com.employmentplatform.listing.dto.ListingViews.AdminListing;
import com.employmentplatform.listing.dto.ListingViews.Position;
import com.employmentplatform.listing.dto.ListingViews.PublicListing;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface ListingMapper {

    Position toPosition(JobPosition position);

    @Mapping(target = "employerId", source = "employer.id")
    @Mapping(target = "employerName", source = "employer.name")
    AdminListing toAdmin(JobListing listing);

    @Mapping(target = "employerName", expression = "java(publicEmployerName(listing))")
    PublicListing toPublic(JobListing listing);

    default String publicEmployerName(JobListing listing) {
        return listing.isShowEmployerName() ? listing.getEmployer().getName() : null;
    }
}
