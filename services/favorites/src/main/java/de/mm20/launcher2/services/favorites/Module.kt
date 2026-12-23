package de.mm20.launcher2.services.favorites

import org.koin.dsl.module

val favoritesModule = module {
    // Personal build: must be a singleton, it holds launches that have not been committed yet
    single { FavoritesService(get(), get(), get(), get()) }
}