package com.myapp.myapp.services.impl;

import com.myapp.myapp.models.Reservation;
import com.myapp.myapp.models.ReservationStatus;
import com.myapp.myapp.repositories.ReservationRepository;
import com.myapp.myapp.services.EmailService;
import com.myapp.myapp.services.ReservationService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
// ƏLAVƏ EDİLDİ: e-poçtu commit-dən sonra göndərmək üçün
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
// ƏLAVƏ EDİLDİ: HTML escape üçün (Spring-in öz sinfi, əlavə asılılıq lazım deyil)
import org.springframework.web.util.HtmlUtils;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;

@Service
@Slf4j
public class ReservationServiceImpl implements ReservationService {

    private final ReservationRepository reservationRepository;
    private final EmailService emailService;

    // SİLİNDİ: @Value("${admin.email.recipient:ismayanar27@gmail.com}")
    // SƏBƏB: şəxsi e-poçt kodda default olaraq qalmamalıdır (S-06).
    // ADMIN_EMAIL təyin olunmayıbsa tətbiq başlayanda xəta verəcək.
    @Value("${admin.email.recipient}")
    private String adminEmailRecipient;

    @Value("${restaurant.capacity:50}")
    private int restaurantCapacity;

    // ƏLAVƏ EDİLDİ (F-06): server UTC-də işləsə belə Bakı vaxtı ilə yoxlama aparılır
    @Value("${app.timezone:Asia/Baku}")
    private String timezone;

    // ƏLAVƏ EDİLDİ (F-07): iş saatları (footer: B.e - Şənbə 11:00 - 02:00, Bazar bağlı)
    @Value("${restaurant.open-time:11:00}")
    private String openTime;

    @Value("${restaurant.close-time:02:00}")
    private String closeTime;

    @Value("${restaurant.closed-day:SUNDAY}")
    private String closedDay;

    // ƏLAVƏ EDİLDİ (F-07): neçə gün irəli rezervasiya etmək olar
    @Value("${restaurant.max-advance-days:90}")
    private int maxAdvanceDays;

    public ReservationServiceImpl(
            ReservationRepository reservationRepository,
            EmailService emailService
    ) {
        this.reservationRepository = reservationRepository;
        this.emailService = emailService;
    }

    @Override
    @Transactional
    public boolean saveReservation(Reservation reservation) {

        if (reservation.getReservationDate() == null
                || reservation.getReservationTime() == null
                || reservation.getPeople() == null
                || reservation.getPeople() < 1) { // ƏLAVƏ EDİLDİ: people null/0 yoxlaması

            log.warn("Reservation tarixi, saatı və ya nəfər sayı yanlışdır.");
            return false;
        }

        // DÜZƏLDİLDİ (F-06): LocalDateTime.now() əvəzinə Bakı saat qurşağı
        LocalDateTime reservationDateTime = LocalDateTime.of(
                reservation.getReservationDate(),
                reservation.getReservationTime()
        );
        LocalDateTime now = LocalDateTime.now(ZoneId.of(timezone));

        if (reservationDateTime.isBefore(now)) {
            log.warn(
                    "Keçmiş tarixə reservation cəhdi edildi. date={}, time={}",
                    reservation.getReservationDate(),
                    reservation.getReservationTime()
            );
            return false;
        }

        // ƏLAVƏ EDİLDİ (F-07): maksimum irəli tarix
        if (reservationDateTime.isAfter(now.plusDays(maxAdvanceDays))) {
            log.warn("Çox uzaq tarixə reservation cəhdi. date={}", reservation.getReservationDate());
            return false;
        }

        // ƏLAVƏ EDİLDİ (F-07): iş saatı və bağlı gün yoxlaması
        if (!isWithinOpeningHours(reservation.getReservationDate(), reservation.getReservationTime())) {
            log.warn(
                    "İş saatından kənar reservation cəhdi. date={}, time={}",
                    reservation.getReservationDate(),
                    reservation.getReservationTime()
            );
            return false;
        }

        // ƏLAVƏ EDİLDİ (F-07): eyni slot üçün kilid - yarış vəziyyətində overbooking olmasın
        lockSlot(reservation.getReservationDate(), reservation.getReservationTime());

        // DÜZƏLDİLDİ: capacity hesabı ayrıca metoda çıxarıldı (status dəyişəndə də istifadə olunur)
        int reservedPeople = countReservedPeople(
                reservation.getReservationDate(),
                reservation.getReservationTime()
        );

        if (reservedPeople + reservation.getPeople() > restaurantCapacity) {
            log.warn(
                    "Restaurant capacity doludur. date={}, time={}, reservedPeople={}, requestedPeople={}",
                    reservation.getReservationDate(),
                    reservation.getReservationTime(),
                    reservedPeople,
                    reservation.getPeople()
            );
            return false;
        }

        Reservation savedReservation = reservationRepository.save(reservation);

        // DÜZƏLDİLDİ (E-01): e-poçtlar artıq transaction commit olandan SONRA göndərilir.
        // Əvvəl: HTTP thread və DB connection e-poçt API-sini gözləyirdi,
        // commit uğursuz olsa belə e-poçt gedə bilərdi.
        runAfterCommit(() -> {
            sendAdminNotification(savedReservation);
            sendCustomerConfirmation(savedReservation);
        });

        return true;
    }

