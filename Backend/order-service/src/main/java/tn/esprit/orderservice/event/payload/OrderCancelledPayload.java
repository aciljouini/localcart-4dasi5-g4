package tn.esprit.orderservice.event.payload;

import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

/** MS2 utilise items[] pour remettre le stock. */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OrderCancelledPayload {
    private Long orderId;
    private String customerId;
    private String reason;
    @JsonFormat(pattern = "yyyy-MM-dd'T'HH:mm:ss")
    private LocalDateTime cancelledAt;
    private List<CancelledItem> items;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    @Builder
    public static class CancelledItem {
        private String productId;
        private Integer quantity;
    }
}
