// バックグラウンドスクリプト：ページとポップアップからのメッセージを受け取り、
// ストレージへの書き込みを一手に担う（store.js を参照）。
if (typeof importScripts === "function") {
  importScripts("engine.js", "targets.js", "store.js");
}

(function () {
  "use strict";
  const ext = globalThis.browser || globalThis.chrome;
  const store = globalThis.ShutOutStore.create(ext.storage.local);

  ext.runtime.onMessage.addListener(function (msg, sender, sendResponse) {
    // この拡張機能自身のページとコンテンツスクリプトからのメッセージのみ受け付ける。
    if (sender && sender.id && sender.id !== ext.runtime.id) return false;
    store.handle(msg).then(sendResponse, function () { sendResponse(null); });
    return true; // 非同期で応答する
  });
})();
