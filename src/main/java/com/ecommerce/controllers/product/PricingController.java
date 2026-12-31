package com.ecommerce.controllers.product;

import java.io.IOException;
import java.util.Collection;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import com.ecommerce.controllers.common.RequestReader;
import com.ecommerce.controllers.common.Responses;
import com.ecommerce.dto.product.PricingRequestDto;
import com.ecommerce.dto.product.PricingResponseDto;
import com.ecommerce.services.PricingService;
import com.ecommerce.services.ValidationException;
import com.ecommerce.services.serviceInterfaces.PricingServiceInterface;

/** Admin-only page (AdminFilter: MANAGE_STAFF) to edit GST, delivery, Cash on Delivery and quantity limits. */
@WebServlet("/admin/pricing")
public class PricingController extends HttpServlet {

    private static final Logger LOG = Logger.getLogger(PricingController.class.getName());

    private final PricingServiceInterface pricingService = new PricingService();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        PricingResponseDto _pricingResponseDto = pricingService.current();
        if (Responses.wantsJson(request)) {
            Responses.sendJson(response, HttpServletResponse.SC_OK, _pricingResponseDto);
            return;
        }
        show(request, response, _pricingResponseDto);
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        PricingRequestDto _pricingRequestDto = RequestReader.read(request, PricingRequestDto.class);
        Collection<String> errors;
        try {
            PricingResponseDto _pricingResponseDto = pricingService.save(_pricingRequestDto);
            if (Responses.wantsJson(request)) {
                Responses.sendJson(response, HttpServletResponse.SC_OK, _pricingResponseDto);
            } else {
                Responses.done(request, response, "Pricing saved. It applies to all new orders from now on.",
                        "/admin/pricing");
            }
            return;
        } catch (ValidationException _exception) {
            if (Responses.wantsJson(request)) {
                Responses.sendInvalid(response, HttpServletResponse.SC_BAD_REQUEST, _exception);
                return;
            }
            errors = _exception.getErrors().values();
        } catch (RuntimeException _exception) {
            if (Responses.wantsJson(request)) {
                throw _exception; // ErrorFilter logs it and answers 500
            }
            LOG.log(Level.SEVERE, "Saving pricing failed", _exception);
            errors = List.of("Pricing could not be saved. Please try again.");
        }
        // Show the form again with what the admin typed.
        request.setAttribute("errors", errors);
        show(request, response, PricingResponseDto.fromRequest(_pricingRequestDto));
    }

    private static void show(HttpServletRequest request, HttpServletResponse response, PricingResponseDto form)
            throws ServletException, IOException {
        request.setAttribute("form", form);
        request.getRequestDispatcher("/WEB-INF/views/admin/pricing.jsp").forward(request, response);
    }
}
