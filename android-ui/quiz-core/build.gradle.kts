plugins {
    `java-library`
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

// 纯 Java 核心与 Maven 控制台共用根目录的同一份源码，避免业务规则出现两份实现。
sourceSets {
    main {
        java {
            srcDirs("../../src/main/java")
            include(
                "com/example/quiz/domain/**",
                "com/example/quiz/core/**",
                "com/example/quiz/interaction/**",
                "com/example/quiz/port/**",
                "com/example/quiz/persistence/DataAccessException.java",
            )
            // 桌面 JDK HttpClient/文件适配器留在 Maven 模块，不进入 Android 依赖。
            exclude("com/example/quiz/core/OpenAiAnalysisService.java")
        }
    }
}

dependencies {
    api("com.fasterxml.jackson.core:jackson-databind:2.18.2")
}
