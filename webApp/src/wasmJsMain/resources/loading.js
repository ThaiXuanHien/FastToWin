// Màn chờ tải A1: đổi chữ sang tiếng Anh theo trình duyệt; ứng dụng gọi fastToWinHideLoading() khi đã vẽ khung đầu tiên.
// Tệp riêng (không viết thẳng trong HTML) vì CSP chỉ cho chạy script từ chính trang web.
(function () {
    var lang = (navigator.language || 'vi').toLowerCase();
    if (lang.indexOf('vi') !== 0) {
        document.documentElement.lang = 'en';
        document.querySelectorAll('#fastToWinLoading [data-en]').forEach(function (el) { el.textContent = el.getAttribute('data-en'); });
        document.querySelectorAll('#fastToWinLoading [data-en-label]').forEach(function (el) { el.setAttribute('aria-label', el.getAttribute('data-en-label')); });
    }
    window.fastToWinHideLoading = function () {
        var el = document.getElementById('fastToWinLoading');
        if (!el || el.classList.contains('done')) return;
        el.classList.add('done');
        setTimeout(function () { if (el.parentNode) el.parentNode.removeChild(el); }, 400);
    };
})();
