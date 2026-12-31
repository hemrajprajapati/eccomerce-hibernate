package com.ecommerce.services;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.function.Predicate;
import java.util.logging.Level;
import java.util.logging.Logger;

import com.ecommerce.dto.auth.UserResponseDto;
import com.ecommerce.dto.order.CheckoutDetailsResponseDto;
import com.ecommerce.dto.order.DeliveryAddressResponseDto;
import com.ecommerce.dto.order.OrderResponseDto;
import com.ecommerce.dto.order.OrderStatsResponseDto;
import com.ecommerce.dto.order.OrderStatusRequestDto;
import com.ecommerce.models.order.CustomerOrder;
import com.ecommerce.models.order.DeliveryAddress;
import com.ecommerce.models.order.OrderItem;
import com.ecommerce.models.order.OrderStatus;
import com.ecommerce.models.payment.PaymentMethod;
import com.ecommerce.models.payment.PaymentStatus;
import com.ecommerce.models.product.Product;
import com.ecommerce.repositories.OrderRepository;
import com.ecommerce.repositories.ProductRepository;
import com.ecommerce.repositories.UserRepository;
import com.ecommerce.repositories.interfaces.OrderRepositoryInterface;
import com.ecommerce.repositories.interfaces.ProductRepositoryInterface;
import com.ecommerce.repositories.interfaces.UserRepositoryInterface;
import com.ecommerce.services.serviceInterfaces.OrderNotifierInterface;
import com.ecommerce.services.serviceInterfaces.OrderServiceInterface;
import com.ecommerce.util.ParallelQueries;
import com.ecommerce.util.PricingConfig;
import com.ecommerce.util.Transactions;

/** {@link OrderServiceInterface} using the repositories. */
public class OrderService implements OrderServiceInterface {

    private static final Logger LOG = Logger.getLogger(OrderService.class.getName());
    private static final int TIMEOUT_SECONDS = 3;

    private final OrderRepositoryInterface orderRepository;
    private final ProductRepositoryInterface productRepository;
    private final OrderNotifierInterface orderNotifier;
    private final UserRepositoryInterface userRepository;
    private final ExecutorService executor;

    public OrderService() {
        this(new OrderRepository(), new ProductRepository(), new OrderNotifier(), new UserRepository(),
             ParallelQueries.executor());
    }

    public OrderService(OrderRepositoryInterface orderRepository, ProductRepositoryInterface productRepository,
                        OrderNotifierInterface orderNotifier, UserRepositoryInterface userRepository,
                        ExecutorService executor) {
        this.orderRepository = orderRepository;
        this.productRepository = productRepository;
        this.orderNotifier = orderNotifier;
        this.userRepository = userRepository;
        this.executor = executor;
    }

    @Override
    public Optional<OrderResponseDto> findForUser(long orderId, long userId) {
        return orderRepository.findForUser(orderId, userId);
    }

    @Override
    public List<OrderResponseDto> findByUser(long userId) {
        return orderRepository.findByUser(userId);
    }

    @Override
    public List<OrderResponseDto> findForReport(LocalDateTime from, LocalDateTime to) {
        return orderRepository.findForReport(from, to);
    }

    @Override
    public List<OrderResponseDto> filterByView(List<OrderResponseDto> orders, OrderView view, OrderStatus status) {
        return orders.stream()
                .filter(view::matches)
                .filter(_orderResponseDto -> status == null || _orderResponseDto.getStatus() == status)
                .toList();
    }

    @Override
    public List<OrderResponseDto> filterByPayment(List<OrderResponseDto> orders, PaymentMethod method,
                                                  PaymentStatus paymentStatus) {
        return orders.stream()
                .filter(_orderResponseDto -> method == null || _orderResponseDto.getPaymentMethod() == method)
                .filter(_orderResponseDto -> paymentStatus == null
                        || _orderResponseDto.getPaymentStatus() == paymentStatus)
                .toList();
    }

