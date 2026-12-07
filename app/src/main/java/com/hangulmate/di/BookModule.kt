package com.hangulmate.di

import android.content.Context
import com.hangulmate.data.repository.BookRepositoryImpl
import com.hangulmate.domain.repository.BookRepository
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/**
 * Book bindings only, kept in its own module so the existing
 * [AppModule] / [DatabaseModule] stay untouched (same pattern as
 * [GrammarModule]).
 */
@Module
@InstallIn(SingletonComponent::class)
object BookModule {

    @Provides
    @Singleton
    fun provideBookRepository(
        @ApplicationContext context: Context,
    ): BookRepository = BookRepositoryImpl(context)
}
