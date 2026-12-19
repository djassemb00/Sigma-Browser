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

var NATIVE_APP = "sigma";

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

/*
 * Data saver.
 *
 * GeckoView 150 exposes no setting to stop image loads, so the browser asks
 * this extension to do it. The flag lives in the app, not here: the extension
 * asks for it once per top-level navigation and caches the answer. That costs
 * one tiny message per page load instead of one per request.
 */
var dataSaver = false;
var blockMedia = false;
var blockScripts = false;
var configInFlight = false;

function refreshDataSaver() {
  if (configInFlight || !browser.runtime || !browser.runtime.sendNativeMessage) return;
  configInFlight = true;
  try {
    Promise.resolve(browser.runtime.sendNativeMessage(NATIVE_APP, { type: "config" }))
      .then(function (reply) {
        dataSaver = !!(reply && reply.dataSaver);
        blockMedia = !!(reply && reply.media);
        blockScripts = !!(reply && reply.scripts);
      })
      .catch(function () {
        // No answer means no data saver: never block on a failed handshake.
        dataSaver = false;
        blockMedia = false;
        blockScripts = false;
      })
      .then(function () {
        configInFlight = false;
      });
  } catch (e) {
    configInFlight = false;
    dataSaver = false;
    blockMedia = false;
    blockScripts = false;
  }
}

browser.webRequest.onBeforeRequest.addListener(
  function (details) {
    if (details.type === "main_frame") refreshDataSaver();
    if (dataSaver && details.type === "image") return { cancel: true };
    // Video/audio and scripts are opt-in layers on top of the master switch:
    // they save the most data and break the most pages, so they are never on
    // unless the user asked for them by name.
    if (dataSaver && blockMedia && details.type === "media") return { cancel: true };
    if (dataSaver && blockScripts && details.type === "script") return { cancel: true };
    return isBlocked(details.url) ? { cancel: true } : {};
  },
  {
    urls: ["<all_urls>"],
    types: [
      "main_frame",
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
