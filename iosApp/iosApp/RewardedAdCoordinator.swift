import Foundation
import UIKit
import GoogleMobileAds
import UserMessagingPlatform
import Shared

/// Owns Google Mobile Ads + UMP for the shared Kotlin rewarded-ad driver (`IosRewardedAdDriver`).
/// Kotlin decides when each step may run (age gate, consent, mode); this class only performs it
/// on the main thread and reports back with the request token. The reward itself is granted by the
/// server from Google's signed SSV callback, never from `userDidEarnRewardHandler`.
/// No App Tracking Transparency prompt: requests are always non-personalized.
final class RewardedAdCoordinator: NSObject, IosRewardedAdHost {
    static let shared = RewardedAdCoordinator()

    private var started = false
    private var generation = 0
    private var loadedAd: RewardedAd?
    private var presentation: RewardedPresentation?

    /// Call at launch, before Compose creates the rewarded ad gateway. Does not start the SDK.
    func install() {
        IosRewardedAdBridge.shared.install(host: self)
    }

    func requestConsent(token: Int32, underAgeOfConsent: Bool, debugGeographyEea: Bool, testDeviceIds: [String]) {
        Task { @MainActor in
            let parameters = RequestParameters()
            parameters.isTaggedForUnderAgeOfConsent = underAgeOfConsent
            if debugGeographyEea {
                let debugSettings = DebugSettings()
                debugSettings.testDeviceIdentifiers = testDeviceIds
                debugSettings.geography = .EEA
                parameters.debugSettings = debugSettings
            }
            ConsentInformation.shared.requestConsentInfoUpdate(with: parameters) { error in
                Task { @MainActor in
                    if error != nil {
                        // A valid earlier choice can still allow ads when the refresh fails offline.
                        IosRewardedAdBridge.shared.onConsent(token: token, completed: ConsentInformation.shared.canRequestAds)
                        return
                    }
                    do {
                        try await ConsentForm.loadAndPresentIfRequired(from: RewardedAdCoordinator.topViewController())
                        IosRewardedAdBridge.shared.onConsent(token: token, completed: true)
                    } catch {
                        IosRewardedAdBridge.shared.onConsent(token: token, completed: false)
                    }
                }
            }
        }
    }

    func startAds(token: Int32, ageTreatment: Int32, testDeviceIds: [String]) {
        Task { @MainActor in
            let configuration = MobileAds.shared.requestConfiguration
            switch ageTreatment {
            case 1: configuration.ageRestrictedTreatment = .child
            case 2: configuration.ageRestrictedTreatment = .teen
            default: configuration.ageRestrictedTreatment = .unspecified
            }
            configuration.maxAdContentRating = GADMaxAdContentRating.general
            configuration.publisherPrivacyPersonalizationState = .disabled
            configuration.testDeviceIdentifiers = testDeviceIds
            if !self.started {
                self.started = true
                MobileAds.shared.start()
            }
            IosRewardedAdBridge.shared.onStarted(token: token)
        }
    }

    func loadAd(token: Int32, adUnitId: String) {
        Task { @MainActor in
            self.generation += 1
            let fence = self.generation
            self.loadedAd = nil
            do {
                let ad = try await RewardedAd.load(with: adUnitId, request: Request())
                if fence == self.generation {
                    self.loadedAd = ad
                    IosRewardedAdBridge.shared.onLoaded(token: token, success: true)
                } else {
                    IosRewardedAdBridge.shared.onLoaded(token: token, success: false)
                }
            } catch {
                IosRewardedAdBridge.shared.onLoaded(token: token, success: false)
            }
        }
    }

    func showAd(token: Int32, customData: String) {
        Task { @MainActor in
            guard let ad = self.loadedAd, let root = RewardedAdCoordinator.topViewController() else {
                IosRewardedAdBridge.shared.onShowFinished(token: token, result: IosRewardedAdBridge.shared.SHOW_UNAVAILABLE)
                return
            }
            self.loadedAd = nil
            // Only the opaque, single-use server nonce. No user identifier is sent to Google.
            let options = ServerSideVerificationOptions()
            options.customRewardText = customData
            ad.serverSideVerificationOptions = options
            let presentation = RewardedPresentation(token: token, ad: ad) { finished in
                let coordinator = RewardedAdCoordinator.shared
                if coordinator.presentation === finished { coordinator.presentation = nil }
            }
            self.presentation = presentation
            ad.fullScreenContentDelegate = presentation
            ad.present(from: root) {
                presentation.earned = true
            }
        }
    }

    func showPrivacyOptions(token: Int32) {
        Task { @MainActor in
            do {
                try await ConsentForm.presentPrivacyOptionsForm(from: RewardedAdCoordinator.topViewController())
            } catch {
                // The form reports its own errors; Kotlin re-reads the consent state afterwards.
            }
            IosRewardedAdBridge.shared.onPrivacyOptionsFinished(token: token)
        }
    }

    func discardAd() {
        generation += 1
        loadedAd = nil
    }

    func canRequestAds() -> Bool {
        ConsentInformation.shared.canRequestAds
    }

    func privacyOptionsRequired() -> Bool {
        ConsentInformation.shared.privacyOptionsRequirementStatus == .required
    }

    @MainActor
    static func topViewController() -> UIViewController? {
        let scenes = UIApplication.shared.connectedScenes.compactMap { $0 as? UIWindowScene }
        let windows = scenes.flatMap { $0.windows }
        var top = (windows.first { $0.isKeyWindow } ?? windows.first)?.rootViewController
        while let presented = top?.presentedViewController {
            top = presented
        }
        return top
    }
}

/// Keeps the ad alive while it is on screen and reports exactly one outcome.
private final class RewardedPresentation: NSObject, FullScreenContentDelegate {
    let token: Int32
    let ad: RewardedAd
    var earned = false
    private var finished = false
    private let onFinished: (RewardedPresentation) -> Void

    init(token: Int32, ad: RewardedAd, onFinished: @escaping (RewardedPresentation) -> Void) {
        self.token = token
        self.ad = ad
        self.onFinished = onFinished
    }

    func adDidDismissFullScreenContent(_ ad: FullScreenPresentingAd) {
        // Google calls the reward handler before dismissal.
        finish(earned ? IosRewardedAdBridge.shared.SHOW_EARNED : IosRewardedAdBridge.shared.SHOW_DISMISSED)
    }

    func ad(_ ad: FullScreenPresentingAd, didFailToPresentFullScreenContentWithError error: Error) {
        finish(IosRewardedAdBridge.shared.SHOW_UNAVAILABLE)
    }

    private func finish(_ result: Int32) {
        guard !finished else { return }
        finished = true
        IosRewardedAdBridge.shared.onShowFinished(token: token, result: result)
        onFinished(self)
    }
}
