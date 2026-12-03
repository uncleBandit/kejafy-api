package com.pitahmzalendo.kejafy.payment.service;

import com.pitahmzalendo.kejafy.featured.service.FeaturedListingService;
import com.pitahmzalendo.kejafy.payment.dto.request.InitiateCardPaymentRequest;
import com.pitahmzalendo.kejafy.payment.dto.request.InitiateFeaturedCardPaymentRequest;
import com.pitahmzalendo.kejafy.payment.dto.request.InitiateFeaturedMpesaPaymentRequest;
import com.pitahmzalendo.kejafy.payment.dto.request.InitiateMpesaPaymentRequest;
import com.pitahmzalendo.kejafy.payment.dto.response.*;
import com.pitahmzalendo.kejafy.payment.config.StripeProperties;
import com.pitahmzalendo.kejafy.payment.entity.PaymentProvider;
import com.pitahmzalendo.kejafy.payment.entity.PaymentStatus;
import com.pitahmzalendo.kejafy.payment.entity.PaymentTransaction;
import com.pitahmzalendo.kejafy.payment.exception.PaymentException;
import com.pitahmzalendo.kejafy.payment.exception.PaymentNotFoundException;
import com.pitahmzalendo.kejafy.payment.mpesa.MpesaClient;
import com.pitahmzalendo.kejafy.payment.repository.PaymentTransactionRepository;
import com.pitahmzalendo.kejafy.payment.stripe.StripeClient;
import com.pitahmzalendo.kejafy.standing.service.StandingService;
import com.pitahmzalendo.kejafy.subscription.config.SubscriptionProperties;
import com.pitahmzalendo.kejafy.subscription.entity.SellerPlan;
import com.pitahmzalendo.kejafy.subscription.service.SellerPlanService;
import com.pitahmzalendo.kejafy.subscription.service.SubscriptionService;
import com.pitahmzalendo.kejafy.user.entity.User;
import com.pitahmzalendo.kejafy.user.entity.UserRole;
import com.stripe.model.Event;
import com.stripe.model.EventDataObjectDeserializer;
import com.stripe.model.PaymentIntent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

/**
 * Single orchestration point for both payment providers. Neither
 * MpesaClient nor StripeClient nor SubscriptionService talk to each
 * other directly — everything routes through here, so "what happens
 * when a payment succeeds" (mark the transaction, then extend the
 * subscription or feature the listing) lives in exactly one place
 * regardless of which provider triggered it.
 *
 * Two things can be bought: a seller plan (not during the launch free
 * period, when plans aren't needed) and featured time for a listing
 * (any time). Prices always come from the admin-managed catalogue,
 * never from the client.
 */
@Service
@Transactional
public class PaymentService {

    private static final Logger log = LoggerFactory.getLogger(PaymentService.class);

    // How long a PENDING M-Pesa transaction can sit before we consider
    // it abandoned if no callback arrives — see PaymentReconciliationService.
    static final long PENDING_TIMEOUT_MINUTES = 10;

    private final PaymentTransactionRepository paymentTransactionRepository;
    private final SubscriptionService subscriptionService;
    private final SellerPlanService sellerPlanService;
    private final FeaturedListingService featuredListingService;
    private final SubscriptionProperties subscriptionProperties;
    private final StandingService standingService;
    private final MpesaClient mpesaClient;
    private final StripeClient stripeClient;
    private final StripeProperties stripeProperties;

    public PaymentService(PaymentTransactionRepository paymentTransactionRepository,
                          SubscriptionService subscriptionService,
                          SellerPlanService sellerPlanService,
                          FeaturedListingService featuredListingService,
                          SubscriptionProperties subscriptionProperties,
                          StandingService standingService,
                          MpesaClient mpesaClient,
                          StripeClient stripeClient,
                          StripeProperties stripeProperties) {
        this.paymentTransactionRepository = paymentTransactionRepository;
        this.subscriptionService = subscriptionService;
        this.sellerPlanService = sellerPlanService;
        this.featuredListingService = featuredListingService;
        this.subscriptionProperties = subscriptionProperties;
        this.standingService = standingService;
        this.mpesaClient = mpesaClient;
        this.stripeClient = stripeClient;
        this.stripeProperties = stripeProperties;
    }

    // ---------------------------------------------------------------
    // M-Pesa
    // ---------------------------------------------------------------