    @Override
    public OrderStatsResponseDto calculateStats(List<OrderResponseDto> orders) {
        Predicate<OrderResponseDto> live = _orderResponseDto -> _orderResponseDto.getStatus() != OrderStatus.CANCELLED;
        Predicate<OrderResponseDto> paid = OrderResponseDto::isPaid;
        Predicate<OrderResponseDto> cod = OrderResponseDto::isCashOnDelivery;
        Predicate<OrderResponseDto> pendingLive = live.and(paid.negate());

        BigDecimal revenue = sum(orders, live);
        long billable = count(orders, live);
        BigDecimal avgOrder;
        if (billable == 0) {
            avgOrder = BigDecimal.ZERO;
        } else {
            avgOrder = revenue.divide(BigDecimal.valueOf(billable), 2, RoundingMode.HALF_UP);
        }
        int itemsSold = orders.stream().filter(live).mapToInt(OrderResponseDto::getItemCount).sum();

        Map<String, Long> statusCounts = new LinkedHashMap<>();
        for (OrderStatus _orderStatus : OrderStatus.values()) {
            statusCounts.put(_orderStatus.name(),
                    count(orders, _orderResponseDto -> _orderResponseDto.getStatus() == _orderStatus));
        }
        Map<String, Long> viewCounts = new LinkedHashMap<>();
        for (OrderView _orderView : OrderView.values()) {
            viewCounts.put(_orderView.getKey(), count(orders, _orderView::matches));
        }
        return new OrderStatsResponseDto(orders.size(), revenue, avgOrder, itemsSold,
                count(orders, paid), sum(orders, paid), sum(orders, paid.and(cod.negate())), sum(orders, paid.and(cod)),
                count(orders, pendingLive.and(cod)), sum(orders, pendingLive.and(cod)),
                count(orders, pendingLive.and(cod.negate())), statusCounts, viewCounts);
    }

    private static long count(List<OrderResponseDto> orders, Predicate<OrderResponseDto> which) {
        return orders.stream().filter(which).count();
    }

