import SafariServices
import os.log

/// Safari の Web 拡張機能にはネイティブのハンドラが必須。ShutOut は状態をすべて
/// 拡張機能側のストレージに保存するため、ここでは応答を返すだけ。
final class SafariWebExtensionHandler: NSObject, NSExtensionRequestHandling {
    func beginRequest(with context: NSExtensionContext) {
        let request = context.inputItems.first as? NSExtensionItem
        let message = request?.userInfo?[SFExtensionMessageKey]
        os_log(.default, "ShutOut extension received message: %{public}@", String(describing: message))

        let response = NSExtensionItem()
        response.userInfo = [SFExtensionMessageKey: ["ok": true]]
        context.completeRequest(returningItems: [response], completionHandler: nil)
    }
}
