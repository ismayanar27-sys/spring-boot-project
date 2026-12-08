package com.myapp.myapp.services.impl;

import com.myapp.myapp.dtos.ContactDTO;
import com.myapp.myapp.models.Contact;
import com.myapp.myapp.repositories.ContactRepository;
import com.myapp.myapp.services.ContactService;
import com.myapp.myapp.services.EmailService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j; // ƏLAVƏ EDİLDİ (E-05): System.err əvəzinə log
import org.modelmapper.ModelMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
// ƏLAVƏ EDİLDİ (E-01): e-poçtu commit-dən sonra göndərmək üçün
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
// ƏLAVƏ EDİLDİ (S-01): HTML escape üçün (Spring-in öz sinfi)
import org.springframework.web.util.HtmlUtils;

import java.time.LocalDateTime;
import java.time.ZoneId; // ƏLAVƏ EDİLDİ (F-06)
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j // ƏLAVƏ EDİLDİ
public class ContactServiceImpl implements ContactService {

    private final ContactRepository contactRepository;
    private final EmailService emailService;
    private final ModelMapper modelMapper; //DTO-dan Entity-ə çevirmək üçün

    // SİLİNDİ: @Value("${admin.email.recipient:ismayanar27@gmail.com}")
    // SƏBƏB (S-06): şəxsi e-poçt kodda default olaraq qalmamalıdır.
    // ADMIN_EMAIL təyin olunmayıbsa tətbiq başlayanda xəta verəcək.
    @Value("${admin.email.recipient}")
    private String adminEmailRecipient;

    // ƏLAVƏ EDİLDİ (F-06): server UTC-də işləsə belə Bakı vaxtı istifadə olunur
    @Value("${app.timezone:Asia/Baku}")
    private String timezone;

    /**
     * Kontakt mesajını bazaya yazır və adminə mail göndərir.
     * @param contactDTO - Formadan gələn məlumatlar.
     * @return Yaddaşa yazılmış Contact obyekti.
     */
    @Override
    @Transactional
    public Contact saveAndSendContactMessage(ContactDTO contactDTO) {

        // 1. DTO-nu Contact obyektinə çeviririk
        Contact contactMessage = modelMapper.map(contactDTO, Contact.class);

        // SİLİNDİ: contactMessage.setReceivedAt(LocalDateTime.now());
        // DÜZƏLDİLDİ (F-06): Bakı saat qurşağı ilə
        contactMessage.setReceivedAt(LocalDateTime.now(ZoneId.of(timezone)));

        // 2. Məlumatı bazaya yazdır
        Contact savedMessage = contactRepository.save(contactMessage);

        // 3. Adminə bildiriş maili göndər
        // SİLİNDİ: sendAdminNotification(savedMessage);  (transaction daxilində, sinxron)
        // DÜZƏLDİLDİ (E-01): e-poçt transaction commit olandan SONRA göndərilir.
        // Əvvəl: HTTP thread və DB connection e-poçt API-sini gözləyirdi,
        // commit uğursuz olsa belə e-poçt gedə bilərdi.
        runAfterCommit(() -> sendAdminNotification(savedMessage));

        return savedMessage;
    }

    @Override
    @Transactional(readOnly = true)
    public List<Contact> getAllMessages() {
        return contactRepository.findAllByOrderByReceivedAtDesc();
    }

    @Override
    @Transactional
    public boolean deleteMessage(Long id) {
        if (contactRepository.existsById(id)) {
            contactRepository.deleteById(id);
            return true;
        }
        return false;
    }

    @Override
    @Transactional(readOnly = true)
    public long countMessages() {
        return contactRepository.count();
    }

    // ƏLAVƏ EDİLDİ (S-01): istifadəçi mətnini HTML-ə təhlükəsiz çevirir
    private String esc(Object value) {
        return value == null ? "" : HtmlUtils.htmlEscape(String.valueOf(value));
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

    private void sendAdminNotification(Contact contact) {
        try {
            // DÜZƏLDİLDİ (S-01): mövzudakı sətir sonları təmizlənir (başlıq injection olmasın)
            final String safeSubject = String.valueOf(contact.getSubject()).replaceAll("[\\r\\n]", " ");
            final String subject = "YENİ ƏLAQƏ MESAJI: " + safeSubject;

            // DÜZƏLDİLDİ (S-01): bütün istifadəçi dəyərləri escape olunur,
            // mesajdakı sətir sonları <br> ilə saxlanılır
            final String body = String.format(
                    "<b>Kimdən:</b> %s<br><b>Email:</b> %s<br><b>Mövzu:</b> %s<br><b>Göndərilmə Tarixi:</b> %s<br>" +
                            "<h3>Mesaj:</h3>%s",
                    esc(contact.getName()),
                    esc(contact.getEmail()),
                    esc(contact.getSubject()),
                    esc(contact.getReceivedAt()),
                    esc(contact.getMessage()).replace("\n", "<br>")
            );
            // Admin mail ünvanına göndəririk
            emailService.sendEmail(adminEmailRecipient, subject, body);
        } catch (Exception e) {
            // SİLİNDİ: System.err.println("XƏTA: Adminə kontakt maili göndərilərkən xəta: " + e.getMessage());
            // DÜZƏLDİLDİ (E-05): log ilə, stack trace daxil
            log.error("Adminə kontakt e-poçtu göndərilərkən xəta baş verdi", e);
        }
    }
}