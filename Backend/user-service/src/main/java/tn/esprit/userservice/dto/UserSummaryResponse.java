package tn.esprit.userservice.dto;

/** Display names of a user; firstName and lastName are null when unknown. */
public record UserSummaryResponse(
        String id,
        String username,
        String firstName,
        String lastName) {
}
