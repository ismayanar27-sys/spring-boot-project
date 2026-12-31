package com.myapp.myapp.dtos;
import com.myapp.myapp.models.DeliveryType;
import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

@Data
public class OrderCreateDto {

    @NotBlank(message = "Müştərinin adı boş qala bilməz.")
    @Size(max = 100, message = "Müştərinin adı 100 simvoldan çox ola bilməz.")
    private String customerName;

    @NotBlank(message = "E-poçt ünvanı boş qala bilməz.")
    @Email(message = "Düzgün e-poçt formatı daxil edin.")
    //uzunluq həddi (DB sütunu və e-poçt standartı)
    @Size(max = 254, message = "E-poçt ünvanı 254 simvoldan çox ola bilməz.")
    private String customerEmail;

    @NotBlank(message = "Telefon nömrəsi boş qala bilməz.")
    @Size(max = 30, message = "Telefon nömrəsi 30 simvoldan çox ola bilməz.")
    // telefon formatı (yalnız rəqəm, +, boşluq, tire, mötərizə)
    @Pattern(regexp = "^[+0-9()\\-\\s]{7,30}$", message = "Düzgün telefon nömrəsi daxil edin.")
    private String customerPhone;

    @NotEmpty(message = "Sifarişdə ən azı bir məhsul olmalıdır.")
    // yuxarı hədd (menu.html-dəki MAX_DISTINCT_ITEMS ilə eyni)
    @Size(max = 50, message = "Bir sifarişdə ən çox 50 müxtəlif məhsul ola bilər.")
    @Valid
    private List<OrderItemDto> orderItems;

    @NotBlank(message = "Ödəniş üsulu seçilməlidir.")
    // @Pattern(regexp = "^(Nağd \\(çatdırılma zamanı\\)|Kart \\(onlayn\\))$",
    //         message = "Yanlış ödəniş üsulu.")
    //  onlayn əvəzinə POS qəbul olunur (value cart.html ilə eynidir)
    @Pattern(regexp = "^(Nağd \\(çatdırılma zamanı\\)|Kart \\(POS\\))$",
            message = "Yanlış ödəniş üsulu.")
    private String paymentMethod;

    // qəbul üsulu (DELIVERY / PICKUP).
    // Frontend "DELIVERY" və ya "PICKUP" göndərir, yanlış dəyər 400 xətası verir.
    @NotNull(message = "Qəbul üsulu seçilməlidir.")
    private DeliveryType deliveryType;

    // çatdırılma ünvanı (yalnız DELIVERY üçün məcburidir, aşağıdakı @AssertTrue yoxlayır)
    @Size(max = 300, message = "Ünvan 300 simvoldan çox ola bilməz.")
    private String deliveryAddress;

    //  müştərinin qeydi (istəyə bağlı)
    @Size(max = 500, message = "Qeyd 500 simvoldan çox ola bilməz.")
    private String note;

    // çatdırılma seçilibsə ünvan boş ola bilməz.
    // deliveryType null olarsa bu yoxlama keçir, onu yuxarıdakı @NotNull tutur.
    @AssertTrue(message = "Çatdırılma üçün ünvan daxil edilməlidir.")
    public boolean isDeliveryAddressProvided() {
        return deliveryType != DeliveryType.DELIVERY
                || (deliveryAddress != null && !deliveryAddress.isBlank());
    }
}