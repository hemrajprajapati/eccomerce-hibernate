package com.ecommerce.controllers.order;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import com.ecommerce.controllers.auth.LoginController;
import com.ecommerce.controllers.common.RequestReader;
import com.ecommerce.controllers.common.Responses;
import com.ecommerce.dto.auth.UserResponseDto;
import com.ecommerce.dto.order.CartLineResponseDto;
import com.ecommerce.dto.order.CartResponseDto;
import com.ecommerce.dto.order.CheckoutRequestDto;
import com.ecommerce.dto.order.DeliveryAddressResponseDto;
import com.ecommerce.dto.order.OrderResponseDto;
import com.ecommerce.models.order.CartOwner;
import com.ecommerce.models.payment.PaymentMethod;
import com.ecommerce.services.CartException;
import com.ecommerce.services.OrderNotifier;
import com.ecommerce.services.OrderService;
import com.ecommerce.services.UserService;
import com.ecommerce.services.ValidationException;
import com.ecommerce.util.RazorpayClient;
import com.ecommerce.util.SmsService;

/**
 * /checkout-summary: login required (a guest is sent to /login and brought back here afterwards,
 * with their cart merged into their account).
 * GET: validates the cart and shows the Order Summary with the delivery address (name, mobile, email,
 *   address) and payment method form. The mobile number is verified by OTP on the page (OtpController).
 * POST: validates the address, the OTP-verified mobile and the payment method, places the order, then
 *   - Cash on Delivery: emails the receipt and redirects to the confirmation page;
 *   - Pay Online: redirects to /payment, which opens Razorpay Checkout.
 * JSON clients get the checkout details from GET, and the placed order (201) from POST.
 */
@WebServlet("/checkout-summary")
public class CheckoutSummaryController extends HttpServlet {

    private static final Logger LOG = Logger.getLogger(CheckoutSummaryController.class.getName());
    private final OrderService orderService = new OrderService();
    private final UserService userService = new UserService();
    private final OrderNotifier notifier = new OrderNotifier();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        UserResponseDto _user = requireLogin(request, response);
        if (_user == null) {
            return;
        }

        CartResponseDto _cartResponseDto = CartSupport.CART.getCart(CartOwner.user(_user.getId()));
        String problem = cartProblem(_cartResponseDto);
        if (problem != null) {
            Responses.failed(request, response, HttpServletResponse.SC_CONFLICT, problem, "/cart");
            return;
        }
        DeliveryAddressResponseDto _deliveryAddressResponseDto = orderService.findCheckoutAddress(_user);
        if (Responses.wantsJson(request)) {
            Map<String, Object> checkout = new LinkedHashMap<>();
            checkout.put("cart", _cartResponseDto);
            checkout.put("deliveryAddress", _deliveryAddressResponseDto);
            checkout.put("verifiedPhone", userService.findVerifiedPhone(_user.getId()));
            checkout.put("onlineAvailable", RazorpayClient.isConfigured());
            Responses.sendJson(response, HttpServletResponse.SC_OK, checkout);
            return;
        }
        request.setAttribute("shipName", _deliveryAddressResponseDto.getFullName());
        request.setAttribute("shipPhone", _deliveryAddressResponseDto.getPhone());
        request.setAttribute("shipEmail", _deliveryAddressResponseDto.getEmail());
        request.setAttribute("shipAddress", _deliveryAddressResponseDto.getAddressLine());
        request.setAttribute("shipCity", _deliveryAddressResponseDto.getCity());
        request.setAttribute("shipPincode", _deliveryAddressResponseDto.getPincode());
        render(request, response, _user, _cartResponseDto, null, Map.of());
    }

    /** Why this cart can't be checked out, or null if it can. */
    private static String cartProblem(CartResponseDto _cartResponseDto) {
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

    private void render(HttpServletRequest request, HttpServletResponse response, UserResponseDto _user,
                        CartResponseDto _cartResponseDto, PaymentMethod paymentMethod, Map<String, String> errors)
            throws ServletException, IOException {
        boolean onlineAvailable = RazorpayClient.isConfigured();
        if (paymentMethod == null) {
            if (_cartResponseDto.isCodAvailable() || !onlineAvailable) {
                paymentMethod = PaymentMethod.COD;
            } else {
                paymentMethod = PaymentMethod.ONLINE;
            }
        }
        request.setAttribute("summary", _cartResponseDto);
        request.setAttribute("onlineAvailable", onlineAvailable);
        request.setAttribute("paymentMethod", paymentMethod.name());
        request.setAttribute("errors", errors);
        request.setAttribute("verifiedPhone", userService.findVerifiedPhone(_user.getId()));
        request.setAttribute("otpDevMode", SmsService.isDevMode());
        request.getRequestDispatcher("/WEB-INF/views/order-summary.jsp").forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        UserResponseDto _user = requireLogin(request, response);
        if (_user == null) {
            return;
        }
        CheckoutRequestDto _checkoutRequestDto = RequestReader.read(request, CheckoutRequestDto.class);
        try {
            OrderResponseDto _orderResponseDto = CartSupport.CART.placeOrder(_user.getId(), _checkoutRequestDto);
            CartSupport.refreshCount(request, CartOwner.user(_user.getId()));
            String next = "/payment?id=";
            if (_orderResponseDto.isCashOnDelivery()) {
                notifier.notify(_orderResponseDto.getId(), OrderNotifier.Event.COD_ORDER_PLACED, CartSupport.baseUrl(request));
                next = "/order-confirmation?id=";
            }
            if (Responses.wantsJson(request)) {
                Responses.sendJson(response, HttpServletResponse.SC_CREATED, _orderResponseDto);
            } else {
                Responses.done(request, response, null, next + _orderResponseDto.getId());
            }
        } catch (ValidationException _exception) {
            if (Responses.wantsJson(request)) {
                Responses.sendInvalid(response, HttpServletResponse.SC_BAD_REQUEST, _exception);
                return;
            }
            // Show the form again with what the user typed and the problems.
            request.setAttribute("shipName", _checkoutRequestDto.shipName());
            request.setAttribute("shipPhone", _checkoutRequestDto.shipPhone());
            request.setAttribute("shipEmail", _checkoutRequestDto.shipEmail());
            request.setAttribute("shipAddress", _checkoutRequestDto.shipAddress());
            request.setAttribute("shipCity", _checkoutRequestDto.shipCity());
            request.setAttribute("shipPincode", _checkoutRequestDto.shipPincode());
            response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
            render(request, response, _user, CartSupport.CART.getCart(CartOwner.user(_user.getId())),
                    _checkoutRequestDto.paymentMethod(), _exception.getErrors());
        } catch (CartException _exception) {
            Responses.failed(request, response, HttpServletResponse.SC_CONFLICT, _exception.getMessage(), "/cart");
        } catch (RuntimeException _exception) {
            LOG.log(Level.SEVERE, "Placing order failed", _exception);
            Responses.failed(request, response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Your order could not be placed. Please try again.", "/cart");
        }
    }

    /** The logged-in user, or null after sending a guest to /login (returning here afterwards). */
    private static UserResponseDto requireLogin(HttpServletRequest request, HttpServletResponse response) throws IOException {
        UserResponseDto _user = CartSupport.currentUser(request);
        if (_user == null) {
            if (!Responses.wantsJson(request)) {
                request.getSession().setAttribute(LoginController.AFTER_LOGIN, "/checkout-summary");
            }
            Responses.loginRequired(request, response,
                    "Please log in or create an account to place your order. Your cart is saved.");
        }
        return _user;
    }
}
