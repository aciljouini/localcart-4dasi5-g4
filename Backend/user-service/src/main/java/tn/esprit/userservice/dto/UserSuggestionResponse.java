package tn.esprit.userservice.dto;

import java.util.List;

/** A user the requester may want to follow; roles only holds BUYER and/or SELLER. */
public record UserSuggestionResponse(
        String id,
        String username,
        String firstName,
        String lastName,
        List<String> roles,
        long followersCount) {
}
