package com.myapp.myapp.dtos;

import jakarta.validation.constraints.*;
import lombok.Data;
import java.time.LocalDate;
import java.time.LocalTime;

@Data
public class ReservationDTO {

    @NotBlank(message = "Ad boş qala bilməz.")
    @Size(max = 100, message = "Ad 100 simvoldan çox ola bilməz.")
    private String name;

    @NotBlank(message = "Email boş qala bilməz.")
    @Email(message = "Düzgün email formatı daxil edin.")
    private String email;

    @NotBlank(message = "Telefon nömrəsi boş qala bilməz.")
    @Size(max = 30, message = "Telefon nömrəsi 30 simvoldan çox ola bilməz.")
    @Pattern(regexp = "^[+0-9()\\-\\s]{7,30}$", message = "Düzgün telefon nömrəsi daxil edin.")
    private String phone;

    @NotNull(message = "Tarix seçilməlidir.")

    private LocalDate date;

    @NotNull(message = "Saat seçilməlidir.")
    private LocalTime time;


    @NotNull(message = "Nəfər sayı daxil edilməlidir.")
    @Min(value = 1, message = "Nəfər sayı ən azı 1 olmalıdır.")
    @Max(value = 100, message = "Nəfər sayı 100-dən çox ola bilməz.")
    private Integer people;

    @Size(max = 500, message = "Mesaj 500 simvoldan çox ola bilməz.")
    private String message;
}