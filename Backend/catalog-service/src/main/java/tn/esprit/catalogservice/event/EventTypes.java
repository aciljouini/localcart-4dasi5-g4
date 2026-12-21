package tn.esprit.catalogservice.event;

public final class EventTypes {
    // Publiés par MS2 Catalogue
    public static final String PRODUCT_CREATED = "ProductCreated";
    public static final String PRODUCT_UPDATED = "ProductUpdated";
    public static final String LOW_STOCK = "LowStock";
    // Consommés par MS2 Catalogue
    public static final String ORDER_CONFIRMED = "OrderConfirmed";   // de MS3 Commandes
    public static final String ORDER_CANCELLED = "OrderCancelled";   // de MS3 Commandes
    public static final String REVIEW_POSTED = "ReviewPosted";       // de MS6 Avis
    private EventTypes() {}
}