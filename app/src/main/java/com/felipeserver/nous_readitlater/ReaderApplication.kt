package com.felipeserver.nous_readitlater

import android.app.Application
import com.felipeserver.nous_readitlater.data.ArticleDatabase
import com.felipeserver.nous_readitlater.data.ArticleRepository
import com.felipeserver.nous_readitlater.processing.KleadProcessor
import com.felipeserver.nous_readitlater.processing.ReadabilityXbergProcessor

class ReaderApplication : Application() {
    val articleRepository: ArticleRepository by lazy {
        ArticleRepository(
            context = this,
            dao = ArticleDatabase.get(this).articleDao(),
            processors = listOf(KleadProcessor(), ReadabilityXbergProcessor()),
        )
    }
}
