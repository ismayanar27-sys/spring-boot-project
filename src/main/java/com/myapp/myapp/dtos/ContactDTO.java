package com.myapp.myapp.dtos;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ContactDTO {

    @NotBlank(message = "Ad/Soyad boş qala bilməz")
    //  DB sütunu (varchar 255) və spam-dan qorunma üçün yuxarı həddlər
    @Size(max = 100, message = "Ad/Soyad 100 simvoldan çox ola bilməz")
    private String name;

    @NotBlank(message = "Email daxil edilməlidir")
    @Email(message = "Düzgün email formatı daxil edin")
    @Size(max = 254, message = "Email 254 simvoldan çox ola bilməz")
    private String email;

    @NotBlank(message = "Mövzu daxil edilməlidir")
    @Size(max = 200, message = "Mövzu 200 simvoldan çox ola bilməz")
    private String subject;

    @NotBlank(message = "Mesaj boş qala bilməz")
    @Size(max = 5000, message = "Mesaj 5000 simvoldan çox ola bilməz")
    private String message;
}