package dev.peluci.doceenccoreapi.report;

import dev.peluci.doceenccoreapi.order.Order;
import dev.peluci.doceenccoreapi.order.OrderStatus;
import dev.peluci.doceenccoreapi.order.PriceChannel;
import dev.peluci.doceenccoreapi.payment.PaymentMethod;
import dev.peluci.doceenccoreapi.payment.PaymentType;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface ReportRepository extends Repository<Order, UUID> {

    interface DeliveredOrderRow {
        UUID getId();
        Instant getDeliveredAt();
        PriceChannel getPriceChannel();
        BigDecimal getTotalAmount();
        BigDecimal getDeliveryFee();
        BigDecimal getDiscount();
        UUID getCustomerId();
        String getCustomerName();
        String getCustomerStoreName();
    }

    interface DeliveredItemRow {
        UUID getOrderId();
        UUID getProductId();
        String getProductName();
        int getQuantity();
        BigDecimal getUnitPrice();
        BigDecimal getUnitCost();
    }

    interface PaymentRow {
        LocalDate getPaidOn();
        PaymentMethod getMethod();
        PaymentType getType();
        BigDecimal getAmount();
    }

    @Query("""
            SELECT o.id AS id,
                   o.deliveredAt AS deliveredAt,
                   o.priceChannel AS priceChannel,
                   o.totalAmount AS totalAmount,
                   o.deliveryFee AS deliveryFee,
                   o.discount AS discount,
                   c.id AS customerId,
                   c.name AS customerName,
                   c.storeName AS customerStoreName
            FROM Order o
            JOIN o.customer c
            WHERE o.status = :status
              AND o.deliveredAt >= :start
              AND o.deliveredAt < :end""")
    List<DeliveredOrderRow> findDeliveredOrders(@Param("status") OrderStatus status,
                                                @Param("start") Instant start,
                                                @Param("end") Instant end);

    @Query("""
            SELECT o.id AS orderId,
                   p.id AS productId,
                   COALESCE(i.productName, p.name) AS productName,
                   i.quantity AS quantity,
                   i.unitPrice AS unitPrice,
                   i.unitCost AS unitCost
            FROM OrderItem i
            JOIN i.order o
            JOIN i.product p
            WHERE o.id IN :orderIds""")
    List<DeliveredItemRow> findDeliveredOrderItems(@Param("orderIds") Collection<UUID> orderIds);

    @Query("""
            SELECT p.paidOn AS paidOn,
                   p.method AS method,
                   p.type AS type,
                   p.amount AS amount
            FROM OrderPayment p
            WHERE p.voidedAt IS NULL
              AND p.paidOn >= :from
              AND p.paidOn <= :to""")
    List<PaymentRow> findPaymentsInPeriod(@Param("from") LocalDate from, @Param("to") LocalDate to);
}
