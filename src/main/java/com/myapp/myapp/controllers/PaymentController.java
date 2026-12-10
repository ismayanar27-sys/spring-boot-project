package com.myapp.myapp.controllers;

import com.myapp.myapp.services.OrderService;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HexFormat;

@Controller
@RequestMapping("/api/payments")
@RequiredArgsConstructor
@Slf4j
public class PaymentController {

    private final OrderService orderService;

    // Render-də hələ təyin etməmisən - o vaxta qədər boş qalır, kod bunu özü idarə edir.
    @Value("${portmanat.secret-key:}")
    private String secretKey;

    // Portmanat.az tərəfindən göndərilən geri dönüş sorğusunu idarə edir.
    // URL: /api/payments/callback?status=ok&transactionId=...&sign=...
    @GetMapping("/callback")
    public String handlePaymentCallback(
            @RequestParam("status") String status,
            @RequestParam("transactionId") String transactionId,
            @RequestParam(value = "sign", required = false) String sign
    ) {
        if (!isSignatureValid(status, transactionId, sign)) {
            log.error("Ödəniş callback-də imza doğrulanmadı! transactionId={}", transactionId);
            return failureRedirect(transactionId);
        }

        boolean success = "ok".equalsIgnoreCase(status);

        try {
            orderService.confirmPaymentByTransactionId(transactionId, success);
        } catch (EntityNotFoundException e) {
            log.error("Callback-də bilinməyən transactionId: {}", transactionId);
            return failureRedirect(transactionId);
        }

        if (success) {
            // transactionId URL-ə yazılanda encode olunur
            return "redirect:/api/orders/checkout/success?transactionId=" + encode(transactionId);
        } else {
            return failureRedirect(transactionId);
        }
    }

    // eyni redirect-in təkrarını və encode-u bir yerdə saxlayır
    private String failureRedirect(String transactionId) {
        return "redirect:/api/orders/checkout/failure?transactionId=" + encode(transactionId);
    }

    // query parametrində xüsusi simvol (&, #, boşluq) redirect-i pozmasın
    private String encode(String value) {
        return URLEncoder.encode(value == null ? "" : value, StandardCharsets.UTF_8);
    }

    /**
     * HMAC-SHA256 ilə imza yoxlaması.
     *
     * DÜZƏLDİLDİ (şərh kodla uyğunlaşdırıldı): secretKey boşdursa yoxlama KEÇMİR,
     * callback rədd edilir (təhlükəsiz davranış). Yəni kart hazır olana qədər
     * heç bir ödəniş callback-i sifarişi PAID edə bilməz.
     *
     * KART HAZIR OLANDA İŞ:
     * 1) Render-də PORTMANAT_SECRET_KEY environment variable-ını təyin et.
     * 2) Portmanat-ın rəsmi sənədlərinə bax - HANSI sahələri, HANSI SIRAYLA və
     *    HANSI hash alqoritmi ilə imzaladıqlarına uyğun "payload" sətrini dəyiş.
     *    (Hazırkı "status:transactionId" formatı YALNIZ nümunədir.)
     */
    private boolean isSignatureValid(String status, String transactionId, String sign) {
        if (secretKey == null || secretKey.isBlank()) {
            // SİLİNDİ: "imza yoxlaması ATLANILIR" (yanıldıcı idi, kod əslində false qaytarır)
            log.warn("PORTMANAT_SECRET_KEY təyin olunmayıb - callback RƏDD EDİLİR.");
            return false;
        }

        if (sign == null || sign.isBlank()) {
            return false;
        }

        try {
            String payload = status + ":" + transactionId;
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(secretKey.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] hash = mac.doFinal(payload.getBytes(StandardCharsets.UTF_8));
            String expectedSign = HexFormat.of().formatHex(hash);

            //constant-time müqayisə (timing hücumlarının qarşısı)
            return MessageDigest.isEqual(
                    expectedSign.getBytes(StandardCharsets.UTF_8),
                    sign.trim().toLowerCase().getBytes(StandardCharsets.UTF_8)
            );
        } catch (Exception e) {
            log.error("İmza hesablanarkən xəta baş verdi", e);
            return false;
        }
    }
}