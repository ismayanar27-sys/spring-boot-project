package com.myapp.myapp.services;

import com.cloudinary.Cloudinary;
import com.cloudinary.utils.ObjectUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class CloudinaryService {

    private final Cloudinary cloudinary;

    public String uploadImage(MultipartFile file) {
        try {
            // Şəkli Cloudinary-ə yükləmək və nəticəni Map olaraq almaq
            Map<?, ?> uploadResult = cloudinary.uploader().upload(file.getBytes(), ObjectUtils.emptyMap());
            //Yüklənmiş şəklin URL-ini qaytarmaq
            //secure_url istifadə olunur ki, HTTPS URL qaytarılsın.
            // secure_url yoxdursa NPE əvəzinə aydın xəta
            Object secureUrl = uploadResult.get("secure_url");
            if (secureUrl == null) {
                throw new RuntimeException("Cloudinary cavabında secure_url tapılmadı.");
            }
            return secureUrl.toString();
        } catch (IOException e) {
            // Yükləmə zamanı xəta baş verərsə, xətanı istisna kimi atmaq
            throw new RuntimeException("Şəkil yüklənərkən xəta baş verdi.", e);
        }
    }

    public void deleteImage(String photoUrl) {
        if (photoUrl != null && !photoUrl.isBlank()) {
            try {
                String publicId = extractPublicId(photoUrl);

                // public ID çıxarıla bilmirsə səhv şəkil silinməsin
                if (publicId == null || publicId.isBlank()) {
                    log.warn("Cloudinary public ID çıxarıla bilmədi, silmə atlandı. url={}", photoUrl);
                    return;
                }

                Map<?, ?> result = cloudinary.uploader().destroy(publicId, ObjectUtils.emptyMap());

                // Cloudinary "not found" və s. qaytararsa, bu loglanır
                Object status = result == null ? null : result.get("result");
                if (!"ok".equals(status)) {
                    log.warn("Cloudinary şəkli silmədi. publicId={}, result={}", publicId, status);
                }
            } catch (IOException e) {
                // Şəkil silinərkən xəta baş verərsə, onu istisna kimi yuxarı ötürürük.
                throw new RuntimeException("Şəkil silinərkən xəta baş verdi.", e);
            }
        }
    }

    //Cloudinary URL-dən public ID-ni düzgün çıxarmaq üçün istifadə olunur.
    // "/upload/" tapılmayanda null qaytarır, versiya seqmenti yalnız varsa silinir
    private String extractPublicId(String photoUrl) {

        int uploadIndex = photoUrl.indexOf("/upload/");
        if (uploadIndex == -1) {
            return null;
        }

        String publicId = photoUrl.substring(uploadIndex + "/upload/".length());

        // Query string varsa atılır
        int queryIndex = publicId.indexOf('?');
        if (queryIndex != -1) {
            publicId = publicId.substring(0, queryIndex);
        }
        // Versiya seqmenti (v1234567/) yalnız varsa silinir
        publicId = publicId.replaceFirst("^v\\d+/", "");

        int extensionIndex = publicId.lastIndexOf(".");

        if (extensionIndex != -1) {
            publicId = publicId.substring(0, extensionIndex);
        }

        return publicId;
    }
}