package com.myapp.myapp.exceptions;

import com.myapp.myapp.controllers.OrderController;
import jakarta.persistence.EntityNotFoundException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/* OrderController üçün xəta idarəetməsi.

 * Məqsəd: gözlənilməz exception-lar səbəbindən müştəriyə boş/qeyri-müəyyən
 * 500 səhifəsi getməsin. Məsələn, bir müşteri localStorage-dəki köhnə
 * səbətdən artıq silinmiş bir məhsulla sifariş yaratmağa çalışsa,
 * createOrder() EntityNotFoundException atır - bu handler onu
 * frontend-in oxuya biləcəyi aydın bir JSON mesajına çevirir.
 * Qəsdən yalnız OrderController-ə bağlanıb (assignableTypes), çünki bu
 * class-da JSON qaytaran (@ResponseBody) və Thymeleaf view qaytaran
 * metodlar qarışıqdır. Bunu bütün controller-lərə tətbiq etsəydik, məsələn
 * "/products" səhifəsi xəta versə, brauzerə HTML error page yerinə xam
 * JSON göndərilərdi. viewCart/createPayment kimi view-qaytaran metodlar
 * artıq öz try-catch-lərini istifadə edir və bu handler onlara toxunmur.
 */
@RestControllerAdvice(assignableTypes = OrderController.class)
@Slf4j
public class GlobalExceptionHandler {

    @ExceptionHandler(EntityNotFoundException.class)
    public ResponseEntity<Map<String, Object>> handleEntityNotFound(EntityNotFoundException ex) {
        log.warn("Entity tapılmadı: {}", ex.getMessage());

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("timestamp", LocalDateTime.now());
        body.put("status", HttpStatus.NOT_FOUND.value());
        body.put("error", "Not Found");
        body.put(
                "message",
                "Sifarişdəki bəzi məhsullar artıq mövcud deyil. "
                        + "Zəhmət olmasa səbətinizi yeniləyib yenidən cəhd edin."
        );

        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(body);
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<Map<String, Object>> handleValidationErrors(MethodArgumentNotValidException ex) {

        Map<String, String> fieldErrors = new LinkedHashMap<>();
        for (FieldError fieldError : ex.getBindingResult().getFieldErrors()) {
            fieldErrors.put(fieldError.getField(), fieldError.getDefaultMessage());
        }

        log.warn("Validasiya xətası: {}", fieldErrors);

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("timestamp", LocalDateTime.now());
        body.put("status", HttpStatus.BAD_REQUEST.value());
        body.put("error", "Validation Failed");
        body.put("message", "Daxil edilən məlumatlarda xəta var.");
        body.put("fieldErrors", fieldErrors);

        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(body);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, Object>> handleIllegalArgument(IllegalArgumentException ex) {
        log.warn("Yanlış sorğu: {}", ex.getMessage());

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("timestamp", LocalDateTime.now());
        body.put("status", HttpStatus.BAD_REQUEST.value());
        body.put("error", "Bad Request");
        body.put("message", ex.getMessage());

        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(body);
    }
}