package com.pitahmzalendo.kejafy.preference.service;

import com.pitahmzalendo.kejafy.preference.dto.HomePreferencesResponse;
import com.pitahmzalendo.kejafy.preference.dto.UpdateHomePreferencesRequest;
import com.pitahmzalendo.kejafy.preference.entity.HomePreferences;
import com.pitahmzalendo.kejafy.preference.repository.HomePreferencesRepository;
import com.pitahmzalendo.kejafy.user.entity.User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
public class HomePreferencesService {

    private final HomePreferencesRepository repository;

    public HomePreferencesService(HomePreferencesRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public HomePreferencesResponse get(User user) {
        return repository.findByUserId(user.getId())
                .map(HomePreferencesResponse::from)
                .orElseGet(HomePreferencesResponse::empty);
    }

    @Transactional
    public HomePreferencesResponse replace(User user, UpdateHomePreferencesRequest request) {
        HomePreferences prefs = repository.findByUserId(user.getId())
                .orElseGet(() -> new HomePreferences(user));
        String area = request.neighbourhood() == null ? null : request.neighbourhood().trim();
        prefs.replace(
                request.intent(),
                area == null || area.isEmpty() ? null : area,
                request.propertyTypes(),
                request.minPrice(),
                request.maxPrice(),
                request.minBedrooms(),
                Boolean.TRUE.equals(request.notificationsEnabled()),
                Instant.now()
        );
        return HomePreferencesResponse.from(repository.save(prefs));
    }
}
