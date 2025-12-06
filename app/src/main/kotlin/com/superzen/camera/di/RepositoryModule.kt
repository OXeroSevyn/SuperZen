package com.superzen.camera.di

import com.superzen.camera.data.repository.CameraRepository
import com.superzen.camera.domain.repository.ICameraRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindCameraRepository(
        cameraRepository: CameraRepository
    ): ICameraRepository
}
