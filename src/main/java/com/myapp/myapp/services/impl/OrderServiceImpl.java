package com.myapp.myapp.services.impl;

import com.myapp.myapp.dtos.OrderCreateDto;
import com.myapp.myapp.dtos.OrderDto;
import com.myapp.myapp.dtos.OrderItemDto;
import com.myapp.myapp.models.DeliveryType; // ƏLAVƏ EDİLDİ
import com.myapp.myapp.models.Order;
import com.myapp.myapp.models.OrderItem;
import com.myapp.myapp.models.OrderStatus;
import com.myapp.myapp.models.Product;
import com.myapp.myapp.repositories.OrderRepository;
import com.myapp.myapp.repositories.ProductRepository;
import com.myapp.myapp.services.EmailService;
import com.myapp.myapp.services.OrderService;
import jakarta.persistence.EntityNotFoundException;
import lombok.extern.slf4j.Slf4j;
// SİLİNDİ: import org.modelmapper.ModelMapper;
// SƏBƏB: mapToDto artıq əl ilə yazılıb, bu sinifdə ModelMapper istifadə olunmur
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.util.HtmlUtils;
import java.math.BigDecimal;
import java.util.List;
import java.util.stream.Collectors;

@Service
@Slf4j
public class OrderServiceImpl implements OrderService {

    private final OrderRepository orderRepository;
    private final ProductRepository productRepository;
    // SİLİNDİ: private final ModelMapper modelMapper;
    private final EmailService emailService;

    @Value("${admin.email.recipient}")
    private String adminEmailRecipient;

    public OrderServiceImpl(
            OrderRepository orderRepository,
            ProductRepository productRepository,
            // SİLİNDİ: ModelMapper modelMapper,
            EmailService emailService
    ) {
        this.orderRepository = orderRepository;
        this.productRepository = productRepository;
        // SİLİNDİ: this.modelMapper = modelMapper;
        this.emailService = emailService;
    }

    /**
     * Order obyektini OrderDto-ya çevirir
     * Order.status enum tipindədir
     * OrderDto.status isə String tipindədir
     * Buna görə statusun Azərbaycanca label dəyərini ayrıca təyin edirik
     */
    // SİLİNDİ: OrderDto dto = modelMapper.map(order, OrderDto.class);
    // SƏBƏB: OrderItem-də həm öz price/productName, həm də product.price/product.name var.
    // ModelMapper OrderItemDto-dakı price və productName üçün hansını seçəcəyini bilmirdi
    // (ConfigurationException) və createOrder sifariş yaratmırdı.
    // DÜZƏLDİLDİ: çevirmə əl ilə aparılır.
    private OrderDto mapToDto(Order order) {
        OrderDto dto = new OrderDto();

        dto.setId(order.getId());
        dto.setCustomerName(order.getCustomerName());
        dto.setCustomerEmail(order.getCustomerEmail());
        dto.setCustomerPhone(order.getCustomerPhone());
        dto.setTotalAmount(order.getTotalAmount());
        dto.setOrderDate(order.getOrderDate());
        dto.setPaymentMethod(order.getPaymentMethod());

        if (order.getStatus() != null) {
            dto.setStatus(order.getStatus().getLabel());
        }

        // çatdırılma / götürmə məlumatı (enum əvəzinə Azərbaycanca label)
        if (order.getDeliveryType() != null) {
            dto.setDeliveryType(order.getDeliveryType().getLabel());
        }
        dto.setDeliveryAddress(order.getDeliveryAddress());
        dto.setNote(order.getNote());

        // sifariş məhsulları. price və productName sifariş anındakı snapshot-dır
        // (məhsulun sonradan dəyişən cari qiyməti/adı yox)
        dto.setOrderItems(
                order.getOrderItems().stream().map(item -> {
                    OrderItemDto itemDto = new OrderItemDto();
                    itemDto.setProductId(item.getProduct() != null ? item.getProduct().getId() : null);
                    itemDto.setProductName(item.getProductName());
                    itemDto.setQuantity(item.getQuantity());
                    itemDto.setPrice(item.getPrice());
                    return itemDto;
                }).toList()
        );

        return dto;
    }
    /**
     * String status dəyərini OrderStatus enum-una çevirir.
     * Həm Azərbaycanca label qəbul edir:
     * "Hazırlanır"
     * Həm də enum adı qəbul edir:
     * "PENDING"
     */
    private OrderStatus parseOrderStatus(String status) {

        if (status == null || status.isBlank()) {
            throw new IllegalArgumentException(
                    "Sifariş statusu boş ola bilməz."
            );
        }

        OrderStatus orderStatus = OrderStatus.fromLabel(status);

        if (orderStatus != null) {
            return orderStatus;
        }

        try {
            return OrderStatus.valueOf(status.trim().toUpperCase());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(
                    "Naməlum sifariş statusu: " + status
            );
        }
    }

