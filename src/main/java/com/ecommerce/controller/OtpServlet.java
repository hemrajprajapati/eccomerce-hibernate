package com.ecommerce.controller;

import com.ecommerce.dao.UserDao;
import com.ecommerce.model.DeliveryAddress;
import com.ecommerce.model.User;
import com.ecommerce.service.PhoneOtp;
import com.ecommerce.util.SmsService;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.json.JSONObject;

import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Mobile number verification for checkout, called by js/app.js (POST, form-encoded, with _csrf).
 * <ul>
 *   <li>/otp/send   phone=...           sends a 6-digit OTP by SMS</li>
 *   <li>/otp/verify phone=... code=...  checks it; on success the number is saved as the user's verified number</li>
 * </ul>
 * Responses are JSON: {"ok": bool, "message": "...", "retryAfter": seconds, "devCode": "123456" (dev mode only)}.
 */
@WebServlet({"/otp/send", "/otp/verify"})
public class OtpServlet extends HttpServlet {

    private static final Logger LOG = Logger.getLogger(OtpServlet.class.getName());
    private final UserDao userDao = new UserDao();

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        User user = CartSupport.currentUser(req);
        if (user == null) {
            reply(resp, HttpServletResponse.SC_UNAUTHORIZED, new JSONObject()
                    .put("ok", false).put("message", "Please log in again."));
            return;
        }
        String phone = DeliveryAddress.normalize(req.getParameter("phone"));
        if (!phone.matches("[6-9]\\d{9}")) {
            reply(resp, HttpServletResponse.SC_BAD_REQUEST, new JSONObject()
                    .put("ok", false).put("message", "Enter a valid 10-digit mobile number first."));
            return;
        }

        if (req.getServletPath().equals("/otp/send")) {
            PhoneOtp.Result r = PhoneOtp.issue(req.getSession(), phone);
            JSONObject json = new JSONObject().put("ok", r.ok()).put("message", r.message())
                    .put("retryAfter", r.retryAfterSeconds());
            if (r.ok()) {
                boolean sent = SmsService.send(phone,
                        r.code() + " is your ShopEase OTP to confirm your order. Valid for 5 minutes. Do not share it.");
                if (!sent) {
                    json.put("ok", false).put("message", "We couldn't send the SMS. Please try again shortly.");
                } else if (SmsService.isDevMode()) {
                    // No SMS provider configured: show the code so the flow can be tested locally.
                    json.put("devCode", r.code());
                }
            }
            reply(resp, json.getBoolean("ok") ? 200 : 429, json);
            return;
        }

        PhoneOtp.Result r = PhoneOtp.verify(req.getSession(), phone, req.getParameter("code"));
        if (r.ok()) {
            try {
                userDao.setVerifiedPhone(user.getId(), phone);
                user.setVerifiedPhone(phone); // the session copy, used by checkout
            } catch (RuntimeException e) {
                LOG.log(Level.WARNING, "Could not save verified phone for user " + user.getId(), e);
            }
        }
        reply(resp, r.ok() ? 200 : 400, new JSONObject().put("ok", r.ok()).put("message", r.message()));
    }

    private static void reply(HttpServletResponse resp, int status, JSONObject json) throws IOException {
        resp.setStatus(status);
        resp.setContentType("application/json;charset=UTF-8");
        resp.setHeader("Cache-Control", "no-store");
        resp.getWriter().write(json.toString());
    }
}
