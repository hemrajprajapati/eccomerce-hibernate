package com.ecommerce.services;

import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.logging.Level;
import java.util.logging.Logger;

import com.ecommerce.dto.auth.UserResponseDto;
import com.ecommerce.dto.common.DashboardResponseDto;
import com.ecommerce.dto.order.OrderResponseDto;
import com.ecommerce.models.auth.UserType;
import com.ecommerce.models.payment.PaymentMethod;
import com.ecommerce.services.serviceInterfaces.DashboardServiceInterface;
import com.ecommerce.services.serviceInterfaces.OrderServiceInterface;
import com.ecommerce.services.serviceInterfaces.ProductServiceInterface;
import com.ecommerce.services.serviceInterfaces.UserServiceInterface;
import com.ecommerce.util.ParallelQueries;

/** {@link DashboardServiceInterface} running its queries in parallel. */
public class DashboardService implements DashboardServiceInterface {

    private static final Logger LOG = Logger.getLogger(DashboardService.class.getName());
    /** Longer than elsewhere: a wide date range loads many orders. */
    private static final int TIMEOUT_SECONDS = 10;
    private static final int RECENT_ORDERS = 8;
    private static final int RECENT_USERS = 5;

    private final UserServiceInterface userService;
    private final OrderServiceInterface orderService;
    private final ProductServiceInterface productService;
    private final ExecutorService executor;

    public DashboardService() {
        this(new UserService(), new OrderService(), new ProductService(), ParallelQueries.executor());
    }

    public DashboardService(UserServiceInterface userService, OrderServiceInterface orderService,
                            ProductServiceInterface productService, ExecutorService executor) {
        this.userService = userService;
        this.orderService = orderService;
        this.productService = productService;
        this.executor = executor;
    }

    @Override
    public DashboardResponseDto getDashboard(LocalDateTime from, LocalDateTime to, PaymentMethod method) {
        CompletableFuture<List<OrderResponseDto>> ordersFuture = CompletableFuture.supplyAsync(
                () -> orderService.findForReport(from, to), executor);
        CompletableFuture<Long> endUserCountFuture = CompletableFuture.supplyAsync(
                () -> userService.countByUserType(UserType.END_USER), executor);
        CompletableFuture<Long> adminCountFuture = CompletableFuture.supplyAsync(
                () -> userService.countByUserType(UserType.ADMIN), executor);
        CompletableFuture<Long> staffCountFuture = CompletableFuture.supplyAsync(userService::countStaff, executor);
        CompletableFuture<Long> newUsersFuture = CompletableFuture.supplyAsync(
                () -> userService.countRegisteredSince(LocalDateTime.now().minusDays(7)), executor);
        CompletableFuture<Long> productCountFuture = CompletableFuture.supplyAsync(productService::count, executor);
        CompletableFuture<List<UserResponseDto>> recentUsersFuture = CompletableFuture.supplyAsync(
                () -> userService.findRecent(RECENT_USERS), executor)
                .exceptionally(_exception -> { // only a side list: show the rest of the dashboard without it
                    LOG.log(Level.WARNING, "Could not load the newest users for the dashboard", _exception);
                    return List.of();
                });

        ParallelQueries.awaitAll(TIMEOUT_SECONDS, ordersFuture, endUserCountFuture, adminCountFuture,
                staffCountFuture, newUsersFuture, productCountFuture, recentUsersFuture);

        List<OrderResponseDto> orders = orderService.filterByPayment(ordersFuture.join(), method, null);
        return new DashboardResponseDto(endUserCountFuture.join(), adminCountFuture.join(), staffCountFuture.join(),
                newUsersFuture.join(), productCountFuture.join(), orderService.calculateStats(orders),
                orders.stream().limit(RECENT_ORDERS).toList(), recentUsersFuture.join());
    }
}
