package tn.esprit.reviewservice.controller;

import org.springframework.web.bind.annotation.*;
import tn.esprit.reviewservice.dto.RatingSummary;
import tn.esprit.reviewservice.dto.ReviewResponse;
import tn.esprit.reviewservice.service.ReviewService;

import java.util.List;

@RestController
@RequestMapping("/products")
public class ProductReviewController {

    private final ReviewService service;

    public ProductReviewController(ReviewService service) {
        this.service = service;
    }

    @GetMapping("/{id}/reviews")
    public List<ReviewResponse> reviews(@PathVariable String id) {
        return service.productReviews(id);
    }

    @GetMapping("/{id}/rating")
    public RatingSummary rating(@PathVariable String id) {
        return service.productRating(id);
    }
}
