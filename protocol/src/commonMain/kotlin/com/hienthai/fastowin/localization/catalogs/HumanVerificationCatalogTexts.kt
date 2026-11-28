package com.hienthai.fastowin.localization.catalogs

import com.hienthai.fastowin.localization.AppLanguage
import com.hienthai.fastowin.localization.TextKey

/** SEC-07: copy for the Turnstile challenge shown before sign-up, password reset and code resends. */
internal fun humanVerificationTexts(language: AppLanguage): Map<TextKey, String> = if (language == AppLanguage.VIETNAMESE) mapOf(
    TextKey.HumanVerificationTitle to "Xác minh nhanh",
    TextKey.HumanVerificationDescription to "Giúp chúng tôi chặn tài khoản ảo.",
    TextKey.HumanVerificationLoading to "Đang kiểm tra trình duyệt…",
    TextKey.HumanVerificationRequired to "Vui lòng hoàn tất bước xác minh để tiếp tục.",
    TextKey.HumanVerificationFailed to "Xác minh không thành công. Vui lòng thử lại.",
    TextKey.HumanVerificationUnavailable to "Chưa thể xác minh lúc này. Vui lòng thử lại sau.",
) else mapOf(
    TextKey.HumanVerificationTitle to "Quick check",
    TextKey.HumanVerificationDescription to "Helps us block fake accounts.",
    TextKey.HumanVerificationLoading to "Checking your browser…",
    TextKey.HumanVerificationRequired to "Complete the verification to continue.",
    TextKey.HumanVerificationFailed to "Verification failed. Please try again.",
    TextKey.HumanVerificationUnavailable to "Verification isn't available right now. Please try again later.",
)
