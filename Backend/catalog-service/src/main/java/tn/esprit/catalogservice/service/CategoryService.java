package tn.esprit.catalogservice.service;

import org.springframework.stereotype.Service;
import tn.esprit.catalogservice.dto.CategoryRequest;
import tn.esprit.catalogservice.exception.ConflictException;
import tn.esprit.catalogservice.model.Category;
import tn.esprit.catalogservice.repository.CategoryRepository;

import java.util.List;

@Service
public class CategoryService {

    private final CategoryRepository repository;

    public CategoryService(CategoryRepository repository) {
        this.repository = repository;
    }

    public List<Category> findAll() {
        return repository.findAll();
    }

    public Category create(CategoryRequest req) {
        if (repository.existsByNameIgnoreCase(req.name())) {
            throw new ConflictException("Une catégorie avec ce nom existe déjà");
        }
        boolean hasParent = req.parentId() != null && !req.parentId().isBlank();
        if (hasParent && !repository.existsById(req.parentId())) {
            throw new IllegalArgumentException("Catégorie parente introuvable");
        }
        Category c = new Category();
        c.setName(req.name());
        c.setParentId(hasParent ? req.parentId() : null);
        return repository.save(c);
    }

    public boolean exists(String id) {
        return repository.existsById(id);
    }

    /** Nom de la catégorie, envoyé dans ProductCreated / ProductUpdated. */
    public String findName(String id) {
        return repository.findById(id).map(Category::getName).orElse(id);
    }
}