package dev.peluci.doceenccoreapi.order;

import dev.peluci.doceenccoreapi.order.dto.OrderDetailResponse;
import dev.peluci.doceenccoreapi.payment.OrderPayment;
import dev.peluci.doceenccoreapi.payment.PaymentService;
import dev.peluci.doceenccoreapi.product.ProductCostResolver;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.List;

@Component
public class OrderDetailAssembler {

    private final PaymentService payments;
    private final ProductCostResolver productCosts;

    public OrderDetailAssembler(PaymentService payments, ProductCostResolver productCosts) {
        this.payments = payments;
        this.productCosts = productCosts;
    }

    public OrderDetailResponse assemble(Order order) {
        BigDecimal hourlyLaborRate = order.isPending()
                ? productCosts.hourlyLaborRate()
                : BigDecimal.ZERO;
        return assemble(PricedOrder.of(order, hourlyLaborRate));
    }

    public OrderDetailResponse assemble(PricedOrder priced) {
        Order order = priced.order();
        List<OrderPayment> ledger = order.isPending()
                ? List.of()
                : payments.ledgerOf(order.getId());
        return OrderDetailResponse.from(priced, ledger);
    }
}
