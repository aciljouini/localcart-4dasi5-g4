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
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tn.esprit.customorderservice.dto.CreateMessageDTO;
import tn.esprit.customorderservice.dto.CreateQuoteDTO;
import tn.esprit.customorderservice.dto.QuoteDTO;
import tn.esprit.customorderservice.dto.QuoteMessageDTO;
import tn.esprit.customorderservice.enums.MessageSenderType;
import tn.esprit.customorderservice.services.QuoteService;

import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
@Slf4j
@Tag(name = "Quote Management", description = "APIs pour gérer les devis et la négociation")
public class QuoteController {

    private final QuoteService quoteService;

    @PostMapping("/requests/{requestId}/quotes")
    @Operation(summary = "Créer un devis",
            description = "Permet à un artisan de soumettre un devis pour une demande")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "Devis créé avec succès",
                    content = @Content(schema = @Schema(implementation = QuoteDTO.class))),
            @ApiResponse(responseCode = "400", description = "Données invalides ou devis déjà soumis"),
            @ApiResponse(responseCode = "404", description = "Demande non trouvée")
    })
    public ResponseEntity<QuoteDTO> createQuote(
            @Parameter(description = "ID de la demande") @PathVariable Long requestId,
            @Valid @RequestBody CreateQuoteDTO createQuoteDTO,
            @RequestHeader("X-User-Id") String userId) {

        log.info("REST request to create quote for request {} by artisan: {}", requestId, userId);

        QuoteDTO createdQuote = quoteService.createQuote(requestId, createQuoteDTO, userId);

        return ResponseEntity.status(HttpStatus.CREATED).body(createdQuote);
    }

    @GetMapping("/requests/{requestId}/quotes")
    @Operation(summary = "Récupérer les devis d'une demande",
            description = "Récupère les devis d'une demande : tous pour son client ou un ADMIN, le sien pour un artisan")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Liste des devis récupérée avec succès"),
            @ApiResponse(responseCode = "404", description = "Demande non trouvée")
    })
    public ResponseEntity<List<QuoteDTO>> getQuotesForRequest(
            @Parameter(description = "ID de la demande") @PathVariable Long requestId,
            @RequestHeader("X-User-Id") String userId,
            @RequestHeader(value = "X-User-Roles", required = false) String userRoles) {

        log.info("REST request to get quotes for request: {}", requestId);

        List<QuoteDTO> quotes = quoteService.getQuotesForRequest(requestId, userId, userRoles);

        return ResponseEntity.ok(quotes);
    }

    @GetMapping("/quotes/{id}")
    @Operation(summary = "Récupérer un devis par ID",
            description = "Récupère les détails d'un devis avec son historique de messages")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Devis trouvé",
                    content = @Content(schema = @Schema(implementation = QuoteDTO.class))),
            @ApiResponse(responseCode = "403", description = "Non autorisé à consulter ce devis"),
            @ApiResponse(responseCode = "404", description = "Devis non trouvé")
    })
    public ResponseEntity<QuoteDTO> getQuoteById(
            @Parameter(description = "ID du devis") @PathVariable Long id,
            @RequestHeader("X-User-Id") String userId,
            @RequestHeader(value = "X-User-Roles", required = false) String userRoles) {

        log.info("REST request to get quote: {}", id);

        QuoteDTO quote = quoteService.getQuoteById(id, userId, userRoles);

        return ResponseEntity.ok(quote);
    }

    @PostMapping("/quotes/{id}/messages")
    @Operation(summary = "Ajouter un message de négociation",
            description = "Permet au client ou à l'artisan d'ajouter un message sur un devis")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "Message ajouté avec succès",
                    content = @Content(schema = @Schema(implementation = QuoteMessageDTO.class))),
            @ApiResponse(responseCode = "400", description = "Message invalide ou devis dans un état invalide"),
            @ApiResponse(responseCode = "403", description = "Non autorisé à envoyer un message sur ce devis"),
            @ApiResponse(responseCode = "404", description = "Devis non trouvé")
    })
    public ResponseEntity<QuoteMessageDTO> addMessage(
            @Parameter(description = "ID du devis") @PathVariable Long id,
            @Valid @RequestBody CreateMessageDTO createMessageDTO,
            @RequestHeader("X-User-Id") String userId,
            @Parameter(description = "Type d'expéditeur (CUSTOMER ou SELLER)")
            @RequestParam MessageSenderType senderType) {

        log.info("REST request to add message to quote {} by {} (type: {})", id, userId, senderType);

        QuoteMessageDTO message = quoteService.addMessage(id, createMessageDTO, userId, senderType);

        return ResponseEntity.status(HttpStatus.CREATED).body(message);
    }

    @GetMapping("/quotes/{id}/messages")
    @Operation(summary = "Récupérer les messages d'un devis",
            description = "Récupère l'historique complet des messages de négociation d'un devis")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Historique des messages récupéré avec succès"),
            @ApiResponse(responseCode = "403", description = "Non autorisé à consulter ce devis"),
            @ApiResponse(responseCode = "404", description = "Devis non trouvé")
    })
    public ResponseEntity<List<QuoteMessageDTO>> getMessages(
            @Parameter(description = "ID du devis") @PathVariable Long id,
            @RequestHeader("X-User-Id") String userId,
            @RequestHeader(value = "X-User-Roles", required = false) String userRoles) {

        log.info("REST request to get messages for quote: {}", id);

        List<QuoteMessageDTO> messages = quoteService.getMessages(id, userId, userRoles);

        return ResponseEntity.ok(messages);
    }

    @GetMapping("/artisan/{artisanId}/quotes")
    @Operation(summary = "Récupérer mes devis",
            description = "Récupère tous les devis soumis par l'artisan connecté (l'ID du chemin est ignoré)")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Liste des devis de l'artisan récupérée avec succès")
    })
    public ResponseEntity<List<QuoteDTO>> getQuotesByArtisan(
            @RequestHeader("X-User-Id") String userId) {

        log.info("REST request to get quotes for artisan: {}", userId);

        List<QuoteDTO> quotes = quoteService.getQuotesByArtisan(userId);

        return ResponseEntity.ok(quotes);
    }

    @GetMapping("/artisan/{artisanId}/quotes/pending")
    @Operation(summary = "Récupérer mes devis en attente",
            description = "Récupère tous les devis en statut PENDING de l'artisan connecté (l'ID du chemin est ignoré)")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Liste des devis en attente récupérée avec succès")
    })
    public ResponseEntity<List<QuoteDTO>> getPendingQuotesByArtisan(
            @RequestHeader("X-User-Id") String userId) {

        log.info("REST request to get pending quotes for artisan: {}", userId);

        List<QuoteDTO> quotes = quoteService.getPendingQuotesByArtisan(userId);

        return ResponseEntity.ok(quotes);
    }
}
