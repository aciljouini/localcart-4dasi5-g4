package tn.esprit.userservice.dto;

import jakarta.validation.constraints.Size;
import tn.esprit.userservice.entity.Visibility;

public record SharePostRequest(
        @Size(max = 5000) String comment,
        Visibility visibility) {
}
