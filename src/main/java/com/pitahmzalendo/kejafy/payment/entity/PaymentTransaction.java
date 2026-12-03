package com.pitahmzalendo.kejafy.payment.entity;

import com.pitahmzalendo.kejafy.user.entity.User;
import jakarta.persistence.*;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * One record per payment attempt, regardless of provider. This is the
 * source of truth for "did this specific checkout succeed" — separate
 * from Subscription, which only tracks current access. A single
 * Subscription can be extended by many PaymentTransactions over time.
 *
 * providerReference is the provider's handle for the attempt
 * (CheckoutRequestID for M-Pesa, PaymentIntent id for Stripe) — how we
 * match an inbound callback/webhook back to the row that started it.
 * providerReceipt is only set once SUCCEEDED (M-Pesa receipt number /
 * Stripe charge id) — the proof-of-payment reference to show the user
 * or reconcile against provider statements.
 *
 * A payment buys either a seller plan (purpose PLAN: planCode +
 * planMonths) or featured time for one listing (purpose
 * FEATURED_LISTING: listingId + featuredPackageCode + featureDays). The
 * months/days are copied from the plan or package when the payment
 * starts, so an admin editing it mid-checkout doesn't change what the
 * buyer gets. Use the forPlan/forFeature factories.
 *
 * Both PaymentService callback handlers check status before flipping it
 * (see markSucceeded/markFailed) so a duplicate callback — Safaricom
 * retries, Stripe redelivering an event — is a no-op instead of
 * double-extending a subscription.
 */
@Entity
@Table(
        name = "payment_transactions",
        indexes = {
                @Index(name = "idx_payment_tx_user", columnList = "user_id"),
                @Index(name = "idx_payment_tx_provider_reference", columnList = "provider_reference")
        }
)
public class PaymentTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false,
            foreignKey = @ForeignKey(name = "fk_payment_tx_user"))
    private User user;

    // Nullable so rows from before this column existed still load; read
    // through getPurpose(), which treats null as PLAN.
    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private PaymentPurpose purpose;

    // SellerPlan code for PLAN payments (or a retired seeker plan code on
    // old rows). Null for FEATURED_LISTING.
    @Column(name = "plan", length = 20)
    private String planCode;

    // Null on rows from before plans could last more than a month.
    @Column(name = "plan_months")
    private Integer planMonths;

    @Column(name = "listing_id")
    private Long listingId;

    @Column(name = "featured_package", length = 20)
    private String featuredPackageCode;

    @Column(name = "feature_days")
    private Integer featureDays;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PaymentProvider provider;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PaymentStatus status;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Column(nullable = false, length = 3)
    private String currency;

    // CheckoutRequestID (M-Pesa) or PaymentIntent id (Stripe). Unique so
    // a provider retrying its initiation call can't create two rows for
    // what should be one attempt.
    @Column(name = "provider_reference", unique = true, length = 128)
    private String providerReference;

    // MerchantRequestID — M-Pesa only, kept alongside CheckoutRequestID
    // because Daraja's own support/reconciliation tooling asks for both.
    @Column(name = "provider_merchant_reference", length = 128)
    private String providerMerchantReference;

    // M-Pesa receipt number (e.g. "QGR7XXXXHT") or Stripe charge id.
    // Null until SUCCEEDED.
    @Column(name = "provider_receipt", length = 128)
    private String providerReceipt;

    // M-Pesa only — the MSISDN the STK push was sent to.
    @Column(name = "phone_number", length = 20)
    private String phoneNumber;

    @Column(name = "failure_reason", length = 500)
    private String failureReason;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    private Instant updatedAt;

    // Optimistic locking: the provider callback and a reconciliation
    // sweep (see PaymentReconciliationService) could race on the same
    // PENDING row. Whichever loses the race retries or is a no-op — see
    // callers of markSucceeded/markFailed.
    @Version
    private Long version;

    protected PaymentTransaction() {
        // JPA
    }

    private PaymentTransaction(User user, PaymentPurpose purpose, PaymentProvider provider,
                               BigDecimal amount, String currency, String phoneNumber) {
        this.user = user;
        this.purpose = purpose;
        this.provider = provider;
        this.status = PaymentStatus.PENDING;
        this.amount = amount;
        this.currency = currency;
        this.phoneNumber = phoneNumber;
    }

    public static PaymentTransaction forPlan(User user, String planCode, int months, PaymentProvider provider,
                                             BigDecimal amount, String currency, String phoneNumber) {
        PaymentTransaction tx = new PaymentTransaction(user, PaymentPurpose.PLAN, provider, amount, currency, phoneNumber);
        tx.planCode = planCode;
        tx.planMonths = months;
        return tx;
    }

    public static PaymentTransaction forFeature(User user, Long listingId, String packageCode, int days,
                                                PaymentProvider provider, BigDecimal amount, String currency,
                                                String phoneNumber) {
        PaymentTransaction tx = new PaymentTransaction(
                user, PaymentPurpose.FEATURED_LISTING, provider, amount, currency, phoneNumber);
        tx.listingId = listingId;
        tx.featuredPackageCode = packageCode;
        tx.featureDays = days;
        return tx;
    }

    @PrePersist
    protected void onCreate() {
        createdAt = Instant.now();
        updatedAt = Instant.now();
    }

    @PreUpdate
    protected void onUpdate() {
        updatedAt = Instant.now();
    }

    public boolean isTerminal() {
        return status == PaymentStatus.SUCCEEDED
                || status == PaymentStatus.FAILED
                || status == PaymentStatus.EXPIRED;
    }

    public void attachProviderReferences(String providerReference, String providerMerchantReference) {
        this.providerReference = providerReference;
        this.providerMerchantReference = providerMerchantReference;
    }

    public void markSucceeded(String providerReceipt) {
        if (isTerminal()) {
            return; // already resolved — duplicate callback/webhook, ignore
        }
        this.status = PaymentStatus.SUCCEEDED;
        this.providerReceipt = providerReceipt;
    }

    public void markFailed(String reason) {
        if (isTerminal()) {
            return;
        }
        this.status = PaymentStatus.FAILED;
        this.failureReason = reason;
    }

    public void markExpired() {
        if (isTerminal()) {
            return;
        }
        this.status = PaymentStatus.EXPIRED;
        this.failureReason = "No confirmation received from provider in time.";
    }

    public Long getId() {
        return id;
    }

    public User getUser() {
        return user;
    }

    public PaymentPurpose getPurpose() {
        return purpose == null ? PaymentPurpose.PLAN : purpose;
    }

    public String getPlanCode() {
        return planCode;
    }

    /** Plan length bought; 1 for rows from before plans had a length. */
    public int getPlanMonths() {
        return planMonths == null ? 1 : planMonths;
    }

    public Long getListingId() {
        return listingId;
    }

    public String getFeaturedPackageCode() {
        return featuredPackageCode;
    }

    public Integer getFeatureDays() {
        return featureDays;
    }

    public PaymentProvider getProvider() {
        return provider;
    }

    public PaymentStatus getStatus() {
        return status;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public String getCurrency() {
        return currency;
    }

    public String getProviderReference() {
        return providerReference;
    }

    public String getProviderMerchantReference() {
        return providerMerchantReference;
    }

    public String getProviderReceipt() {
        return providerReceipt;
    }

    public String getPhoneNumber() {
        return phoneNumber;
    }

    public String getFailureReason() {
        return failureReason;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}
