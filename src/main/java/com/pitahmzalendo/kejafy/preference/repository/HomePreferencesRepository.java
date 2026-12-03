package com.pitahmzalendo.kejafy.preference.repository;

import com.pitahmzalendo.kejafy.preference.entity.HomePreferences;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface HomePreferencesRepository extends JpaRepository<HomePreferences, Long> {

    Optional<HomePreferences> findByUserId(Long userId);
}
