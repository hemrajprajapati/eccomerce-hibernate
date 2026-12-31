package com.ecommerce.services;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.ecommerce.dto.order.CartItemResponseDto;
import com.ecommerce.dto.order.CartLineResponseDto;
import com.ecommerce.dto.order.CartRequestDto;
import com.ecommerce.dto.order.CartResponseDto;
import com.ecommerce.dto.order.CheckoutRequestDto;
import com.ecommerce.dto.order.OrderResponseDto;
import com.ecommerce.models.order.Cart;
import com.ecommerce.models.order.CartItem;
import com.ecommerce.models.order.CartOwner;
import com.ecommerce.models.order.CustomerOrder;
import com.ecommerce.models.order.DeliveryAddress;
import com.ecommerce.models.payment.PaymentMethod;
import com.ecommerce.models.payment.PaymentStatus;
import com.ecommerce.models.product.Product;
import com.ecommerce.repositories.CartRepository;
import com.ecommerce.repositories.OrderRepository;
import com.ecommerce.repositories.ProductRepository;
import com.ecommerce.repositories.UserRepository;
import com.ecommerce.repositories.interfaces.CartRepositoryInterface;
import com.ecommerce.repositories.interfaces.OrderRepositoryInterface;
import com.ecommerce.repositories.interfaces.ProductRepositoryInterface;
import com.ecommerce.repositories.interfaces.UserRepositoryInterface;
import com.ecommerce.services.serviceInterfaces.CartServiceInterface;
import com.ecommerce.services.serviceInterfaces.OrderNotifierInterface;
import com.ecommerce.util.PricingConfig;
import com.ecommerce.util.RazorpayClient;
import com.ecommerce.util.Transactions;

/** {@link CartServiceInterface} using the repositories. */
public class CartService implements CartServiceInterface {

    private final CartRepositoryInterface cartRepository;
    private final ProductRepositoryInterface productRepository;
    private final OrderRepositoryInterface orderRepository;
    private final UserRepositoryInterface userRepository;
    private final OrderNotifierInterface orderNotifier;

    public CartService() {
        this(new CartRepository(), new ProductRepository(), new OrderRepository(), new UserRepository(),
             new OrderNotifier());
    }

    public CartService(CartRepositoryInterface cartRepository, ProductRepositoryInterface productRepository,
                       OrderRepositoryInterface orderRepository, UserRepositoryInterface userRepository,
                       OrderNotifierInterface orderNotifier) {
        this.cartRepository = cartRepository;
        this.productRepository = productRepository;
        this.orderRepository = orderRepository;
        this.userRepository = userRepository;
        this.orderNotifier = orderNotifier;
    }

    // ---------------- cart operations ----------------

    @Override
    public void apply(CartOwner owner, CartRequestDto _cartRequestDto) throws CartException {
        long productId = _cartRequestDto.productId();
        switch (_cartRequestDto.action()) {
            case "add" -> addItem(owner, productId, _cartRequestDto.quantity());
            case "update" -> {
                if ("dec".equals(_cartRequestDto.op())) {
                    changeQuantity(owner, productId, -1);
                } else {
                    changeQuantity(owner, productId, 1);
                }
            }
            case "remove" -> removeItem(owner, productId);
            default -> { }
        }
    }

    /** Adds quantity of a product; increments the line if the product is already in the cart. */
    private void addItem(CartOwner owner, long productId, int quantity) throws CartException {
        int qty = Math.max(1, Math.min(quantity, PricingConfig.current().getMaxQtyPerItem()));
        Transactions.run(() -> {
            Product product = productRepository.findById(productId).orElse(null);
            if (product == null) {
                throw new CartException("That product is no longer available.");
            }
            Cart cart = findOrCreateCart(owner);
            CartItem item = cart.findItem(productId);
            int alreadyInCart;
            if (item == null) {
                alreadyInCart = 0;
            } else {
                alreadyInCart = item.getQuantity();
            }
            int newQty = alreadyInCart + qty;
            checkStock(product, newQty, alreadyInCart);
            if (item == null) {
                cart.getItems().add(new CartItem(cart, product, newQty));
            } else {
                item.setQuantity(newQty);
            }
            cart.touch();
            return null;
        });
    }

    /** Changes a line by delta (+1 / -1). Reaching 0 removes the line. */
    private void changeQuantity(CartOwner owner, long productId, int delta) throws CartException {
        Transactions.run(() -> {
            Cart cart = cartRepository.find(owner).orElse(null);
            if (cart == null) {
                return null;
            }
            CartItem item = cart.findItem(productId);
            if (item == null) {
                return null;
            }
            int newQty = item.getQuantity() + delta;
            if (newQty <= 0) {
                cart.getItems().remove(item); // orphanRemoval deletes the row
            } else {
                if (delta > 0) {
                    checkStock(item.getProduct(), newQty, item.getQuantity());
                }
                item.setQuantity(newQty);
            }
            cart.touch();
            return null;
        });
    }

