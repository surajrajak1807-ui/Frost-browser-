// Network-level blocker: cancels ad & tracker scripts before they download
const BLOCKED_HOSTS = [
  "*://*.doubleclick.net/*",
  "*://*.googlesyndication.com/*",
  "*://*.googleadservices.com/*",
  "*://*.google-analytics.com/*",
  "*://*.googletagmanager.com/*",
  "*://*.facebook.net/*",
  "*://*.adnxs.com/*",
  "*://*.taboola.com/*",
  "*://*.outbrain.com/*",
  "*://*.amazon-adsystem.com/*"
];

browser.webRequest.onBeforeRequest.addListener(
  () => ({ cancel: true }),
  { urls: BLOCKED_HOSTS },
  ["blocking"]
);
