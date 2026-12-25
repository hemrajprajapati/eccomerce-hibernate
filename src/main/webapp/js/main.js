/*
 * RequireJS entry point (loaded by the single <script> at the end of common/footer.jsp).
 * Every CDN stylesheet and script, plus the site's own css/style.css and js/app.js,
 * is loaded from here. No page contains <link>/<script> tags for them.
 */
(function () {
    'use strict';

    var loader = document.querySelector('script[data-main]');
    var assetVersion = (loader && loader.getAttribute('data-asset-version')) || '1';

    var CDN = 'https://cdn.jsdelivr.net/npm/';

    requirejs.config({
        // baseUrl is /js/ (taken from data-main)
        paths: {
            // RequireJS plugin that loads stylesheets: 'css!<module>'
            'css': CDN + 'require-css@0.1.10/css.min',

            // CDN libraries (no .js / .css extension)
            'bootstrap': CDN + 'bootstrap@5.3.9/dist/js/bootstrap.bundle.min',
            'bootstrap-css': CDN + 'bootstrap@5.3.9/dist/css/bootstrap.min',
            'bootstrap-icons-css': CDN + 'bootstrap-icons@1.13.2/font/bootstrap-icons.min',

            // Razorpay Checkout (only requested on the payment page, by js/app.js)
            'razorpay': 'https://checkout.razorpay.com/v1/checkout',

            // Site's own stylesheet
            'site-css': '../css/style'
        },
        // checkout.js is a plain script that sets window.Razorpay
        shim: {
            'razorpay': { exports: 'Razorpay' }
        },
        // Cache-busting ?v= for the site's own files only (CDN URLs are already versioned)
        urlArgs: function (id, url) {
            if (/^(https?:)?\/\//.test(url)) {
                return '';
            }
            return (url.indexOf('?') === -1 ? '?' : '&') + 'v=' + assetVersion;
        },
        waitSeconds: 15
    });

    var revealed = false;
    function reveal() {
        if (!revealed) {
            revealed = true;
            document.body.classList.add('assets-ready');
        }
    }
    // Never leave the page hidden if a CDN is slow or unreachable.
    setTimeout(reveal, 4000);

    // Bootstrap first, then the site stylesheet so its rules override Bootstrap's.
    require(['css!bootstrap-css', 'css!bootstrap-icons-css'], function () {
        require(['css!site-css'], reveal, reveal);
    }, reveal);

    // Bootstrap JS (navbar toggle, alerts) and the site's behaviour.
    require(['app']);
})();
