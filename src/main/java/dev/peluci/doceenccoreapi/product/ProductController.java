package dev.peluci.doceenccoreapi.product;

import dev.peluci.doceenccoreapi.product.dto.CreateProductRequest;
import dev.peluci.doceenccoreapi.product.dto.ProductDetailResponse;
import dev.peluci.doceenccoreapi.product.dto.ProductSimulationResponse;
import dev.peluci.doceenccoreapi.product.dto.ProductSummaryResponse;
import dev.peluci.doceenccoreapi.product.dto.SimulateProductRequest;
import dev.peluci.doceenccoreapi.product.dto.UpdateProductRequest;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.net.URI;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/products")
@Tag(name = "Products")
public class ProductController {

    private final ProductService service;

    public ProductController(ProductService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(operationId = "listProducts")
    public List<ProductSummaryResponse> list() {
        return service.list();
    }

    @GetMapping("/{id}")
    @Operation(operationId = "getProduct")
    public ProductDetailResponse get(@PathVariable UUID id) {
        return service.get(id);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(operationId = "createProduct")
    public ResponseEntity<ProductDetailResponse> create(@Valid @RequestBody CreateProductRequest request) {
        ProductDetailResponse created = service.create(request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(created.id())
                .toUri();
        return ResponseEntity.created(location).body(created);
    }

    @PutMapping("/{id}")
    @Operation(operationId = "updateProduct")
    public ProductDetailResponse update(@PathVariable UUID id, @Valid @RequestBody UpdateProductRequest request) {
        return service.update(id, request);
    }

    @PostMapping("/{id}/archive")
    @Operation(operationId = "archiveProduct")
    public ProductDetailResponse archive(@PathVariable UUID id) {
        return service.archive(id);
    }

    @PostMapping("/{id}/restore")
    @Operation(operationId = "restoreProduct")
    public ProductDetailResponse restore(@PathVariable UUID id) {
        return service.restore(id);
    }

    @PostMapping("/simulation")
    @Operation(operationId = "simulateProduct")
    public ProductSimulationResponse simulate(@Valid @RequestBody SimulateProductRequest request) {
        return service.simulate(request);
    }
}
