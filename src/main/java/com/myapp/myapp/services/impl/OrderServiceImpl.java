package com.myapp.myapp.services.impl;

import com.myapp.myapp.dtos.OrderCreateDto;
import com.myapp.myapp.dtos.OrderDto;
import com.myapp.myapp.dtos.OrderItemDto;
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
import org.modelmapper.ModelMapper;
import org.springframework.beans.factory.annotation.Value; // admin e-poçtu üçün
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
    private final ModelMapper modelMapper;
    private final EmailService emailService;

    // SİLİNDİ: @Value("${admin.email.recipient:ismayanar27@gmail.com}")
    // SƏBƏB (S-06): şəxsi e-poçt kodda default olaraq qalmamalıdır.
    // ADMIN_EMAIL təyin olunmayıbsa tətbiq başlayanda xəta verəcək.
    @Value("${admin.email.recipient}")
    private String adminEmailRecipient;

    public OrderServiceImpl(
            OrderRepository orderRepository,
            ProductRepository productRepository,
            ModelMapper modelMapper,
            EmailService emailService
    ) {
        this.orderRepository = orderRepository;
        this.productRepository = productRepository;
        this.modelMapper = modelMapper;
        this.emailService = emailService;
    }

    /**
     * Order obyektini OrderDto-ya çevirir.
     *
     * Order.status enum tipindədir,
     * OrderDto.status isə String tipindədir.
     * Buna görə statusun Azərbaycanca label dəyərini ayrıca təyin edirik.
     */
    private OrderDto mapToDto(Order order) {
        OrderDto dto = modelMapper.map(order, OrderDto.class);

        if (order.getStatus() != null) {
            dto.setStatus(order.getStatus().getLabel());
        }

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

    // (S-01): istifadəçi mətnini HTML-ə təhlükəsiz çevirir
    private String esc(Object value) {
        return value == null ? "" : HtmlUtils.htmlEscape(String.valueOf(value));
    }

    // (E-01): commit-dən sonra işlət; aktiv transaction yoxdursa dərhal işlət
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
        //  (E-06): N+1 olmadan, ən yeni sifariş yuxarıda.
        // (OrderRepository-də findAllByOrderByOrderDateDesc() metodu lazımdır)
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

            // Order ilə OrderItem arasındakı əlaqəni düzgün qurur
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

            // DÜZƏLDİLDİ (S-01): müştəri adı escape olunur
            String body = String.format(
                    "Hörmətli %s,<br><br>"
                            + "Sifarişiniz (%s AZN) uğurla qəbul edildi. "
                            + "Tezliklə sizinlə əlaqə saxlayacağıq.<br><br>"
                            + "Sifariş ID: %d",

                    esc(order.getCustomerName()),
                    esc(order.getTotalAmount()),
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
                // (S-01): məhsul adı escape olunur
                itemsHtml.append(String.format(
                        "%s x %d (%s AZN)<br>",
                        esc(item.getProductName()),
                        item.getQuantity(),
                        esc(item.getPrice())
                ));
            }

            final String subject = "Yeni sifariş: #" + order.getId();

            // (S-01): müştəridən gələn bütün dəyərlər escape olunur
            // (itemsHtml artıq escape olunmuş hissələrdən yığılıb, ona görə yenidən escape olunmur)
            final String body = String.format(
                    "<b>Müştəri:</b> %s<br>" +
                            "<b>Telefon:</b> %s<br>" +
                            "<b>E-poçt:</b> %s<br>" +
                            "<b>Ödəniş üsulu:</b> %s<br>" +
                            "<b>Ümumi məbləğ:</b> %s AZN<br><br>" +
                            "<h3>Məhsullar:</h3>%s",

                    esc(order.getCustomerName()),
                    esc(order.getCustomerPhone()),
                    esc(order.getCustomerEmail()),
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

        // (S-03): callback yalnız PENDING və ya FAILED sifarişin statusunu dəyişə bilər.
        // Əvvəl: gecikmiş/təkrar callback DELIVERED və ya CANCELLED sifarişi
        // yenidən PAID/FAILED edə bilərdi və gəlir hesabatı pozulurdu.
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
        return orderRepository.sumTotalAmountByStatus(OrderStatus.PAID);
    }

}