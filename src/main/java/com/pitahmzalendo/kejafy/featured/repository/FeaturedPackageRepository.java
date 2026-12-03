package com.pitahmzalendo.kejafy.featured.repository;

import com.pitahmzalendo.kejafy.featured.entity.FeaturedPackage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface FeaturedPackageRepository extends JpaRepository<FeaturedPackage, Long> {

    Optional<FeaturedPackage> findByCode(String code);

    boolean existsByCode(String code);

    List<FeaturedPackage> findAllByOrderByDisplayOrderAscIdAsc();

    List<FeaturedPackage> findByActiveTrueOrderByDisplayOrderAscIdAsc();
}
