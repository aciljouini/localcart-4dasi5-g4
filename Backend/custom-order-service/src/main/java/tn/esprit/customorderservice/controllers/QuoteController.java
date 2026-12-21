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
            @RequestParam String artisanId) {

        log.info("REST request to create quote for request {} by artisan: {}", requestId, artisanId);

        QuoteDTO createdQuote = quoteService.createQuote(requestId, createQuoteDTO, artisanId);

        return ResponseEntity.status(HttpStatus.CREATED).body(createdQuote);
    }

    @GetMapping("/requests/{requestId}/quotes")
    @Operation(summary = "Récupérer les devis d'une demande",
            description = "Récupère tous les devis soumis pour une demande spécifique")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Liste des devis récupérée avec succès"),
            @ApiResponse(responseCode = "404", description = "Demande non trouvée")
    })
    public ResponseEntity<List<QuoteDTO>> getQuotesForRequest(
            @Parameter(description = "ID de la demande") @PathVariable Long requestId) {

        log.info("REST request to get quotes for request: {}", requestId);

        List<QuoteDTO> quotes = quoteService.getQuotesForRequest(requestId);

        return ResponseEntity.ok(quotes);
    }

    @GetMapping("/quotes/{id}")
    @Operation(summary = "Récupérer un devis par ID",
            description = "Récupère les détails d'un devis avec son historique de messages")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Devis trouvé",
                    content = @Content(schema = @Schema(implementation = QuoteDTO.class))),
            @ApiResponse(responseCode = "404", description = "Devis non trouvé")
    })
    public ResponseEntity<QuoteDTO> getQuoteById(
            @Parameter(description = "ID du devis") @PathVariable Long id) {

        log.info("REST request to get quote: {}", id);

        QuoteDTO quote = quoteService.getQuoteById(id);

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
            @Parameter(description = "ID de l'expéditeur") @RequestParam String senderId,
            @Parameter(description = "Type d'expéditeur (CUSTOMER ou SELLER)")
            @RequestParam MessageSenderType senderType) {

        log.info("REST request to add message to quote {} by {} (type: {})", id, senderId, senderType);

        QuoteMessageDTO message = quoteService.addMessage(id, createMessageDTO, senderId, senderType);

        return ResponseEntity.status(HttpStatus.CREATED).body(message);
    }

    @GetMapping("/quotes/{id}/messages")
    @Operation(summary = "Récupérer les messages d'un devis",
            description = "Récupère l'historique complet des messages de négociation d'un devis")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Historique des messages récupéré avec succès"),
            @ApiResponse(responseCode = "404", description = "Devis non trouvé")
    })
    public ResponseEntity<List<QuoteMessageDTO>> getMessages(
            @Parameter(description = "ID du devis") @PathVariable Long id) {

        log.info("REST request to get messages for quote: {}", id);

        List<QuoteMessageDTO> messages = quoteService.getMessages(id);

        return ResponseEntity.ok(messages);
    }

    @GetMapping("/artisan/{artisanId}/quotes")
    @Operation(summary = "Récupérer les devis d'un artisan",
            description = "Récupère tous les devis soumis par un artisan")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Liste des devis de l'artisan récupérée avec succès")
    })
    public ResponseEntity<List<QuoteDTO>> getQuotesByArtisan(
            @Parameter(description = "ID de l'artisan") @PathVariable String artisanId) {

        log.info("REST request to get quotes for artisan: {}", artisanId);

        List<QuoteDTO> quotes = quoteService.getQuotesByArtisan(artisanId);

        return ResponseEntity.ok(quotes);
    }

    @GetMapping("/artisan/{artisanId}/quotes/pending")
    @Operation(summary = "Récupérer les devis en attente d'un artisan",
            description = "Récupère tous les devis en statut PENDING d'un artisan")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Liste des devis en attente récupérée avec succès")
    })
    public ResponseEntity<List<QuoteDTO>> getPendingQuotesByArtisan(
            @Parameter(description = "ID de l'artisan") @PathVariable String artisanId) {

        log.info("REST request to get pending quotes for artisan: {}", artisanId);

        List<QuoteDTO> quotes = quoteService.getPendingQuotesByArtisan(artisanId);

        return ResponseEntity.ok(quotes);
    }
}
