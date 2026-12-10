package com.myapp.myapp.models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId; // Bakı saat qurşağı üçün

// JPA-ya deyir ki, bu class bazada bir cədvəldir
@Entity
@Table(name = "reservations")
public class Reservation {

    // Primary Key (Əsas açar)
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Formdan gələn məlumatlar
    // DTO-dakı @NotBlank və @Size limitlərinə uyğunlaşdırıldı
    @Column(nullable = false, length = 100)
    private String name;

    @Column(nullable = false, length = 30)
    private String phone;

    @Column(nullable = false, length = 254)
    private String email;

    // Rezervasiya tarixi
    @Column(nullable = false) // ƏLAVƏ EDİLDİ
    private LocalDate reservationDate;

    // Rezervasiya saatı
    @Column(nullable = false) // ƏLAVƏ EDİLDİ
    private LocalTime reservationTime;

    // Rezervasiyada iştirak edəcək insanların sayı
    @Column(nullable = false) // ƏLAVƏ EDİLDİ
    private Integer people;

    // Müştərinin əlavə mesajı
    // DÜZƏLDİLDİ: DTO 500 simvola icazə verir, default varchar(255) xəta verirdi
    @Column(length = 500)
    private String message;

    // Rezervasiyanın bazaya yazılma vaxtı
    // yaradılma vaxtı sonradan dəyişdirilə bilməsin
    @Column(updatable = false)
    private LocalDateTime createdAt;

    // Reservation statusunu idarə etmək üçün istifadə olunur.
    // @PrePersist həmişə təyin etdiyi üçün nullable = false
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private ReservationStatus status;

    // Boş Konstruktor (JPA üçün vacibdir)
    public Reservation() {
    }

    // Məlumatları qəbul edən Konstruktor
    public Reservation(
            String name,
            String phone,
            String email,
            LocalDate reservationDate,
            LocalTime reservationTime,
            Integer people,
            String message
    ) {
        this.name = name;
        this.phone = phone;
        this.email = email;
        this.reservationDate = reservationDate;
        this.reservationTime = reservationTime;
        this.people = people;
        this.message = message;
    }

    // Entity bazaya ilk dəfə yazılmadan əvvəl avtomatik işləyir
    @PrePersist
    protected void onCreate() {
        // server UTC-də işləsə də Bakı vaxtı yazılır (servis qatındakı F-06 ilə uyğun)
        this.createdAt = LocalDateTime.now(ZoneId.of("Asia/Baku"));

        // Yeni reservation default olaraq PENDING statusu ilə başlayır.
        if (this.status == null) {
            this.status = ReservationStatus.PENDING;
        }
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    public String getPhone() {
        return phone;
    }

    public void setPhone(String phone) {
        this.phone = phone;
    }

    public String getEmail() {
        return email;
    }

    public void setEmail(String email) {
        this.email = email;
    }

    public LocalDate getReservationDate() {
        return reservationDate;
    }

    public void setReservationDate(LocalDate reservationDate) {
        this.reservationDate = reservationDate;
    }

    public LocalTime getReservationTime() {
        return reservationTime;
    }

    public void setReservationTime(LocalTime reservationTime) {
        this.reservationTime = reservationTime;
    }

    public Integer getPeople() {
        return people;
    }

    public void setPeople(Integer people) {
        this.people = people;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }

    public ReservationStatus getStatus() {
        return status;
    }

    public void setStatus(ReservationStatus status) {
        this.status = status;
    }
}