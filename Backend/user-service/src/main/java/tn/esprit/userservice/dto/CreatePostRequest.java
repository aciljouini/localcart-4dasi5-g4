package tn.esprit.userservice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import tn.esprit.userservice.entity.Visibility;

public record CreatePostRequest(
        @NotBlank @Size(max = 5000) String content,
        String imageUrl,
        Visibility visibility) {
}
