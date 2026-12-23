package tn.esprit.customorderservice.services;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tn.esprit.customorderservice.dto.CreateRequestDTO;
import tn.esprit.customorderservice.dto.RequestDTO;
import tn.esprit.customorderservice.dto.UpdateRequestDTO;
import tn.esprit.customorderservice.entities.Quote;
import tn.esprit.customorderservice.entities.Request;
import tn.esprit.customorderservice.entities.RequestAttachment;
import tn.esprit.customorderservice.enums.QuoteStatus;
import tn.esprit.customorderservice.enums.RequestStatus;
import tn.esprit.customorderservice.exceptions.BadRequestException;
import tn.esprit.customorderservice.exceptions.ResourceNotFoundException;
import tn.esprit.customorderservice.exceptions.UnauthorizedException;
import tn.esprit.customorderservice.mappers.RequestMapper;
import tn.esprit.customorderservice.repositories.QuoteRepository;
import tn.esprit.customorderservice.repositories.RequestRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
@Transactional
public class RequestService {

    private final RequestRepository requestRepository;
    private final QuoteRepository quoteRepository;
    private final RequestMapper requestMapper;

    /**
     * Créer une nouvelle demande personnalisée
     */
    public RequestDTO createRequest(CreateRequestDTO createRequestDTO, String customerId) {
        log.info("Creating custom request for customer: {}", customerId);

        Request request = new Request();
        request.setCustomerId(customerId);
        request.setTitle(createRequestDTO.getTitle());
        request.setDescription(createRequestDTO.getDescription());
        request.setBudget(createRequestDTO.getBudget());
        request.setDesiredDate(createRequestDTO.getDesiredDate());
        request.setStatus(RequestStatus.OPEN);
        request.setCreatedAt(LocalDateTime.now());
        request.setUpdatedAt(LocalDateTime.now());

        // Gérer les pièces jointes si présentes
        if (createRequestDTO.getAttachmentUrls() != null && !createRequestDTO.getAttachmentUrls().isEmpty()) {
            List<RequestAttachment> attachments = createRequestDTO.getAttachmentUrls().stream()
                    .map(url -> {
                        RequestAttachment attachment = new RequestAttachment();
                        attachment.setFileUrl(url);
                        attachment.setFileName(extractFileNameFromUrl(url));
                        attachment.setRequest(request);
                        attachment.setUploadedAt(LocalDateTime.now());
                        return attachment;
                    })
                    .collect(Collectors.toList());
            request.setAttachments(attachments);
        }

        Request savedRequest = requestRepository.save(request);
        log.info("Custom request created successfully with ID: {}", savedRequest.getId());

        return requestMapper.toDTO(savedRequest);
    }

    /**
     * Mettre à jour une demande existante
     */
    public RequestDTO updateRequest(Long requestId, UpdateRequestDTO updateRequestDTO, String customerId) {
        log.info("Updating request {} for customer: {}", requestId, customerId);

        Request request = requestRepository.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Request not found with ID: " + requestId));

        // Vérifier que c'est bien le propriétaire
        if (!request.getCustomerId().equals(customerId)) {
            throw new UnauthorizedException("You are not authorized to update this request");
        }

        // Vérifier que la demande est modifiable (statut OPEN ou QUOTED)
        if (request.getStatus() == RequestStatus.ACCEPTED || 
            request.getStatus() == RequestStatus.COMPLETED || 
            request.getStatus() == RequestStatus.CANCELLED) {
            throw new BadRequestException("Cannot update request with status: " + request.getStatus());
        }

        // Mettre à jour les champs
        if (updateRequestDTO.getTitle() != null) {
            request.setTitle(updateRequestDTO.getTitle());
        }
        if (updateRequestDTO.getDescription() != null) {
            request.setDescription(updateRequestDTO.getDescription());
        }
        if (updateRequestDTO.getBudget() != null) {
            request.setBudget(updateRequestDTO.getBudget());
        }
        if (updateRequestDTO.getDesiredDate() != null) {
            request.setDesiredDate(updateRequestDTO.getDesiredDate());
        }

        request.setUpdatedAt(LocalDateTime.now());

        Request updatedRequest = requestRepository.save(request);
        log.info("Request {} updated successfully", requestId);

        return requestMapper.toDTO(updatedRequest);
    }

    /**
     * Supprimer une demande
     */
    public void deleteRequest(Long requestId, String customerId) {
        log.info("Deleting request {} for customer: {}", requestId, customerId);

        Request request = requestRepository.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Request not found with ID: " + requestId));

        // Vérifier que c'est bien le propriétaire
        if (!request.getCustomerId().equals(customerId)) {
            throw new UnauthorizedException("You are not authorized to delete this request");
        }

        // Vérifier que la demande est supprimable (pas encore acceptée)
        if (request.getStatus() == RequestStatus.ACCEPTED || request.getStatus() == RequestStatus.COMPLETED) {
            throw new BadRequestException("Cannot delete request with status: " + request.getStatus());
        }

        requestRepository.delete(request);
        log.info("Request {} deleted successfully", requestId);
    }

