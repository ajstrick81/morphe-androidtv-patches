group = "app.morphe"

patches {
    about {
        name = "ajstrick81 Patches"
        description = "Ad-blocking patches for Android TV streaming apps"
        source = "https://github.com/ajstrick81/morphe-androidtv-patches"
        author = "ajstrick81"
        contact = "https://github.com/ajstrick81"
        website = "https://github.com/ajstrick81/morphe-androidtv-patches"
        license = "GPLv3"
    }
}

kotlin {
    compilerOptions {
        freeCompilerArgs.add("-Xcontext-parameters")
    }
}

dependencies {
    implementation(libs.gson)
}

tasks {
    register<JavaExec>("generatePatchesList") {
        description = "Build patch with patch list"
        dependsOn(build)
        classpath = sourceSets["main"].runtimeClasspath
        mainClass.set("ajstrick81.morphe.util.PatchListGeneratorKt")
    }
    publish {
        dependsOn("generatePatchesList")
    }
    processResources {
        // The Prime Video live slate page has one source: the design preview
        // under docs/. Copy it in so the patch can ship it in the APK.
        from(rootProject.file("docs/slates/primevideo_overlay/index.html")) {
            into("primevideo/slate")
            rename { "pv_slate.html" }
        }
    }
}
