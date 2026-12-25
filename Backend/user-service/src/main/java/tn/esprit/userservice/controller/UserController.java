package tn.esprit.userservice.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tn.esprit.userservice.config.CurrentUserId;
import tn.esprit.userservice.dto.UserSuggestionResponse;
import tn.esprit.userservice.dto.UserSummaryResponse;
import tn.esprit.userservice.service.UserSuggestionService;
import tn.esprit.userservice.service.UserSummaryService;

import java.util.List;

/** Keycloak users: display names for screens that only hold ids, and follow suggestions. */
@Tag(name = "Users")
@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final UserSummaryService userSummaryService;
    private final UserSuggestionService userSuggestionService;

    @Operation(summary = "Resolve user ids to names (cached a few minutes)",
            parameters = {@Parameter(ref = "XUserId")})
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "One entry per distinct id; \"Utilisateur xxxxxxxx\" when the user is unknown or Keycloak is unavailable"),
            @ApiResponse(responseCode = "400", description = "Missing ids, more than 100 ids, or missing X-User-Id header")
    })
    @GetMapping("/summary")
    public List<UserSummaryResponse> summary(
            @RequestParam List<String> ids,
            @Parameter(hidden = true) @CurrentUserId String currentUserId) {
        return userSummaryService.summaries(ids);
    }

    @Operation(summary = "Suggest buyers and sellers the current user does not follow yet, most followed first",
            parameters = {@Parameter(ref = "XUserId")})
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "At most limit users (1 to 20); empty when Keycloak is unavailable"),
            @ApiResponse(responseCode = "400", description = "Invalid limit type or missing X-User-Id header")
    })
    @GetMapping("/suggestions")
    public List<UserSuggestionResponse> suggestions(
            @RequestParam(defaultValue = "5") int limit,
            @Parameter(hidden = true) @CurrentUserId String currentUserId) {
        return userSuggestionService.suggestions(currentUserId, limit);
    }
}
