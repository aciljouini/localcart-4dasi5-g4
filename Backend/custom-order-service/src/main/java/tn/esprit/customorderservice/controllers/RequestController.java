package tn.esprit.customorderservice.controllers;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tn.esprit.customorderservice.dto.CreateRequestDTO;
import tn.esprit.customorderservice.dto.RequestDTO;
import tn.esprit.customorderservice.dto.UpdateRequestDTO;
import tn.esprit.customorderservice.enums.RequestStatus;
import tn.esprit.customorderservice.services.RequestService;

import java.util.List;

@RestController
@RequestMapping("/api/requests")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Request Management", description = "APIs pour gérer les demandes personnalisées")
public class RequestController {

    private final RequestService requestService;

    @PostMapping
    @Operation(summary = "Créer une demande personnalisée",
            description = "Permet à un client de créer une nouvelle demande personnalisée")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "Demande créée avec succès",
                    content = @Content(schema = @Schema(implementation = RequestDTO.class))),
            @ApiResponse(responseCode = "400", description = "Données invalides")
    })
    public ResponseEntity<RequestDTO> createRequest(
            @Valid @RequestBody CreateRequestDTO createRequestDTO,
            @RequestHeader("X-User-Id") String userId) {

        log.info("REST request to create custom request by customer: {}", userId);

        RequestDTO createdRequest = requestService.createRequest(createRequestDTO, userId);

        return ResponseEntity.status(HttpStatus.CREATED).body(createdRequest);
    }

    @GetMapping
    @Operation(summary = "Récupérer toutes les demandes",
            description = "Récupère les demandes avec pagination et filtrage optionnel par statut : toutes pour un SELLER ou un ADMIN, les siennes pour un client")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Liste des demandes récupérée avec succès")
    })
    public ResponseEntity<Page<RequestDTO>> getAllRequests(
            @Parameter(description = "Filtrer par statut")
            @RequestParam(required = false) RequestStatus status,
            @RequestHeader("X-User-Id") String userId,
            @RequestHeader(value = "X-User-Roles", required = false) String userRoles,
            @PageableDefault(size = 20, sort = "createdAt") Pageable pageable) {

        log.info("REST request to get all requests with status: {}", status);

        Page<RequestDTO> requests = requestService.getAllRequests(status, pageable, userId, userRoles);

        return ResponseEntity.ok(requests);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Récupérer une demande par ID",
            description = "Récupère les détails d'une demande spécifique avec ses pièces jointes et devis")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Demande trouvée",
                    content = @Content(schema = @Schema(implementation = RequestDTO.class))),
            @ApiResponse(responseCode = "403", description = "Demande d'un autre client"),
            @ApiResponse(responseCode = "404", description = "Demande non trouvée")
    })
    public ResponseEntity<RequestDTO> getRequestById(
            @Parameter(description = "ID de la demande") @PathVariable Long id,
            @RequestHeader("X-User-Id") String userId,
            @RequestHeader(value = "X-User-Roles", required = false) String userRoles) {

        log.info("REST request to get request: {}", id);

        RequestDTO request = requestService.getRequestById(id, userId, userRoles);

        return ResponseEntity.ok(request);
    }

    @PutMapping("/{id}")
    @Operation(summary = "Mettre à jour une demande",
            description = "Permet au propriétaire de modifier sa demande (seulement si elle est OPEN ou QUOTED)")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Demande mise à jour avec succès",
                    content = @Content(schema = @Schema(implementation = RequestDTO.class))),
            @ApiResponse(responseCode = "400", description = "Modification non autorisée (statut invalide)"),
            @ApiResponse(responseCode = "403", description = "Vous n'êtes pas le propriétaire"),
            @ApiResponse(responseCode = "404", description = "Demande non trouvée")
    })
    public ResponseEntity<RequestDTO> updateRequest(
            @Parameter(description = "ID de la demande") @PathVariable Long id,
            @Valid @RequestBody UpdateRequestDTO updateRequestDTO,
            @RequestHeader("X-User-Id") String userId) {

        log.info("REST request to update request {} by customer: {}", id, userId);

        RequestDTO updatedRequest = requestService.updateRequest(id, updateRequestDTO, userId);

        return ResponseEntity.ok(updatedRequest);
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Supprimer une demande",
            description = "Permet au propriétaire de supprimer sa demande (seulement si elle n'est pas acceptée/complétée)")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "204", description = "Demande supprimée avec succès"),
            @ApiResponse(responseCode = "400", description = "Suppression non autorisée (statut invalide)"),
            @ApiResponse(responseCode = "403", description = "Vous n'êtes pas le propriétaire"),
            @ApiResponse(responseCode = "404", description = "Demande non trouvée")
    })
    public ResponseEntity<Void> deleteRequest(
            @Parameter(description = "ID de la demande") @PathVariable Long id,
            @RequestHeader("X-User-Id") String userId) {

        log.info("REST request to delete request {} by customer: {}", id, userId);

        requestService.deleteRequest(id, userId);

        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{id}/accept/{quoteId}")
    @Operation(summary = "Accepter un devis",
            description = "Permet au client d'accepter un devis")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Devis accepté avec succès",
                    content = @Content(schema = @Schema(implementation = RequestDTO.class))),
            @ApiResponse(responseCode = "400", description = "Acceptation non autorisée (statut invalide ou devis invalide)"),
            @ApiResponse(responseCode = "403", description = "Vous n'êtes pas le propriétaire"),
            @ApiResponse(responseCode = "404", description = "Demande ou devis non trouvé")
    })
    public ResponseEntity<RequestDTO> acceptQuote(
            @Parameter(description = "ID de la demande") @PathVariable Long id,
            @Parameter(description = "ID du devis à accepter") @PathVariable Long quoteId,
            @RequestHeader("X-User-Id") String userId) {

        log.info("REST request to accept quote {} for request {} by customer: {}", quoteId, id, userId);

        RequestDTO acceptedRequest = requestService.acceptQuote(id, quoteId, userId);

        return ResponseEntity.ok(acceptedRequest);
    }

    @GetMapping("/customer/{customerId}")
    @Operation(summary = "Récupérer mes demandes",
            description = "Récupère toutes les demandes du client connecté (l'ID du chemin est ignoré)")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Liste des demandes du client récupérée avec succès")
    })
    public ResponseEntity<List<RequestDTO>> getRequestsByCustomer(
            @RequestHeader("X-User-Id") String userId) {

        log.info("REST request to get requests for customer: {}", userId);

        List<RequestDTO> requests = requestService.getRequestsByCustomer(userId);

        return ResponseEntity.ok(requests);
    }
}
