import Foundation
import CoreLocation
import Security
import UIKit

/// Native iOS device capabilities service for AION (`aion/device@1.0.0`):
/// CoreLocation GPS, Keychain secure storage, UIActivityViewController Share Sheet, haptics, and app metadata.
final class AionDeviceService: AionExtService {
    private static let serviceId = "dev.aion.ext.device.secure"

    static func invoke(
        method: String,
        args: [Any],
        clientEnv: [String: String],
        completion: @escaping (Result<Any, Error>) -> Void
    ) {
        switch method {
        case "get_location":
            let mgr = CLLocationManager()
            let status = mgr.authorizationStatus
            if status == .denied || status == .restricted {
                completion(.failure(makeError("permission_denied", "Location permission denied")))
                return
            }
            if let loc = mgr.location {
                completion(.success([
                    "lat": loc.coordinate.latitude,
                    "lng": loc.coordinate.longitude,
                    "accuracy_m": loc.horizontalAccuracy,
                    "ts": Int64(loc.timestamp.timeIntervalSince1970 * 1000.0)
                ]))
            } else {
                completion(.failure(makeError("location_unavailable", "No cached location fix available")))
            }
        case "secure_set":
            let key = (args.count > 0 ? args[0] as? String : nil) ?? ""
            let val = (args.count > 1 ? args[1] as? String : nil) ?? ""
            completion(.success(keychainSet(key: key, value: val)))
        case "secure_get":
            let key = (args.count > 0 ? args[0] as? String : nil) ?? ""
            completion(.success(keychainGet(key: key) ?? ""))
        case "secure_del":
            let key = (args.count > 0 ? args[0] as? String : nil) ?? ""
            completion(.success(keychainDel(key: key)))
        case "share":
            let text = (args.count > 0 ? args[0] as? String : nil) ?? ""
            DispatchQueue.main.async {
                if let scene = UIApplication.shared.connectedScenes.first as? UIWindowScene,
                   let root = scene.windows.first?.rootViewController {
                    let vc = UIActivityViewController(activityItems: [text], applicationActivities: nil)
                    root.present(vc, animated: true)
                    completion(.success(true))
                } else {
                    completion(.failure(makeError("share_failed", "No active UIWindowScene")))
                }
            }
        case "haptic":
            let styleStr = (args.count > 0 ? args[0] as? String : nil) ?? "medium"
            DispatchQueue.main.async {
                let style: UIImpactFeedbackGenerator.FeedbackStyle =
                    styleStr == "heavy" ? .heavy : (styleStr == "light" ? .light : .medium)
                let gen = UIImpactFeedbackGenerator(style: style)
                gen.prepare()
                gen.impactOccurred()
            }
            completion(.success(true))
        case "app_info":
            let name = Bundle.main.object(forInfoDictionaryKey: "CFBundleDisplayName") as? String
                ?? Bundle.main.object(forInfoDictionaryKey: "CFBundleName") as? String
                ?? "AION App"
            let ver = Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? "1.0.0"
            completion(.success(["name": name, "version": ver, "platform": "ios"]))
        default:
            completion(.failure(makeError("storage_error", "Unknown aion/device method `\(method)`")))
        }
    }

    private static func keychainSet(key: String, value: String) -> Bool {
        guard !key.isEmpty, let data = value.data(using: .utf8) else { return false }
        let query: [String: Any] = [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: serviceId,
            kSecAttrAccount as String: key
        ]
        SecItemDelete(query as CFDictionary)
        var item = query
        item[kSecValueData as String] = data
        return SecItemAdd(item as CFDictionary, nil) == errSecSuccess
    }

    private static func keychainGet(key: String) -> String? {
        let query: [String: Any] = [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: serviceId,
            kSecAttrAccount as String: key,
            kSecReturnData as String: true,
            kSecMatchLimit as String: kSecMatchLimitOne
        ]
        var result: AnyObject?
        guard SecItemCopyMatching(query as CFDictionary, &result) == errSecSuccess,
              let data = result as? Data else { return nil }
        return String(data: data, encoding: .utf8)
    }

    private static func keychainDel(key: String) -> Bool {
        let query: [String: Any] = [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: serviceId,
            kSecAttrAccount as String: key
        ]
        let st = SecItemDelete(query as CFDictionary)
        return st == errSecSuccess || st == errSecItemNotFound
    }

    private static func makeError(_ code: String, _ msg: String) -> NSError {
        NSError(domain: "dev.aion.ext.device", code: 1, userInfo: [NSLocalizedDescriptionKey: "\(code): \(msg)"])
    }
}
