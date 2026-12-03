.class public Lajstrick81/morphe/receiver/yttv/TvShim;
.super Ljava/lang/Object;

.field public static sWC:Lorg/chromium/content_public/browser/WebContents;
.field public static sHandler:Landroid/os/Handler;
.field private static sTask:Lajstrick81/morphe/receiver/yttv/TvShim$Task;
.field private static sStarted:Z

# B5: racha de respuestas "hook:OK" del script inyectado (compartido con TvShim$Cb y TvShim$Task).
# NOTA: declarado public (no private) porque TvShim$Cb/TvShim$Task escriben/leen desde otra
# clase; el acceso cross-class a un campo private dispararia IllegalAccessError en verific
# de ART.
.field public static sOkStreak:I

.method public constructor <init>()V
    .locals 1
    invoke-direct {p0}, Ljava/lang/Object;-><init>()V
    return-void
.end method

.method public static start(Lorg/chromium/content_public/browser/WebContents;)V
    .locals 5
    sput-object p0, Lajstrick81/morphe/receiver/yttv/TvShim;->sWC:Lorg/chromium/content_public/browser/WebContents;
    sget-boolean v0, Lajstrick81/morphe/receiver/yttv/TvShim;->sStarted:Z
    if-eqz v0, :do_init
    const-string v0, "TvShim"
    const-string v1, "start() re-llamado (ya corriendo), wc actualizado"
    invoke-static {v0, v1}, Landroid/util/Log;->w(Ljava/lang/String;Ljava/lang/String;)I
    return-void
    :do_init
    const/4 v0, 0x1
    sput-boolean v0, Lajstrick81/morphe/receiver/yttv/TvShim;->sStarted:Z
    .catch Ljava/lang/Throwable; {:ts .. :te} :err
    :ts
    new-instance v1, Lajstrick81/morphe/receiver/yttv/TvShim$Task;
    invoke-direct {v1}, Lajstrick81/morphe/receiver/yttv/TvShim$Task;-><init>()V
    sput-object v1, Lajstrick81/morphe/receiver/yttv/TvShim;->sTask:Lajstrick81/morphe/receiver/yttv/TvShim$Task;
    new-instance v2, Landroid/os/Handler;
    invoke-static {}, Landroid/os/Looper;->getMainLooper()Landroid/os/Looper;
    move-result-object v3
    invoke-direct {v2, v3}, Landroid/os/Handler;-><init>(Landroid/os/Looper;)V
    sput-object v2, Lajstrick81/morphe/receiver/yttv/TvShim;->sHandler:Landroid/os/Handler;
    const-wide/16 v3, 0x5dc
    invoke-virtual {v2, v1, v3, v4}, Landroid/os/Handler;->postDelayed(Ljava/lang/Runnable;J)Z
    const-string v1, "TvShim"
    const-string v2, "HOOK INSTALADO via Handler(main) - verificador superado"
    invoke-static {v1, v2}, Landroid/util/Log;->w(Ljava/lang/String;Ljava/lang/String;)I
    :te
    return-void
    :err
    const/4 v1, 0x0
    sput-boolean v1, Lajstrick81/morphe/receiver/yttv/TvShim;->sStarted:Z
    const-string v1, "TvShim"
    const-string v2, "init handler failed, reintentando en proximo start()"
    invoke-static {v1, v2}, Landroid/util/Log;->w(Ljava/lang/String;Ljava/lang/String;)I
    return-void
.end method
