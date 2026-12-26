package com.ecommerce.controllers.common;

import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import com.ecommerce.dto.common.MessageResponseDto;

/**
 * Safety net for every controller: logs any exception a controller did not handle itself and answers
 * 500 (400 for an unreadable request body), as JSON for clients that want JSON and with the error page for everyone else.
 * The user never sees the exception or its message.
 *
 * <p>Registered first in web.xml so it also covers the other filters.</p>
 */
public class ErrorFilter extends HttpFilter {

    private static final Logger LOG = Logger.getLogger(ErrorFilter.class.getName());

    @Override
    protected void doFilter(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        try {
            chain.doFilter(request, response);
        } catch (BadRequestException _exception) {
            Responses.error(request, response, HttpServletResponse.SC_BAD_REQUEST, _exception.getMessage());
        } catch (RuntimeException | ServletException _exception) {
            if (response.isCommitted()) {
                throw _exception; // part of the page was already sent: too late to answer 500, Tomcat ends the response
            }
            LOG.log(Level.SEVERE, request.getMethod() + " " + request.getRequestURI() + " failed", _exception);

            if (request.getServletPath().startsWith("/otp/") || Responses.wantsJson(request)) {
                response.reset();
                Responses.sendJson(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                        MessageResponseDto.failed("Something went wrong. Please try again."));
            } else {
                response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR); // error.jsp, see web.xml
            }
        }
    }
}
