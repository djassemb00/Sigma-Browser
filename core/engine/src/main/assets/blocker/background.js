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

// Curated seed: maintained by hand, with the reason each group is here.
// tools/blocklist_bundled.py never touches this array — it only rewrites
// IMPORTED_HOSTS below, so a bulk import cannot erase the reasoning.
var CURATED_HOSTS = [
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

// BEGIN GENERATED: tools/blocklist_bundled.py (do not edit by hand)
var IMPORTED_HOSTS = [];
// END GENERATED

var BLOCKED_HOSTS = CURATED_HOSTS.concat(IMPORTED_HOSTS);

function hostMatches(host, rule) {
  if (rule.indexOf("/") !== -1) {
    return false;
  }
  return host === rule || host.slice(-rule.length - 1) === "." + rule;
}

function isBlocked(url) {
  try {
    var host = new URL(url).hostname.toLowerCase();
    for (var i = 0; i < activeRules.length; i++) {
      if (hostMatches(host, activeRules[i])) {
        return true;
      }
    }
  } catch (e) {
    return false;
  }
  return false;
}

/*
 * Downloaded rules.
 *
 * The bundled list above only changes with a new APK. Signed lists that the app
 * downloaded (docs/BLOCKLIST_AR.md) arrive through the same native-messaging
 * channel the data saver already uses: one message, `{type: "hosts"}`, answered
 * with `{version, hosts}`. The app validates and signs them; this file still
 * re-sanitises every entry, because a bug in the app must not become a rule
 * like "bank.example/../".
 *
 * Rules are fetched once at startup and retried on a top-level navigation while
 * no answer has arrived; after that the set is stable until the extension is
 * reloaded. A page load therefore costs no extra message once the list is known.
 */
var HOST_RULE = /^[a-z0-9]([a-z0-9.-]*[a-z0-9])?$/;

var remoteHosts = [];
var hostsVersion = 0;
var hostsInFlight = false;
var activeRules = BLOCKED_HOSTS;

function sanitizeRule(rule) {
  if (typeof rule !== "string") {
    return null;
  }
  var value = rule.trim().toLowerCase();
  if (!value || value.length > 253) {
    return null;
  }
  if (!HOST_RULE.test(value) || value.indexOf(".") === -1) {
    return null;
  }
  // Per label: "bad-.example" passes the whole-string pattern but its label is
  // invalid, and a rule the matcher cannot reason about never fires.
  var labels = value.split(".");
  for (var i = 0; i < labels.length; i++) {
    var label = labels[i];
    if (!label || label.length > 63 || label.charAt(0) === "-" || label.charAt(label.length - 1) === "-") {
      return null;
    }
  }
  return value;
}

function rebuildRules() {
  var seen = Object.create(null);
  var merged = [];
  var all = BLOCKED_HOSTS.concat(remoteHosts);
  for (var i = 0; i < all.length; i++) {
    var rule = sanitizeRule(all[i]);
    if (!rule || seen[rule]) {
      continue;
    }
    seen[rule] = true;
    merged.push(rule);
  }
  activeRules = merged;
}

function refreshHosts() {
  if (hostsInFlight || !browser.runtime || !browser.runtime.sendNativeMessage) {
    return;
  }
  hostsInFlight = true;
  try {
    Promise.resolve(browser.runtime.sendNativeMessage(NATIVE_APP, { type: "hosts" }))
      .then(function (reply) {
        var version = (reply && typeof reply.version === "number") ? reply.version : 0;
        var hosts = (reply && reply.hosts && reply.hosts.length) ? reply.hosts : [];
        if (version === hostsVersion && hosts.length === remoteHosts.length) {
          return;
        }
        hostsVersion = version;
        remoteHosts = hosts;
        rebuildRules();
      })
      .catch(function () {
        // No answer means bundled rules only: never block on a failed handshake.
      })
      .then(function () {
        hostsInFlight = false;
      });
  } catch (e) {
    hostsInFlight = false;
  }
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
    if (details.type === "main_frame") {
      refreshDataSaver();
      if (hostsVersion === 0) refreshHosts();
    }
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

// Ask once now, so the first page already uses the downloaded list if any.
refreshHosts();
