package tn.esprit.reviewservice.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import tn.esprit.reviewservice.client.OrderClient;
import tn.esprit.reviewservice.entity.Report;
import tn.esprit.reviewservice.entity.Review;
import tn.esprit.reviewservice.entity.ReviewStatus;
import tn.esprit.reviewservice.exception.GlobalExceptionHandler;
import tn.esprit.reviewservice.producer.ReviewProducer;
import tn.esprit.reviewservice.repository.ReportRepository;
import tn.esprit.reviewservice.repository.ReviewRepository;
import tn.esprit.reviewservice.repository.SellerReplyRepository;
import tn.esprit.reviewservice.service.ReviewService;

import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** POST /reviews/{id}/report : qui a le droit de signaler un avis (sans MongoDB ni RabbitMQ). */
class ReviewReportTests {

    private final ReviewRepository reviews = mock(ReviewRepository.class);
    private final ReportRepository reports = mock(ReportRepository.class);
    private MockMvc mvc;

    @BeforeEach
    void setUp() {
        Review review = new Review();
        review.setId("r1");
        review.setCustomerId("buyer-1");
        review.setSellerId("seller-1");
        review.setStatus(ReviewStatus.PUBLISHED);
        when(reviews.findById("r1")).thenReturn(Optional.of(review));
        when(reports.save(any(Report.class))).thenAnswer(call -> call.getArgument(0));

        ReviewService service = new ReviewService(reviews, mock(SellerReplyRepository.class), reports,
                mock(OrderClient.class), mock(ReviewProducer.class));
        mvc = MockMvcBuilders.standaloneSetup(new ReviewController(service))
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void sellerCannotReportReviewOfAnotherSeller() throws Exception {
        report("seller-2", "ROLE_SELLER")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("A seller can only report reviews about their own products"));
        verify(reports, never()).save(any());
    }

    @Test
    void sellerWithAnotherNonAdminRoleIsStillRestricted() throws Exception {
        report("seller-2", "ROLE_BUYER,ROLE_SELLER").andExpect(status().isForbidden());
        verify(reports, never()).save(any());
    }

    @Test
    void nobodyCanReportTheirOwnReview() throws Exception {
        for (String roles : new String[]{"ROLE_BUYER", "ROLE_SELLER", "ROLE_ADMIN", null}) {
            report("buyer-1", roles)
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.error").value("You cannot report your own review"));
        }
        verify(reports, never()).save(any());
    }

    @Test
    void sellerCanReportReviewOfOwnProduct() throws Exception {
        report("seller-1", "ROLE_SELLER").andExpect(status().isCreated());
    }

    @Test
    void buyerCanReportReviewOfSomeoneElse() throws Exception {
        report("buyer-2", "ROLE_BUYER").andExpect(status().isCreated());
    }

    @Test
    void adminIsNotRestrictedEvenIfAlsoSeller() throws Exception {
        report("admin-1", "ROLE_SELLER,ROLE_ADMIN").andExpect(status().isCreated());
    }

    private ResultActions report(String userId, String roles) throws Exception {
        MockHttpServletRequestBuilder request = post("/reviews/r1/report")
                .header("X-User-Id", userId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"reason\":\"Propos injurieux\"}");
        if (roles != null) {
            request.header("X-User-Roles", roles);
        }
        return mvc.perform(request);
    }
}
