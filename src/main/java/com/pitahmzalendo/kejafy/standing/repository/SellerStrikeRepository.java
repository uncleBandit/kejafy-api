package com.pitahmzalendo.kejafy.standing.repository;

import com.pitahmzalendo.kejafy.standing.entity.SellerStrike;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

public interface SellerStrikeRepository extends JpaRepository<SellerStrike, Long> {

    @Query("""
            select count(s) from SellerStrike s
            where s.seller.id = :sellerId and s.liftedAt is null and s.expiresAt > :now
            """)
    long countActive(@Param("sellerId") Long sellerId, @Param("now") Instant now);

    @Query("""
            select count(s) > 0 from SellerStrike s
            where s.listingId = :listingId and s.liftedAt is null and s.expiresAt > :now
            """)
    boolean existsActiveForListing(@Param("listingId") Long listingId, @Param("now") Instant now);

    List<SellerStrike> findBySellerIdOrderByCreatedAtDesc(Long sellerId);
}
