package com.ecommerce.controllers.order;

import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import com.ecommerce.controllers.common.RequestReader;
import com.ecommerce.controllers.common.Responses;
import com.ecommerce.dto.common.MessageResponseDto;
import com.ecommerce.dto.order.CartRequestDto;
import com.ecommerce.dto.order.CartResponseDto;
import com.ecommerce.services.CartException;
import com.ecommerce.models.order.CartOwner;

/**
 * /cart for logged-in users AND anonymous visitors.
 * GET shows the cart; POST action=add | update | remove, then redirects (Post-Redirect-Get).
 * JSON clients get the cart, also after a POST.
 */
@WebServlet("/cart")
public class CartController extends HttpServlet {

    private static final Logger LOG = Logger.getLogger(CartController.class.getName());

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        CartOwner owner = CartSupport.owner(request, response, false);
        CartResponseDto _cartResponseDto = CartSupport.CART.getCart(owner);
        request.getSession().setAttribute(CartSupport.COUNT_ATTR, _cartResponseDto.getItemCount());
        if (Responses.wantsJson(request)) {
            Responses.sendJson(response, HttpServletResponse.SC_OK, _cartResponseDto);
            return;
        }
        request.setAttribute("summary", _cartResponseDto);
        request.getRequestDispatcher("/WEB-INF/views/cart.jsp").forward(request, response);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        CartRequestDto _cartRequestDto = RequestReader.read(request, CartRequestDto.class);
        CartOwner owner = CartSupport.owner(request, response, _cartRequestDto.isAdd()); // only "add" may start a guest cart
        int status = HttpServletResponse.SC_OK;
        String message = null;
        try {
            if (_cartRequestDto.action() == null || _cartRequestDto.productId() == null) {
                status = HttpServletResponse.SC_BAD_REQUEST;
                message = "action and productId are required.";
            } else if (owner != null) {
                CartSupport.CART.apply(owner, _cartRequestDto);
            }
        } catch (CartException _exception) {
            status = HttpServletResponse.SC_CONFLICT;
            message = _exception.getMessage();
        } catch (RuntimeException _exception) {
            LOG.log(Level.SEVERE, "Cart action failed", _exception);
            status = HttpServletResponse.SC_INTERNAL_SERVER_ERROR;
            message = "Your cart could not be updated. Please try again.";
        }
        CartSupport.refreshCount(request, owner);

        if (Responses.wantsJson(request)) {
            if (message == null) {
                Responses.sendJson(response, status, CartSupport.CART.getCart(owner));
            } else {
                Responses.sendJson(response, status, MessageResponseDto.failed(message));
            }
            return;
        }
        if (message != null) {
            Responses.failed(request, response, status, message, nextPage(_cartRequestDto));
        } else if (_cartRequestDto.isAdd()) {
            Responses.done(request, response, "Added to your cart.", nextPage(_cartRequestDto));
        } else if ("remove".equals(_cartRequestDto.action())) {
            Responses.done(request, response, "Item removed from your cart.", nextPage(_cartRequestDto));
        } else {
            Responses.done(request, response, null, nextPage(_cartRequestDto));
        }
    }

    /** The cart, or back to the product for someone who is still shopping on the product list. */
    private static String nextPage(CartRequestDto _cartRequestDto) {
        if ("products".equals(_cartRequestDto.returnTo()) && _cartRequestDto.productId() != null) {
            return "/#product-" + _cartRequestDto.productId();
        } else {
            return "/cart";
        }
    }
}
