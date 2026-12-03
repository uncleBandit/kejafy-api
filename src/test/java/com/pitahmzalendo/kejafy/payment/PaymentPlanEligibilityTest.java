package com.pitahmzalendo.kejafy.payment;

import com.pitahmzalendo.kejafy.featured.service.FeaturedListingService;
import com.pitahmzalendo.kejafy.payment.config.StripeProperties;
import com.pitahmzalendo.kejafy.payment.dto.request.InitiateCardPaymentRequest;
import com.pitahmzalendo.kejafy.payment.dto.request.InitiateMpesaPaymentRequest;
import com.pitahmzalendo.kejafy.payment.exception.PaymentException;
import com.pitahmzalendo.kejafy.payment.mpesa.MpesaClient;
import com.pitahmzalendo.kejafy.payment.repository.PaymentTransactionRepository;
import com.pitahmzalendo.kejafy.payment.service.PaymentService;
import com.pitahmzalendo.kejafy.payment.stripe.StripeClient;
import com.pitahmzalendo.kejafy.subscription.config.SubscriptionProperties;
import com.pitahmzalendo.kejafy.subscription.entity.SubscriptionSettings;
import com.pitahmzalendo.kejafy.subscription.service.SellerPlanService;
import com.pitahmzalendo.kejafy.subscription.service.SubscriptionService;
import com.pitahmzalendo.kejafy.user.entity.User;
import com.pitahmzalendo.kejafy.user.entity.UserRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.*;

class PaymentPlanEligibilityTest {

    private final PaymentTransactionRepository transactions = mock(PaymentTransactionRepository.class);
    private final SubscriptionService subscriptions = mock(SubscriptionService.class);
    private final SellerPlanService plans = mock(SellerPlanService.class);
    private final MpesaClient mpesa = mock(MpesaClient.class);
    private final StripeClient stripe = mock(StripeClient.class);
    private final PaymentService service = new PaymentService(transactions, subscriptions, plans,
            mock(FeaturedListingService.class), new SubscriptionProperties(),
            mock(com.pitahmzalendo.kejafy.standing.service.StandingService.class), mpesa, stripe,
            mock(StripeProperties.class));

    @BeforeEach
    void setUp() {
        when(subscriptions.settings()).thenReturn(new SubscriptionSettings(null, 20, 2));
        when(plans.findPurchasable(anyString())).thenReturn(Optional.empty());
    }

    @Test
    void seekersCannotBuyPlans() {
        User seeker = user(UserRole.CUSTOMER);
        assertThatThrownBy(() -> service.initiateMpesaPayment(seeker,
                new InitiateMpesaPaymentRequest("STARTER", "0712345678")))
                .isInstanceOf(PaymentException.class);
        verifyNoInteractions(transactions, mpesa);
    }

    @Test
    void unknownOrRetiredPlansCannotBeBought() {
        User seller = user(UserRole.AGENT);
        assertThatThrownBy(() -> service.initiateCardPayment(seller, new InitiateCardPaymentRequest("MONTHLY")))
                .isInstanceOf(PaymentException.class)
                .hasMessageContaining("not an available plan");
        verifyNoInteractions(transactions, stripe);
    }

    @Test
    void plansCannotBeBoughtDuringFreePeriod() {
        when(subscriptions.settings())
                .thenReturn(new SubscriptionSettings(Instant.now().plus(Duration.ofDays(90)), 20, 2));
        User seller = user(UserRole.AGENT);
        assertThatThrownBy(() -> service.initiateMpesaPayment(seller,
                new InitiateMpesaPaymentRequest("STARTER", "0712345678")))
                .isInstanceOf(PaymentException.class)
                .hasMessageContaining("launch period");
        verifyNoInteractions(transactions, mpesa);
    }

    private static User user(UserRole role) {
        User u = new User();
        u.setRole(role);
        return u;
    }
}
