package com.ecommerce.controllers.payment;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.logging.Level;
import java.util.logging.Logger;

import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.json.JSONException;
import org.json.JSONObject;

import com.ecommerce.controllers.common.Responses;
import com.ecommerce.dto.payment.RazorpayWebhookRequestDto;
import com.ecommerce.dto.payment.WebhookResponseDto;
import com.ecommerce.services.OrderService;
import com.ecommerce.util.RazorpayClient;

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
public class RazorpayWebhookController extends HttpServlet {

    private static final Logger LOG = Logger.getLogger(RazorpayWebhookController.class.getName());
    private static final int MAX_BODY = 256 * 1024;

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        if (!RazorpayClient.isWebhookConfigured()) {
            LOG.warning("Razorpay webhook received but RAZORPAY_WEBHOOK_SECRET is not set; ignored.");
            response.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            return;
        }
        byte[] body;
        try (InputStream in = request.getInputStream()) {
            body = in.readNBytes(MAX_BODY + 1);
        }
        if (body.length > MAX_BODY) {
            response.sendError(HttpServletResponse.SC_REQUEST_ENTITY_TOO_LARGE);
            return;
        }
        if (!RazorpayClient.verifyWebhook(body, request.getHeader("X-Razorpay-Signature"))) {
            LOG.warning("Rejected Razorpay webhook with a missing or invalid signature from " + request.getRemoteAddr());
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
            return;
        }

        try {
            RazorpayWebhookRequestDto _webhookRequestDto = RazorpayWebhookRequestDto.fromJson(
                    new JSONObject(new String(body, StandardCharsets.UTF_8)));
            if (!_webhookRequestDto.isPaymentEvent()) {
                ok(response, "ignored " + _webhookRequestDto.event()); // e.g. payment.failed: the order simply stays unpaid
                return;
            }
            if (_webhookRequestDto.orderId() == null || !"INR".equals(_webhookRequestDto.currency())) {
                ok(response, "no order id / not INR");
                return;
            }
            OrderService.PaymentResult _paymentResult = OnlinePayments.record(request, _webhookRequestDto.orderId(),
                    _webhookRequestDto.paymentId(), null, _webhookRequestDto.amountPaise(),
                    "webhook " + _webhookRequestDto.event());
            ok(response, _paymentResult.outcome().name());
        } catch (JSONException _exception) {
            LOG.log(Level.WARNING, "Malformed Razorpay webhook body", _exception);
            response.sendError(HttpServletResponse.SC_BAD_REQUEST);
        } catch (RuntimeException _exception) {
            LOG.log(Level.SEVERE, "Razorpay webhook could not be processed; Razorpay will retry", _exception);
            response.sendError(HttpServletResponse.SC_INTERNAL_SERVER_ERROR);
        }
    }

    private static void ok(HttpServletResponse response, String result) throws IOException {
        Responses.sendJson(response, HttpServletResponse.SC_OK, new WebhookResponseDto(result));
    }
}
