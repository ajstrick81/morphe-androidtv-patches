.class public Lajstrick81/morphe/receiver/yttv/TvShim$Task;
.super Ljava/lang/Object;
.implements Ljava/lang/Runnable;

.field private static final sSCRIPT:Ljava/lang/String;
.field private static sCount:I

.method static constructor <clinit>()V
    .locals 1
    const-string v0, "// Strip YouTube TV ads at the JSON.parse boundary: every InnerTube response is parsed here\n// before the player/feed code reads it, so deleting the ad schedule and the sponsored feed\n// items takes effect without touching playback. Ported from farotv-patches ads.js/runtime.js\n// (GPLv3), itself based on DylanDuff/utv-runtime (MIT).\n(function () {\n    if (location.hostname !== 'www.youtube.com' || window.__ytvAds) return;\n    window.__ytvAds = true;\n\n    var AD_KEYS = ['adPlacements', 'adSlots', 'playerAds', 'adBreakHeartbeatParams'];\n    var AD_ITEMS = ['adSlotRenderer', 'inFeedAdLayoutRenderer', 'promotedVideoRenderer',\n        'compactPromotedVideoRenderer', 'promotedSparklesWebRenderer'];\n    var RESPONSE_KEYS = ['responseContext', 'contents', 'onResponseReceivedActions',\n        'continuationContents', 'playerResponse', 'adPlacements', 'playerAds'];\n    var MAX_DEPTH = 24;\n\n    var failureReported = false;\n\n    function owns(object, key) {\n        return Object.prototype.hasOwnProperty.call(object, key);\n    }\n\n    // Only touch InnerTube responses; unrelated JSON that happens to have an\n    // \"adSlots\"-like key must come back unchanged.\n    function isInnerTube(value) {\n        for (var i = 0; i < RESPONSE_KEYS.length; i++) {\n            if (owns(value, RESPONSE_KEYS[i])) return true;\n        }\n        return false;\n    }\n\n    // Feed items that are ads. Seen on Home: adSlotRenderer wrapping an\n    // inFeedAdLayoutRenderer, as the first tile of the first shelf.\n    function isAdItem(item) {\n        if (!item || typeof item !== 'object' || Array.isArray(item)) return false;\n        for (var i = 0; i < AD_ITEMS.length; i++) {\n            if (owns(item, AD_ITEMS[i])) return true;\n        }\n        return false;\n    }\n\n    function strip(value, depth) {\n        if (!value || typeof value !== 'object' || depth > MAX_DEPTH) return 0;\n        var hits = 0;\n        if (Array.isArray(value)) {\n            for (var i = value.length - 1; i >= 0; i--) {\n                if (isAdItem(value[i])) {\n                    value.splice(i, 1);\n                    hits++;\n                } else {\n                    hits += strip(value[i], depth + 1);\n                }\n            }\n            return hits;\n        }\n        for (var k = 0; k < AD_KEYS.length; k++) {\n            if (owns(value, AD_KEYS[k])) {\n                delete value[AD_KEYS[k]];\n                hits++;\n            }\n        }\n        for (var key in value) {\n            if (owns(value, key)) hits += strip(value[key], depth + 1);\n        }\n        return hits;\n    }\n\n    // Cobalt drops evaluateJavaScript's return value, so the only observable\n    // channel back to Java is the page title: titleWasSet is patched to log it.\n    function report(message) { console.log('AMSShim: ' + message);\n        document.title = 'tvp:' + message;\n    }\n\n    var parse = JSON.parse;\n    JSON.parse = function () {\n        var result = parse.apply(this, arguments);\n        if (!result || typeof result !== 'object') return result;\n        try {\n            if (!isInnerTube(result)) return result;\n            var hits = strip(result, 0);\n            if (hits > 0) report('ads: removed ' + hits + ' ad object(s)');\n        } catch (e) {\n            if (!failureReported) {\n                failureReported = true;\n                report('ads: strip failed: ' + e);\n            }\n        }\n        return result;\n    };\n\n    report('ads: hook installed');\n})();;(function(){ if (window.__ytvAds) return \"hook:OK\"; return \"hook:pending host=\" + location.hostname; })();\n\n"
    sput-object v0, Lajstrick81/morphe/receiver/yttv/TvShim$Task;->sSCRIPT:Ljava/lang/String;
    return-void
.end method

.method public constructor <init>()V
    .locals 1
    invoke-direct {p0}, Ljava/lang/Object;-><init>()V
    return-void
