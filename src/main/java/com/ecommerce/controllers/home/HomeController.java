package com.ecommerce.controllers.home;

import java.io.IOException;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import com.ecommerce.controllers.common.Responses;
import com.ecommerce.services.ProductService;
import com.ecommerce.services.serviceInterfaces.ProductServiceInterface;

@WebServlet(urlPatterns = {"", "/home"})
public class HomeController extends HttpServlet {

    private static final Logger LOG = Logger.getLogger(HomeController.class.getName());
    private final ProductServiceInterface productService = new ProductService();

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws ServletException, IOException {
        if (Responses.wantsJson(request)) {
            Responses.sendJson(response, HttpServletResponse.SC_OK, productService.findAll());
            return;
        }
        try {
            request.setAttribute("products", productService.findAll());
        } catch (RuntimeException _exception) {
            LOG.log(Level.WARNING, "Could not load products", _exception);
            request.setAttribute("products", List.of());
            request.setAttribute("error", "Products are unavailable right now. Please check the database connection.");
        }
        request.getRequestDispatcher("/WEB-INF/views/index.jsp").forward(request, response);
    }
}
