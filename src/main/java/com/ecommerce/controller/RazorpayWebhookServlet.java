package com.ecommerce.controller;

import com.ecommerce.dao.OrderDao;
import com.ecommerce.util.RazorpayClient;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * POST /webhooks/razorpay: Razorpay tells us about payments server-to-server, so an order is marked
 * paid even if the customer closed the browser right after paying.
 *
 * <p>Set up in the Razorpay dashboard (Test Mode → Account &amp; Settings → Webhooks): URL
 * {@code https://<your-site>/webhooks/razorpay}, a secret (put it in RAZORPAY_WEBHOOK_SECRET), and the
 * events <b>payment.captured</b> and <b>order.paid</b>. The URL must be reachable from the internet:
 * for local testing use a tunnel such as ngrok or cloudflared.</p>
 *
 * <p>Security: the X-Razorpay-Signature header (HMAC-SHA256 of the raw body with the webhook secret) is
 * checked before anything is read; the amount must equal the order total. The endpoint is exempt from the
 * CSRF token check (CsrfFilter) because it is authenticated by that signature instead.
 * Recording is idempotent, so Razorpay's retries and the two events for one payment are harmless.</p>
 *
 * <p>Responses: 200 when handled or ignored; 400 for a bad signature or body (Razorpay won't fix those
 * by retrying, but they show up in its webhook log); 500 on our errors, so Razorpay retries later.</p>
 */
@WebServlet("/webhooks/razorpay")
public class RazorpayWebhookServlet extends HttpServlet {

    private static final Logger LOG = Logger.getLogger(RazorpayWebhookServlet.class.getName());
    private static final int MAX_BODY = 256 * 1024;

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        if (!RazorpayClient.isWebhookConfigured()) {
            LOG.warning("Razorpay webhook received but RAZORPAY_WEBHOOK_SECRET is not set; ignored.");
            resp.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            return;
        }
        byte[] body;
        try (InputStream in = req.getInputStream()) {
            body = in.readNBytes(MAX_BODY + 1);
        }
        if (body.length > MAX_BODY) {
            resp.sendError(HttpServletResponse.SC_REQUEST_ENTITY_TOO_LARGE);
            return;
        }
        if (!RazorpayClient.verifyWebhook(body, req.getHeader("X-Razorpay-Signature"))) {
            LOG.warning("Rejected Razorpay webhook with a missing or invalid signature from " + req.getRemoteAddr());
            resp.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }

        try {
            JSONObject event = new JSONObject(new String(body, StandardCharsets.UTF_8));
            String type = event.optString("event");
            if (!"payment.captured".equals(type) && !"order.paid".equals(type)) {
                ok(resp, "ignored " + type); // e.g. payment.failed: the order simply stays unpaid
                return;
            }
            JSONObject payment = event.getJSONObject("payload").getJSONObject("payment").getJSONObject("entity");
            String razorpayOrderId = payment.optString("order_id", null);
            if (razorpayOrderId == null || !"INR".equals(payment.optString("currency"))) {
                ok(resp, "no order id / not INR");
                return;
            }
            OrderDao.PaymentResult r = OnlinePayments.record(req, razorpayOrderId, payment.getString("id"), null,
                    payment.getLong("amount"), "webhook " + type);
            ok(resp, r.outcome().name());
        } catch (JSONException e) {
            LOG.log(Level.WARNING, "Malformed Razorpay webhook body", e);
            resp.sendError(HttpServletResponse.SC_BAD_REQUEST);
        } catch (RuntimeException e) {
            LOG.log(Level.SEVERE, "Razorpay webhook could not be processed; Razorpay will retry", e);
            resp.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        }
    }

    private static void ok(HttpServletResponse resp, String result) throws IOException {
        resp.setContentType("application/json");
        resp.getWriter().write(new JSONObject().put("status", "ok").put("result", result).toString());
    }
}
