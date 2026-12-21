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
    public ReviewResponse create(@Valid @RequestBody CreateReviewRequest req) {
        return service.create(req);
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
    public ReviewResponse update(@PathVariable String id, @Valid @RequestBody UpdateReviewRequest req) {
        return service.update(id, req);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable String id) {
        service.delete(id);
    }

    @PostMapping("/{id}/reply")
    @ResponseStatus(HttpStatus.CREATED)
    public SellerReply reply(@PathVariable String id, @Valid @RequestBody ReplyRequest req) {
        return service.reply(id, req);
    }

    @PostMapping("/{id}/report")
    @ResponseStatus(HttpStatus.CREATED)
    public Report report(@PathVariable String id, @Valid @RequestBody ReportRequest req) {
        return service.report(id, req);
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
