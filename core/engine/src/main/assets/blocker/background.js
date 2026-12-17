/*
 * Sigma Blocker — bundled content blocker.
 *
 * Runs inside GeckoView as a built-in WebExtension. The list below is a
 * conservative seed: well-known ad/tracker networks only. It is expanded by
 * shipping a new app version (or, later, by downloading signed lists).
 *
 * Deliberately no "storage" or native messaging: the extension must never need
 * permissions it does not use.
 */

var BLOCKED_HOSTS = [
  // Google advertising & analytics
  "doubleclick.net",
  "googleadservices.com",
  "googlesyndication.com",
  "google-analytics.com",
  "googletagmanager.com",
  "googletagservices.com",
  "adservice.google.com",
  "pagead2.googlesyndication.com",
  "analytics.google.com",

  // Meta
  "connect.facebook.net",
  "pixel.facebook.com",

  // Ad exchanges & networks
  "adnxs.com",
  "adsrvr.org",
  "advertising.com",
  "amazon-adsystem.com",
  "appnexus.com",
  "criteo.com",
  "criteo.net",
  "openx.net",
  "pubmatic.com",
  "rubiconproject.com",
  "smartadserver.com",
  "taboola.com",
  "outbrain.com",
  "revcontent.com",
  "mgid.com",
  "zedo.com",
  "propellerads.com",
  "popads.net",
  "adcash.com",

  // Trackers, attribution & session replay
  "scorecardresearch.com",
  "quantserve.com",
  "hotjar.com",
  "mouseflow.com",
  "fullstory.com",
  "mixpanel.com",
  "segment.io",
  "segment.com",
  "amplitude.com",
  "heap.io",
  "newrelic.com",
  "nr-data.net",
  "bugsnag.com",
  "sentry-cdn.com",
  "mc.yandex.ru",
  "statcounter.com",
  "chartbeat.com",
  "parsely.com",
  "matomo.cloud",

  // Mobile ad SDK endpoints
  "applovin.com",
  "unityads.unity3d.com",
  "vungle.com",
  "ironsrc.com",
  "chartboost.com",
  "adjust.com",
  "appsflyer.com",
  "branch.io",
  "kochava.com",
  "singular.net"
];

function hostMatches(host, rule) {
  if (rule.indexOf("/") !== -1) {
    return false;
  }
  return host === rule || host.slice(-rule.length - 1) === "." + rule;
}

function isBlocked(url) {
  try {
    var host = new URL(url).hostname.toLowerCase();
    for (var i = 0; i < BLOCKED_HOSTS.length; i++) {
      if (hostMatches(host, BLOCKED_HOSTS[i])) {
        return true;
      }
    }
  } catch (e) {
    return false;
  }
  return false;
}

browser.webRequest.onBeforeRequest.addListener(
  function (details) {
    return isBlocked(details.url) ? { cancel: true } : {};
  },
  {
    urls: ["<all_urls>"],
    types: [
      "script",
      "image",
      "stylesheet",
      "font",
      "object",
      "xmlhttprequest",
      "sub_frame",
      "media",
      "other"
    ]
  },
  ["blocking"]
);