    public MpesaPaymentInitiationResponse initiateMpesaPayment(User user, InitiateMpesaPaymentRequest request) {
        SellerPlan plan = requirePlanPurchasable(user, request.plan());
        PaymentTransaction transaction = PaymentTransaction.forPlan(user, plan.getCode(), plan.getDurationMonths(),
                PaymentProvider.MPESA, plan.getPrice(), currency(), request.phoneNumber());
        return startMpesa(transaction, "KejaFy " + plan.getName() + " plan");
    }

    public MpesaPaymentInitiationResponse initiateFeaturedMpesaPayment(User user,
                                                                       InitiateFeaturedMpesaPaymentRequest request) {
        var order = requireCanFeature(user, request.listingId(), request.featuredPackage());
        PaymentTransaction transaction = PaymentTransaction.forFeature(user, order.listing().getId(),
                order.featuredPackage().getCode(), order.featuredPackage().getDurationDays(),
                PaymentProvider.MPESA, order.featuredPackage().getPrice(), currency(), request.phoneNumber());
        return startMpesa(transaction, "KejaFy featured listing");
    }

    private MpesaPaymentInitiationResponse startMpesa(PaymentTransaction transaction, String description) {
        transaction = paymentTransactionRepository.save(transaction);

        StkPushResponse stkResponse = mpesaClient.stkPush(
                transaction.getPhoneNumber(),
                transaction.getAmount(),
                accountReferenceFor(transaction.getUser()),
                description
        );

        transaction.attachProviderReferences(stkResponse.checkoutRequestId(), stkResponse.merchantRequestId());
        // No explicit save needed — 'transaction' is a managed entity
        // within this @Transactional method, so the field change is
        // flushed automatically at commit.

        return MpesaPaymentInitiationResponse.from(transaction, stkResponse.customerMessage());
    }

    /**
     * Called by MpesaCallbackController when Safaricom posts the result
     * of an STK push. Daraja callbacks aren't signed, so this treats the
     * callback purely as a trigger to re-check status with Daraja
     * directly (queryStkStatus) rather than trusting the POST body's
     * ResultCode outright — a spoofed callback to this endpoint can't
     * mark a payment as paid on its own.
     */
    public void handleMpesaCallback(MpesaCallbackPayload payload) {
        MpesaCallbackPayload.StkCallback callback = payload.body().stkCallback();
        String checkoutRequestId = callback.checkoutRequestId();

        PaymentTransaction transaction = paymentTransactionRepository
                .findByProviderReference(checkoutRequestId)
                .orElse(null);

        if (transaction == null) {
            log.warn("Received M-Pesa callback for unknown CheckoutRequestID={}", checkoutRequestId);
            return;
        }

        if (transaction.isTerminal()) {
            return; // already resolved — duplicate delivery, ignore
        }

        StkStatusQueryResponse confirmed = mpesaClient.queryStkStatus(checkoutRequestId);

        if (confirmed.paid()) {
            String receipt = callback.mpesaReceiptNumber().orElse(checkoutRequestId);
            transaction.markSucceeded(receipt);
            fulfil(transaction);
            log.info("M-Pesa payment succeeded for transactionId={} receipt={}", transaction.getId(), receipt);
        } else if (confirmed.stillPending()) {
            // Query came back inconclusive (rare) — leave PENDING; the
            // reconciliation sweep will retry or eventually expire it.
            log.info("M-Pesa status query inconclusive for transactionId={}, leaving PENDING",
                    transaction.getId());
        } else {
            transaction.markFailed(callback.resultDesc());
            log.info("M-Pesa payment failed for transactionId={}: {}", transaction.getId(), callback.resultDesc());
        }
    }

    // ---------------------------------------------------------------
    // Stripe (card)
    // ---------------------------------------------------------------

    public CardPaymentInitiationResponse initiateCardPayment(User user, InitiateCardPaymentRequest request) {
        SellerPlan plan = requirePlanPurchasable(user, request.plan());
        PaymentTransaction transaction = PaymentTransaction.forPlan(user, plan.getCode(), plan.getDurationMonths(),
                PaymentProvider.STRIPE, plan.getPrice(), currency(), null);
        return startCard(transaction, Map.of("plan", plan.getCode()));
    }

