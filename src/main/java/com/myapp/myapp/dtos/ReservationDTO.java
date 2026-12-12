package com.myapp.myapp.dtos;

import jakarta.validation.constraints.*;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat; // HTML date/time input-larının ISO formatı üçün
import java.time.LocalDate;
import java.time.LocalTime;

@Data
public class ReservationDTO {

    @NotBlank(message = "Ad boş qala bilməz.")
    @Size(max = 100, message = "Ad 100 simvoldan çox ola bilməz.")
    private String name;

    @NotBlank(message = "Email boş qala bilməz.")
    @Email(message = "Düzgün email formatı daxil edin.")
    // Reservation.email sütunu (length = 254) ilə uyğun limit
    @Size(max = 254, message = "Email 254 simvoldan çox ola bilməz.")
    private String email;

    @NotBlank(message = "Telefon nömrəsi boş qala bilməz.")
    @Size(max = 30, message = "Telefon nömrəsi 30 simvoldan çox ola bilməz.")
    @Pattern(regexp = "^[+0-9()\\-\\s]{7,30}$", message = "Düzgün telefon nömrəsi daxil edin.")
    private String phone;

    @NotNull(message = "Tarix seçilməlidir.")
    // <input type="date"> ISO formatda (yyyy-MM-dd) göndərir
    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate date;

    @NotNull(message = "Saat seçilməlidir.")
    // <input type="time"> ISO formatda (HH:mm) göndərir
    @DateTimeFormat(iso = DateTimeFormat.ISO.TIME)
    private LocalTime time;

    @NotNull(message = "Nəfər sayı daxil edilməlidir.")
    @Min(value = 1, message = "Nəfər sayı ən azı 1 olmalıdır.")
    @Max(value = 100, message = "Nəfər sayı 100-dən çox ola bilməz.")
    private Integer people;

    @Size(max = 500, message = "Mesaj 500 simvoldan çox ola bilməz.")
    private String message;
}