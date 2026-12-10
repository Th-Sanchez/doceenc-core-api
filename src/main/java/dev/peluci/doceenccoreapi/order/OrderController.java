package dev.peluci.doceenccoreapi.order;

import dev.peluci.doceenccoreapi.order.dto.CancelRequest;
import dev.peluci.doceenccoreapi.order.dto.ConfirmRequest;
import dev.peluci.doceenccoreapi.order.dto.OrderDetailResponse;
import dev.peluci.doceenccoreapi.order.dto.OrderRequest;
import dev.peluci.doceenccoreapi.order.dto.OrderSimulationResponse;
import dev.peluci.doceenccoreapi.order.dto.OrderSimulationRequest;
import dev.peluci.doceenccoreapi.order.dto.OrderSummaryResponse;
import dev.peluci.doceenccoreapi.order.dto.UpdateConfirmedOrderDetailsRequest;
import dev.peluci.doceenccoreapi.payment.PaymentStatus;
import dev.peluci.doceenccoreapi.payment.dto.PaymentRequest;
import dev.peluci.doceenccoreapi.shared.PageResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/orders")
@Tag(name = "Orders")
public class OrderController {

    private static final String BASE = "/api/v1/orders";

    private final OrderService service;
    private final OrderPaymentService orderPayments;

    public OrderController(OrderService service, OrderPaymentService orderPayments) {
        this.service = service;
        this.orderPayments = orderPayments;
    }

    @GetMapping
    @Operation(operationId = "listOrders")
    public PageResponse<OrderSummaryResponse> list(
            @RequestParam(required = false) List<OrderStatus> status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate deliveryFrom,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate deliveryTo,
            @RequestParam(required = false) UUID customerId,
            @RequestParam(required = false) List<PaymentStatus> paymentStatus,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return service.list(new OrderFilter(status, deliveryFrom, deliveryTo, customerId, paymentStatus), page, size);
    }

    @GetMapping("/{id}")
    @Operation(operationId = "getOrder")
    public OrderDetailResponse get(@PathVariable UUID id) {
        return service.get(id);
    }

    @PostMapping("/simulation")
    @Operation(operationId = "simulateOrder")
    public OrderSimulationResponse simulate(@Valid @RequestBody OrderSimulationRequest request) {
        return service.simulate(request);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(operationId = "createOrder")
    public ResponseEntity<OrderDetailResponse> create(@Valid @RequestBody OrderRequest request) {
        OrderDetailResponse created = service.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}").buildAndExpand(created.id()).toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PutMapping("/{id}")
    @Operation(operationId = "updateOrder")
    public OrderDetailResponse update(@PathVariable UUID id, @Valid @RequestBody OrderRequest request) {
        return service.update(id, request);
    }

    @PutMapping("/{id}/details")
    @Operation(operationId = "updateConfirmedOrderDetails")
    public OrderDetailResponse updateConfirmedDetails(@PathVariable UUID id,
                                                      @Valid @RequestBody UpdateConfirmedOrderDetailsRequest request) {
        return service.updateConfirmedDetails(id, request);
    }

    @PostMapping("/{id}/confirm")
    @Operation(operationId = "confirmOrder")
    public OrderDetailResponse confirm(@PathVariable UUID id, @Valid @RequestBody(required = false) ConfirmRequest request) {
        return service.confirm(id, request == null ? null : request.initialPayment());
    }

    @PostMapping("/{id}/deliver")
    @Operation(operationId = "deliverOrder")
    public OrderDetailResponse deliver(@PathVariable UUID id) {
        return service.deliver(id);
    }

    @PostMapping("/{id}/cancel")
    @Operation(operationId = "cancelOrder")
    public OrderDetailResponse cancel(@PathVariable UUID id, @RequestBody(required = false) CancelRequest request) {
        return service.cancel(id, request == null ? null : request.refundMethod());
    }

    @PostMapping("/{id}/payments")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(operationId = "registerOrderPayment")
    public ResponseEntity<OrderDetailResponse> registerPayment(@PathVariable UUID id,
                                                               @Valid @RequestBody PaymentRequest request) {
        OrderDetailResponse detail = orderPayments.register(id, request);
        URI location = ServletUriComponentsBuilder.fromCurrentContextPath()
                .path(BASE + "/{id}").buildAndExpand(id).toUri();
        return ResponseEntity.created(location).body(detail);
    }

    @PostMapping("/{id}/payments/{paymentId}/void")
    @Operation(operationId = "voidOrderPayment")
    public OrderDetailResponse voidPayment(@PathVariable UUID id, @PathVariable UUID paymentId) {
        return orderPayments.voidPayment(id, paymentId);
    }
}
