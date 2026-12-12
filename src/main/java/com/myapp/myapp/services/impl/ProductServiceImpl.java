package com.myapp.myapp.services.impl;

import com.myapp.myapp.dtos.ProductDtos.ProductCreateDto;
import com.myapp.myapp.dtos.ProductDtos.ProductDto;
import com.myapp.myapp.dtos.ProductDtos.ProductUpdateDto;
import com.myapp.myapp.models.Product;
import com.myapp.myapp.repositories.OrderItemRepository;
import com.myapp.myapp.repositories.ProductRepository;
import com.myapp.myapp.services.CloudinaryService;
import com.myapp.myapp.services.ProductService;
// SİLİNDİ: import jakarta.transaction.Transactional;
// SƏBƏB: layihənin qalan hissəsi Spring-in @Transactional-ından istifadə edir.
import jakarta.persistence.EntityNotFoundException;
import lombok.extern.slf4j.Slf4j;
import org.modelmapper.ModelMapper;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Set;

@Service
@Slf4j
public class ProductServiceImpl implements ProductService {

    // ƏLAVƏ EDİLDİ (S-07): icazə verilən şəkil tipləri
    private static final Set<String> ALLOWED_IMAGE_TYPES = Set.of(
            "image/jpeg", "image/png", "image/webp", "image/gif"
    );

    private final ProductRepository productRepository;
    private final OrderItemRepository orderItemRepository; // ƏLAVƏ EDİLDİ (F-01)
    private final ModelMapper modelMapper;
    private final CloudinaryService cloudinaryService;

    public ProductServiceImpl(
            ProductRepository productRepository,
            OrderItemRepository orderItemRepository, // ƏLAVƏ EDİLDİ
            ModelMapper modelMapper,
            CloudinaryService cloudinaryService
    ) {
        this.productRepository = productRepository;
        this.orderItemRepository = orderItemRepository;
        this.modelMapper = modelMapper;
        this.cloudinaryService = cloudinaryService;
    }

