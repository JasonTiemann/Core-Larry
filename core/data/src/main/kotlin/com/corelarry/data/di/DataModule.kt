package com.corelarry.data.di

import android.content.Context
import androidx.room.Room
import com.corelarry.data.db.CoreLarryDatabase
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DataModule {
    @Provides
    @Singleton
    fun database(@ApplicationContext context: Context): CoreLarryDatabase =
        Room.databaseBuilder(context, CoreLarryDatabase::class.java, "core_larry.db").build()
}