    private static BigDecimal sum(List<OrderResponseDto> orders, Predicate<OrderResponseDto> which) {
        return orders.stream().filter(which).map(OrderResponseDto::getTotalAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    @Override
    public CheckoutDetailsResponseDto findCheckoutDetails(UserResponseDto _user) {
        CompletableFuture<DeliveryAddressResponseDto> lastAddressFuture = CompletableFuture.supplyAsync(
                () -> orderRepository.findLastAddress(_user.getId()).orElse(null), executor)
                .exceptionally(_exception -> { // only prefills the form: the customer can type the address
                    LOG.log(Level.WARNING, "Could not load the last address of user " + _user.getId(), _exception);
                    return null;
                });
        CompletableFuture<String> verifiedPhoneFuture = CompletableFuture.supplyAsync(
                () -> userRepository.findVerifiedPhone(_user.getId()).orElse(null), executor);

        ParallelQueries.awaitAll(TIMEOUT_SECONDS, lastAddressFuture, verifiedPhoneFuture);

        return new CheckoutDetailsResponseDto(prefillAddress(lastAddressFuture.join(), _user),
                verifiedPhoneFuture.join());
    }

    /** The last address, or else the user's name and email. */
    private static DeliveryAddressResponseDto prefillAddress(DeliveryAddressResponseDto _lastAddress,
                                                             UserResponseDto _user) {
        if (_lastAddress == null) {
            return DeliveryAddressResponseDto.fromEntity(
                    new DeliveryAddress(_user.getFullName(), "", _user.getEmail(), "", "", ""));
        } else if (_lastAddress.getEmail() == null || _lastAddress.getEmail().isBlank()) {
            return DeliveryAddressResponseDto.fromEntity(new DeliveryAddress(_lastAddress.getFullName(),
                    _lastAddress.getPhone(), _user.getEmail(), _lastAddress.getAddressLine(), _lastAddress.getCity(),
                    _lastAddress.getPincode()));
        } else {
            return _lastAddress;
        }
    }

    @Override
    public boolean isCodAllowed(OrderResponseDto _orderResponseDto) {
        return _orderResponseDto.getTotalAmount().compareTo(PricingConfig.current().getCodMaxAmount()) <= 0;
    }

    @Override
    public StatusChange updateStatus(OrderStatusRequestDto _orderStatusRequestDto, String baseUrl)
            throws ValidationException {
        if (_orderStatusRequestDto.orderId() == null || _orderStatusRequestDto.newStatus() == null) {
            throw new ValidationException("Please choose an order and a valid status.");
        }
        long orderId = _orderStatusRequestDto.orderId();
        OrderStatus newStatus = _orderStatusRequestDto.newStatus();
        StatusChange _statusChange = Transactions.run(() -> {
            CustomerOrder _customerOrder = orderRepository.findByIdForUpdate(orderId).orElse(null);
            if (_customerOrder == null) {
                return new StatusChange(false, false, 0, false, "Order #" + orderId + " was not found.");
            }
            if (_customerOrder.getStatus() == newStatus) {
                return new StatusChange(true, false, 0, false, null);
            }
            if (_customerOrder.getStatus() == OrderStatus.CANCELLED) {
                return new StatusChange(false, false, 0, false,
                        "Order #" + orderId + " is cancelled and its items are back in stock, so it can't be reopened. "
                                + "Ask the customer to place a new order.");
            }
            int restocked = 0;
            if (newStatus == OrderStatus.CANCELLED) {
                List<OrderItem> items = new ArrayList<>(_customerOrder.getItems());
                items.sort(Comparator.comparing(_orderItem -> _orderItem.getProduct().getId())); // same lock order everywhere
                for (OrderItem item : items) {
                    Product _product = productRepository.findByIdForUpdate(item.getProduct().getId()).orElseThrow();
                    _product.setStockQuantity(_product.getStockQuantity() + item.getQuantity());
                    restocked += item.getQuantity();
                }
            }
            _customerOrder.setStatus(newStatus);
            boolean collected = false;
            if ((newStatus == OrderStatus.DELIVERED || newStatus == OrderStatus.PAID)
                    && _customerOrder.getPaymentMethod() == PaymentMethod.COD && !_customerOrder.isPaid()) {
                _customerOrder.setPaymentStatus(PaymentStatus.PAID);
                _customerOrder.setPaidAt(LocalDateTime.now());
                collected = true;
            }
            boolean refundNeeded = newStatus == OrderStatus.CANCELLED && _customerOrder.isPaid();
            return new StatusChange(true, collected, restocked, refundNeeded, null);
        });
        if (_statusChange.codPaymentCollected()) { // after the commit, so the email shows the stored state
            orderNotifier.notify(orderId, OrderNotifierInterface.Event.COD_PAYMENT_COLLECTED, baseUrl);
        }
        return _statusChange;
    }

    @Override
    public PaymentResult recordOnlinePayment(String razorpayOrderId, String paymentId, Long userId, Long amountPaise) {
        return Transactions.run(() -> {
            CustomerOrder _customerOrder = orderRepository.findByRazorpayOrderIdForUpdate(razorpayOrderId).orElse(null);
            if (_customerOrder == null || (userId != null && !_customerOrder.getUser().getId().equals(userId))) {
                return new PaymentResult(PaymentOutcome.NOT_FOUND, null);
            }
            if (_customerOrder.isPaid()) {
                return new PaymentResult(PaymentOutcome.ALREADY_PAID, _customerOrder.getId());
            }
            if (amountPaise != null && amountPaise != _customerOrder.getAmountInPaise()) {
                return new PaymentResult(PaymentOutcome.AMOUNT_MISMATCH, _customerOrder.getId());
            }
            // Money was received online even if the customer had meanwhile switched to COD.
            _customerOrder.setPaymentMethod(PaymentMethod.ONLINE);
            _customerOrder.setPaymentStatus(PaymentStatus.PAID);
            _customerOrder.setRazorpayPaymentId(paymentId);
            _customerOrder.setPaidAt(LocalDateTime.now());
            if (_customerOrder.getStatus() == OrderStatus.CANCELLED) {
                return new PaymentResult(PaymentOutcome.RECORDED_NEEDS_REFUND, _customerOrder.getId());
            }
            if (_customerOrder.getStatus() == OrderStatus.PENDING) {
                _customerOrder.setStatus(OrderStatus.PAID);
            }
            return new PaymentResult(PaymentOutcome.RECORDED, _customerOrder.getId());
        });
    }

    @Override
    public String attachRazorpayOrder(long orderId, String razorpayOrderId) {
        return Transactions.run(() -> {
            orderRepository.setRazorpayOrderIdIfAbsent(orderId, razorpayOrderId);
            return orderRepository.findRazorpayOrderId(orderId);
        });
    }

    @Override
    public boolean switchToCashOnDelivery(long orderId, long userId) {
        return orderRepository.switchToCashOnDelivery(orderId, userId);
    }
}