    @Override
    @Cacheable(value = "products")
    public List<ProductDto> getAllProducts() {

        return productRepository.findAll()
                .stream()
                .map(product -> modelMapper.map(product, ProductDto.class))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public ProductDto getProductsId(Long id) {

        // DÜZƏLDİLDİ: RuntimeException əvəzinə EntityNotFoundException (daha dəqiq)
        Product product = productRepository.findById(id)
                .orElseThrow(() ->
                        new EntityNotFoundException("Məhsul tapılmadı: ID " + id)
                );

        return modelMapper.map(product, ProductDto.class);
    }

    @Override
    @CacheEvict(value = "products", allEntries = true)
    public boolean createProducts(
            ProductCreateDto productCreateDto,
            MultipartFile image
    ) {

        Product existingProduct =
                productRepository.findByNameIgnoreCase(productCreateDto.getName());

        if (existingProduct != null) {
            return false;
        }

        if (image == null || image.isEmpty()) {
            return false;
        }

        // ƏLAVƏ EDİLDİ (S-07): şəkil serverdə yoxlanılır.
        // Yanlışdırsa IllegalArgumentException atılır, controller konkret mesaj göstərir.
        validateImage(image);

        String photoUrl = null;

        try {

            photoUrl = cloudinaryService.uploadImage(image);

            Product product =
                    modelMapper.map(productCreateDto, Product.class);

            product.setPhotoUrl(photoUrl);

            productRepository.save(product);

            log.info(
                    "Məhsul uğurla yaradıldı. name={}",
                    product.getName()
            );

            return true;

        } catch (Exception e) {

            // ƏLAVƏ EDİLDİ: şəkil yüklənib, amma DB-yə yazılmayıbsa, "yetim" şəkil Cloudinary-də qalmasın
            if (photoUrl != null) {
                safeDeleteImage(photoUrl);
            }

            log.error(
                    "Məhsul yaradılarkən xəta baş verdi. name={}",
                    productCreateDto.getName(),
                    e
            );

            return false;
        }
    }

    @Override
    @Transactional(readOnly = true)
    public ProductUpdateDto findProductById(Long id) {

        Product product = productRepository.findById(id)
                .orElseThrow(() ->
                        new EntityNotFoundException("Məhsul tapılmadı: ID " + id)
                );

        return modelMapper.map(product, ProductUpdateDto.class);
    }

    @Override
    @Transactional
    @CacheEvict(value = "products", allEntries = true)
    public boolean updateProducts(
            ProductUpdateDto productUpdateDto,
            Long id,
            MultipartFile image
    ) {

        Product product = productRepository.findById(id)
                .orElse(null);

        if (product == null) {
            return false;
        }

        if (!product.getName().equalsIgnoreCase(productUpdateDto.getName())) {

            Product existingProduct =
                    productRepository.findByNameIgnoreCase(
                            productUpdateDto.getName()
                    );

            if (existingProduct != null) {
                return false;
            }
        }

        // ƏLAVƏ EDİLDİ (S-07): yeni şəkil seçilibsə serverdə yoxlanılır
        boolean hasNewImage = image != null && !image.isEmpty();
        if (hasNewImage) {
            validateImage(image);
        }

        final String oldPhotoUrl = product.getPhotoUrl();
        String newPhotoUrl = null;

        try {

            // Yeni şəkil əvvəl yüklənir, köhnə hələ silinmir.
            if (hasNewImage) {
                newPhotoUrl = cloudinaryService.uploadImage(image);
            }

            // SİLİNDİ: modelMapper.map(productUpdateDto, product);
            // SƏBƏB (F-04): ModelMapper DTO-dakı id-ni də entity-nin üzərinə yazırdı.
            // Hidden id null/dəyişdirilmiş gələndə "identifier altered" xətası verirdi.
            // ƏVƏZİNƏ: yalnız lazım olan sahələr əl ilə köçürülür, id toxunulmaz qalır.
            product.setName(productUpdateDto.getName());
            product.setDescription(productUpdateDto.getDescription());
            product.setPrice(productUpdateDto.getPrice());
            product.setPreparationTime(productUpdateDto.getPreparationTime());
            product.setCategory(productUpdateDto.getCategory());

            if (newPhotoUrl != null) {
                product.setPhotoUrl(newPhotoUrl);
            }

            productRepository.save(product);

            // DÜZƏLDİLDİ (F-13): köhnə şəkil artıq transaction commit olandan SONRA silinir.
            // Commit uğursuz olarsa (rollback), əksinə, yeni yüklənən şəkil silinir.
            final String uploadedUrl = newPhotoUrl;
            if (uploadedUrl != null) {
                afterTransaction(
                        () -> {
                            if (oldPhotoUrl != null && !oldPhotoUrl.isBlank()) {
                                safeDeleteImage(oldPhotoUrl);
                            }
                        },
                        () -> safeDeleteImage(uploadedUrl)
                );
            }

            log.info(
                    "Məhsul uğurla yeniləndi. ID={}",
                    id
            );

            return true;

        } catch (Exception e) {

            // Yeni şəkil yüklənib, amma sonrakı mərhələdə xəta baş veribsə, onu silirik.
            if (newPhotoUrl != null) {
                safeDeleteImage(newPhotoUrl);
            }

            log.error(
                    "Məhsul yenilənərkən xəta baş verdi. ID={}",
                    id,
                    e
            );

            return false;
        }
    }

    @Override
    @Transactional
    @CacheEvict(value = "products", allEntries = true)
    public boolean deleteProducts(Long id) {

        Product product = productRepository.findById(id)
                .orElse(null);

        if (product == null) {
            return false;
        }

        // ƏLAVƏ EDİLDİ (F-01): sifarişlərdə istifadə olunan məhsul silinmir.
        // Əvvəl: şəkil Cloudinary-dən silinirdi, sonra FK xətası commit-də 500 verirdi,
        // məhsul qalırdı, amma şəkli itirdi.
        if (orderItemRepository.existsByProductId(id)) {
            log.warn("Məhsul sifarişlərdə istifadə olunur, silinmədi. ID={}", id);
            throw new IllegalStateException(
                    "Bu məhsul əvvəlki sifarişlərdə istifadə olunub, ona görə silinə bilməz."
            );
        }

        try {

            final String photoUrl = product.getPhotoUrl();

            productRepository.delete(product);

            // DÜZƏLDİLDİ (F-01): şəkil yalnız DB silmə commit olunandan SONRA silinir.
            if (photoUrl != null && !photoUrl.isBlank()) {
                afterTransaction(
                        () -> safeDeleteImage(photoUrl),
                        () -> { } // rollback olarsa şəkilə toxunmuruq
                );
            }

            log.info(
                    "Məhsul uğurla silindi. ID={}",
                    id
            );

            return true;

        } catch (Exception e) {

            log.error(
                    "Məhsul silinərkən xəta baş verdi. ID={}",
                    id,
                    e
            );

            return false;
        }
    }

    @Override
    public List<ProductDto> searchProducts(String keyword) {

        if (keyword == null || keyword.isBlank()) {
            return getAllProducts();
        }

        String trimmedKeyword = keyword.trim();

        return productRepository
                .findByNameContainingIgnoreCaseOrDescriptionContainingIgnoreCaseOrCategoryContainingIgnoreCase(
                        trimmedKeyword,
                        trimmedKeyword,
                        trimmedKeyword
                )
                .stream()
                .map(product -> modelMapper.map(product, ProductDto.class))
                .toList();
    }

    @Override
    public long countProducts() {
        return productRepository.count();
    }

    // ƏLAVƏ EDİLDİ (S-07): serverdə şəkil yoxlaması.
    // 1) Content-Type icazə verilənlərdən biri olmalıdır.
    // 2) Faylın ilk baytları (magic bytes) həqiqətən şəkil formatına uyğun olmalıdır,
    //    çünki Content-Type başlığını istənilən kəs saxtalaşdıra bilər.
    private void validateImage(MultipartFile image) {

        String contentType = image.getContentType();

        if (contentType == null || !ALLOWED_IMAGE_TYPES.contains(contentType.toLowerCase())) {
            throw new IllegalArgumentException(
                    "Yalnız JPG, PNG, WEBP və ya GIF şəkilləri yüklənə bilər."
            );
        }

        try (InputStream in = image.getInputStream()) {

            byte[] h = in.readNBytes(12);

            boolean jpeg = h.length >= 3
                    && (h[0] & 0xFF) == 0xFF && (h[1] & 0xFF) == 0xD8 && (h[2] & 0xFF) == 0xFF;

            boolean png = h.length >= 8
                    && (h[0] & 0xFF) == 0x89 && h[1] == 'P' && h[2] == 'N' && h[3] == 'G';

            boolean gif = h.length >= 6
                    && h[0] == 'G' && h[1] == 'I' && h[2] == 'F' && h[3] == '8';

            boolean webp = h.length >= 12
                    && h[0] == 'R' && h[1] == 'I' && h[2] == 'F' && h[3] == 'F'
                    && h[8] == 'W' && h[9] == 'E' && h[10] == 'B' && h[11] == 'P';

            if (!(jpeg || png || gif || webp)) {
                throw new IllegalArgumentException(
                        "Fayl şəkil formatında deyil. Zəhmət olmasa düzgün şəkil seçin."
                );
            }

        } catch (IOException e) {
            throw new IllegalArgumentException("Şəkil faylı oxuna bilmədi.");
        }
    }

    // ƏLAVƏ EDİLDİ: transaction bitəndən sonra işləyir.
    // commit olarsa onCommit, rollback olarsa onRollback çağırılır.
    // Aktiv transaction yoxdursa onCommit dərhal işləyir.
    private void afterTransaction(Runnable onCommit, Runnable onRollback) {

        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCompletion(int status) {
                    if (status == STATUS_COMMITTED) {
                        onCommit.run();
                    } else {
                        onRollback.run();
                    }
                }
            });
        } else {
            onCommit.run();
        }
    }

    // Cloudinary xətası əsas əməliyyatı pozmasın, yalnız loglanır
    private void safeDeleteImage(String photoUrl) {
        try {
            cloudinaryService.deleteImage(photoUrl);
        } catch (Exception e) {
            log.error("Cloudinary şəklini silmək alınmadı. url={}", photoUrl, e);
        }
    }
}