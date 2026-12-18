package com.employmentplatform.listing.controller;

import java.util.UUID;

import com.employmentplatform.listing.dto.ListingPage;
import com.employmentplatform.listing.dto.ListingViews.PublicListing;
import com.employmentplatform.listing.service.ListingService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/jobs")
public class PublicListingResource {

    private final ListingService listings;

    public PublicListingResource(ListingService listings) {
        this.listings = listings;
    }

    @GetMapping
    public ListingPage<PublicListing> list(@RequestParam(defaultValue = "0") @Min(0) @Max(20_000_000) int page,
                                          @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        return ListingPage.from(listings.publicListings(PageRequest.of(page, size,
                Sort.by(Sort.Order.desc("publishedAt"), Sort.Order.asc("id")))));
    }

    @GetMapping("/{id}")
    public PublicListing get(@PathVariable UUID id) {
        return listings.publicListing(id);
    }
}
