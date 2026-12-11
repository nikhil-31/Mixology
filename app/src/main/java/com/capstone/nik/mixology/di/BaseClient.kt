package com.capstone.nik.mixology.di

import javax.inject.Qualifier

/**
 * The OkHttp client every other client is built from, so they share one connection
 * pool and one dispatcher. It has the default timeouts and no cache or interceptors.
 */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class BaseClient
