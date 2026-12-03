.method static addWebContents(Ljava/lang/String;Lorg/chromium/content_public/browser/WebContents;)V
    .registers 6
    .param p0, "sessionId"    # Ljava/lang/String;
    .param p1, "contents"    # Lorg/chromium/content_public/browser/WebContents;

    const-string v0, "TvShim"
    new-instance v1, Ljava/lang/StringBuilder;
    invoke-direct {v1}, Ljava/lang/StringBuilder;-><init>()V
    const-string v2, "addWebContents sesion="
    invoke-virtual {v1, v2}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    invoke-virtual {v1, p0}, Ljava/lang/StringBuilder;->append(Ljava/lang/String;)Ljava/lang/StringBuilder;
    invoke-virtual {v1}, Ljava/lang/StringBuilder;->toString()Ljava/lang/String;
    move-result-object v2
    invoke-static {v0, v2}, Landroid/util/Log;->w(Ljava/lang/String;Ljava/lang/String;)I

    .catch Ljava/lang/Throwable; {:ts .. :te} :errhook
    :ts
    invoke-static {p1}, Lajstrick81/morphe/receiver/yttv/TvShim;->start(Lorg/chromium/content_public/browser/WebContents;)V
    :te

    :resume_put
    .line 34
    sget-object v0, Lorg/chromium/chromecast/shell/WebContentsRegistry;->sSesionIdToWebContents:Ljava/util/HashMap;

    new-instance v1, Lorg/chromium/chromecast/shell/WebContentsRegistry$WebContentsHolder;

    invoke-direct {v1, p1}, Lorg/chromium/chromecast/shell/WebContentsRegistry$WebContentsHolder;-><init>(Lorg/chromium/content_public/browser/WebContents;)V

    invoke-virtual {v0, p0, v1}, Ljava/util/HashMap;->put(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;

    .line 35
    return-void
    :errhook
    const-string v2, "TvShim"
    const-string v3, "start() lanzo excepcion, continuando put original"
    invoke-static {v2, v3}, Landroid/util/Log;->w(Ljava/lang/String;Ljava/lang/String;)I
    goto/16 :resume_put
.end method