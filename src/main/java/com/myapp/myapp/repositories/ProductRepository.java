package com.myapp.myapp.repositories;

import com.myapp.myapp.models.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface ProductRepository extends JpaRepository<Product, Long> {

    Product findByNameIgnoreCase(String name);

    List<Product> findByNameContainingIgnoreCaseOrDescriptionContainingIgnoreCase(
            String name,
            String description
    );
    //  kateqoriyaya görə də axtarış (admin axtarış placeholder-i
    // "Ad və ya kateqoriyaya görə axtar..." və README ilə uyğun olması üçün)
    List<Product> findByNameContainingIgnoreCaseOrDescriptionContainingIgnoreCaseOrCategoryContainingIgnoreCase(
            String name,
            String description,
            String category
    );
}