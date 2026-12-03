package com.pitahmzalendo.kejafy.subscription.repository;


import com.pitahmzalendo.kejafy.subscription.entity.Subscription;
import com.pitahmzalendo.kejafy.subscription.entity.SubscriptionStatus;
import com.pitahmzalendo.kejafy.user.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SubscriptionRepository extends JpaRepository<Subscription, Long> {

    // A list rather than findFirst: a seller who was a paying seeker before
    // seekers became free can still have a legacy ACTIVE row, which
    // SubscriptionService filters out before picking the current plan.
    List<Subscription> findByUserAndStatusOrderByExpiresAtDesc(User user, SubscriptionStatus status);
}
