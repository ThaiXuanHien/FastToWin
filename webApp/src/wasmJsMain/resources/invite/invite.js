// Trang link mời bạn fasttowin.xyz/invite/MÃ (issue #187). Tệp riêng vì CSP chỉ cho chạy script từ chính trang web.
(function () {
    var match = /^\/invite\/([A-Za-z0-9]{6,12})\/?$/.exec(window.location.pathname);
    var code = match ? match[1].toUpperCase() : null;

    // PWA đã cài: vào thẳng game, mã đi theo route /join/MÃ để app giữ lại.
    var standalone = (window.matchMedia && window.matchMedia('(display-mode: standalone)').matches) ||
        window.navigator.standalone === true;
    if (standalone) {
        window.location.replace(code ? '/join/' + code : '/play');
        return;
    }

    var STORAGE_KEY = 'fastToWin.landingLanguage';
    var copiedText = { vi: 'Đã chép mã mời.', en: 'Invite code copied.' };
    var namedTitle = { vi: ' mời bạn chơi Fast To Win', en: ' invited you to play Fast To Win' };
    var lang = 'vi';
    var inviterName = null;

    // Tên người mời là chữ người chơi tự đặt: chỉ gán bằng textContent, không bao giờ qua innerHTML.
    function renderTitle() {
        var title = document.getElementById('invite-title');
        if (!title || !inviterName) return;
        title.textContent = inviterName + namedTitle[lang];
        document.title = title.textContent;
    }

    function loadInviter() {
        if (!code || !window.fetch) return;
        fetch('/api/referrals/invite/' + encodeURIComponent(code), { headers: { Accept: 'application/json' }, cache: 'no-store' })
            .then(function (response) { return response.ok ? response.json() : null; })
            .then(function (body) {
                var name = body && typeof body.inviterName === 'string' ? body.inviterName.trim() : '';
                if (!name) return;
                inviterName = name.length > 32 ? name.slice(0, 32) : name;
                renderTitle();
            })
            .catch(function () {});
    }

    function applyLanguage(next) {
        lang = next === 'en' ? 'en' : 'vi';
        var english = lang === 'en';
        document.documentElement.lang = lang;
        document.querySelectorAll('[data-en]').forEach(function (el) {
            if (!el.hasAttribute('data-vi')) el.setAttribute('data-vi', el.textContent);
            el.textContent = english ? el.getAttribute('data-en') : el.getAttribute('data-vi');
        });
        document.querySelectorAll('[data-en-label]').forEach(function (el) {
            if (!el.hasAttribute('data-vi-label')) el.setAttribute('data-vi-label', el.getAttribute('aria-label') || '');
            el.setAttribute('aria-label', english ? el.getAttribute('data-en-label') : el.getAttribute('data-vi-label'));
        });
        document.querySelectorAll('.lang-seg button').forEach(function (button) {
            button.setAttribute('aria-pressed', String(button.getAttribute('data-lang') === lang));
        });
        document.title = english ? "You're invited to play Fast To Win" : 'Bạn được mời chơi Fast To Win';
        renderTitle();
    }

    // Link Google Play kèm referrer=invite_MÃ để app Android tự điền mã sau khi cài (Install Referrer).
    function storeUrl(kind, url) {
        if (kind !== 'googlePlay' || !code) return url;
        return url + (url.indexOf('?') >= 0 ? '&' : '?') + 'referrer=' + encodeURIComponent('invite_' + code);
    }

    function setupStores() {
        var stores = (window.FASTTOWIN_CONFIG && window.FASTTOWIN_CONFIG.stores) || {};
        var anyStore = false;
        document.querySelectorAll('[data-store]').forEach(function (link) {
            var kind = link.getAttribute('data-store');
            var url = stores[kind];
            if (typeof url === 'string' && /^https:\/\//.test(url)) {
                link.setAttribute('href', storeUrl(kind, url));
                link.setAttribute('rel', 'noopener');
                link.hidden = false;
                anyStore = true;
            }
        });
        document.querySelectorAll('[data-stores-soon]').forEach(function (el) { el.hidden = anyStore; });
    }

    function copy(text) {
        if (navigator.clipboard && window.isSecureContext) return navigator.clipboard.writeText(text);
        return new Promise(function (resolve, reject) {
            var area = document.createElement('textarea');
            area.value = text;
            area.setAttribute('readonly', '');
            area.style.position = 'fixed';
            area.style.opacity = '0';
            document.body.appendChild(area);
            area.select();
            var ok = false;
            try { ok = document.execCommand('copy'); } catch (_) {}
            document.body.removeChild(area);
            ok ? resolve() : reject();
        });
    }

    document.addEventListener('DOMContentLoaded', function () {
        var saved = null;
        try { saved = window.localStorage.getItem(STORAGE_KEY); } catch (_) {}
        applyLanguage(saved || ((navigator.language || 'vi').toLowerCase().indexOf('vi') === 0 ? 'vi' : 'en'));
        document.querySelectorAll('.lang-seg button').forEach(function (button) {
            button.addEventListener('click', function () {
                var next = button.getAttribute('data-lang');
                try { window.localStorage.setItem(STORAGE_KEY, next); } catch (_) {}
                applyLanguage(next);
            });
        });
        setupStores();

        var codeEl = document.querySelector('[data-invite-code]');
        var copyButton = document.querySelector('[data-copy]');
        var play = document.querySelector('[data-play]');
        var openApp = document.querySelector('[data-open-app]');
        if (!code) {
            // Địa chỉ sai: vẫn cho vào game, ẩn phần mã.
            document.querySelector('.invite-code').hidden = true;
            return;
        }
        codeEl.textContent = code;
        loadInviter();
        play.setAttribute('href', '/join/' + code);
        if (/Android|iPhone|iPad|iPod/i.test(navigator.userAgent)) {
            openApp.setAttribute('href', 'fasttowin://invite/' + code);
            openApp.hidden = false;
        }
        var status = document.querySelector('[data-copied]');
        copyButton.addEventListener('click', function () {
            copy(code).then(function () { status.textContent = copiedText[lang]; }, function () { status.textContent = ''; });
        });
    });
})();
