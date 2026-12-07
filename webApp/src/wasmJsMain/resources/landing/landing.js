// Landing page Fast To Win (tệp riêng vì CSP chỉ cho chạy script từ chính trang web).
(function () {
    // Ứng dụng đã cài (PWA) mở thẳng vào game: iOS giữ địa chỉ "/" lúc cài, manifest cũ cũng trỏ về "/".
    var standalone = (window.matchMedia && window.matchMedia('(display-mode: standalone)').matches) ||
        window.navigator.standalone === true;
    if (standalone) {
        window.location.replace('/play');
        return;
    }

    var STORAGE_KEY = 'fastToWin.landingLanguage';

    function applyLanguage(lang) {
        var english = lang === 'en';
        document.documentElement.lang = english ? 'en' : 'vi';
        document.querySelectorAll('[data-en]').forEach(function (el) {
            if (!el.hasAttribute('data-vi')) el.setAttribute('data-vi', el.innerHTML);
            el.innerHTML = english ? el.getAttribute('data-en') : el.getAttribute('data-vi');
        });
        document.querySelectorAll('[data-en-label]').forEach(function (el) {
            if (!el.hasAttribute('data-vi-label')) el.setAttribute('data-vi-label', el.getAttribute('aria-label') || '');
            el.setAttribute('aria-label', english ? el.getAttribute('data-en-label') : el.getAttribute('data-vi-label'));
        });
        document.querySelectorAll('[data-href-en]').forEach(function (el) {
            if (!el.hasAttribute('data-href-vi')) el.setAttribute('data-href-vi', el.getAttribute('href'));
            el.setAttribute('href', english ? el.getAttribute('data-href-en') : el.getAttribute('data-href-vi'));
        });
        document.querySelectorAll('.lang-seg button').forEach(function (button) {
            button.setAttribute('aria-pressed', String(button.getAttribute('data-lang') === lang));
        });
        document.title = english ? 'Fast To Win · Find 1 → 50 faster than your friends' : 'Fast To Win · Tìm số 1 → 50 nhanh hơn bạn bè';
    }

    function setupStores() {
        // Link cửa hàng đặt trong config.js khi ứng dụng đã phát hành công khai: { stores: { appStore, googlePlay } }.
        var stores = (window.FASTTOWIN_CONFIG && window.FASTTOWIN_CONFIG.stores) || {};
        var anyStore = false;
        document.querySelectorAll('[data-store]').forEach(function (link) {
            var url = stores[link.getAttribute('data-store')];
            if (typeof url === 'string' && /^https:\/\//.test(url)) {
                link.setAttribute('href', url);
                link.setAttribute('rel', 'noopener');
                link.hidden = false;
                anyStore = true;
            } else {
                // Chưa phát hành trên cửa hàng này: hiện "Sắp có trên …", không bấm được.
                link.removeAttribute('href');
                link.setAttribute('aria-disabled', 'true');
                link.classList.add('store-soon');
                link.hidden = false;
            }
        });
        document.querySelectorAll('[data-stores-soon]').forEach(function (el) { el.hidden = anyStore; });
    }

    document.addEventListener('DOMContentLoaded', function () {
        var saved = null;
        try { saved = window.localStorage.getItem(STORAGE_KEY); } catch (_) {}
        var lang = saved || ((navigator.language || 'vi').toLowerCase().indexOf('vi') === 0 ? 'vi' : 'en');
        applyLanguage(lang);
        setupStores();
        document.querySelectorAll('.lang-seg button').forEach(function (button) {
            button.addEventListener('click', function () {
                var next = button.getAttribute('data-lang');
                try { window.localStorage.setItem(STORAGE_KEY, next); } catch (_) {}
                applyLanguage(next);
            });
        });
    });
})();