    public CardPaymentInitiationResponse initiateFeaturedCardPayment(User user,
                                                                     InitiateFeaturedCardPaymentRequest request) {
        var order = requireCanFeature(user, request.listingId(), request.featuredPackage());
        PaymentTransaction transaction = PaymentTransaction.forFeature(user, order.listing().getId(),
                order.featuredPackage().getCode(), order.featuredPackage().getDurationDays(),
                PaymentProvider.STRIPE, order.featuredPackage().getPrice(), currency(), null);
        return startCard(transaction, Map.of(
                "listingId", order.listing().getId().toString(),
                "featuredPackage", order.featuredPackage().getCode()));
    }

    private CardPaymentInitiationResponse startCard(PaymentTransaction transaction, Map<String, String> extraMetadata) {
        transaction = paymentTransactionRepository.save(transaction);

        var metadata = new java.util.HashMap<String, String>(extraMetadata);
        metadata.put("paymentTransactionId", transaction.getId().toString());
        metadata.put("userId", transaction.getUser().getId().toString());
        metadata.put("purpose", transaction.getPurpose().name());
        PaymentIntent intent = stripeClient.createPaymentIntent(
                transaction.getAmount(), transaction.getCurrency(), metadata);

        transaction.attachProviderReferences(intent.getId(), null);

        return CardPaymentInitiationResponse.from(transaction, intent.getClientSecret(),
                stripeProperties.getPublishableKey());
    }

    /**
     * Called by StripeWebhookController after signature verification
     * (see StripeClient#parseWebhookEvent) — unlike M-Pesa, Stripe
     * signs its webhooks, so a valid signature is enough to trust the
     * event without a secondary confirmation call.
     */
    public void handleStripeWebhook(Event event) {
        if (!"payment_intent.succeeded".equals(event.getType())
                && !"payment_intent.payment_failed".equals(event.getType())) {
            return; // not a transition we act on
        }

        EventDataObjectDeserializer deserializer = event.getDataObjectDeserializer();
        if (deserializer.getObject().isEmpty()) {
            log.warn("Could not deserialize Stripe event {} (possible API version mismatch)", event.getId());
            return;
        }

        Object stripeObject = deserializer.getObject().get();
        if (!(stripeObject instanceof PaymentIntent intent)) {
            return;
        }

        PaymentTransaction transaction = paymentTransactionRepository
                .findByProviderReference(intent.getId())
                .orElse(null);

        if (transaction == null) {
            log.warn("Received Stripe event for unknown PaymentIntent id={}", intent.getId());
            return;
        }

        if (transaction.isTerminal()) {
            return; // already resolved — Stripe redelivered the event
        }

        if ("payment_intent.succeeded".equals(event.getType())) {
            String receipt = intent.getLatestCharge() != null ? intent.getLatestCharge() : intent.getId();
            transaction.markSucceeded(receipt);
            fulfil(transaction);
            log.info("Stripe payment succeeded for transactionId={} receipt={}", transaction.getId(), receipt);
        } else {
            String reason = intent.getLastPaymentError() != null
                    ? intent.getLastPaymentError().getMessage()
                    : "Card payment failed.";
            transaction.markFailed(reason);
            log.info("Stripe payment failed for transactionId={}: {}", transaction.getId(), reason);
        }
    }

    // ---------------------------------------------------------------
    // Shared
    // ---------------------------------------------------------------

    @Transactional(readOnly = true)
    public PaymentTransaction getTransaction(Long transactionId, User viewer) {
        return paymentTransactionRepository.findByIdAndUser(transactionId, viewer)
                .orElseThrow(() -> new PaymentNotFoundException("Payment not found."));
    }

    /** Used by PaymentReconciliationService's scheduled sweep. */
    @Transactional(readOnly = true)
    public List<PaymentTransaction> findStalePending() {
        Instant cutoff = Instant.now().minusSeconds(PENDING_TIMEOUT_MINUTES * 60);
        return paymentTransactionRepository.findByStatusAndCreatedAtBefore(PaymentStatus.PENDING, cutoff);
    }