    // ƏLAVƏ EDİLDİ: aktiv rezervasiyalardakı nəfər sayı (CANCELLED sayılmır)
    private int countReservedPeople(LocalDate date, LocalTime time) {
        return reservationRepository
                .findByReservationDateAndReservationTimeAndStatusNot(
                        date, time, ReservationStatus.CANCELLED
                )
                .stream()
                .mapToInt(Reservation::getPeople)
                .sum();
    }

    // ƏLAVƏ EDİLDİ: slot üçün PostgreSQL advisory lock (transaction bitəndə avtomatik açılır)
    private void lockSlot(LocalDate date, LocalTime time) {
        long key = date.toEpochDay() * 100_000L + time.toSecondOfDay();
        reservationRepository.lockSlot(key);
    }

    // ƏLAVƏ EDİLDİ: iş saatı yoxlaması.
    // Gecə yarısından sonrakı saatlar (məs. 01:00) əvvəlki iş gününə aid sayılır.
    private boolean isWithinOpeningHours(LocalDate date, LocalTime time) {
        LocalTime open = LocalTime.parse(openTime);
        LocalTime close = LocalTime.parse(closeTime);

        boolean overnight = close.isBefore(open); // 11:00 - 02:00

        boolean inHours;
        LocalDate businessDay = date;

        if (overnight) {
            if (!time.isBefore(open)) {
                inHours = true;                    // 11:00 - 23:59
            } else if (time.isBefore(close)) {
                inHours = true;                    // 00:00 - 01:59
                businessDay = date.minusDays(1);   // əvvəlki gün
            } else {
                inHours = false;                   // 02:00 - 10:59
            }
        } else {
            inHours = !time.isBefore(open) && time.isBefore(close);
        }

        if (!inHours) {
            return false;
        }

        return businessDay.getDayOfWeek() != DayOfWeek.valueOf(closedDay.trim().toUpperCase());
    }