.end method

.method public run()V
    .locals 8

    .catch Ljava/lang/Throwable; {:try_eval .. :eval_end} :err_eval

    :try_eval
    invoke-static {}, Lorg/chromium/chromecast/shell/WebContentsRegistry;->wcsVivos()Ljava/util/ArrayList;
    move-result-object v1
    invoke-virtual {v1}, Ljava/util/ArrayList;->iterator()Ljava/util/Iterator;
    move-result-object v2
    :wl
    invoke-interface {v2}, Ljava/util/Iterator;->hasNext()Z
    move-result v3
    if-eqz v3, :after_loop
    invoke-interface {v2}, Ljava/util/Iterator;->next()Ljava/lang/Object;
    move-result-object v3
    check-cast v3, Lorg/chromium/content_public/browser/WebContents;
    invoke-interface {v3}, Lorg/chromium/content_public/browser/WebContents;->isDestroyed()Z
    move-result v4
    if-nez v4, :wl
    sget-object v4, Lajstrick81/morphe/receiver/yttv/TvShim$Task;->sSCRIPT:Ljava/lang/String;
    new-instance v5, Lajstrick81/morphe/receiver/yttv/TvShim$Cb;
    invoke-direct {v5}, Lajstrick81/morphe/receiver/yttv/TvShim$Cb;-><init>()V
    invoke-interface {v3, v4, v5}, Lorg/chromium/content_public/browser/WebContents;->evaluateJavaScript(Ljava/lang/String;Lorg/chromium/content_public/browser/JavaScriptCallback;)V
    sget v5, Lajstrick81/morphe/receiver/yttv/TvShim$Task;->sCount:I
    add-int/lit8 v5, v5, 0x1
    sput v5, Lajstrick81/morphe/receiver/yttv/TvShim$Task;->sCount:I
    rem-int/lit8 v5, v5, 0x14
    if-nez v5, :wl
    const-string v5, "TvShim"
    new-instance v6, Ljava/lang/StringBuilder;
    invoke-direct {v6}, Ljava/lang/StringBuilder;-><init>()V
    const-string v7, "evals enviados: "
    invoke-virtual {v6, v7}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    sget v7, Lajstrick81/morphe/receiver/yttv/TvShim$Task;->sCount:I
    invoke-virtual {v6, v7}, Ljava/lang/StringBuilder;->append(I)Ljava/lang/StringBuilder;
    invoke-virtual {v6}, Ljava/lang/StringBuilder;->toString()Ljava/lang/String;
    move-result-object v6
    invoke-static {v5, v6}, Landroid/util/Log;->w(Ljava/lang/String;Ljava/lang/String;)I
    goto/16 :wl
    :after_loop
    :eval_end
    :resched
    sget-object v1, Lajstrick81/morphe/receiver/yttv/TvShim;->sHandler:Landroid/os/Handler;
    if-eqz v1, :done
    # B5: racha estable >= 40 respuestas "hook:OK" -> re-agendar cada 10s en vez de 1.5s
    sget v2, Lajstrick81/morphe/receiver/yttv/TvShim;->sOkStreak:I
    const/16 v3, 0x28
    if-lt v2, v3, :intervalo_normal
    const-wide/16 v2, 0x2710
    goto :post
    :intervalo_normal
    const-wide/16 v2, 0x5dc
    :post
    invoke-virtual {v1, p0, v2, v3}, Landroid/os/Handler;->postDelayed(Ljava/lang/Runnable;J)Z
    return-void
    :done
    return-void

    :err_eval
    move-exception v1
    sget v4, Lajstrick81/morphe/receiver/yttv/TvShim$Task;->sCount:I
    rem-int/lit8 v4, v4, 0x5
    if-nez v4, :resched_quiet
    new-instance v4, Ljava/lang/StringBuilder;
    invoke-direct {v4}, Ljava/lang/StringBuilder;-><init>()V
    const-string v2, "eval failed: "
    invoke-virtual {v4, v2}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    invoke-virtual {v1}, Ljava/lang/Throwable;->toString()Ljava/lang/String;
    move-result-object v2
    invoke-virtual {v4, v2}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    invoke-virtual {v4}, Ljava/lang/StringBuilder;->toString()Ljava/lang/String;
    move-result-object v2
    const-string v4, "TvShim"
    invoke-static {v4, v2}, Landroid/util/Log;->w(Ljava/lang/String;Ljava/lang/String;)I
    :resched_quiet
    goto/16 :resched
.end method
