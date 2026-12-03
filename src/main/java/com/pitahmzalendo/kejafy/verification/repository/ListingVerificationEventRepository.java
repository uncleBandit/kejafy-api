package com.pitahmzalendo.kejafy.verification.repository;

import com.pitahmzalendo.kejafy.listing.entity.Listing;
import com.pitahmzalendo.kejafy.verification.entity.ListingVerificationEvent;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

/** Append-only: only save() and reads are used. Nothing updates or deletes these rows. */
public interface ListingVerificationEventRepository extends JpaRepository<ListingVerificationEvent, Long> {

    @EntityGraph(attributePaths = "reviewer")
    List<ListingVerificationEvent> findByListingOrderByCreatedAtDescIdDesc(Listing listing);
}
