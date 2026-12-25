package tn.esprit.reviewservice.service;

import org.springframework.stereotype.Service;
import tn.esprit.reviewservice.client.OrderClient;
import tn.esprit.reviewservice.dto.*;
import tn.esprit.reviewservice.entity.Report;
import tn.esprit.reviewservice.entity.Review;
import tn.esprit.reviewservice.entity.ReviewStatus;
import tn.esprit.reviewservice.entity.SellerReply;
import tn.esprit.reviewservice.exception.BadRequestException;
import tn.esprit.reviewservice.exception.ConflictException;
import tn.esprit.reviewservice.exception.ForbiddenException;
import tn.esprit.reviewservice.exception.NotFoundException;
import tn.esprit.reviewservice.producer.ReviewProducer;
import tn.esprit.reviewservice.repository.ReportRepository;
import tn.esprit.reviewservice.repository.ReviewRepository;
import tn.esprit.reviewservice.repository.SellerReplyRepository;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class ReviewService {

    /** Statuts visibles par le public (un avis signalé reste visible jusqu'à la modération). */
    private static final List<ReviewStatus> VISIBLE = List.of(ReviewStatus.PUBLISHED, ReviewStatus.REPORTED);

    private final ReviewRepository reviewRepository;
    private final SellerReplyRepository replyRepository;
    private final ReportRepository reportRepository;
    private final OrderClient orderClient;
    private final ReviewProducer reviewProducer;

    public ReviewService(ReviewRepository reviewRepository,
                         SellerReplyRepository replyRepository,
                         ReportRepository reportRepository,
                         OrderClient orderClient,
                         ReviewProducer reviewProducer) {
        this.reviewRepository = reviewRepository;
        this.replyRepository = replyRepository;
        this.reportRepository = reportRepository;
        this.orderClient = orderClient;
        this.reviewProducer = reviewProducer;
    }

    // ---------- Review : CRUD ----------

    public ReviewResponse create(String customerId, CreateReviewRequest req) {
        // Un avis par achat (orderId + productId)
        if (reviewRepository.existsByOrderIdAndProductId(req.orderId(), req.productId())) {
            throw new ConflictException("A review already exists for order " + req.orderId()
                    + " and product " + req.productId());
        }
        // SYNCHRONE : MS3 confirme que le client a acheté le produit (403 sinon, 503 si MS3 en panne)
        PurchaseVerificationResponse verification = orderClient.verifyPurchase(customerId, req.productId());
        if (verification == null || !Boolean.TRUE.equals(verification.hasPurchased())) {
            throw new ForbiddenException("Customer " + customerId
                    + " has not purchased product " + req.productId());
        }
        Review r = new Review();
        r.setProductId(req.productId());
        r.setCustomerId(customerId);
        r.setSellerId(req.sellerId());
        r.setOrderId(req.orderId());
        r.setRating(req.rating());
        r.setComment(req.comment());
        r.setStatus(ReviewStatus.PUBLISHED);
        r.setCreatedAt(Instant.now());
        // Sauvegarde dans MongoDB
        Review saved = reviewRepository.save(r);

        // ASYNCHRONE : publication de ReviewPosted dans RabbitMQ (MS2 met à jour la note moyenne)
        String message = "ReviewPosted;reviewId=" + saved.getId()
                + ";productId=" + saved.getProductId()
                + ";rating=" + saved.getRating();
        try {
            reviewProducer.envoyerReviewPosted(message);
        } catch (Exception e) {
            // RabbitMQ arrêté : l'avis reste enregistré, on signale seulement l'échec
            System.out.println("RabbitMQ indisponible, ReviewPosted non envoyé : " + e.getMessage());
        }

        return toResponse(saved);
    }

    public ReviewResponse get(String id) {
        return toResponse(find(id));
    }

    /** Liste d'administration, filtrable par statut (ex. REPORTED = file de modération). */
    public List<ReviewResponse> list(ReviewStatus status) {
        List<Review> reviews = status == null
                ? reviewRepository.findAllByOrderByCreatedAtDesc()
                : reviewRepository.findByStatusOrderByCreatedAtDesc(status);
        return reviews.stream().map(this::toResponse).toList();
    }

    public ReviewResponse update(String id, String customerId, UpdateReviewRequest req) {
        Review r = find(id);
        if (!r.getCustomerId().equals(customerId)) {
            throw new ForbiddenException("Only the author can edit this review");
        }
        if (r.getStatus() == ReviewStatus.HIDDEN) {
            throw new ConflictException("A hidden review cannot be edited");
        }
        r.setRating(req.rating());
        r.setComment(req.comment());
        return toResponse(reviewRepository.save(r));
    }

    /** Réservé à l'auteur de l'avis ou à un ADMIN. */
    public void delete(String id, String userId, String userRoles) {
        Review r = find(id);
        if (!hasRole(userRoles, "ROLE_ADMIN") && !r.getCustomerId().equals(userId)) {
            throw new ForbiddenException("Only the author can delete this review");
        }
        replyRepository.deleteByReviewId(r.getId());
        reportRepository.deleteByReviewId(r.getId());
        reviewRepository.delete(r);
    }

    // ---------- Produit ----------

    public List<ReviewResponse> productReviews(String productId) {
        return reviewRepository.findByProductIdAndStatusInOrderByCreatedAtDesc(productId, VISIBLE)
                .stream().map(this::toResponse).toList();
    }

    public RatingSummary productRating(String productId) {
        List<Review> reviews = reviewRepository.findByProductIdAndStatusInOrderByCreatedAtDesc(productId, VISIBLE);
        Map<Integer, Long> distribution = new LinkedHashMap<>();
        for (int star = 5; star >= 1; star--) {
            distribution.put(star, 0L);
        }
        reviews.forEach(r -> distribution.merge(r.getRating(), 1L, Long::sum));
        double avg = reviews.stream().mapToInt(Review::getRating).average().orElse(0);
        avg = Math.round(avg * 100.0) / 100.0;
        return new RatingSummary(productId, avg, reviews.size(), distribution);
    }

    // ---------- Réponse vendeur ----------

    public SellerReply reply(String reviewId, String sellerId, ReplyRequest req) {
        Review r = find(reviewId);
        if (!r.getSellerId().equals(sellerId)) {
            throw new ForbiddenException("Only the seller of this product can reply");
        }
        if (replyRepository.existsByReviewId(reviewId)) {
            throw new ConflictException("The seller has already replied to this review");
        }
        SellerReply reply = new SellerReply();
        reply.setReviewId(reviewId);
        reply.setSellerId(sellerId);
        reply.setText(req.text());
        reply.setCreatedAt(Instant.now());
        return replyRepository.save(reply);
    }

    // ---------- Signalement ----------

    /** Personne ne signale son propre avis ; un SELLER (non ADMIN) ne signale que les avis sur ses produits. */
    public Report report(String reviewId, String reporterId, String userRoles, ReportRequest req) {
        Review r = find(reviewId);
        if (r.getCustomerId().equals(reporterId)) {
            throw new ForbiddenException("You cannot report your own review");
        }
        if (hasRole(userRoles, "ROLE_SELLER") && !hasRole(userRoles, "ROLE_ADMIN")
                && !reporterId.equals(r.getSellerId())) {
            throw new ForbiddenException("A seller can only report reviews about their own products");
        }
        if (reportRepository.existsByReviewIdAndReporterId(reviewId, reporterId)) {
            throw new ConflictException("You have already reported this review");
        }
        Report report = new Report();
        report.setReviewId(reviewId);
        report.setReporterId(reporterId);
        report.setReason(req.reason());
        report.setCreatedAt(Instant.now());
        Report saved = reportRepository.save(report);

        // Un avis publié passe en REPORTED (file de modération) ; un avis masqué le reste.
        if (r.getStatus() == ReviewStatus.PUBLISHED) {
            r.setStatus(ReviewStatus.REPORTED);
            reviewRepository.save(r);
        }
        return saved;
    }

    public List<Report> reports(String reviewId) {
        find(reviewId);
        return reportRepository.findByReviewIdOrderByCreatedAtDesc(reviewId);
    }

    // ---------- Modération ----------

    public ReviewResponse moderate(String reviewId, ModerateRequest req) {
        if (req.status() == ReviewStatus.REPORTED) {
            throw new BadRequestException("Moderation decision must be PUBLISHED or HIDDEN");
        }
        Review r = find(reviewId);
        r.setStatus(req.status());
        return toResponse(reviewRepository.save(r));
    }

    // ---------- utilitaires ----------

    /** userRoles : header X-User-Roles de la Gateway, rôles séparés par des virgules (null si absent). */
    private static boolean hasRole(String userRoles, String role) {
        return userRoles != null && List.of(userRoles.split(",")).contains(role);
    }

    private Review find(String id) {
        return reviewRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Review " + id + " not found"));
    }

    private ReviewResponse toResponse(Review r) {
        SellerReply reply = replyRepository.findByReviewId(r.getId()).orElse(null);
        return ReviewResponse.of(r, reply, reportRepository.countByReviewId(r.getId()));
    }
}
