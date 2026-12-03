package com.pitahmzalendo.kejafy.payment.dto.response;

import com.pitahmzalendo.kejafy.payment.entity.PaymentProvider;
import com.pitahmzalendo.kejafy.payment.entity.PaymentPurpose;
import com.pitahmzalendo.kejafy.payment.entity.PaymentStatus;
import com.pitahmzalendo.kejafy.payment.entity.PaymentTransaction;

import java.math.BigDecimal;

/** plan is set for PLAN payments; listingId/featuredPackage/featureDays for FEATURED_LISTING ones. */
public record PaymentStatusResponse(
        Long transactionId,
        PaymentPurpose purpose,
        PaymentProvider provider,
        PaymentStatus status,
        String plan,
        Long listingId,
        String featuredPackage,
        Integer featureDays,
        BigDecimal amount,
        String currency,
        String providerReceipt,
        String failureReason
) {
    public static PaymentStatusResponse from(PaymentTransaction transaction) {
        return new PaymentStatusResponse(
                transaction.getId(),
                transaction.getPurpose(),
                transaction.getProvider(),
                transaction.getStatus(),
                transaction.getPlanCode(),
                transaction.getListingId(),
                transaction.getFeaturedPackageCode(),
                transaction.getFeatureDays(),
                transaction.getAmount(),
                transaction.getCurrency(),
                transaction.getProviderReceipt(),
                transaction.getFailureReason()
        );
    }
}
