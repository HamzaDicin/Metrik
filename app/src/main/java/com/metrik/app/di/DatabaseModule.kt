package com.metrik.app.di

import android.content.Context
import androidx.room.Room
import com.metrik.app.data.db.MetrikDatabase
import com.metrik.app.data.db.Migrations
import com.metrik.app.data.repository.IdClock
import com.metrik.app.data.repository.LocalBoqRepository
import com.metrik.app.data.repository.LocalCustomCurrencyRepository
import com.metrik.app.data.repository.LocalPriceBookRepository
import com.metrik.app.data.repository.LocalProjectRepository
import com.metrik.app.data.repository.SystemIdClock
import com.metrik.domain.project.BoqRepository
import com.metrik.domain.project.CustomCurrencyRepository
import com.metrik.domain.project.PriceBookRepository
import com.metrik.domain.project.ProjectRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): MetrikDatabase =
        Room.databaseBuilder(context, MetrikDatabase::class.java, MetrikDatabase.NAME)
            .addMigrations(*Migrations.ALL)
            .build()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class DataBindingsModule {
    @Binds @Singleton abstract fun bindClock(impl: SystemIdClock): IdClock
    @Binds @Singleton abstract fun bindProjects(impl: LocalProjectRepository): ProjectRepository
    @Binds @Singleton abstract fun bindBoq(impl: LocalBoqRepository): BoqRepository
    @Binds @Singleton abstract fun bindPriceBook(impl: LocalPriceBookRepository): PriceBookRepository
    @Binds @Singleton abstract fun bindCustomCurrencies(impl: LocalCustomCurrencyRepository): CustomCurrencyRepository
}
