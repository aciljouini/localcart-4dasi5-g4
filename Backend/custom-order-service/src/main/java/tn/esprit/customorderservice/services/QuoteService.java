package tn.esprit.customorderservice.services;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.customorderservice.dto.CreateMessageDTO;
import tn.esprit.customorderservice.dto.CreateQuoteDTO;
import tn.esprit.customorderservice.dto.QuoteDTO;
import tn.esprit.customorderservice.dto.QuoteMessageDTO;
import tn.esprit.customorderservice.entities.Quote;
import tn.esprit.customorderservice.entities.QuoteMessage;
import tn.esprit.customorderservice.entities.Request;
import tn.esprit.customorderservice.enums.MessageSenderType;
import tn.esprit.customorderservice.enums.QuoteStatus;
import tn.esprit.customorderservice.enums.RequestStatus;
import tn.esprit.customorderservice.exceptions.BadRequestException;
import tn.esprit.customorderservice.exceptions.ResourceNotFoundException;
import tn.esprit.customorderservice.exceptions.UnauthorizedException;
import tn.esprit.customorderservice.mappers.QuoteMapper;
import tn.esprit.customorderservice.mappers.QuoteMessageMapper;
import tn.esprit.customorderservice.repositories.QuoteMessageRepository;
import tn.esprit.customorderservice.repositories.QuoteRepository;
import tn.esprit.customorderservice.repositories.RequestRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class QuoteService {

    private final QuoteRepository quoteRepository;
    private final RequestRepository requestRepository;
    private final QuoteMessageRepository quoteMessageRepository;
    private final QuoteMapper quoteMapper;
    private final QuoteMessageMapper quoteMessageMapper;

    /**
     * Créer un nouveau devis (par un artisan)
     */
    public QuoteDTO createQuote(Long requestId, CreateQuoteDTO createQuoteDTO, String artisanId) {
        log.info("Creating quote for request {} by artisan {}", requestId, artisanId);

        // Vérifier que la demande existe
        Request request = requestRepository.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Request not found with ID: " + requestId));

        // Vérifier que la demande est ouverte
        if (request.getStatus() != RequestStatus.OPEN && request.getStatus() != RequestStatus.QUOTED) {
            throw new BadRequestException("Cannot create quote for request with status: " + request.getStatus());
        }

        // Vérifier que l'artisan n'a pas déjà soumis un devis pour cette demande
        boolean alreadyQuoted = quoteRepository.existsByRequestIdAndArtisanId(requestId, artisanId);
        if (alreadyQuoted) {
            throw new BadRequestException("You have already submitted a quote for this request");
        }

        // Créer le devis
        Quote quote = new Quote();
        quote.setRequest(request);
        quote.setArtisanId(artisanId);
        quote.setPrice(createQuoteDTO.getPrice());
        quote.setDeliveryDays(createQuoteDTO.getDeliveryDays());
        quote.setMessage(createQuoteDTO.getMessage());
        quote.setValidUntil(createQuoteDTO.getValidUntil());
        quote.setStatus(QuoteStatus.PENDING);
        quote.setCreatedAt(LocalDateTime.now());

        Quote savedQuote = quoteRepository.save(quote);

        // Mettre à jour le statut de la demande à QUOTED si elle était OPEN
        if (request.getStatus() == RequestStatus.OPEN) {
            request.setStatus(RequestStatus.QUOTED);
            request.setUpdatedAt(LocalDateTime.now());
            requestRepository.save(request);
        }

        log.info("Quote created successfully with ID: {}", savedQuote.getId());

        return quoteMapper.toDTO(savedQuote);
    }

    /**
     * Récupérer les devis d'une demande : tous pour son client ou un ADMIN, le sien pour un artisan
     */
    @Transactional(readOnly = true)
    public List<QuoteDTO> getQuotesForRequest(Long requestId, String userId, String userRoles) {
        log.info("Fetching quotes for request: {}", requestId);

        // Vérifier que la demande existe
        Request request = requestRepository.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Request not found with ID: " + requestId));
        boolean seesAllQuotes = isAdmin(userRoles) || request.getCustomerId().equals(userId);

        List<Quote> quotes = quoteRepository.findByRequestIdWithMessagesOrderByCreatedAtDesc(requestId);

        return quotes.stream()
                .filter(quote -> seesAllQuotes || quote.getArtisanId().equals(userId))
                .map(quoteMapper::toDTO)
                .collect(Collectors.toList());
    }

    /**
     * Récupérer un devis par ID
     */
    @Transactional(readOnly = true)
    public QuoteDTO getQuoteById(Long quoteId, String userId, String userRoles) {
        log.info("Fetching quote with ID: {}", quoteId);

        Quote quote = quoteRepository.findByIdWithMessages(quoteId)
                .orElseThrow(() -> new ResourceNotFoundException("Quote not found with ID: " + quoteId));
        checkCanView(quote, userId, userRoles);

        return quoteMapper.toDTO(quote);
    }

    /**
     * Ajouter un message à un devis (négociation)
     */
    public QuoteMessageDTO addMessage(Long quoteId, CreateMessageDTO createMessageDTO, String senderId, MessageSenderType senderType) {
        log.info("Adding message to quote {} by {} (type: {})", quoteId, senderId, senderType);

        // Récupérer le devis
        Quote quote = quoteRepository.findById(quoteId)
                .orElseThrow(() -> new ResourceNotFoundException("Quote not found with ID: " + quoteId));

        // Vérifier l'autorisation selon le type d'expéditeur
        if (senderType == MessageSenderType.CUSTOMER) {
            // Vérifier que c'est bien le client de la demande
            if (!quote.getRequest().getCustomerId().equals(senderId)) {
                throw new UnauthorizedException("You are not authorized to send messages on this quote");
            }
        } else if (senderType == MessageSenderType.SELLER) {
            // Vérifier que c'est bien l'artisan du devis
            if (!quote.getArtisanId().equals(senderId)) {
                throw new UnauthorizedException("You are not authorized to send messages on this quote");
            }
        }

        // Vérifier que le devis est en attente (pas encore accepté ou rejeté)
        if (quote.getStatus() != QuoteStatus.PENDING) {
            throw new BadRequestException("Cannot send messages on quote with status: " + quote.getStatus());
        }

        // Créer le message
        QuoteMessage message = new QuoteMessage();
        message.setQuote(quote);
        message.setSenderId(senderId);
        message.setSenderType(senderType);
        message.setContent(createMessageDTO.getContent());
        message.setSentAt(LocalDateTime.now());

        QuoteMessage savedMessage = quoteMessageRepository.save(message);

        log.info("Message added successfully to quote {}", quoteId);

        return quoteMessageMapper.toDTO(savedMessage);
    }

    /**
     * Récupérer tous les messages d'un devis
     */
    @Transactional(readOnly = true)
    public List<QuoteMessageDTO> getMessages(Long quoteId, String userId, String userRoles) {
        log.info("Fetching messages for quote: {}", quoteId);

        // Vérifier que le devis existe
        Quote quote = quoteRepository.findById(quoteId)
                .orElseThrow(() -> new ResourceNotFoundException("Quote not found with ID: " + quoteId));
        checkCanView(quote, userId, userRoles);

        List<QuoteMessage> messages = quoteMessageRepository.findByQuoteIdOrderBySentAtAsc(quoteId);

        return messages.stream()
                .map(quoteMessageMapper::toDTO)
                .collect(Collectors.toList());
    }

    /**
     * Récupérer les devis d'un artisan
     */
    @Transactional(readOnly = true)
    public List<QuoteDTO> getQuotesByArtisan(String artisanId) {
        log.info("Fetching quotes for artisan: {}", artisanId);

        List<Quote> quotes = quoteRepository.findByArtisanIdOrderByCreatedAtDesc(artisanId);

        return quotes.stream()
                .map(quoteMapper::toDTO)
                .collect(Collectors.toList());
    }

    /**
     * Récupérer les devis en attente d'un artisan
     */
    @Transactional(readOnly = true)
    public List<QuoteDTO> getPendingQuotesByArtisan(String artisanId) {
        log.info("Fetching pending quotes for artisan: {}", artisanId);

        List<Quote> quotes = quoteRepository.findByArtisanIdAndStatus(artisanId, QuoteStatus.PENDING);

        return quotes.stream()
                .map(quoteMapper::toDTO)
                .collect(Collectors.toList());
    }

    /**
     * Un devis n'est visible que par le client de la demande, son artisan ou un ADMIN
     */
    private void checkCanView(Quote quote, String userId, String userRoles) {
        if (!isAdmin(userRoles)
                && !quote.getArtisanId().equals(userId)
                && !quote.getRequest().getCustomerId().equals(userId)) {
            throw new UnauthorizedException("You are not authorized to view this quote");
        }
    }

    private boolean isAdmin(String userRoles) {
        return userRoles != null && List.of(userRoles.split(",")).contains("ROLE_ADMIN");
    }
}
