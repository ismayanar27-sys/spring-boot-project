package com.myapp.myapp.repositories;

import com.myapp.myapp.models.OrderItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

// (F-01): məhsulun sifarişlərdə istifadə olunub-olunmadığını yoxlamaq üçün
@Repository
public interface OrderItemRepository extends JpaRepository<OrderItem, Long> {

    boolean existsByProductId(Long productId);
}