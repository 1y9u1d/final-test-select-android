plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.example.quiz"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.example.quiz"
        minSdk = 24
        targetSdk = 37
        // 发版时只改这里：versionCode 必须递增；关于页/更新检查使用 versionName。
        versionCode = 37
        versionName = "3.6.1"
    }

    compileOptions {
        isCoreLibraryDesugaringEnabled = true
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    implementation(project(":quiz-core"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.room.runtime)
    annotationProcessor(libs.androidx.room.compiler)
    coreLibraryDesugaring(libs.desugar.jdk.libs)

    debugImplementation(libs.androidx.compose.ui.tooling)
}

// 手动同步内置题库：在 android-ui 目录执行
//   .\gradlew.bat :app:syncBundledQuestionBank
// 也可以直接用文件管理器用新的 database.db 覆盖 app/src/main/assets/databases/question_bank.db。
tasks.register<Copy>("syncBundledQuestionBank") {
    group = "quiz"
    description = "Copy ../data/database.db to app/src/main/assets/databases/question_bank.db"
    from(rootProject.file("../data/database.db"))
    into(layout.projectDirectory.dir("src/main/assets/databases"))
    rename { "question_bank.db" }
}
