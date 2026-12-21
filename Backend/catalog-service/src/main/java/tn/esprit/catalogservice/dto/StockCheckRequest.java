package tn.esprit.catalogservice.dto;

import jakarta.validation.constraints.Positive;

public record StockCheckRequest(@Positive int quantity) {}