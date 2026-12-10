pluginManagement {
    repositories { google(); mavenCentral(); gradlePluginPortal() }
    plugins {
        id("com.android.application") version "9.5.3"
        id("com.android.library") version "9.5.3"
        id("org.jetbrains.kotlin.android") version "2.4.21"
        id("org.jetbrains.kotlin.plugin.compose") version "2.4.21"
        id("dev.rikka.tools.refine") version "4.4.0"
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories { google(); mavenCentral() }
    versionCatalogs {
        create("libs") {
            version("hidden-api", "4.4.0")
            library("hidden-compat", "dev.rikka.hidden", "compat").versionRef("hidden-api")
            library("hidden-stub", "dev.rikka.hidden", "stub").versionRef("hidden-api")
            version("refine", "4.4.0")
            library("refine-runtime", "dev.rikka.tools.refine", "runtime").versionRef("refine")
            library("refine-annotation", "dev.rikka.tools.refine", "annotation").versionRef("refine")
            library("refine-annotation-processor", "dev.rikka.tools.refine", "annotation-processor").versionRef("refine")
        }
    }
}
rootProject.name = "TimerRootAssistant"
include(":app", ":adbpairing", ":crashdoctor")
include(":server", ":starter", ":common")
include(":aidl", ":rish", ":shared", ":api", ":provider", ":server-shared", ":hidden-api-stub")
project(":server").projectDir = file("../third_party/Shizuku/server")
project(":starter").projectDir = file("../third_party/Shizuku/starter")
project(":common").projectDir = file("../third_party/Shizuku/common")
project(":aidl").projectDir = file("../third_party/Shizuku/api/aidl")
project(":rish").projectDir = file("../third_party/Shizuku/api/rish")
project(":shared").projectDir = file("../third_party/Shizuku/api/shared")
project(":api").projectDir = file("../third_party/Shizuku/api/api")
project(":provider").projectDir = file("../third_party/Shizuku/api/provider")
project(":server-shared").projectDir = file("../third_party/Shizuku/api/server-shared")
project(":hidden-api-stub").projectDir = file("../third_party/Shizuku/api/demo-hidden-api-stub")
