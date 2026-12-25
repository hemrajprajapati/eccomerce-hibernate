/* ShopEase - site-wide behaviour, loaded by RequireJS (see js/main.js). No inline handlers in the pages. */
define(['bootstrap'], function (bootstrap) {
    'use strict';

    function init() {
        // Buttons marked data-action="print" print the page (report pages).
        document.querySelectorAll('[data-action="print"]').forEach(function (btn) {
            btn.addEventListener('click', function () {
                window.print();
            });
        });

        // Selects marked data-autosubmit submit their form when changed
        // (order status and user type on the admin reports).
        // data-confirm-on="VALUE" + data-confirm="question": ask first when that value is chosen
        // (cancelling an order is permanent); declining puts the previous value back.
        document.querySelectorAll('select[data-autosubmit]').forEach(function (select) {
            var previous = select.value;
            select.addEventListener('change', function () {
                var risky = select.dataset.confirmOn && select.value === select.dataset.confirmOn;
                if (risky && !window.confirm(select.dataset.confirm)) {
                    select.value = previous;
                    return;
                }
                select.form.submit();
            });
        });

        // Checkout: verify the mobile number by OTP before the order can be placed.
        var otpBox = document.getElementById('otp-box');
        if (otpBox) {
            initOtp(otpBox);
        }

        // Payment page: open Razorpay Checkout with the options in the button's data-* attributes.
        var payButton = document.getElementById('rzp-pay');
        if (payButton) {
            initRazorpay(payButton);
        }
    }

    /** Same rules as DeliveryAddress.normalize on the server: keep the 10-digit mobile number. */
    function normalizePhone(value) {
        var d = (value || '').replace(/[\s()-]/g, '');
        if (d.indexOf('+91') === 0) d = d.substring(3);
        else if (d.length === 12 && d.indexOf('91') === 0) d = d.substring(2);
        else if (d.length === 11 && d.charAt(0) === '0') d = d.substring(1);
        return d;
    }

    function initOtp(box) {
        var phoneInput = document.getElementById('shipPhone');
        var sendBtn = document.getElementById('otp-send');
        var verifyBtn = document.getElementById('otp-verify');
        var codeRow = document.getElementById('otp-code-row');
        var codeInput = document.getElementById('otp-code');
        var badge = document.getElementById('otp-verified-badge');
        var status = document.getElementById('otp-status');
        var verified = box.dataset.verifiedPhone || '';
        var cooldownTimer = null;

        function setStatus(text, kind) {
            status.textContent = text || '';
            status.className = 'form-text' + (kind ? ' text-' + kind : '');
        }

        function isVerified() {
            return verified !== '' && normalizePhone(phoneInput.value) === verified;
        }

        function refresh() {
            var ok = isVerified();
            badge.classList.toggle('d-none', !ok);
            sendBtn.classList.toggle('d-none', ok);
            if (ok) {
                codeRow.classList.add('d-none');
                phoneInput.classList.remove('is-invalid');
            }
        }

        function post(url, data) {
            var body = new URLSearchParams(data);
            body.append('_csrf', box.dataset.csrf);
            return fetch(url, {
                method: 'POST',
                credentials: 'same-origin',
                headers: { 'Accept': 'application/json' },
                body: body
            }).then(function (r) {
                return r.json().catch(function () {
                    return { ok: false, message: 'Your session may have expired. Please reload the page.' };
                });
            }).catch(function () {
                return { ok: false, message: 'Network error. Please try again.' };
            });
        }

        function cooldown(seconds) {
            clearInterval(cooldownTimer);
            var left = seconds;
            sendBtn.disabled = true;
            sendBtn.textContent = 'Resend in ' + left + 's';
            cooldownTimer = setInterval(function () {
                left -= 1;
                if (left <= 0) {
                    clearInterval(cooldownTimer);
                    sendBtn.disabled = false;
                    sendBtn.textContent = 'Resend OTP';
                } else {
                    sendBtn.textContent = 'Resend in ' + left + 's';
                }
            }, 1000);
        }

        sendBtn.addEventListener('click', function () {
            var phone = normalizePhone(phoneInput.value);
            if (!/^[6-9]\d{9}$/.test(phone)) {
                setStatus('Enter a valid 10-digit mobile number first.', 'danger');
                phoneInput.focus();
                return;
            }
            sendBtn.disabled = true;
            setStatus('Sending OTP…');
            post(box.dataset.sendUrl, { phone: phone }).then(function (res) {
                if (res.ok) {
                    var msg = res.message + (res.devCode ? '  [Dev mode OTP: ' + res.devCode + ']' : '');
                    setStatus(msg, 'success');
                    codeRow.classList.remove('d-none');
                    codeInput.value = '';
                    codeInput.focus();
                    cooldown(res.retryAfter || 30);
                } else {
                    setStatus(res.message, 'danger');
                    if (res.retryAfter) cooldown(res.retryAfter); else sendBtn.disabled = false;
                }
            });
        });

        function verify() {
            var phone = normalizePhone(phoneInput.value);
            var code = codeInput.value.trim();
            if (!/^\d{6}$/.test(code)) {
                setStatus('Enter the 6-digit OTP.', 'danger');
                codeInput.focus();
                return;
            }
            verifyBtn.disabled = true;
            post(box.dataset.verifyUrl, { phone: phone, code: code }).then(function (res) {
                verifyBtn.disabled = false;
                if (res.ok) {
                    verified = phone;
                    clearInterval(cooldownTimer);
                    sendBtn.disabled = false;
                    sendBtn.textContent = 'Send OTP';
                    setStatus(res.message, 'success');
                    refresh();
                } else {
                    setStatus(res.message, 'danger');
                }
            });
        }

        verifyBtn.addEventListener('click', verify);
        codeInput.addEventListener('keydown', function (e) {
            if (e.key === 'Enter') {
                e.preventDefault(); // don't submit the order form
                verify();
            }
        });
        phoneInput.addEventListener('input', function () {
            refresh();
            if (!isVerified()) setStatus('');
        });

        // Don't let the order be submitted until the number is verified (the server checks this too).
        phoneInput.form.addEventListener('submit', function (e) {
            if (!isVerified()) {
                e.preventDefault();
                phoneInput.classList.add('is-invalid');
                setStatus('Please verify your mobile number with the OTP before placing the order.', 'danger');
                phoneInput.scrollIntoView({ block: 'center' });
            }
        });

        refresh();
    }

    function initRazorpay(button) {
        var d = button.dataset;
        var errorBox = document.getElementById('rzp-error');
        var verifyForm = document.getElementById('rzp-verify-form');

        function showError(message) {
            errorBox.textContent = message;
            errorBox.classList.remove('d-none');
        }

        require(['razorpay'], function (Razorpay) {
            Razorpay = Razorpay || window.Razorpay;
            var checkout = new Razorpay({
                key: d.key,
                amount: d.amount,          // paise
                currency: d.currency,
                order_id: d.orderId,       // created by our server for this exact amount
                name: d.name,
                description: d.description,
                prefill: { name: d.prefillName, email: d.prefillEmail, contact: d.prefillContact },
                theme: { color: '#0d6efd' },
                // Success: send the ids and signature to our server, which verifies the signature.
                handler: function (response) {
                    verifyForm.elements['razorpay_order_id'].value = response.razorpay_order_id;
                    verifyForm.elements['razorpay_payment_id'].value = response.razorpay_payment_id;
                    verifyForm.elements['razorpay_signature'].value = response.razorpay_signature;
                    button.disabled = true;
                    verifyForm.submit();
                },
                modal: {
                    ondismiss: function () {
                        button.disabled = false;
                    }
                }
            });
            checkout.on('payment.failed', function (response) {
                var e = response && response.error;
                showError('Payment failed' + (e && e.description ? ': ' + e.description : '') +
                    '. You have not been charged; please try again.');
                button.disabled = false;
            });

            button.querySelector('.rzp-loading').classList.add('d-none');
            button.querySelector('.rzp-ready').classList.remove('d-none');
            button.disabled = false;
            button.addEventListener('click', function () {
                errorBox.classList.add('d-none');
                button.disabled = true;
                checkout.open();
            });
        }, function () {
            showError('Could not load the payment window. Check your connection and reload the page.');
        });
    }

    if (document.readyState === 'loading') {
        document.addEventListener('DOMContentLoaded', init);
    } else {
        init();
    }

    return { bootstrap: bootstrap };
});
