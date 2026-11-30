.method public static wcsVivos()Ljava/util/ArrayList;
    .registers 5
    new-instance v1, Ljava/util/ArrayList;
    invoke-direct {v1}, Ljava/util/ArrayList;-><init>()V
    sget-object v0, Lorg/chromium/chromecast/shell/WebContentsRegistry;->sSesionIdToWebContents:Ljava/util/HashMap;
    if-eqz v0, :ret
    invoke-virtual {v0}, Ljava/util/HashMap;->values()Ljava/util/Collection;
    move-result-object v0
    invoke-interface {v0}, Ljava/util/Collection;->iterator()Ljava/util/Iterator;
    move-result-object v2
    :lp
    invoke-interface {v2}, Ljava/util/Iterator;->hasNext()Z
    move-result v3
    if-eqz v3, :ret
    invoke-interface {v2}, Ljava/util/Iterator;->next()Ljava/lang/Object;
    move-result-object v3
    check-cast v3, Lorg/chromium/chromecast/shell/WebContentsRegistry$WebContentsHolder;
    iget-object v3, v3, Lorg/chromium/chromecast/shell/WebContentsRegistry$WebContentsHolder;->webContents:Lorg/chromium/content_public/browser/WebContents;
    if-eqz v3, :lp
    invoke-interface {v3}, Lorg/chromium/content_public/browser/WebContents;->isDestroyed()Z
    move-result v4
    if-nez v4, :lp
    invoke-virtual {v1, v3}, Ljava/util/ArrayList;->add(Ljava/lang/Object;)Z
    goto :lp
    :ret
    return-object v1
.end method