package com.myapp.myapp.repositories;

import com.myapp.myapp.models.Reservation;
import com.myapp.myapp.models.ReservationStatus;
import org.springframework.data.jpa.repository.JpaRepository;
// ƏLAVƏ EDİLDİ: native sorğu üçün lazım olan import-lar
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

@Repository
public interface ReservationRepository extends JpaRepository<Reservation, Long> {

    // Spring Data JPA bizə bazada məlumatı saxlamaq, tapmaq və silmək üçün
    // bütün metodları (məsələn: save(), findAll()) avtomatik yaradır.

    // Eyni tarix və saat üzrə yalnız aktiv reservation-ları gətirir
    // CANCELLED reservation-lar capacity hesablamasına daxil edilmir
    List<Reservation> findByReservationDateAndReservationTimeAndStatusNot(
            LocalDate reservationDate,
            LocalTime reservationTime,
            ReservationStatus status
    );

    // Admin panelində statusa görə rezervasiyaları filtrləmək üçün.
    List<Reservation> findByStatus(ReservationStatus status);

    // Admin panelində ən yeni rezervasiyaları yuxarıda göstərmək üçün.
    List<Reservation> findAllByOrderByCreatedAtDesc();

    long countByStatusNot(ReservationStatus reservationStatus);

    //(Statistics üçün): statusa görə rezervasiya sayını birbaşa bazada hesablayır.
    long countByStatus(ReservationStatus status);

    // PostgreSQL advisory lock çağıran native sorğu.
    // Kilid transaction bitəndə (commit/rollback) avtomatik açılır.
    // Qaytarma tipi Integer-dir, çünki pg_advisory_xact_lock "void" qaytarır
    // və JPA void nəticəni oxuya bilmir; ona görə sabit "1" seçilir.
    // Yalnız @Transactional metod daxilində çağırılmalıdır (saveReservation və
    // updateReservationStatus belədir).
    @Query(value = "SELECT 1 FROM (SELECT pg_advisory_xact_lock(:key)) t", nativeQuery = true)
    Integer lockSlot(@Param("key") long key);
}