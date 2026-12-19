package com.kaisarnajar.secondbrain.di

import android.content.Context
import com.kaisarnajar.secondbrain.ai.AndroidDeviceInfo
import com.kaisarnajar.secondbrain.ai.DeviceInfo
import com.kaisarnajar.secondbrain.ai.ModelManager
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.io.File
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object ModelModule {

    @Provides
    @Singleton
    fun provideDeviceInfo(@ApplicationContext context: Context): DeviceInfo = AndroidDeviceInfo(context)

    @Provides
    @Singleton
    fun provideModelManager(@ApplicationContext context: Context, device: DeviceInfo): ModelManager =
        ModelManager(File(context.filesDir, "models"), device)
}
