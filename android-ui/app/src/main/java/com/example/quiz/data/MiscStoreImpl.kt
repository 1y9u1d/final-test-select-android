package com.example.quiz.data

import com.example.quiz.data.local.MiscDao
import com.example.quiz.data.local.MiscEntity
import com.example.quiz.persistence.DataAccessException
import com.example.quiz.port.MiscStore

/** Android Room 的 misc 表适配器；只在后台线程调用。 */
class MiscStoreImpl(private val dao: MiscDao) : MiscStore {
    override fun load(): MiscStore.MiscConfig {
        try {
            val entity: MiscEntity = dao.find()
                ?: throw DataAccessException("misc 表缺少 id=1 的配置行")
            return MiscStore.MiscConfig(
                entity.callCount,
                entity.apiKey ?: "",
                entity.url ?: "",
                entity.model ?: "",
            )
        } catch (e: DataAccessException) {
            throw e
        } catch (e: RuntimeException) {
            throw DataAccessException("读取 misc 配置失败：${e.message}", e)
        }
    }

    override fun updateServiceConfig(encryptedApiKey: String, url: String, model: String) {
        try {
            dao.updateServiceConfig(encryptedApiKey, url, model)
        } catch (e: RuntimeException) {
            throw DataAccessException("保存 AI 服务配置失败：${e.message}", e)
        }
    }

    override fun incrementCallCount() {
        try {
            dao.incrementCallCount()
        } catch (e: RuntimeException) {
            throw DataAccessException("更新 AI 调用次数失败：${e.message}", e)
        }
    }
}
