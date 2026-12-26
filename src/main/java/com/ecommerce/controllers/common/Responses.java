package com.ecommerce.controllers.common;

import java.io.IOException;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.json.JSONObject;

import com.ecommerce.dto.common.MessageResponseDto;
import com.ecommerce.services.ValidationException;

/**
 * Answers a request as JSON for clients that ask for it, and as a page or redirect for browsers.
 * Only pass response DTOs (or lists / maps of them) to {@link #sendJson}, never entities.
 */
public final class Responses {

    private Responses() {
    }

    /** True if the client sent JSON, or accepts JSON but not HTML. Browsers opening a page always accept HTML. */
    public static boolean wantsJson(HttpServletRequest request) {
        String accept = request.getHeader("Accept");
        boolean acceptsOnlyJson = accept != null && accept.contains("application/json") && !accept.contains("text/html");
        return acceptsOnlyJson || RequestReader.hasJsonBody(request);
    }

    public static void sendJson(HttpServletResponse response, int status, Object _responseDto) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json;charset=UTF-8");
        response.setHeader("Cache-Control", "no-store");
        response.getWriter().write(JSONObject.wrap(_responseDto).toString());
    }

    /**
     * The action succeeded: JSON clients get the message, browsers are redirected and see it on the next page.
     *
     * @param message may be null
     * @param path    where a browser goes next, without the context path
     */
    public static void done(HttpServletRequest request, HttpServletResponse response, String message, String path)
            throws IOException {
        if (wantsJson(request)) {
            sendJson(response, HttpServletResponse.SC_OK, MessageResponseDto.done(message, path));
            return;
        }
        if (message != null) {
            request.getSession().setAttribute("flash", message);
        }
        response.sendRedirect(request.getContextPath() + path);
    }

    /** The action failed: like {@link #done}, with the given status for JSON clients. */
    public static void failed(HttpServletRequest request, HttpServletResponse response, int status, String message,
                              String path) throws IOException {
        if (wantsJson(request)) {
            sendJson(response, status, MessageResponseDto.failed(message));
            return;
        }
        request.getSession().setAttribute("flashError", message);
        response.sendRedirect(request.getContextPath() + path);
    }

    /** Login needed: 401 for JSON clients; browsers go to /login, with a message if one is given. */
    public static void loginRequired(HttpServletRequest request, HttpServletResponse response, String message)
            throws IOException {
        if (wantsJson(request)) {
            sendJson(response, HttpServletResponse.SC_UNAUTHORIZED, MessageResponseDto.failed("Please log in."));
            return;
        }
        if (message != null) {
            request.getSession().setAttribute("flash", message);
        }
        response.sendRedirect(request.getContextPath() + "/login");
    }

    /** An error status: JSON clients get the message, browsers the error page. */
    public static void error(HttpServletRequest request, HttpServletResponse response, int status, String message)
            throws IOException {
        if (wantsJson(request)) {
            sendJson(response, status, MessageResponseDto.failed(message));
        } else {
            response.sendError(status); // error.jsp, see web.xml
        }
    }

    public static void notFound(HttpServletRequest request, HttpServletResponse response) throws IOException {
        error(request, response, HttpServletResponse.SC_NOT_FOUND, "Not found.");
    }

    /** For JSON clients only: what was wrong, per field if known. */
    public static void sendInvalid(HttpServletResponse response, int status, ValidationException _exception)
            throws IOException {
        sendJson(response, status, MessageResponseDto.invalid(_exception.getMessage(), _exception.getErrors()));
    }
}
