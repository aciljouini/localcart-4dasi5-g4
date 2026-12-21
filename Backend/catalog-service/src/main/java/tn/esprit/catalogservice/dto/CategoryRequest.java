package tn.esprit.catalogservice.dto;

import jakarta.validation.constraints.NotBlank;

public record CategoryRequest(@NotBlank String name, String parentId) {}