    // ƏLAVƏ EDİLDİ (E-01): commit-dən sonra işlət; aktiv transaction yoxdursa dərhal işlət
    private void runAfterCommit(Runnable task) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    task.run();
                }
            });
        } else {
            task.run();
        }
    }

    // ƏLAVƏ EDİLDİ (S-01): istifadəçi mətnini HTML-ə təhlükəsiz çevirir
    private String esc(Object value) {
        return value == null ? "" : HtmlUtils.htmlEscape(String.valueOf(value));
    }

    private void sendCustomerConfirmation(Reservation reservation) {

        try {

            final String subject = "Rezervasiyanız qəbul edildi!";

            // DÜZƏLDİLDİ (S-01): bütün dəyişənlər esc() ilə escape olunur
            final String body = String.format(
                    "Hörmətli %s,<br><br>" +
                            "Rezervasiyanız uğurla qəbul edildi. Məlumatlarınız:<br><br>" +
                            "<b>Tarix:</b> %s<br>" +
                            "<b>Saat:</b> %s<br>" +
                            "<b>Nəfər sayı:</b> %s<br><br>" +
                            "Sizi gözləyirik!",

                    esc(reservation.getName()),
                    esc(reservation.getReservationDate()),
                    esc(reservation.getReservationTime()),
                    esc(reservation.getPeople())
            );

            emailService.sendEmail(
                    reservation.getEmail(),
                    subject,
                    body
            );

        } catch (Exception e) {
            log.error(
                    "Müştəriyə rezervasiya təsdiq e-poçtu göndərilərkən xəta baş verdi",
                    e
            );
        }
    }

    private void sendAdminNotification(Reservation reservation) {

        try {

            // DÜZƏLDİLDİ (S-01): subject mətn olsa da, təmiz saxlamaq üçün sətir sonları təmizlənir
            final String subject =
                    "Yeni rezervasiya: " + String.valueOf(reservation.getName()).replaceAll("[\\r\\n]", " ");

            // DÜZƏLDİLDİ (S-01): escape + qeyddə sətir sonları <br> ilə saxlanılır
            final String body = String.format(
                    "<b>Ad:</b> %s<br>" +
                            "<b>Telefon:</b> %s<br>" +
                            "<b>E-poçt:</b> %s<br>" +
                            "<b>Tarix:</b> %s<br>" +
                            "<b>Saat:</b> %s<br>" +
                            "<b>Nəfər sayı:</b> %s<br>" +
                            "<b>Status:</b> %s<br>" +
                            "<h3>Qeyd:</h3>%s",

                    esc(reservation.getName()),
                    esc(reservation.getPhone()),
                    esc(reservation.getEmail()),
                    esc(reservation.getReservationDate()),
                    esc(reservation.getReservationTime()),
                    esc(reservation.getPeople()),
                    esc(reservation.getStatus()),
                    esc(reservation.getMessage()).replace("\n", "<br>")
            );

            emailService.sendEmail(
                    adminEmailRecipient,
                    subject,
                    body
            );

        } catch (Exception e) {
            log.error(
                    "Adminə rezervasiya e-poçtu göndərilərkən xəta baş verdi",
                    e
            );
        }
    }

    @Override
    @Transactional(readOnly = true)
    public long countReservations() {
        return reservationRepository.countByStatusNot(ReservationStatus.CANCELLED);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Reservation> getAllReservations() {
        return reservationRepository.findAllByOrderByCreatedAtDesc();
    }

    @Override
    @Transactional(readOnly = true)
    public Reservation getReservationById(Long id) {
        return reservationRepository.findById(id)
                .orElse(null);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Reservation> getReservationsByStatus(ReservationStatus status) {
        return reservationRepository.findByStatus(status);
    }

    @Override
    @Transactional
    public boolean updateReservationStatus(
            Long id,
            ReservationStatus status
    ) {

        Reservation reservation = reservationRepository.findById(id)
                .orElse(null);

        if (reservation == null || status == null) {
            return false;
        }

        // ƏLAVƏ EDİLDİ (F-07): CANCELLED rezervasiya yenidən aktiv edilirsə
        // capacity təkrar yoxlanılır (əvvəl bu yoxlama yox idi, overbooking mümkün idi).
        boolean reactivating = reservation.getStatus() == ReservationStatus.CANCELLED
                && status != ReservationStatus.CANCELLED;

        if (reactivating) {
            lockSlot(reservation.getReservationDate(), reservation.getReservationTime());

            int reservedPeople = countReservedPeople(
                    reservation.getReservationDate(),
                    reservation.getReservationTime()
            );

            if (reservedPeople + reservation.getPeople() > restaurantCapacity) {
                log.warn(
                        "Ləğv edilmiş rezervasiyanı bərpa etmək mümkün deyil, capacity dolu. ID={}",
                        id
                );
                return false;
            }
        }

        reservation.setStatus(status);

        reservationRepository.save(reservation);

        log.info(
                "Reservation status yeniləndi. ID={}, Status={}",
                id,
                status
        );
        return true;
    }

    @Override
    @Transactional(readOnly = true)
    public long countReservationsByStatus(ReservationStatus reservationStatus) {
        return reservationRepository.countByStatus(reservationStatus);
    }
}