package com.pitahmzalendo.kejafy.config.seed;

import com.pitahmzalendo.kejafy.agent.entity.AgentApplication;
import com.pitahmzalendo.kejafy.agent.repository.AgentApplicationRepository;
import com.pitahmzalendo.kejafy.chat.entity.Conversation;
import com.pitahmzalendo.kejafy.chat.entity.Message;
import com.pitahmzalendo.kejafy.chat.repository.ConversationRepository;
import com.pitahmzalendo.kejafy.chat.repository.MessageRepository;
import com.pitahmzalendo.kejafy.listing.entity.AmenitySource;
import com.pitahmzalendo.kejafy.listing.entity.AmenityType;
import com.pitahmzalendo.kejafy.listing.entity.Comment;
import com.pitahmzalendo.kejafy.listing.entity.EnvironmentSource;
import com.pitahmzalendo.kejafy.listing.entity.Listing;
import com.pitahmzalendo.kejafy.listing.entity.ListingAmenity;
import com.pitahmzalendo.kejafy.listing.entity.ListingLike;
import com.pitahmzalendo.kejafy.listing.entity.ListingPurpose;
import com.pitahmzalendo.kejafy.listing.entity.ListingStatus;
import com.pitahmzalendo.kejafy.listing.entity.ListingVideo;
import com.pitahmzalendo.kejafy.listing.entity.PropertyType;
import com.pitahmzalendo.kejafy.listing.repository.CommentRepository;
import com.pitahmzalendo.kejafy.listing.repository.ListingLikeRepository;
import com.pitahmzalendo.kejafy.listing.repository.ListingRepository;
import com.pitahmzalendo.kejafy.payment.entity.PaymentProvider;
import com.pitahmzalendo.kejafy.payment.entity.PaymentTransaction;
import com.pitahmzalendo.kejafy.payment.repository.PaymentTransactionRepository;
import com.pitahmzalendo.kejafy.report.entity.Report;
import com.pitahmzalendo.kejafy.report.entity.ReportReason;
import com.pitahmzalendo.kejafy.report.entity.ReportStatus;
import com.pitahmzalendo.kejafy.report.repository.ReportRepository;
import com.pitahmzalendo.kejafy.subscription.config.SubscriptionProperties;
import com.pitahmzalendo.kejafy.subscription.repository.SellerPlanRepository;
import com.pitahmzalendo.kejafy.listing.entity.VerificationLevel;
import com.pitahmzalendo.kejafy.verification.entity.ListingVerificationEvent;
import com.pitahmzalendo.kejafy.verification.entity.VerificationEvidence;
import com.pitahmzalendo.kejafy.verification.repository.ListingVerificationEventRepository;
import com.pitahmzalendo.kejafy.subscription.entity.Subscription;
import com.pitahmzalendo.kejafy.subscription.entity.SubscriptionStatus;
import com.pitahmzalendo.kejafy.subscription.repository.SubscriptionRepository;
import com.pitahmzalendo.kejafy.user.entity.SellerType;
import com.pitahmzalendo.kejafy.user.entity.User;
import com.pitahmzalendo.kejafy.user.entity.UserRole;
import com.pitahmzalendo.kejafy.user.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.Set;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Fills an empty database with realistic demo data so the app looks like a
 * live marketplace: agents (and the admin who approved them), customers with
 * on free and paid seller plans, customers, published listings across Nairobi, Mombasa and
 * Kisumu with videos, nearby amenities and environment scores, plus likes,
 * comments, chats, payments and reports — and listings in every other
 * status, so the agent and admin queues aren't empty either.
 *
 * Off by default. Enable with APP_SEED_DEMO_DATA=true; it runs once at
 * startup and does nothing if the demo admin already exists, so leaving the
 * flag on is harmless.
 *
 * Every demo account uses the reserved {@value #EMAIL_DOMAIN} domain and has
 * no password or linked social account, so none of them can be signed into
 * and none can collide with a real Google account. Media points at public
 * sample videos and Unsplash photos.
 */
@Component
@ConditionalOnProperty(name = "app.seed.demo-data", havingValue = "true")
public class DemoDataSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);

    static final String EMAIL_DOMAIN = "demo.kejafy.test";
    private static final String ADMIN_EMAIL = "admin@" + EMAIL_DOMAIN;

    private final UserRepository userRepository;
    private final AgentApplicationRepository agentApplicationRepository;
    private final ListingRepository listingRepository;
    private final ListingLikeRepository listingLikeRepository;
    private final CommentRepository commentRepository;
    private final ConversationRepository conversationRepository;
    private final MessageRepository messageRepository;
    private final SubscriptionRepository subscriptionRepository;
    private final PaymentTransactionRepository paymentTransactionRepository;
    private final ReportRepository reportRepository;
    private final JdbcTemplate jdbc;
    private final TransactionTemplate transactionTemplate;
    private final SellerPlanRepository sellerPlanRepository;
    private final ListingVerificationEventRepository verificationEventRepository;
    private final SubscriptionProperties subscriptionProperties;

    // Fixed seed: the same "random" likes and view counts on every run.
    private final Random random = new Random(42);
    private final LocalDateTime now = LocalDateTime.now();

    public DemoDataSeeder(UserRepository userRepository,
                          AgentApplicationRepository agentApplicationRepository,
                          ListingRepository listingRepository,
                          ListingLikeRepository listingLikeRepository,
                          CommentRepository commentRepository,
                          ConversationRepository conversationRepository,
                          MessageRepository messageRepository,
                          SubscriptionRepository subscriptionRepository,
                          PaymentTransactionRepository paymentTransactionRepository,
                          ReportRepository reportRepository,
                          JdbcTemplate jdbc,
                          PlatformTransactionManager transactionManager,
                          SellerPlanRepository sellerPlanRepository,
                          ListingVerificationEventRepository verificationEventRepository,
                          SubscriptionProperties subscriptionProperties) {
        this.userRepository = userRepository;
        this.agentApplicationRepository = agentApplicationRepository;
        this.listingRepository = listingRepository;
        this.listingLikeRepository = listingLikeRepository;
        this.commentRepository = commentRepository;
        this.conversationRepository = conversationRepository;
        this.messageRepository = messageRepository;
        this.subscriptionRepository = subscriptionRepository;
        this.paymentTransactionRepository = paymentTransactionRepository;
        this.reportRepository = reportRepository;
        this.jdbc = jdbc;
        this.transactionTemplate = new TransactionTemplate(transactionManager);
        this.sellerPlanRepository = sellerPlanRepository;
        this.verificationEventRepository = verificationEventRepository;
        this.subscriptionProperties = subscriptionProperties;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (userRepository.existsByEmail(ADMIN_EMAIL)) {
            log.info("Demo data already present ({} exists); skipping seed.", ADMIN_EMAIL);
            return;
        }
        log.info("Seeding demo data…");
        transactionTemplate.executeWithoutResult(status -> seed());
        log.info("Demo data seeded.");
    }

    // ------------------------------------------------------------------
    // Orchestration
    // ------------------------------------------------------------------

    /** Entity timestamps come from @PrePersist (always "now"); these are backdated at the end. */
    private final List<Runnable> backdates = new ArrayList<>();

    private void seed() {
        User admin = user("KejaFy", "Admin", "admin", "+254700000001", UserRole.ADMIN, 120, 1);

        Map<String, User> agents = new LinkedHashMap<>();
        agents.put("wanjiru", user("Wanjiru", "Kamau", "wanjiru.kamau", "+254712345601", UserRole.AGENT, 110, 5));
        agents.put("brian", user("Brian", "Otieno", "brian.otieno", "+254712345602", UserRole.AGENT, 104, 12));
        agents.put("amina", user("Amina", "Hassan", "amina.hassan", "+254712345603", UserRole.AGENT, 96, 26));
        agents.put("david", user("David", "Mutua", "david.mutua", "+254712345604", UserRole.AGENT, 90, 33));
        agents.put("grace", user("Grace", "Njeri", "grace.njeri", "+254712345605", UserRole.AGENT, 85, 44));
        agents.put("tom", user("Tom", "Kiptoo", "tom.kiptoo", "+254712345606", UserRole.AGENT, 20, 51));
        approvedApplication(agents.get("wanjiru"), SellerType.AGENT, admin);
        approvedApplication(agents.get("brian"), SellerType.AGENT, admin);
        approvedApplication(agents.get("amina"), SellerType.AGENT, admin);
        approvedApplication(agents.get("david"), SellerType.DEVELOPER, admin);
        approvedApplication(agents.get("grace"), SellerType.OWNER, admin);
        approvedApplication(agents.get("tom"), SellerType.OWNER, admin);

        Map<String, User> customers = new LinkedHashMap<>();
        customers.put("kevin", user("Kevin", "Mwangi", "kevin.mwangi", "+254722100201", UserRole.CUSTOMER, 60, 15));
        customers.put("faith", user("Faith", "Achieng", "faith.achieng", "+254722100202", UserRole.CUSTOMER, 45, 47));
        customers.put("peter", user("Peter", "Kiprotich", "peter.kiprotich", "+254722100203", UserRole.CUSTOMER, 30, 53));
        customers.put("mercy", user("Mercy", "Wambui", "mercy.wambui", "+254722100204", UserRole.CUSTOMER, 70, 32));
        customers.put("james", user("James", "Omondi", "james.omondi", "+254722100205", UserRole.CUSTOMER, 14, 59));
        customers.put("lucy", user("Lucy", "Chebet", "lucy.chebet", "+254722100206", UserRole.CUSTOMER, 9, 41));
        customers.put("samuel", user("Samuel", "Kariuki", "samuel.kariuki", "+254722100207", UserRole.CUSTOMER, 25, 60));
        customers.put("esther", user("Esther", "Nduta", "esther.nduta", "+254722100208", UserRole.CUSTOMER, 18, 9));

        // Agent applications still in the admin queue / turned down.
        agentApplicationRepository.save(new AgentApplication(customers.get("samuel"), SellerType.OWNER, "31245678",
                placeholderDoc("ID+Front"), placeholderDoc("ID+Back"), placeholderDoc("Selfie")));
        AgentApplication rejected = new AgentApplication(customers.get("esther"), SellerType.AGENT, "29876543",
                placeholderDoc("ID+Front"), null, null);
        rejected.reject(admin, "The ID photo is too blurry to read. Please upload a clearer photo and apply again.");
        agentApplicationRepository.save(rejected);

        seedSubscriptions(agents);

        List<Listing> published = new ArrayList<>();
        for (int i = 0; i < PUBLISHED.size(); i++) {
            ListingSpec spec = PUBLISHED.get(i);
            Listing listing = listing(spec, agents.get(spec.agent()));
            listing.submitForReview();
            listing.publish();
            if (spec.verified()) listing.verify(VerificationLevel.DOCUMENTS_CHECKED);
            published.add(listingRepository.save(listing));
            if (spec.verified()) {
                verificationEventRepository.save(ListingVerificationEvent.verified(listing,
                        VerificationLevel.DOCUMENTS_CHECKED,
                        Set.of(VerificationEvidence.OWNERSHIP_DOCUMENT, VerificationEvidence.MEDIA_MATCHES_PROPERTY),
                        List.of(), "Demo data: title deed and listing video checked.", admin));
            }
            // Newest first in the feed: spread publish dates over ~5 weeks.
            backdateListing(listing, i * 1.6 + 0.2, 300 + random.nextInt(2700));
        }
        Listing flagged = seedOtherStatuses(agents);

        seedLikes(published, customers);
        seedComments(published, customers);
        seedConversations(published, agents, customers);
        seedReports(published, flagged, customers, admin);

        listingRepository.flush();
        backdates.forEach(Runnable::run);
    }

    // ------------------------------------------------------------------
    // Users
    // ------------------------------------------------------------------

    private User user(String first, String last, String handle, String phone, UserRole role,
                      int joinedDaysAgo, int avatarImg) {
        User user = new User();
        user.setFirstName(first);
        user.setLastName(last);
        user.setEmail(handle + "@" + EMAIL_DOMAIN);
        user.setPhoneNumber(phone);
        user.setRole(role);
        user.setVerified(true);
        user.setAvatarUrl("https://i.pravatar.cc/300?img=" + avatarImg);
        User saved = userRepository.save(user);
        backdates.add(() -> jdbc.update("UPDATE users SET created_at = ?, updated_at = ? WHERE id = ?",
                ts(daysAgo(joinedDaysAgo)), ts(daysAgo(joinedDaysAgo)), saved.getId()));
        return saved;
    }

    private void approvedApplication(User agent, SellerType sellerType, User admin) {
        agent.setSellerType(sellerType);
        AgentApplication application = new AgentApplication(agent, sellerType, String.valueOf(20000000 + agent.getId() * 7919),
                placeholderDoc("ID+Front"), placeholderDoc("ID+Back"), placeholderDoc("Selfie"));
        application.approve(admin);
        agentApplicationRepository.save(application);
    }

    /**
     * Sellers pay, seekers don't. Plans are picked against each seller's
     * demo listing count: wanjiru and david are inside their paid limits,
     * brian's Starter lapsed so he's over the free limit (listings stay
     * live, but he can't submit more), grace and tom are on the free tier,
     * and amina backed out at the M-Pesa prompt.
     */
    private void seedSubscriptions(Map<String, User> agents) {
        subscription(agents.get("wanjiru"), "STARTER", 12, "SLK4H7XQ2P");
        subscription(agents.get("david"), "PROFESSIONAL", 3, "SLM8D2RT5K");

        Subscription lapsed = subscription(agents.get("brian"), "STARTER", 45, "SKP6J1VN4E");
        lapsed.setStatus(SubscriptionStatus.EXPIRED);

        PaymentTransaction abandoned = PaymentTransaction.forPlan(agents.get("amina"), "STARTER", 1,
                PaymentProvider.MPESA, priceOf("STARTER"), subscriptionProperties.getCurrency(),
                agents.get("amina").getPhoneNumber());
        abandoned.markFailed("Request cancelled by user");
        paymentTransactionRepository.save(abandoned);
    }

    private BigDecimal priceOf(String planCode) {
        return sellerPlanRepository.findByCode(planCode)
                .orElseThrow(() -> new IllegalStateException("Plan " + planCode + " missing; SubscriptionBootstrap should have created it"))
                .getPrice();
    }

    private Subscription subscription(User user, String plan, int startedDaysAgo, String mpesaReceipt) {
        Instant start = Instant.now().minus(Duration.ofDays(startedDaysAgo));
        Instant end = start.plus(Duration.ofDays(30));

        PaymentTransaction payment = PaymentTransaction.forPlan(user, plan, 1, PaymentProvider.MPESA,
                priceOf(plan), subscriptionProperties.getCurrency(), user.getPhoneNumber());
        payment.markSucceeded(mpesaReceipt);
        paymentTransactionRepository.save(payment);

        return subscriptionRepository.save(new Subscription(user, plan, start, end));
    }

    // ------------------------------------------------------------------
    // Listings
    // ------------------------------------------------------------------

    private Listing listing(ListingSpec spec, User agent) {
        Listing listing = new Listing(agent, spec.title(), spec.description(), spec.type(), spec.purpose(),
                BigDecimal.valueOf(spec.price()), spec.beds(), spec.baths(), spec.area(),
                BigDecimal.valueOf(spec.lat()), BigDecimal.valueOf(spec.lng()));

        List<String> photos = photosFor(spec.type());
        int videoCount = spec.type() == PropertyType.LAND ? 1 : 2;
        for (int i = 0; i < videoCount; i++) {
            SampleVideo video = VIDEOS.get(Math.floorMod(spec.title().hashCode() + i, VIDEOS.size()));
            String photo = photos.get(Math.floorMod(spec.title().hashCode() + i, photos.size()));
            listing.addVideo(new ListingVideo(video.url(), photo, video.seconds(), i));
        }

        List<AmenitySpec> nearby = AMENITIES.getOrDefault(spec.area(), List.of());
        for (int i = 0; i < nearby.size(); i++) {
            AmenitySpec a = nearby.get(i);
            AmenitySource source = spec.verified() ? AmenitySource.ADMIN_VERIFIED
                    : i % 2 == 0 ? AmenitySource.PLACES_API : AmenitySource.AGENT_ENTERED;
            listing.addAmenity(new ListingAmenity(a.type(), a.name(), BigDecimal.valueOf(a.km()),
                    a.walkMinutes(), source));
        }

        int[] env = spec.environment();
        if (env != null) {
            listing.getEnvironmentProfile().applyUpdate(env[0], env[1], env[2], env[3], env[4], env[5],
                    spec.verified() ? EnvironmentSource.ADMIN_ASSESSED : EnvironmentSource.AGENT_SELF_REPORTED);
        }
        return listing;
    }

    /** Draft, pending, rejected and archived listings, plus one live listing flagged by reports. */
    private Listing seedOtherStatuses(Map<String, User> agents) {
        Listing pending = listing(new ListingSpec("wanjiru", "New 2BR Apartment, Kilimani (Off Ngong Road)",
                "Brand-new 2 bedroom apartment in a just-completed block off Ngong Road. Lift, backup generator, "
                        + "borehole and a rooftop terrace with city views. Ready for occupation from next month.",
                PropertyType.APARTMENT, ListingPurpose.FOR_RENT, 78_000, 2, 2, "Kilimani", -1.2990, 36.7840,
                new int[]{3, 1, 5, 4, 4, 4}, false), agents.get("wanjiru"));
        pending.submitForReview();
        listingRepository.save(pending);
        backdateListing(pending, 0.4, 0);

        Listing pendingShop = listing(new ListingSpec("david", "Ground-floor Shop on Kenyatta Highway, Thika",
                "Prime 40 sq m shop on the busy Kenyatta Highway with heavy foot traffic. Suitable for a pharmacy, "
                        + "M-Pesa shop or boutique. Three months' deposit.",
                PropertyType.COMMERCIAL, ListingPurpose.FOR_RENT, 35_000, null, 1, "Thika Town", -1.0396, 37.0900,
                null, false), agents.get("david"));
        pendingShop.submitForReview();
        listingRepository.save(pendingShop);
        backdateListing(pendingShop, 1.1, 0);

        Listing draft = listing(new ListingSpec("brian", "Studio Apartment, Westlands (Waiyaki Way)",
                "Compact studio a short walk from Sarit Centre. Photos and video to follow.",
                PropertyType.STUDIO, ListingPurpose.FOR_RENT, 42_000, 0, 1, "Westlands", -1.2610, 36.8020,
                null, false), agents.get("brian"));
        listingRepository.save(draft);

        Listing rejected = listing(new ListingSpec("david", "5BR Mansion in Karen for KES 20,000",
                "Huge 5 bedroom mansion in Karen with pool, very cheap, call now.",
                PropertyType.HOUSE, ListingPurpose.FOR_RENT, 20_000, 5, 5, "Karen", -1.3210, 36.7100,
                null, false), agents.get("david"));
        rejected.submitForReview();
        rejected.reject("The price doesn't match the property described. Please correct the price and add real photos and video of the house.");
        listingRepository.save(rejected);
        backdateListing(rejected, 6, 0);

        Listing archived = listing(new ListingSpec("wanjiru", "1BR Apartment, Kilimani (Let)",
                "Cosy 1 bedroom near Yaya Centre. This unit has been let — thank you for your interest!",
                PropertyType.APARTMENT, ListingPurpose.FOR_RENT, 48_000, 1, 1, "Kilimani", -1.2925, 36.7870,
                new int[]{3, 1, 5, 4, 4, 5}, false), agents.get("wanjiru"));
        archived.submitForReview();
        archived.publish();
        archived.archive();
        listingRepository.save(archived);
        backdateListing(archived, 38, 1400);

        // Looks like a classic rental scam; customers have reported it and it's
        // hidden from the feed while an admin reviews it.
        Listing flagged = listing(new ListingSpec("tom", "Fully Furnished 4BR in Westlands — KES 30,000 only",
                "Owner travelling abroad, house must be occupied urgently. Pay viewing fee and deposit via M-Pesa "
                        + "to reserve, keys will be delivered to you.",
                PropertyType.APARTMENT, ListingPurpose.FOR_RENT, 30_000, 4, 3, "Westlands", -1.2670, 36.8060,
                null, false), agents.get("tom"));
        flagged.submitForReview();
        flagged.publish();
        flagged.flagForReview();
        listingRepository.save(flagged);
        backdateListing(flagged, 2.5, 410);
        return flagged;
    }

    private void backdateListing(Listing listing, double publishedDaysAgo, int views) {
        LocalDateTime published = now.minusMinutes((long) (publishedDaysAgo * 24 * 60));
        LocalDateTime created = published.minusDays(1).minusHours(3);
        LocalDateTime submitted = published.minusHours(9);
        backdates.add(() -> jdbc.update(
                // Only move timestamps the listing actually has (a pending listing has no published_at).
                "UPDATE listings SET created_at = ?, updated_at = ?, "
                        + "submitted_at = CASE WHEN submitted_at IS NULL THEN NULL ELSE CAST(? AS timestamp) END, "
                        + "published_at = CASE WHEN published_at IS NULL THEN NULL ELSE CAST(? AS timestamp) END, "
                        + "verified_at = CASE WHEN verified_at IS NULL THEN NULL ELSE CAST(? AS timestamp) END, "
                        + "view_count = ? WHERE id = ?",
                ts(created), ts(published), ts(submitted), ts(published), ts(published.plusHours(2)), views, listing.getId()));
    }

    // ------------------------------------------------------------------
    // Engagement
    // ------------------------------------------------------------------

    private void seedLikes(List<Listing> published, Map<String, User> customers) {
        for (Listing listing : published) {
            for (User customer : customers.values()) {
                if (random.nextInt(100) < 45) {
                    listingLikeRepository.save(new ListingLike(listing, customer));
                    listing.incrementLikeCount();
                }
            }
        }
    }

    private void seedComments(List<Listing> published, Map<String, User> customers) {
        List<User> people = List.of(customers.get("kevin"), customers.get("faith"),
                customers.get("peter"), customers.get("mercy"));
        for (int i = 0; i < published.size(); i++) {
            Listing listing = published.get(i);
            int threads = i % 3 == 2 ? 0 : 1 + (i % 2);
            for (int t = 0; t < threads; t++) {
                String[] thread = listing.getPropertyType() == PropertyType.LAND
                        ? LAND_COMMENTS[(i + t) % LAND_COMMENTS.length]
                        : COMMENTS[(i * 2 + t) % COMMENTS.length];
                User author = people.get((i + t * 3) % people.size());
                Comment question = commentRepository.save(new Comment(listing, author, thread[0], null));
                listing.incrementCommentCount();
                LocalDateTime askedAt = now.minusHours(6L + i * 7L + t * 3L);
                backdateComment(question, askedAt);
                if (thread.length > 1) {
                    Comment reply = commentRepository.save(new Comment(listing, listing.getAgent(), thread[1], question));
                    listing.incrementCommentCount();
                    backdateComment(reply, askedAt.plusMinutes(35));
                }
            }
        }
    }

    private void backdateComment(Comment comment, LocalDateTime at) {
        backdates.add(() -> jdbc.update("UPDATE comments SET created_at = ?, updated_at = ? WHERE id = ?",
                ts(at), ts(at), comment.getId()));
    }

    private void seedConversations(List<Listing> published, Map<String, User> agents, Map<String, User> customers) {
        conversation(customers.get("kevin"), agents.get("wanjiru"), byTitle(published, "Modern 2BR Apartment off Argwings Kodhek"),
                List.of(
                        msg(true, 4320, "Hi Wanjiru, I'm interested in the 2BR off Argwings Kodhek. Can I view it this Saturday?"),
                        msg(false, 4290, "Hi Kevin! Saturday works. Would 10am be okay?"),
                        msg(true, 4200, "10am is perfect. Is there parking for visitors?"),
                        msg(false, 4185, "Yes, there's visitor parking at the front. I'll share the exact pin on Friday."),
                        msg(true, 4180, "Great, thanks."),
                        msg(false, 55, "Here's the pin: the black gate next to the pharmacy. See you at 10!")),
                false);
        conversation(customers.get("kevin"), agents.get("amina"), byTitle(published, "Beachside 3BR Apartment, Nyali"),
                List.of(
                        msg(true, 2900, "Hi Amina, is the Nyali apartment available from January?"),
                        msg(false, 2700, "Hi Kevin, it's available from mid-December. Are you relocating to Mombasa?"),
                        msg(true, 2650, "Yes, for work. I'll be there in the first week of January.")),
                true);
        conversation(customers.get("faith"), agents.get("grace"), byTitle(published, "5BR Maisonette on Half an Acre, Karen"),
                List.of(
                        msg(true, 1500, "Good afternoon. Is the price of the Karen maisonette negotiable?"),
                        msg(false, 1440, "Good afternoon Faith. The owner is open to reasonable offers. Are you buying with cash or a mortgage?"),
                        msg(true, 1400, "Mortgage. I already have pre-approval from my bank."),
                        msg(false, 1380, "Perfect. I'll send you the title search and the latest valuation report.")),
                true);
        conversation(customers.get("peter"), agents.get("david"), byTitle(published, "3BR Bungalow, Syokimau"),
                List.of(
                        msg(true, 180, "Hello, does the Syokimau bungalow have a borehole?"),
                        msg(false, 20, "Hi Peter, yes: a borehole plus a 10,000L tank, so water is never an issue.")),
                false);
        conversation(customers.get("mercy"), agents.get("brian"), byTitle(published, "3BR Family Apartment, Parklands 4th Avenue"),
                List.of(
                        msg(true, 36000, "Hi, is the Parklands apartment close to schools?"),
                        msg(false, 35800, "Hi Mercy, yes: Visa Oshwal and Aga Khan Academy are both within 2km.")),
                true);
    }

    /** offsetMinutes = how long ago it was sent; read-receipts on all but the agent's last unread reply. */
    private void conversation(User customer, User agent, Listing origin, List<Msg> script, boolean allRead) {
        Conversation conversation = conversationRepository.save(new Conversation(customer, agent, origin));
        LocalDateTime first = now.minusMinutes(script.getFirst().minutesAgo());
        LocalDateTime last = now.minusMinutes(script.getLast().minutesAgo());

        for (int i = 0; i < script.size(); i++) {
            Msg m = script.get(i);
            Message message = messageRepository.save(new Message(conversation, m.fromCustomer() ? customer : agent, m.body()));
            LocalDateTime sentAt = now.minusMinutes(m.minutesAgo());
            boolean read = allRead || i < script.size() - 1;
            backdates.add(() -> jdbc.update("UPDATE messages SET created_at = ?, read_at = ? WHERE id = ?",
                    ts(sentAt), read ? ts(sentAt.plusMinutes(4)) : null, message.getId()));
        }
        backdates.add(() -> jdbc.update("UPDATE conversations SET created_at = ?, last_message_at = ? WHERE id = ?",
                ts(first), ts(last), conversation.getId()));
    }

    private void seedReports(List<Listing> published, Listing flagged, Map<String, User> customers, User admin) {
        reportRepository.save(Report.forListing(customers.get("lucy"), flagged, ReportReason.UPFRONT_PAYMENT_REQUEST,
                "The agent asked me to send KES 5,000 via M-Pesa before any viewing."));
        flagged.incrementReportCount();
        reportRepository.save(Report.forListing(customers.get("james"), flagged, ReportReason.MISLEADING_PRICE_OR_DETAILS,
                "A furnished 4BR in Westlands for 30k is not realistic. The photos look copied from another site."));
        flagged.incrementReportCount();
        reportRepository.save(Report.forAgent(customers.get("lucy"), flagged.getAgent(), ReportReason.IMPERSONATING_AGENT,
                "He claims to work for a big agency but the agency says they don't know him."));

        Listing stillAvailable = byTitle(published, "Affordable Bedsitter, Roysambu");
        Report dismissed = Report.forListing(customers.get("esther"), stillAvailable, ReportReason.ALREADY_SOLD_OR_RENTED,
                "I called and they said it's taken.");
        dismissed.resolve(admin, ReportStatus.DISMISSED, "Agent confirmed another unit in the same block is still available.");
        reportRepository.save(dismissed);
        stillAvailable.incrementReportCount();
    }

    // ------------------------------------------------------------------
    // Helpers
    // ------------------------------------------------------------------

    private static Listing byTitle(List<Listing> listings, String title) {
        return listings.stream().filter(l -> l.getTitle().equals(title)).findFirst()
                .orElseThrow(() -> new IllegalStateException("Demo listing missing: " + title));
    }

    private LocalDateTime daysAgo(int days) {
        return now.minusDays(days);
    }

    private static Timestamp ts(LocalDateTime time) {
        return Timestamp.valueOf(time);
    }

    private static String placeholderDoc(String label) {
        return "https://placehold.co/600x380/png?text=" + label;
    }

    private static Msg msg(boolean fromCustomer, int minutesAgo, String body) {
        return new Msg(fromCustomer, minutesAgo, body);
    }

    private static List<String> photosFor(PropertyType type) {
        return switch (type) {
            case HOUSE, TOWNHOUSE -> HOUSE_PHOTOS;
            case LAND -> LAND_PHOTOS;
            case COMMERCIAL, OFFICE -> OFFICE_PHOTOS;
            default -> APARTMENT_PHOTOS;
        };
    }

    // ------------------------------------------------------------------
    // Data
    // ------------------------------------------------------------------

    private record ListingSpec(String agent, String title, String description, PropertyType type,
                               ListingPurpose purpose, long price, Integer beds, Integer baths, String area,
                               double lat, double lng,
                               /* noise, flood, road, security, water, power (1-5); null = not assessed */
                               int[] environment, boolean verified) {
    }

    private record AmenitySpec(AmenityType type, String name, double km, int walkMinutes) {
    }

    private record SampleVideo(String url, int seconds) {
    }

    private record Msg(boolean fromCustomer, int minutesAgo, String body) {
    }

    private static final List<SampleVideo> VIDEOS = List.of(
            new SampleVideo("https://samplelib.com/lib/preview/mp4/sample-5s.mp4", 5),
            new SampleVideo("https://samplelib.com/lib/preview/mp4/sample-10s.mp4", 10),
            new SampleVideo("https://samplelib.com/lib/preview/mp4/sample-15s.mp4", 15),
            new SampleVideo("https://samplelib.com/lib/preview/mp4/sample-20s.mp4", 20),
            new SampleVideo("https://test-videos.co.uk/vids/bigbuckbunny/mp4/h264/720/Big_Buck_Bunny_720_10s_1MB.mp4", 10),
            new SampleVideo("https://test-videos.co.uk/vids/jellyfish/mp4/h264/720/Jellyfish_720_10s_1MB.mp4", 10),
            new SampleVideo("https://test-videos.co.uk/vids/sintel/mp4/h264/720/Sintel_720_10s_1MB.mp4", 10)
    );

    private static String unsplash(String id) {
        return "https://images.unsplash.com/photo-" + id + "?w=720&q=80";
    }

    private static final List<String> APARTMENT_PHOTOS = List.of(
            unsplash("1502672260266-1c1ef2d93688"), unsplash("1522708323590-d24dbb6b0267"),
            unsplash("1560448204-e02f11c3d0e2"), unsplash("1493809842364-78817add7ffb"),
            unsplash("1484154218962-a197022b5858"), unsplash("1545324418-cc1a3fa10c00"),
            unsplash("1505691938895-1758d7feb511"));
    private static final List<String> HOUSE_PHOTOS = List.of(
            unsplash("1600585154340-be6161a56a0c"), unsplash("1512917774080-9991f1c4c750"),
            unsplash("1600596542815-ffad4c1539a9"), unsplash("1600607687939-ce8a6c25118c"),
            unsplash("1580587771525-78b9dba3b914"), unsplash("1568605114967-8130f3a36994"),
            unsplash("1570129477492-45c003edd2be"), unsplash("1564013799919-ab600027ffc6"),
            unsplash("1613490493576-7fde63acd811"));
    private static final List<String> OFFICE_PHOTOS = List.of(
            unsplash("1486406146926-c627a92ad1ab"), unsplash("1497366216548-37526070297c"),
            unsplash("1554995207-c18c203602cb"));
    private static final List<String> LAND_PHOTOS = List.of(unsplash("1500382017468-9049fed747ef"));

    private static AmenitySpec a(AmenityType type, String name, double km, int walk) {
        return new AmenitySpec(type, name, km, walk);
    }

    private static final Map<String, List<AmenitySpec>> AMENITIES = Map.ofEntries(
            Map.entry("Kilimani", List.of(
                    a(AmenityType.MATATU_STAGE, "Argwings Kodhek Rd stage", 0.3, 4),
                    a(AmenityType.SUPERMARKET, "Naivas Supermarket, Kilimani", 0.5, 7),
                    a(AmenityType.SHOPPING_MALL, "Yaya Centre", 0.6, 8),
                    a(AmenityType.PRIMARY_SCHOOL, "Kilimani Primary School", 0.9, 12),
                    a(AmenityType.POLICE_STATION, "Kilimani Police Station", 1.2, 16),
                    a(AmenityType.HOSPITAL, "The Nairobi Hospital", 2.1, 28))),
            Map.entry("Kileleshwa", List.of(
                    a(AmenityType.MATATU_STAGE, "Laikipia Rd stage", 0.2, 3),
                    a(AmenityType.SUPERMARKET, "Kileleshwa Shopping Centre", 0.4, 6),
                    a(AmenityType.POLICE_STATION, "Kileleshwa Police Station", 0.8, 11),
                    a(AmenityType.GYM, "Kileleshwa Fitness Centre", 0.9, 12),
                    a(AmenityType.PARK, "Nairobi Arboretum", 1.8, 24))),
            Map.entry("Westlands", List.of(
                    a(AmenityType.BANK, "Equity Bank, Westlands", 0.3, 4),
                    a(AmenityType.MATATU_STAGE, "Westlands stage", 0.4, 6),
                    a(AmenityType.SHOPPING_MALL, "Sarit Centre", 0.7, 9),
                    a(AmenityType.RESTAURANT, "Restaurants on Woodvale Grove", 0.5, 7),
                    a(AmenityType.HOSPITAL, "Aga Khan University Hospital", 1.6, 21))),
            Map.entry("Parklands", List.of(
                    a(AmenityType.POLICE_STATION, "Parklands Police Station", 0.5, 7),
                    a(AmenityType.SHOPPING_MALL, "Diamond Plaza", 0.6, 8),
                    a(AmenityType.HOSPITAL, "Aga Khan University Hospital", 0.8, 11),
                    a(AmenityType.PARK, "City Park", 1.2, 16),
                    a(AmenityType.SECONDARY_SCHOOL, "Visa Oshwal Academy", 1.7, 22))),
            Map.entry("Roysambu", List.of(
                    a(AmenityType.MATATU_STAGE, "Roysambu stage (Thika Rd)", 0.2, 3),
                    a(AmenityType.SHOPPING_MALL, "Thika Road Mall (TRM)", 0.8, 11),
                    a(AmenityType.MARKET, "Zimmerman Market", 1.0, 13),
                    a(AmenityType.POLICE_STATION, "Kasarani Police Station", 2.5, 33))),
            Map.entry("Kasarani", List.of(
                    a(AmenityType.MATATU_STAGE, "Mwiki Rd stage", 0.3, 4),
                    a(AmenityType.SUPERMARKET, "Naivas Supermarket, Kasarani", 0.6, 8),
                    a(AmenityType.POLICE_STATION, "Kasarani Police Station", 0.9, 12),
                    a(AmenityType.RECREATION_CENTER, "Moi International Sports Centre", 1.1, 15),
                    a(AmenityType.SHOPPING_MALL, "Garden City Mall", 3.0, 40))),
            Map.entry("Ruaka", List.of(
                    a(AmenityType.MATATU_STAGE, "Ruaka stage (Limuru Rd)", 0.3, 4),
                    a(AmenityType.SUPERMARKET, "Quickmart Ruaka", 0.4, 6),
                    a(AmenityType.POLICE_STATION, "Ruaka Police Post", 0.7, 9),
                    a(AmenityType.PRIMARY_SCHOOL, "Ruaka Primary School", 0.8, 11),
                    a(AmenityType.SHOPPING_MALL, "Two Rivers Mall", 2.2, 29))),
            Map.entry("South B", List.of(
                    a(AmenityType.SUPERMARKET, "South B Shopping Centre", 0.3, 4),
                    a(AmenityType.POLICE_STATION, "South B Police Station", 0.6, 8),
                    a(AmenityType.TARMAC_ROAD_ACCESS, "Mombasa Road", 0.9, 12),
                    a(AmenityType.SHOPPING_MALL, "Capital Centre", 1.2, 16),
                    a(AmenityType.HOSPITAL, "Mater Hospital", 1.4, 19))),
            Map.entry("Nyali", List.of(
                    a(AmenityType.PARK, "Nyali Beach", 0.4, 6),
                    a(AmenityType.CLINIC, "Nyali Healthcare Clinic", 0.8, 11),
                    a(AmenityType.SHOPPING_MALL, "City Mall Nyali", 0.9, 12),
                    a(AmenityType.SUPERMARKET, "Naivas Supermarket, Nyali", 1.0, 13),
                    a(AmenityType.POLICE_STATION, "Nyali Police Station", 1.1, 15))),
            Map.entry("Mombasa CBD", List.of(
                    a(AmenityType.BANK, "KCB, Moi Avenue", 0.2, 3),
                    a(AmenityType.POLICE_STATION, "Central Police Station, Mombasa", 0.5, 7),
                    a(AmenityType.MARKET, "Marikiti Market", 0.6, 8),
                    a(AmenityType.TRAIN_STATION, "Mombasa Railway Station", 1.0, 13),
                    a(AmenityType.HOSPITAL, "Coast General Hospital", 1.3, 17))),
            Map.entry("Lavington", List.of(
                    a(AmenityType.GATED_ESTATE_SECURITY, "24/7 manned gate and CCTV", 0.0, 0),
                    a(AmenityType.SHOPPING_MALL, "Lavington Mall", 0.5, 7),
                    a(AmenityType.SUPERMARKET, "Valley Arcade", 0.9, 12),
                    a(AmenityType.SECONDARY_SCHOOL, "Strathmore School", 1.8, 24),
                    a(AmenityType.POLICE_STATION, "Kileleshwa Police Station", 2.0, 26))),
            Map.entry("Karen", List.of(
                    a(AmenityType.SHOPPING_MALL, "The Hub Karen", 1.4, 19),
                    a(AmenityType.SECONDARY_SCHOOL, "Hillcrest School", 1.6, 21),
                    a(AmenityType.POLICE_STATION, "Karen Police Station", 1.9, 25),
                    a(AmenityType.HOSPITAL, "The Karen Hospital", 2.0, 26),
                    a(AmenityType.PARK, "Ngong Road Forest", 2.5, 33))),
            Map.entry("Runda", List.of(
                    a(AmenityType.GATED_ESTATE_SECURITY, "Runda Estate security patrols", 0.0, 0),
                    a(AmenityType.SHOPPING_MALL, "Village Market", 1.8, 24),
                    a(AmenityType.SECONDARY_SCHOOL, "Rosslyn Academy", 2.0, 26),
                    a(AmenityType.SHOPPING_MALL, "Rosslyn Riviera Mall", 2.2, 29),
                    a(AmenityType.PARK, "Karura Forest", 2.8, 37))),
            Map.entry("Syokimau", List.of(
                    a(AmenityType.SUPERMARKET, "Quickmart Syokimau", 1.0, 13),
                    a(AmenityType.TARMAC_ROAD_ACCESS, "Mombasa Road", 1.2, 16),
                    a(AmenityType.TRAIN_STATION, "Syokimau Railway Station", 1.5, 20),
                    a(AmenityType.SHOPPING_MALL, "Gateway Mall", 2.0, 26))),
            Map.entry("Kitengela", List.of(
                    a(AmenityType.TARMAC_ROAD_ACCESS, "Namanga Road", 1.0, 13),
                    a(AmenityType.MARKET, "Kitengela town market", 3.5, 45),
                    a(AmenityType.POLICE_STATION, "Kitengela Police Station", 3.6, 47),
                    a(AmenityType.HOSPITAL, "Kitengela Sub-County Hospital", 3.8, 50))),
            Map.entry("Ruiru", List.of(
                    a(AmenityType.TARMAC_ROAD_ACCESS, "Eastern Bypass", 0.6, 8),
                    a(AmenityType.SHOPPING_MALL, "Spur Mall", 2.5, 33),
                    a(AmenityType.TRAIN_STATION, "Ruiru Railway Station", 3.0, 39))),
            Map.entry("Milimani, Kisumu", List.of(
                    a(AmenityType.HOSPITAL, "Aga Khan Hospital, Kisumu", 1.0, 13),
                    a(AmenityType.SHOPPING_MALL, "Mega City Mall", 1.6, 21),
                    a(AmenityType.POLICE_STATION, "Kisumu Central Police Station", 1.8, 24),
                    a(AmenityType.PARK, "Dunga Beach, Lake Victoria", 3.0, 39))),
            Map.entry("Thika Town", List.of(
                    a(AmenityType.MARKET, "Thika Main Market", 0.4, 6),
                    a(AmenityType.TARMAC_ROAD_ACCESS, "Thika Superhighway", 0.5, 7),
                    a(AmenityType.HOSPITAL, "Thika Level 5 Hospital", 1.2, 16)))
    );

    // Newest first: index 0 is published most recently.
    private static final List<ListingSpec> PUBLISHED = List.of(
            new ListingSpec("wanjiru", "Modern 2BR Apartment off Argwings Kodhek",
                    "Bright 2 bedroom, 2 bathroom apartment on the 5th floor with an open-plan kitchen, a balcony and "
                            + "a master en-suite. Lift, backup generator, borehole and one parking slot. Walking distance "
                            + "to Yaya Centre. Rent KES 85,000 plus KES 6,000 service charge.",
                    PropertyType.APARTMENT, ListingPurpose.FOR_RENT, 85_000, 2, 2, "Kilimani", -1.2921, 36.7856,
                    new int[]{3, 1, 5, 4, 4, 4}, true),
            new ListingSpec("david", "Affordable Bedsitter, Roysambu",
                    "Clean bedsitter with a separate kitchenette and tiled floors, 2 minutes from the Thika Road stage. "
                            + "Water included. Prepaid tokens. Ideal for students and young professionals.",
                    PropertyType.BEDSITTER, ListingPurpose.FOR_RENT, 12_000, 0, 1, "Roysambu", -1.2190, 36.8870,
                    new int[]{4, 2, 4, 3, 3, 4}, false),
            new ListingSpec("grace", "5BR Maisonette on Half an Acre, Karen",
                    "Elegant 5 bedroom maisonette, all en-suite, on a well-kept half acre with a mature garden. Family "
                            + "lounge, study, a DSQ for two and a solar water heater. Ready title. Quiet, leafy neighbourhood "
                            + "near The Hub.",
                    PropertyType.HOUSE, ListingPurpose.FOR_SALE, 85_000_000, 5, 5, "Karen", -1.3190, 36.7120,
                    new int[]{1, 1, 4, 5, 4, 4}, true),
            new ListingSpec("brian", "Executive 1BR in Westlands",
                    "Fully serviced 1 bedroom apartment with a gym, swimming pool and rooftop lounge. Fibre internet ready. "
                            + "5 minutes' walk to Sarit Centre and the Westlands office district.",
                    PropertyType.APARTMENT, ListingPurpose.FOR_RENT, 70_000, 1, 1, "Westlands", -1.2637, 36.8030,
                    new int[]{4, 1, 5, 4, 4, 5}, true),
            new ListingSpec("amina", "Beachside 3BR Apartment, Nyali",
                    "Spacious 3 bedroom apartment with ocean views, 300m from Nyali Beach. Swimming pool, 24h security, "
                            + "backup generator and covered parking. Available from mid-December.",
                    PropertyType.APARTMENT, ListingPurpose.FOR_RENT, 150_000, 3, 3, "Nyali", -4.0435, 39.7090,
                    new int[]{2, 2, 4, 4, 3, 4}, true),
            new ListingSpec("david", "3BR Bungalow, Syokimau",
                    "Newly built 3 bedroom bungalow (master en-suite) on a 50x100 plot in a gated community. Borehole, "
                            + "10,000L tank, cabro driveway. 5 minutes to Syokimau SGR station. Title deed ready.",
                    PropertyType.HOUSE, ListingPurpose.FOR_SALE, 9_500_000, 3, 2, "Syokimau", -1.3640, 36.9230,
                    new int[]{2, 2, 3, 4, 4, 3}, false),
            new ListingSpec("wanjiru", "Spacious 3BR with DSQ, Kileleshwa",
                    "3 bedroom apartment, all en-suite, with a DSQ, a large lounge with a balcony and a fitted kitchen. "
                            + "Kids' play area, lift and 2 parking slots. Quiet street near the Arboretum.",
                    PropertyType.APARTMENT, ListingPurpose.FOR_RENT, 120_000, 3, 3, "Kileleshwa", -1.2800, 36.7820,
                    new int[]{2, 1, 5, 4, 4, 4}, false),
            new ListingSpec("david", "1/8 Acre Plot with Ready Title, Kitengela",
                    "50x100 residential plot in a fast-growing area off Namanga Road. Electricity and water on site, "
                            + "ready title, clean search. Flexible payment plan over 12 months.",
                    PropertyType.LAND, ListingPurpose.FOR_SALE, 1_200_000, null, null, "Kitengela", -1.4740, 36.9600,
                    new int[]{1, 2, 3, 3, 2, 3}, false),
            new ListingSpec("brian", "Open-plan Office Space, Westlands (1,200 sq ft)",
                    "Grade A office space on the 8th floor with partitioning, a boardroom and a kitchenette. 3 parking "
                            + "slots, backup generator and fibre. Service charge KES 25,000.",
                    PropertyType.OFFICE, ListingPurpose.FOR_RENT, 180_000, null, 2, "Westlands", -1.2655, 36.8075,
                    new int[]{4, 1, 5, 5, 4, 5}, true),
            new ListingSpec("grace", "4BR Townhouse in Gated Community, Lavington",
                    "Contemporary 4 bedroom townhouse in a gated community of 12 units: shared pool, clubhouse and "
                            + "children's play area. DSQ, private garden and 2 covered parking slots.",
                    PropertyType.TOWNHOUSE, ListingPurpose.FOR_RENT, 250_000, 4, 4, "Lavington", -1.2780, 36.7690,
                    new int[]{1, 1, 5, 5, 4, 4}, true),
            new ListingSpec("david", "2BR Apartment near Thika Road, Kasarani",
                    "Well-finished 2 bedroom apartment, master en-suite, 3rd floor. Borehole and secure parking. "
                            + "Close to Mwiki Road and Moi International Sports Centre.",
                    PropertyType.APARTMENT, ListingPurpose.FOR_RENT, 28_000, 2, 1, "Kasarani", -1.2210, 36.8980,
                    new int[]{3, 2, 4, 3, 3, 4}, false),
            new ListingSpec("brian", "3BR Family Apartment, Parklands 4th Avenue",
                    "Large 3 bedroom family apartment with a separate dining area and a DSQ. Near Aga Khan Hospital, "
                            + "Visa Oshwal and City Park. Swimming pool and gym in the compound.",
                    PropertyType.APARTMENT, ListingPurpose.FOR_RENT, 95_000, 3, 2, "Parklands", -1.2580, 36.8150,
                    new int[]{3, 1, 4, 4, 4, 4}, false),
            new ListingSpec("amina", "4BR Townhouse for Sale, Nyali",
                    "Modern 4 bedroom townhouse in a secure gated complex: rooftop terrace, shared pool, borehole and "
                            + "solar water heating. 10 minutes to City Mall.",
                    PropertyType.TOWNHOUSE, ListingPurpose.FOR_SALE, 32_000_000, 4, 4, "Nyali", -4.0380, 39.7180,
                    new int[]{2, 2, 4, 4, 3, 4}, false),
            new ListingSpec("wanjiru", "Furnished Studio near Yaya Centre",
                    "Fully furnished studio with a queen bed, smart TV, Wi-Fi and weekly cleaning. Ideal for short "
                            + "stays and consultants. All bills included.",
                    PropertyType.STUDIO, ListingPurpose.FOR_RENT, 45_000, 0, 1, "Kilimani", -1.2935, 36.7880,
                    new int[]{3, 1, 5, 4, 4, 5}, false),
            new ListingSpec("grace", "Luxury 6BR Villa with Pool, Runda",
                    "Exceptional 6 bedroom villa on 1 acre with a heated pool, home cinema, wine cellar and a "
                            + "3-bedroom guest wing. Solar power with battery backup, borehole and staff quarters.",
                    PropertyType.HOUSE, ListingPurpose.FOR_SALE, 145_000_000, 6, 7, "Runda", -1.2180, 36.8100,
                    new int[]{1, 1, 4, 5, 5, 5}, true),
            new ListingSpec("david", "1BR Apartment, Ruaka Town",
                    "Affordable 1 bedroom apartment a short walk from Ruaka town and Quickmart. Water 24/7, lift "
                            + "and secure parking.",
                    PropertyType.APARTMENT, ListingPurpose.FOR_RENT, 25_000, 1, 1, "Ruaka", -1.2050, 36.7790,
                    new int[]{3, 2, 3, 3, 3, 3}, false),
            new ListingSpec("amina", "Ground-floor Shop, Moi Avenue Mombasa",
                    "40 sq m shop on Moi Avenue with heavy foot traffic, a roller shutter and a washroom. Suits retail, "
                            + "a forex bureau or a pharmacy.",
                    PropertyType.COMMERCIAL, ListingPurpose.FOR_RENT, 60_000, null, 1, "Mombasa CBD", -4.0610, 39.6720,
                    null, false),
            new ListingSpec("wanjiru", "3BR Apartment for Sale, Kileleshwa",
                    "Well-maintained 3 bedroom apartment with a DSQ, sold with a 99-year lease and a share of the "
                            + "management company. Currently tenanted at KES 110,000 per month.",
                    PropertyType.APARTMENT, ListingPurpose.FOR_SALE, 18_500_000, 3, 3, "Kileleshwa", -1.2815, 36.7850,
                    new int[]{2, 1, 5, 4, 4, 4}, false),
            new ListingSpec("david", "1/4 Acre Plot near the Eastern Bypass, Ruiru",
                    "Quarter-acre plot 600m off the Eastern Bypass. Suitable for apartments or a family home. Water "
                            + "and electricity nearby. Title deed available.",
                    PropertyType.LAND, ListingPurpose.FOR_SALE, 3_500_000, null, null, "Ruiru", -1.1480, 36.9600,
                    null, false),
            new ListingSpec("brian", "2BR Apartment, Milimani Kisumu",
                    "2 bedroom apartment in leafy Milimani with views of Lake Victoria. Secure compound, ample parking, "
                            + "close to Aga Khan Hospital and Mega City Mall.",
                    PropertyType.APARTMENT, ListingPurpose.FOR_RENT, 35_000, 2, 2, "Milimani, Kisumu", -0.1000, 34.7550,
                    new int[]{2, 2, 4, 4, 3, 3}, false),
            new ListingSpec("david", "2BR Apartment, South B Shopping Centre",
                    "Spacious 2 bedroom with a balcony, master en-suite, borehole water and a lift. Walk to South B "
                            + "Shopping Centre, with a quick hop to the CBD via Mombasa Road.",
                    PropertyType.APARTMENT, ListingPurpose.FOR_RENT, 38_000, 2, 2, "South B", -1.3080, 36.8370,
                    new int[]{4, 3, 4, 3, 3, 4}, false)
    );

    private static final String[][] COMMENTS = {
            {"Is this still available?", "Yes it is! Viewings are on weekdays 9am–5pm and Saturday mornings."},
            {"Is water available throughout the week?", "Borehole plus county supply, so water is steady all week."},
            {"Is the rent negotiable?", "There's a little room for a long lease. Send me a message and let's talk."},
            {"How much is the deposit?", "One month's rent as deposit, plus the first month's rent."},
            {"Are pets allowed?", "Small pets are fine with the landlord's approval."},
            {"This place looks lovely 😍"},
            {"Is there parking for two cars?", "Yes, two dedicated parking slots."},
            {"How far is it from the main road?", "About 300m off the tarmac, with a paved access road."},
            {"Does the price include service charge?", "Service charge is separate; details are in the description."},
            {"Can I do a video viewing? I'm currently abroad.", "Of course! Message me and we'll set up a WhatsApp video call."},
    };

    private static final String[][] LAND_COMMENTS = {
            {"Is the title deed ready?", "Yes, ready title. A clean official search is available on request."},
            {"Is there a payment plan?", "Yes, a 30% deposit and the balance over 12 months."},
            {"Is the land fenced?"},
    };
}