    /**
     * Récupérer une demande par ID (son client, un SELLER ou un ADMIN)
     */
    @Transactional(readOnly = true)
    public RequestDTO getRequestById(Long requestId, String userId, String userRoles) {
        log.info("Fetching request with ID: {}", requestId);

        Request request = requestRepository.findByIdWithAttachmentsAndQuotes(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Request not found with ID: " + requestId));

        if (!canSeeAllRequests(userRoles) && !request.getCustomerId().equals(userId)) {
            throw new UnauthorizedException("You are not authorized to view this request");
        }

        return requestMapper.toDTO(request);
    }

    /**
     * Récupérer les demandes avec pagination et filtres (un client ne voit que les siennes)
     */
    @Transactional(readOnly = true)
    public Page<RequestDTO> getAllRequests(RequestStatus status, Pageable pageable, String userId, String userRoles) {
        log.info("Fetching all requests with status: {}", status);

        Page<Request> requests;
        if (!canSeeAllRequests(userRoles)) {
            requests = status != null
                    ? requestRepository.findByCustomerIdAndStatus(userId, status, pageable)
                    : requestRepository.findByCustomerId(userId, pageable);
        } else if (status != null) {
            requests = requestRepository.findByStatus(status, pageable);
        } else {
            requests = requestRepository.findAll(pageable);
        }

        return requests.map(requestMapper::toDTO);
    }

    /**
     * Récupérer les demandes d'un client spécifique
     */
    @Transactional(readOnly = true)
    public List<RequestDTO> getRequestsByCustomer(String customerId) {
        log.info("Fetching requests for customer: {}", customerId);

        List<Request> requests = requestRepository.findByCustomerIdOrderByCreatedAtDesc(customerId);

        return requests.stream()
                .map(requestMapper::toDTO)
                .collect(Collectors.toList());
    }

    /**
     * Accepter un devis et créer une commande
     */
    public RequestDTO acceptQuote(Long requestId, Long quoteId, String customerId) {
        log.info("Customer {} accepting quote {} for request {}", customerId, quoteId, requestId);

        // Récupérer la demande
        Request request = requestRepository.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Request not found with ID: " + requestId));

        // Vérifier que c'est bien le propriétaire
        if (!request.getCustomerId().equals(customerId)) {
            throw new UnauthorizedException("You are not authorized to accept this quote");
        }

        // Vérifier que la demande est dans un état valide
        if (request.getStatus() != RequestStatus.OPEN && request.getStatus() != RequestStatus.QUOTED) {
            throw new BadRequestException("Cannot accept quote for request with status: " + request.getStatus());
        }

        // Récupérer le devis
        Quote quote = quoteRepository.findById(quoteId)
                .orElseThrow(() -> new ResourceNotFoundException("Quote not found with ID: " + quoteId));

        // Vérifier que le devis appartient à cette demande
        if (!quote.getRequest().getId().equals(requestId)) {
            throw new BadRequestException("Quote does not belong to this request");
        }

        // Vérifier que le devis est en attente
        if (quote.getStatus() != QuoteStatus.PENDING) {
            throw new BadRequestException("Quote is not in PENDING status");
        }

        // Mettre à jour le statut du devis accepté
        quote.setStatus(QuoteStatus.ACCEPTED);
        quoteRepository.save(quote);

        // Rejeter tous les autres devis
        List<Quote> otherQuotes = quoteRepository.findByRequestIdOrderByCreatedAtDesc(requestId);
        otherQuotes.stream()
                .filter(q -> !q.getId().equals(quoteId) && q.getStatus() == QuoteStatus.PENDING)
                .forEach(q -> {
                    q.setStatus(QuoteStatus.REJECTED);
                    quoteRepository.save(q);
                });

        // Mettre à jour la demande
        request.setStatus(RequestStatus.ACCEPTED);
        request.setAcceptedQuoteId(quoteId);
        request.setUpdatedAt(LocalDateTime.now());

        Request updatedRequest = requestRepository.save(request);

        log.info("Quote {} accepted for request {}", quoteId, requestId);

        return requestMapper.toDTO(updatedRequest);
    }

    /**
     * Mettre à jour l'orderId d'une demande
     */
    public void updateRequestOrderId(Long requestId, Long orderId) {
        log.info("Updating request {} with orderId: {}", requestId, orderId);

        Request request = requestRepository.findById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Request not found with ID: " + requestId));

        request.setOrderId(orderId);
        request.setStatus(RequestStatus.COMPLETED);
        request.setUpdatedAt(LocalDateTime.now());

        requestRepository.save(request);
        log.info("Request {} updated with orderId: {}", requestId, orderId);
    }

    /**
     * Les artisans consultent toutes les demandes pour y répondre ; un ADMIN aussi
     */
    private boolean canSeeAllRequests(String userRoles) {
        if (userRoles == null) {
            return false;
        }
        List<String> roles = List.of(userRoles.split(","));
        return roles.contains("ROLE_SELLER") || roles.contains("ROLE_ADMIN");
    }

    /**
     * Extraire le nom de fichier depuis une URL
     */
    private String extractFileNameFromUrl(String url) {
        if (url == null || url.isEmpty()) {
            return "unknown";
        }
        int lastSlashIndex = url.lastIndexOf('/');
        if (lastSlashIndex >= 0 && lastSlashIndex < url.length() - 1) {
            return url.substring(lastSlashIndex + 1);
        }
        return "unknown";
    }
}