    // istifadəçi mətnini HTML-ə təhlükəsiz çevirir
    private String esc(Object value) {
        return value == null ? "" : HtmlUtils.htmlEscape(String.valueOf(value));
    }

    // commit-dən sonra işlət; aktiv transaction yoxdursa dərhal işlət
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

    @Override
    @Transactional(readOnly = true)
    public List<OrderDto> getAllOrders() {
        return orderRepository.findAllByOrderByOrderDateDesc()
                .stream()
                .map(this::mapToDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public OrderDto getOrderById(Long id) {

        Order order = orderRepository.findById(id)
                .orElseThrow(() ->
                        new EntityNotFoundException(
                                "Sifariş tapılmadı, ID: " + id
                        )
                );

        return mapToDto(order);
    }

    @Override
    @Transactional
    public OrderDto createOrder(OrderCreateDto orderCreateDto) {

        Order order = new Order();

        order.setCustomerName(orderCreateDto.getCustomerName());
        order.setCustomerEmail(orderCreateDto.getCustomerEmail());
        order.setCustomerPhone(orderCreateDto.getCustomerPhone());
        order.setStatus(OrderStatus.PENDING);
        order.setPaymentMethod(orderCreateDto.getPaymentMethod());

        //  qəbul üsulu (çatdırılma / götürmə), ünvan və qeyd
        DeliveryType deliveryType = orderCreateDto.getDeliveryType();
        order.setDeliveryType(deliveryType);

        if (deliveryType == DeliveryType.DELIVERY) {
            // DTO-dakı @AssertTrue onsuz da yoxlayır, bu servis səviyyəsində ikinci qoruyucudur
            String address = orderCreateDto.getDeliveryAddress();
            if (address == null || address.isBlank()) {
                throw new IllegalArgumentException("Çatdırılma üçün ünvan daxil edilməlidir.");
            }
            order.setDeliveryAddress(address.trim());
        } else {
            // götürmədə ünvan saxlanmır
            order.setDeliveryAddress(null);
        }

        String note = orderCreateDto.getNote();
        order.setNote(note == null || note.isBlank() ? null : note.trim());

        BigDecimal totalAmount = BigDecimal.ZERO;

        for (OrderItemDto itemDto : orderCreateDto.getOrderItems()) {

            Product product = productRepository.findById(itemDto.getProductId())
                    .orElseThrow(() ->
                            new EntityNotFoundException(
                                    "Məhsul tapılmadı, ID: "
                                            + itemDto.getProductId()
                            ));
            OrderItem orderItem = new OrderItem();
            orderItem.setProduct(product);
            // Sifariş zamanı məhsulun adını snapshot kimi saxlayır
            orderItem.setProductName(product.getName());

            orderItem.setQuantity(itemDto.getQuantity());
            orderItem.setPrice(product.getPrice());

            order.addOrderItem(orderItem);

            BigDecimal itemTotal = product.getPrice()
                    .multiply(
                            BigDecimal.valueOf(itemDto.getQuantity())
                    );
            totalAmount = totalAmount.add(itemTotal);
        }
        order.setTotalAmount(totalAmount);
        Order savedOrder = orderRepository.save(order);
        runAfterCommit(() -> {
            sendOrderConfirmationEmail(savedOrder);
            // admin bildiriş alır
            sendAdminOrderNotification(savedOrder);
        });

        return mapToDto(savedOrder);
    }
    /**
     * Sifariş təsdiqi ilə bağlı e-poçt göndərir
     * E-poçt göndərilməsə belə
     * sifarişin yaradılması ləğv edilmir
     */
    private void sendOrderConfirmationEmail(Order order) {

        try {
            String subject = "Sifariş təsdiqi! #" + order.getId();

            // ƏLAVƏ EDİLDİ: müştəri qəbul üsulunu və ünvanı e-poçtda görür
            String deliveryLabel = order.getDeliveryType() == null
                    ? "" : order.getDeliveryType().getLabel();
            String addressLine = (order.getDeliveryAddress() == null || order.getDeliveryAddress().isBlank())
                    ? "" : "<b>Ünvan:</b> " + esc(order.getDeliveryAddress()) + "<br>";

            // müştəri adı escape olunur
            String body = String.format(
                    "Hörmətli %s,<br><br>"
                            + "Sifarişiniz (%s AZN) uğurla qəbul edildi. "
                            + "Tezliklə sizinlə əlaqə saxlayacağıq.<br><br>"
                            + "<b>Qəbul üsulu:</b> %s<br>"   // ƏLAVƏ EDİLDİ
                            + "%s"                           // ƏLAVƏ EDİLDİ (ünvan sətri, yalnız çatdırılmada)
                            + "Sifariş ID: %d",

                    esc(order.getCustomerName()),
                    esc(order.getTotalAmount()),
                    esc(deliveryLabel),
                    addressLine,
                    order.getId()
            );

            emailService.sendOrderConfirmationEmail(
                    order.getCustomerEmail(),
                    subject,
                    body
            );

        } catch (Exception e) {

            log.error(
                    "Sifariş təsdiqi e-poçtu göndərilərkən xəta baş verdi. "
                            + "Sifariş ID: {}",
                    order.getId(),
                    e
            );
        }
    }

    /**
     * Yeni sifariş yarananda admin-ə bildiriş e-poçtu göndərir
     * Bu, yuxarıdakı sendOrderConfirmationEmail-dən FƏRQLİDİR — o, müştəriyə
     * göndərir, bu isə admin.email.recipient-ə göndərir (ReservationServiceImpl-dəki
     * eyni məntiq və eyni konfiqurasiya açarı istifadə olunur)
     * E-poçt göndərilməsə belə, sifarişin yaradılması ləğv edilmir
     */
    private void sendAdminOrderNotification(Order order) {

        try {

            StringBuilder itemsHtml = new StringBuilder();
            for (OrderItem item : order.getOrderItems()) {
                //  məhsul adı escape olunur
                itemsHtml.append(String.format(
                        "%s x %d (%s AZN)<br>",
                        esc(item.getProductName()),
                        item.getQuantity(),
                        esc(item.getPrice())
                ));
            }

            final String subject = "Yeni sifariş: #" + order.getId();

            // müştəridən gələn bütün dəyərlər escape olunur
            // (itemsHtml artıq escape olunmuş hissələrdən yığılıb, ona görə yenidən escape olunmur)
            // DÜZƏLDİLDİ: qəbul üsulu, ünvan və qeyd admin e-poçtuna əlavə olundu
            final String body = String.format(
                    "<b>Müştəri:</b> %s<br>" +
                            "<b>Telefon:</b> %s<br>" +
                            "<b>E-poçt:</b> %s<br>" +
                            "<b>Qəbul üsulu:</b> %s<br>" +   // ƏLAVƏ EDİLDİ
                            "<b>Ünvan:</b> %s<br>" +          // ƏLAVƏ EDİLDİ
                            "<b>Qeyd:</b> %s<br>" +           // ƏLAVƏ EDİLDİ
                            "<b>Ödəniş üsulu:</b> %s<br>" +
                            "<b>Ümumi məbləğ:</b> %s AZN<br><br>" +
                            "<h3>Məhsullar:</h3>%s",

                    esc(order.getCustomerName()),
                    esc(order.getCustomerPhone()),
                    esc(order.getCustomerEmail()),
                    esc(order.getDeliveryType() == null ? null : order.getDeliveryType().getLabel()),
                    esc(order.getDeliveryAddress()),
                    esc(order.getNote()).replace("\r", "").replace("\n", "<br>"),
                    esc(order.getPaymentMethod()),
                    esc(order.getTotalAmount()),
                    itemsHtml
            );

            emailService.sendEmail(
                    adminEmailRecipient,
                    subject,
                    body
            );

        } catch (Exception e) {

            // E-poçt göndərilməsə belə, sifariş bazada qalır
            log.error(
                    "Adminə yeni sifariş e-poçtu göndərilərkən xəta baş verdi. Sifariş ID: {}",
                    order.getId(),
                    e
            );
        }
    }

    @Override
    @Transactional
    public OrderDto updateOrderStatus(Long id, String status) {

        Order order = orderRepository.findById(id)
                .orElseThrow(() ->
                        new EntityNotFoundException(
                                "Sifariş tapılmadı, ID: " + id
                        )
                );

        OrderStatus orderStatus = parseOrderStatus(status);

        order.setStatus(orderStatus);

        Order updatedOrder = orderRepository.save(order);

        return mapToDto(updatedOrder);
    }

    @Override
    @Transactional
    public OrderDto attachTransactionId(Long orderId, String transactionId) {

        Order order = orderRepository.findById(orderId)
                .orElseThrow(() ->
                        new EntityNotFoundException(
                                "Sifariş tapılmadı, ID: " + orderId
                        )
                );

        order.setTransactionId(transactionId);

        Order savedOrder = orderRepository.save(order);

        return mapToDto(savedOrder);
    }

    /** transactionId-yə görə sifariş tapılır, nəticəyə uyğun status
     * yenilənir. Callback ikinci dəfə gəlsə (provayderlər bəzən eyni
     * callback-i təkrar göndərir), status artıq PAID-dirsə təkrar dəyişmirik bu, "idempotency" təmin edir
     */
    @Override
    @Transactional
    public OrderDto confirmPaymentByTransactionId(String transactionId, boolean success) {

        Order order = orderRepository.findByTransactionId(transactionId)
                .orElseThrow(() ->
                        new EntityNotFoundException(
                                "Bu transactionId-yə uyğun sifariş tapılmadı: " + transactionId
                        )
                );

        if (order.getStatus() == OrderStatus.PAID) {
            log.info(
                    "Callback təkrar gəldi, sifariş artıq PAID statusundadır. Sifariş ID={}",
                    order.getId()
            );
            return mapToDto(order);
        }
        if (order.getStatus() != OrderStatus.PENDING
                && order.getStatus() != OrderStatus.FAILED) {
            log.warn(
                    "Callback ignor edildi, status dəyişdirilə bilməz. Sifariş ID={}, cari status={}",
                    order.getId(),
                    order.getStatus()
            );
            return mapToDto(order);
        }

        order.setStatus(success ? OrderStatus.PAID : OrderStatus.FAILED);

        Order savedOrder = orderRepository.save(order);

        log.info(
                "Ödəniş callback-i emal edildi. Sifariş ID={}, transactionId={}, yeni status={}",
                savedOrder.getId(),
                transactionId,
                savedOrder.getStatus()
        );
        return mapToDto(savedOrder);
    }

    @Override
    public Long countOrders() {
        return orderRepository.count();
    }

    @Override
    @Transactional(readOnly = true)
    public long countOrdersByStatus(OrderStatus status) {
        return orderRepository.countByStatus(status);
    }

    @Override
    @Transactional(readOnly = true)
    public BigDecimal getTotalRevenue() {
        // nağd sifariş DELIVERED olanda ödəniş alınmış hesab olunur.
        return orderRepository.sumTotalAmountByStatusIn(
                List.of(OrderStatus.PAID, OrderStatus.DELIVERED));
    }
}