    private void removeItem(CartOwner owner, long productId) throws CartException {
        Transactions.run(() -> {
            Cart cart = cartRepository.find(owner).orElse(null);
            if (cart == null) {
                return null;
            }
            CartItem item = cart.findItem(productId);
            if (item != null) {
                cart.getItems().remove(item);
                cart.touch();
            }
            return null;
        });
    }

    @Override
    public CartResponseDto getCart(CartOwner owner) {
        if (owner == null) {
            return CartResponseDto.fromSummary(CartSummary.of(List.of()));
        } else {
            return CartResponseDto.fromSummary(summarize(owner));
        }
    }

    private CartSummary summarize(CartOwner owner) {
        List<CartSummary.Line> lines = new ArrayList<>();
        for (CartItemResponseDto _cartItem : cartRepository.findItems(owner)) {
            lines.add(new CartSummary.Line(_cartItem.getProductId(), _cartItem.getProductName(), _cartItem.getImageUrl(),
                    _cartItem.getUnitPrice(), _cartItem.getQuantity(), _cartItem.getStockQuantity()));
        }
        return CartSummary.of(lines);
    }

    @Override
    public int countItems(CartOwner owner) {
        return cartRepository.countUnits(owner);
    }

    @Override
    public void mergeGuestCart(String guestToken, long userId) throws CartException {
        Transactions.run(() -> {
            Cart guest = cartRepository.find(CartOwner.guest(guestToken)).orElse(null);
            if (guest == null) {
                return null;
            }
            if (!guest.getItems().isEmpty()) {
                Cart _userCart = findOrCreateCart(CartOwner.user(userId));
                for (CartItem _guestItem : guest.getItems()) {
                    Product _product = _guestItem.getProduct();
                    CartItem existing = _userCart.findItem(_product.getId());
                    int wanted = _guestItem.getQuantity();
                    if (existing != null) {
                        wanted += existing.getQuantity();
                    }
                    int qty = Math.min(wanted, Math.min(_product.getStockQuantity(), PricingConfig.current().getMaxQtyPerItem()));
                    if (qty <= 0) {
                        continue;
                    }
                    if (existing == null) {
                        _userCart.getItems().add(new CartItem(_userCart, _product, qty));
                    } else {
                        existing.setQuantity(qty);
                    }
                }
                _userCart.touch();
            }
            cartRepository.delete(guest);
            return null;
        });
    }

    // ---------------- checkout ----------------

    @Override
    public String findCheckoutProblem(CartResponseDto _cartResponseDto) {
        if (_cartResponseDto.isEmpty()) {
            return "Your cart is empty. Add some products first.";
        }
        List<String> problems = new ArrayList<>();
        for (CartLineResponseDto _line : _cartResponseDto.getLines()) {
            if (_line.isAvailable()) {
                continue;
            }
            if (_line.getStockQuantity() == 0) {
                problems.add(_line.getName() + " is out of stock");
            } else {
                problems.add("only " + _line.getStockQuantity() + " of " + _line.getName() + " left");
            }
        }
        if (problems.isEmpty()) {
            return null;
        } else {
            return "Please update your cart: " + String.join("; ", problems) + ".";
        }
    }

    @Override
    public PaymentMethod defaultPaymentMethod(CartResponseDto _cartResponseDto) {
        if (_cartResponseDto.isCodAvailable() || !RazorpayClient.isConfigured()) {
            return PaymentMethod.COD;
        } else {
            return PaymentMethod.ONLINE;
        }
    }

    @Override
    public OrderResponseDto placeOrder(long userId, CheckoutRequestDto _checkoutRequestDto, String baseUrl)
            throws ValidationException, CartException {
        CartSummary summary = summarize(CartOwner.user(userId));
        if (summary.isEmpty()) {
            throw new CartException("Your cart is empty.");
        }
        DeliveryAddress address = new DeliveryAddress(_checkoutRequestDto.shipName(), _checkoutRequestDto.shipPhone(),
                _checkoutRequestDto.shipEmail(), _checkoutRequestDto.shipAddress(), _checkoutRequestDto.shipCity(),
                _checkoutRequestDto.shipPincode());
        PaymentMethod method = _checkoutRequestDto.paymentMethod();

        Map<String, String> errors = new LinkedHashMap<>(address.validate());
        // The mobile number must have been verified by OTP (now, or on an earlier order).
        String verifiedPhone = userRepository.findVerifiedPhone(userId).orElse(null);
        if (!errors.containsKey("shipPhone") && !address.getPhone().equals(verifiedPhone)) {
            errors.put("shipPhone", "Please verify this mobile number with the OTP before placing the order.");
        }
        if (method == null) {
            errors.put("paymentMethod", "Choose a payment method.");
        } else if (method == PaymentMethod.ONLINE && !RazorpayClient.isConfigured()) {
            errors.put("paymentMethod", "Online payment is not available right now. Please choose Cash on Delivery.");
        } else if (method == PaymentMethod.COD && !summary.isCodAvailable()) {
            errors.put("paymentMethod", "Cash on Delivery is not available for this order amount. Please pay online.");
        }
        if (!errors.isEmpty()) {
            throw new ValidationException("Please correct the delivery and payment details.", errors);
        }
        OrderResponseDto _orderResponseDto = placeOrder(userId, method, address);
        if (_orderResponseDto.isCashOnDelivery()) {
            orderNotifier.notify(_orderResponseDto.getId(), OrderNotifierInterface.Event.COD_ORDER_PLACED, baseUrl);
        }
        return _orderResponseDto;
    }

