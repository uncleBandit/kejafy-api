package com.pitahmzalendo.kejafy.subscription.repository;

import com.pitahmzalendo.kejafy.subscription.entity.SellerPlan;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface SellerPlanRepository extends JpaRepository<SellerPlan, Long> {

    Optional<SellerPlan> findByCode(String code);

    boolean existsByCode(String code);

    List<SellerPlan> findAllByOrderByDisplayOrderAscIdAsc();

    List<SellerPlan> findByActiveTrueOrderByDisplayOrderAscIdAsc();
}