    /**
     * Re-checks a single stale-PENDING transaction directly with its
     * provider and resolves it — called per-row by
     * PaymentReconciliationService rather than in bulk, so one bad
     * provider call doesn't roll back progress on the rest of the sweep.
     */
    public void reconcile(Long transactionId) {
        PaymentTransaction transaction = paymentTransactionRepository.findById(transactionId).orElse(null);
        if (transaction == null || transaction.isTerminal()) {
            return;
        }

        if (transaction.getProvider() == PaymentProvider.MPESA) {
            reconcileMpesa(transaction);
        } else {
            reconcileStripe(transaction);
        }
    }

    private void reconcileMpesa(PaymentTransaction transaction) {
        if (transaction.getProviderReference() == null) {
            transaction.markExpired(); // STK push itself never got a CheckoutRequestID
            return;
        }
        StkStatusQueryResponse status = mpesaClient.queryStkStatus(transaction.getProviderReference());
        if (status.paid()) {
            transaction.markSucceeded(transaction.getProviderReference());
            fulfil(transaction);
        } else if (!status.stillPending()) {
            transaction.markFailed(status.resultDesc());
        } else {
            transaction.markExpired();
        }
    }

    private void reconcileStripe(PaymentTransaction transaction) {
        if (transaction.getProviderReference() == null) {
            transaction.markExpired();
            return;
        }
        PaymentIntent intent = stripeClient.retrievePaymentIntent(transaction.getProviderReference());
        if ("succeeded".equals(intent.getStatus())) {
            String receipt = intent.getLatestCharge() != null ? intent.getLatestCharge() : intent.getId();
            transaction.markSucceeded(receipt);
            fulfil(transaction);
        } else if ("canceled".equals(intent.getStatus())) {
            transaction.markFailed("Card payment was canceled.");
        } else {
            transaction.markExpired();
        }
    }

    /**
     * The one success path for every provider: give the buyer what the
     * payment was for. A seeker payment started before seekers became free
     * can still confirm after the switch; it's recorded as paid but grants
     * nothing, since that plan no longer exists.
     */
    private void fulfil(PaymentTransaction transaction) {
        switch (transaction.getPurpose()) {
            case FEATURED_LISTING -> featuredListingService.applyFeature(
                    transaction.getListingId(), transaction.getFeatureDays());
            case PLAN -> {
                // Checked up front rather than catching activateOrExtend's
                // exception: a throw through that @Transactional proxy would
                // mark this whole transaction rollback-only, undoing the
                // SUCCEEDED status too.
                if (!sellerPlanService.planExists(transaction.getPlanCode())) {
                    log.warn("Payment transactionId={} confirmed for plan {} that grants nothing; recorded, no plan granted",
                            transaction.getId(), transaction.getPlanCode());
                    return;
                }
                subscriptionService.activateOrExtend(
                        transaction.getUser(), transaction.getPlanCode(), transaction.getPlanMonths());
            }
        }
    }

    /**
     * Only sellers pay: plans raise how many listings a seller can run,
     * which means nothing to a seeker. During the launch free period
     * everyone gets the same free-period cap whatever they hold, so
     * selling a plan would only take money for nothing.
     */
    private SellerPlan requirePlanPurchasable(User user, String planCode) {
        requireSeller(user);
        standingService.requireCanBuyPlan(user);
        var settings = subscriptionService.settings();
        if (settings.isFreePeriodActive(Instant.now())) {
            throw new PaymentException("Plans aren't on sale during the launch period: listing is free for "
                    + "every seller until " + DATE.format(settings.getFreePeriodEndsAt()) + ".");
        }
        return sellerPlanService.findPurchasable(planCode)
                .orElseThrow(() -> new PaymentException(planCode + " is not an available plan."));
    }

    private FeaturedListingService.FeatureOrder requireCanFeature(User user, Long listingId, String packageCode) {
        requireSeller(user);
        return featuredListingService.requireFeaturable(user, listingId, packageCode);
    }

    private void requireSeller(User user) {
        if (user.getRole() != UserRole.AGENT) {
            throw new PaymentException(
                    "Only approved sellers (agents, owners and developers) can make this purchase.");
        }
    }

    private String currency() {
        return subscriptionProperties.getCurrency();
    }

    private static final DateTimeFormatter DATE =
            DateTimeFormatter.ofPattern("d MMM yyyy").withZone(ZoneId.of("Africa/Nairobi"));

    private String accountReferenceFor(User user) {
        // Shown on the customer's M-Pesa prompt/statement — keep it
        // short and recognisable rather than a raw user id.
        return "KEJAFY-" + user.getId();
    }
}