package tn.esprit.catalogservice.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.stereotype.Service;
import tn.esprit.catalogservice.dto.ProductRequest;
import tn.esprit.catalogservice.dto.StockCheckResponse;
import tn.esprit.catalogservice.exception.ConflictException;
import tn.esprit.catalogservice.exception.ForbiddenException;
import tn.esprit.catalogservice.exception.NotFoundException;
import tn.esprit.catalogservice.messaging.CatalogEventPublisher;
import tn.esprit.catalogservice.model.Product;
import tn.esprit.catalogservice.repository.ProductRepository;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

@Service
public class ProductService {

    private final ProductRepository repository;
    private final MongoTemplate mongoTemplate;
    private final CategoryService categoryService;
    private final CatalogEventPublisher publisher;

    public ProductService(ProductRepository repository,
                          MongoTemplate mongoTemplate,
                          CategoryService categoryService,
                          CatalogEventPublisher publisher) {
        this.repository = repository;
        this.mongoTemplate = mongoTemplate;
        this.categoryService = categoryService;
        this.publisher = publisher;
    }

    public Page<Product> list(String categoryId, Double minPrice, Double maxPrice, Pageable pageable) {
        List<Criteria> filters = new ArrayList<>();
        filters.add(Criteria.where("active").is(true));
        if (categoryId != null && !categoryId.isBlank()) {
            filters.add(Criteria.where("categoryId").is(categoryId));
        }
        if (minPrice != null) filters.add(Criteria.where("price").gte(minPrice));
        if (maxPrice != null) filters.add(Criteria.where("price").lte(maxPrice));

        Query query = new Query(new Criteria().andOperator(filters.toArray(new Criteria[0])));
        long total = mongoTemplate.count(query, Product.class);
        List<Product> content = mongoTemplate.find(query.with(pageable), Product.class);
        return new PageImpl<>(content, pageable, total);
    }

    public Product getById(String id) {
        return repository.findById(id)
                .filter(Product::isActive)
                .orElseThrow(() -> new NotFoundException("Produit introuvable: " + id));
    }

    public Product create(String sellerId, ProductRequest req) {
        checkCategory(req.categoryId());
        Product p = new Product();
        p.setSellerId(sellerId);
        apply(p, req);
        p.setActive(true);
        Product saved = repository.save(p);
        publisher.publishProductCreated(saved, categoryService.findName(saved.getCategoryId()));   // ASYNC
        return saved;
    }

    public Product update(String id, ProductRequest req, String userId, String userRoles) {
        Product p = getById(id);
        checkOwner(p, userId, userRoles);
        checkCategory(req.categoryId());
        apply(p, req);
        Product saved = repository.save(p);
        publisher.publishProductUpdated(saved, categoryService.findName(saved.getCategoryId()));   // ASYNC
        return saved;
    }

    /** DELETE = désactivation (active = false) -> ProductUpdated avec active=false */
    public void deactivate(String id, String userId, String userRoles) {
        Product p = getById(id);
        checkOwner(p, userId, userRoles);
        p.setActive(false);
        Product saved = repository.save(p);
        publisher.publishProductUpdated(saved, categoryService.findName(saved.getCategoryId()));   // ASYNC
    }

    /** SYNCHRONE : appelé par MS3 Commandes via POST /products/{id}/stock/check */
    public StockCheckResponse checkPriceAndStock(String id, int quantity) {
        Product p = getById(id);
        if (p.getStock() < quantity) {
            throw new ConflictException("Stock insuffisant (disponible: " + p.getStock() + ")");
        }
        return new StockCheckResponse(p.getPrice(), true);
    }

    /** Seul le vendeur du produit (ou un ADMIN) peut le modifier ou le supprimer. */
    private void checkOwner(Product p, String userId, String userRoles) {
        boolean admin = userRoles != null && List.of(userRoles.split(",")).contains("ROLE_ADMIN");
        if (!admin && !userId.equals(p.getSellerId())) {
            throw new ForbiddenException("Ce produit appartient à un autre vendeur");
        }
    }

    private void checkCategory(String categoryId) {
        if (!categoryService.exists(categoryId)) {
            throw new IllegalArgumentException("Catégorie inconnue: " + categoryId);
        }
    }

    private void apply(Product p, ProductRequest req) {
        p.setName(req.name());
        p.setDescription(req.description());
        p.setPrice(req.price());
        p.setCategoryId(req.categoryId());
        p.setAttributes(req.attributes() != null ? req.attributes() : new HashMap<>());
        p.setImageUrls(req.imageUrls() != null ? req.imageUrls() : new ArrayList<>());
        p.setStock(req.stock());
    }
}