    /**
     * Converts the user's cart into a confirmed order: locks each product row, re-checks stock,
     * decrements stock, stores lines at current prices with GST and delivery, and empties the cart.
     * Records the payment method (Cash on Delivery: payment PENDING until delivered) and the
     * delivery address. Returns the new order.
     */
    private OrderResponseDto placeOrder(long userId, PaymentMethod method, DeliveryAddress address) throws CartException {
        return Transactions.run(() -> {
            Cart cart = cartRepository.find(CartOwner.user(userId)).orElse(null);
            if (cart == null || cart.getItems().isEmpty()) {
                throw new CartException("Your cart is empty.");
            }
            CustomerOrder order = new CustomerOrder(userRepository.getReference(userId));
            List<CartSummary.Line> lines = new ArrayList<>();
            List<String> problems = new ArrayList<>();
            List<CartItem> cartItems = new ArrayList<>(cart.getItems());
            // Lock products in id order (as cancellations do), so concurrent transactions can't deadlock.
            cartItems.sort(java.util.Comparator.comparing(_cartItem -> _cartItem.getProduct().getId()));
            for (CartItem item : cartItems) {
                // Lock the product row so two checkouts can't sell the same last unit.
                Product _product = productRepository.findByIdForUpdate(item.getProduct().getId()).orElseThrow();
                if (_product.getStockQuantity() < item.getQuantity()) {
                    if (_product.getStockQuantity() == 0) {
                        problems.add(_product.getName() + " is out of stock");
                    } else {
                        problems.add("only " + _product.getStockQuantity() + " of " + _product.getName() + " left");
                    }
                    continue;
                }
                _product.setStockQuantity(_product.getStockQuantity() - item.getQuantity());
                order.addItem(_product, item.getQuantity(), _product.getPrice());
                lines.add(new CartSummary.Line(_product.getId(), _product.getName(), _product.getImageUrl(), _product.getPrice(),
                        item.getQuantity(), _product.getStockQuantity() + item.getQuantity()));
            }
            if (!problems.isEmpty()) {
                throw new CartException("Some items are no longer available: " + String.join("; ", problems)
                        + ". Please update your cart.");
            }
            CartSummary summary = CartSummary.of(lines);
            order.setCharges(summary.getSubtotal(), summary.getTaxRate(), summary.getTaxAmount(),
                    summary.getDeliveryFee(), summary.getTotal());
            if (method == PaymentMethod.COD && !summary.isCodAvailable()) {
                throw new CartException("Cash on Delivery is available for orders up to ₹"
                        + summary.getCodMaxAmount().toPlainString() + ". Please reduce your cart.");
            }
            order.setPaymentMethod(method);
            order.setPaymentStatus(PaymentStatus.PENDING); // COD: collected by the delivery partner
            order.setDeliveryAddress(address);
            OrderResponseDto _orderResponseDto = orderRepository.save(order);
            cart.getItems().clear();
            cart.touch();
            return _orderResponseDto;
        });
    }

    // ---------------- helpers ----------------

    /** Call inside a transaction. */
    private Cart findOrCreateCart(CartOwner owner) {
        Optional<Cart> existingCart = cartRepository.find(owner);

        if (existingCart.isPresent()) {
            return existingCart.get();
        } else {
            return cartRepository.create(owner);
        }
    }

    private static void checkStock(Product _product, int wanted, int alreadyInCart) throws CartException {
        if (_product.getStockQuantity() <= 0) {
            throw new CartException(_product.getName() + " is out of stock.");
        }
        if (wanted > _product.getStockQuantity()) {
            String message = "Only " + _product.getStockQuantity() + " of " + _product.getName() + " in stock";
            if (alreadyInCart > 0) {
                message += " (you already have " + alreadyInCart + " in your cart).";
            } else {
                message += ".";
            }
            throw new CartException(message);
        }
        if (wanted > PricingConfig.current().getMaxQtyPerItem()) {
            throw new CartException("You can order at most " + PricingConfig.current().getMaxQtyPerItem() + " of one product.");
        }
    }
}
