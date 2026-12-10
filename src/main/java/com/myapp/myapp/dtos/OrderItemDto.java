package com.myapp.myapp.dtos;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class OrderItemDto {

    @NotNull(message = "Məhsul seçilməlidir.")
    // mənfi və ya sıfır ID mənasızdır
    @Positive(message = "Məhsul identifikatoru yanlışdır.")
    private Long productId;

    private String productName;

    @NotNull(message = "Məhsulun sayı daxil edilməlidir.")
    @Min(value = 1, message = "Məhsulun sayı ən azı 1 olmalıdır.")
    // yuxarı hədd (menu.html-dəki MAX_QUANTITY ilə eyni), həddindən böyük məbləğin qarşısını alır
    @Max(value = 100, message = "Bir məhsuldan ən çox 100 ədəd sifariş etmək olar.")
    private Integer quantity;

    private BigDecimal price;

}