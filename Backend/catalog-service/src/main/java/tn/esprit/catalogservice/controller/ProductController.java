package tn.esprit.catalogservice.controller;

import jakarta.validation.Valid;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.web.PagedModel;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tn.esprit.catalogservice.dto.ProductRequest;
import tn.esprit.catalogservice.dto.StockCheckRequest;
import tn.esprit.catalogservice.dto.StockCheckResponse;
import tn.esprit.catalogservice.model.Product;
import tn.esprit.catalogservice.service.ProductService;

@RestController
@RequestMapping("/products")
public class ProductController {

    private final ProductService service;

    public ProductController(ProductService service) {
        this.service = service;
    }

    @GetMapping
    public PagedModel<Product> list(@RequestParam(required = false) String categoryId,
                                    @RequestParam(required = false) Double minPrice,
                                    @RequestParam(required = false) Double maxPrice,
                                    @RequestParam(defaultValue = "0") int page,
                                    @RequestParam(defaultValue = "10") int size) {
        return new PagedModel<>(service.list(categoryId, minPrice, maxPrice, PageRequest.of(page, size)));
    }

    @GetMapping("/{id}")
    public Product get(@PathVariable String id) {
        return service.getById(id);
    }

    @PostMapping
    public ResponseEntity<Product> create(@RequestHeader("X-User-Id") String userId,
                                          @Valid @RequestBody ProductRequest req) {
        return ResponseEntity.status(HttpStatus.CREATED).body(service.create(userId, req));
    }

    @PutMapping("/{id}")
    public Product update(@RequestHeader("X-User-Id") String userId,
                          @RequestHeader(value = "X-User-Roles", required = false) String userRoles,
                          @PathVariable String id, @Valid @RequestBody ProductRequest req) {
        return service.update(id, req, userId, userRoles);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@RequestHeader("X-User-Id") String userId,
                       @RequestHeader(value = "X-User-Roles", required = false) String userRoles,
                       @PathVariable String id) {
        service.deactivate(id, userId, userRoles);
    }

    /** SYNCHRONE : appelé par MS3 Commandes pour vérifier le prix et le stock */
    @PostMapping("/{id}/stock/check")
    public StockCheckResponse checkStock(@PathVariable String id,
                                         @Valid @RequestBody StockCheckRequest req) {
        return service.checkPriceAndStock(id, req.quantity());
    }
}