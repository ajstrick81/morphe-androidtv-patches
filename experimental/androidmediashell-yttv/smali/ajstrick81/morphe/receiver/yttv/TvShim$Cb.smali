.class public Lajstrick81/morphe/receiver/yttv/TvShim$Cb;
.super Ljava/lang/Object;
.implements Lorg/chromium/content_public/browser/JavaScriptCallback;

# M3: deduplicador de log — solo se loga cuando el texto cambia.
.field private static sLast:Ljava/lang/String;

.method public constructor <init>()V
    .locals 1
    invoke-direct {p0}, Ljava/lang/Object;-><init>()V
    return-void
.end method

.method public handleJavaScriptResult(Ljava/lang/String;)V
    .locals 4
    if-eqz p1, :ret
    invoke-virtual {p1}, Ljava/lang/String;->length()I
    move-result v0
    if-eqz v0, :ret

    # B5: streak — "hook:OK" incrementa, cualquier otra cosa resetea a 0
    const-string v0, "hook:OK"
    invoke-virtual {p1, v0}, Ljava/lang/String;->indexOf(Ljava/lang/String;)I
    move-result v0
    if-ltz v0, :reset

    sget v0, Lajstrick81/morphe/receiver/yttv/TvShim;->sOkStreak:I
    add-int/lit8 v0, v0, 0x1
    sput v0, Lajstrick81/morphe/receiver/yttv/TvShim;->sOkStreak:I
    goto :log_check

    :reset
    const/4 v0, 0x0
    sput v0, Lajstrick81/morphe/receiver/yttv/TvShim;->sOkStreak:I

    :log_check
    # M3: solo log si sLast es null o difiere de p1
    sget-object v1, Lajstrick81/morphe/receiver/yttv/TvShim$Cb;->sLast:Ljava/lang/String;
    if-eqz v1, :do_log
    invoke-virtual {v1, p1}, Ljava/lang/String;->equals(Ljava/lang/Object;)Z
    move-result v0
    if-eqz v0, :do_log
    goto :ret

    :do_log
    sput-object p1, Lajstrick81/morphe/receiver/yttv/TvShim$Cb;->sLast:Ljava/lang/String;
    const-string v1, "TvShim"
    new-instance v2, Ljava/lang/StringBuilder;
    invoke-direct {v2}, Ljava/lang/StringBuilder;-><init>()V
    const-string v3, "JS <- "
    invoke-virtual {v2, v3}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    invoke-virtual {v2, p1}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    invoke-virtual {v2}, Ljava/lang/StringBuilder;->toString()Ljava/lang/String;
    move-result-object v2
    invoke-static {v1, v2}, Landroid/util/Log;->d(Ljava/lang/String;Ljava/lang/String;)I

    :ret
    return-void
.end method
