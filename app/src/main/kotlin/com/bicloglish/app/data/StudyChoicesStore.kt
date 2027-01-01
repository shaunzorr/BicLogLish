package com.bicloglish.app.data

import android.content.Context
import com.bicloglish.core.study.StudyChoices
import com.bicloglish.core.study.StudyChoicesCodec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Persists which words you chose to study or skip, in app-private storage. */
class StudyChoicesStore(context: Context) {
    private val file = File(context.filesDir, "study_choices.tsv")

    suspend fun load(): StudyChoices = withContext(Dispatchers.IO) {
        if (file.exists()) StudyChoicesCodec.decode(file.readText()) else StudyChoices.EMPTY
    }

    suspend fun save(choices: StudyChoices) = withContext(Dispatchers.IO) {
        val tmp = File(file.parentFile, "${file.name}.tmp")
        tmp.writeText(StudyChoicesCodec.encode(choices))
        if (!tmp.renameTo(file)) {
            file.writeText(tmp.readText())
            tmp.delete()
        }
    }
}
