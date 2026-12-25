package com.example.quiz

import android.app.Application
import android.content.Context
import com.example.quiz.core.AiAnalysisEngine
import com.example.quiz.core.FernetCipher
import com.example.quiz.data.AndroidAiTransport
import com.example.quiz.data.AnalysisArchiveSettings
import com.example.quiz.data.MiscStoreImpl
import com.example.quiz.data.ModelCatalogClient
import com.example.quiz.data.PrivateAnalysisArchive
import com.example.quiz.data.PrivatePromptSource
import com.example.quiz.data.ProgressStoreImpl
import com.example.quiz.data.QuestionBankLocalProvider
import com.example.quiz.data.QuizRepository
import com.example.quiz.data.local.QuizUserDatabase
import com.fasterxml.jackson.databind.ObjectMapper
import java.io.File

/** 应用级手写依赖容器：数据库/仓储只在 Application 生命周期内构造，不放在 Composable 中。 */
class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val objectMapper = ObjectMapper()
    private val userDatabase = QuizUserDatabase.getInstance(appContext)
    private val progressStore = ProgressStoreImpl(userDatabase.userDataDao(), objectMapper)
    private val miscStore = MiscStoreImpl(userDatabase.miscDao())
    private val questionBankProvider = QuestionBankLocalProvider(appContext)
    private val fernetCipher = FernetCipher(FernetCipher.DEFAULT_KEY)
    private val aiAnalysisService = AiAnalysisEngine(
        miscStore,
        objectMapper,
        fernetCipher,
        AndroidAiTransport(),
        PrivateAnalysisArchive { AnalysisArchiveSettings.file(appContext) },
        PrivatePromptSource(File(appContext.filesDir, "prompt_override.txt")),
    )

    val repository: QuizRepository = QuizRepository(
        appContext,
        questionBankProvider,
        objectMapper,
        progressStore,
        miscStore,
        aiAnalysisService,
        userDatabase,
        fernetCipher,
        ModelCatalogClient(objectMapper),
    )
}

class QuizApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
