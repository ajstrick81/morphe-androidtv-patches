// The script the receiver hook evaluates, kept here as readable reference. The copy that is
// actually built and run is the sSCRIPT string in smali/ajstrick81/morphe/receiver/yttv/TvShim$Task.smali;
// this file is byte-for-byte the same text. If you change one, change the other.
//
// Source: the ad-strip script in
// extensions/extension/src/main/java/ajstrick81/morphe/extension/youtubetv/scripts/TvScriptsPayload.java
// (ajstrick81/morphe-androidtv-patches @ 965478a), with two receiver-only additions:
//   1. report() also calls console.log('AMSShim: ' + message), so `adb logcat AMSShim:V` shows it.
//   2. A trailing probe that returns "hook:OK" (or "hook:pending host=...") to the
//      evaluateJavaScript callback, which TvShim$Cb uses for the adaptive cadence.
// Kept locally on purpose so the toolkit is self-contained; re-diff against the upstream file
// after receiver upgrades to catch InnerTube/server-side drift.
// Strip YouTube TV ads at the JSON.parse boundary: every InnerTube response is parsed here
// before the player/feed code reads it, so deleting the ad schedule and the sponsored feed
// items takes effect without touching playback. Ported from farotv-patches ads.js/runtime.js
// (GPLv3), itself based on DylanDuff/utv-runtime (MIT).
(function () {
    if (location.hostname !== 'www.youtube.com' || window.__ytvAds) return;
    window.__ytvAds = true;

    var AD_KEYS = ['adPlacements', 'adSlots', 'playerAds', 'adBreakHeartbeatParams'];
    var AD_ITEMS = ['adSlotRenderer', 'inFeedAdLayoutRenderer', 'promotedVideoRenderer',
        'compactPromotedVideoRenderer', 'promotedSparklesWebRenderer'];
    var RESPONSE_KEYS = ['responseContext', 'contents', 'onResponseReceivedActions',
        'continuationContents', 'playerResponse', 'adPlacements', 'playerAds'];
    var MAX_DEPTH = 24;

    var failureReported = false;

    function owns(object, key) {
        return Object.prototype.hasOwnProperty.call(object, key);
    }

    // Only touch InnerTube responses; unrelated JSON that happens to have an
    // "adSlots"-like key must come back unchanged.
    function isInnerTube(value) {
        for (var i = 0; i < RESPONSE_KEYS.length; i++) {
            if (owns(value, RESPONSE_KEYS[i])) return true;
        }
        return false;
    }

    // Feed items that are ads. Seen on Home: adSlotRenderer wrapping an
    // inFeedAdLayoutRenderer, as the first tile of the first shelf.
    function isAdItem(item) {
        if (!item || typeof item !== 'object' || Array.isArray(item)) return false;
        for (var i = 0; i < AD_ITEMS.length; i++) {
            if (owns(item, AD_ITEMS[i])) return true;
        }
        return false;
    }

    function strip(value, depth) {
        if (!value || typeof value !== 'object' || depth > MAX_DEPTH) return 0;
        var hits = 0;
        if (Array.isArray(value)) {
            for (var i = value.length - 1; i >= 0; i--) {
                if (isAdItem(value[i])) {
                    value.splice(i, 1);
                    hits++;
                } else {
                    hits += strip(value[i], depth + 1);
                }
            }
            return hits;
        }
        for (var k = 0; k < AD_KEYS.length; k++) {
            if (owns(value, AD_KEYS[k])) {
                delete value[AD_KEYS[k]];
                hits++;
            }
        }
        for (var key in value) {
            if (owns(value, key)) hits += strip(value[key], depth + 1);
        }
        return hits;
    }

    // Cobalt drops evaluateJavaScript's return value, so the only observable
    // channel back to Java is the page title: titleWasSet is patched to log it.
    function report(message) { console.log('AMSShim: ' + message);
        document.title = 'tvp:' + message;
    }

    var parse = JSON.parse;
    JSON.parse = function () {
        var result = parse.apply(this, arguments);
        if (!result || typeof result !== 'object') return result;
        try {
            if (!isInnerTube(result)) return result;
            var hits = strip(result, 0);
            if (hits > 0) report('ads: removed ' + hits + ' ad object(s)');
        } catch (e) {
            if (!failureReported) {
                failureReported = true;
                report('ads: strip failed: ' + e);
            }
        }
        return result;
    };

    report('ads: hook installed');
})();;(function(){ if (window.__ytvAds) return "hook:OK"; return "hook:pending host=" + location.hostname; })();
