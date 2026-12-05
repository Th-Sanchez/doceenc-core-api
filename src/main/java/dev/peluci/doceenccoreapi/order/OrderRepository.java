package dev.peluci.doceenccoreapi.order;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OrderRepository extends JpaRepository<Order, UUID>, JpaSpecificationExecutor<Order> {

    interface OrderItemCount {
        UUID getOrderId();
        long getItemCount();
    }

    @Override
    @EntityGraph(attributePaths = {"customer"})
    Page<Order> findAll(Specification<Order> spec, Pageable pageable);

    @EntityGraph(attributePaths = {"customer", "items"})
    Optional<Order> findWithItemsById(UUID id);

    @Query("SELECT i.order.id AS orderId, COUNT(i) AS itemCount FROM OrderItem i WHERE i.order.id IN :orderIds GROUP BY i.order.id")
    List<OrderItemCount> countItemsByOrderIds(@Param("orderIds") Collection<UUID> orderIds);

}
