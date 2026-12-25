package tn.esprit.reviewservice.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import tn.esprit.reviewservice.dto.*;
import tn.esprit.reviewservice.entity.Report;
import tn.esprit.reviewservice.entity.ReviewStatus;
import tn.esprit.reviewservice.entity.SellerReply;
import tn.esprit.reviewservice.service.ReviewService;

import java.util.List;

@RestController
@RequestMapping("/reviews")
public class ReviewController {

    private final ReviewService service;

    public ReviewController(ReviewService service) {
        this.service = service;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ReviewResponse create(@RequestHeader("X-User-Id") String userId,
                                 @Valid @RequestBody CreateReviewRequest req) {
        return service.create(userId, req);
    }

    @GetMapping
    public List<ReviewResponse> list(@RequestParam(required = false) ReviewStatus status) {
        return service.list(status);
    }

    @GetMapping("/{id}")
    public ReviewResponse get(@PathVariable String id) {
        return service.get(id);
    }

    @PutMapping("/{id}")
    public ReviewResponse update(@RequestHeader("X-User-Id") String userId,
                                 @PathVariable String id, @Valid @RequestBody UpdateReviewRequest req) {
        return service.update(id, userId, req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@RequestHeader("X-User-Id") String userId,
                       @RequestHeader(value = "X-User-Roles", required = false) String userRoles,
                       @PathVariable String id) {
        service.delete(id, userId, userRoles);
    }

    @PostMapping("/{id}/reply")
    @ResponseStatus(HttpStatus.CREATED)
    public SellerReply reply(@RequestHeader("X-User-Id") String userId,
                             @PathVariable String id, @Valid @RequestBody ReplyRequest req) {
        return service.reply(id, userId, req);
    }

    @PostMapping("/{id}/report")
    @ResponseStatus(HttpStatus.CREATED)
    public Report report(@RequestHeader("X-User-Id") String userId,
                         @RequestHeader(value = "X-User-Roles", required = false) String userRoles,
                         @PathVariable String id, @Valid @RequestBody ReportRequest req) {
        return service.report(id, userId, userRoles, req);
    }

    @GetMapping("/{id}/reports")
    public List<Report> reports(@PathVariable String id) {
        return service.reports(id);
    }

    @PutMapping("/{id}/moderate")
    public ReviewResponse moderate(@PathVariable String id, @Valid @RequestBody ModerateRequest req) {
        return service.moderate(id, req);
    }
}
