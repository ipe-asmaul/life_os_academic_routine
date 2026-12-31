package com.lifeos.data.di

import android.content.Context
import androidx.room.Room
import com.lifeos.data.local.LifeOsDatabase
import com.lifeos.data.local.MIGRATION_1_2
import com.lifeos.data.repository.RoomPlannerRepository
import com.lifeos.domain.repository.PlannerRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds @Singleton abstract fun planner(impl: RoomPlannerRepository): PlannerRepository
}

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {
    @Provides @Singleton
    fun database(@ApplicationContext context: Context): LifeOsDatabase =
        Room.databaseBuilder(context, LifeOsDatabase::class.java, "lifeos.db").addMigrations(MIGRATION_1_2).build()
}
