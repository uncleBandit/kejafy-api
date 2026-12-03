package com.pitahmzalendo.kejafy.user.repository;

import com.pitahmzalendo.kejafy.user.entity.SellerStanding;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Collection;


import com.pitahmzalendo.kejafy.user.entity.User;
import com.pitahmzalendo.kejafy.user.entity.UserRole;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    Optional<User> findByPhoneNumber(String phoneNumber);

    boolean existsByEmail(String email);

    boolean existsByPhoneNumber(String phoneNumber);

    List<User> findByRole(UserRole role);

    List<User> findByActiveTrue();

    List<User> findByRoleAndActiveTrue(UserRole role);

    @Query("select u.sellerStanding from User u where u.id = :id")
    Optional<SellerStanding> findSellerStanding(@Param("id") Long id);

    // A bulk update rather than a save: it doesn't bump User.version, so
    // it can't make a concurrent profile edit fail with a version conflict.
    @Modifying
    @Query("update User u set u.sellerStanding = :standing where u.id = :id")
    int updateSellerStanding(@Param("id") Long id, @Param("standing") SellerStanding standing);

    @Query("select u.id from User u where u.sellerStanding in :standings")
    List<Long> findIdsBySellerStandingIn(@Param("standings") Collection<SellerStanding> standings);
}