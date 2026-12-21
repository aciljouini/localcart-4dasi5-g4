package tn.esprit.userservice.dto;

import java.util.List;

public record FeedResponse(
        List<PostResponse> items,
        Long nextCursor) {
}
