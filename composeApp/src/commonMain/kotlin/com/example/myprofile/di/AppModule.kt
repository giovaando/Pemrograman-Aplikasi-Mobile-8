package com.example.myprofile.di

import com.example.myprofile.data.NoteRepository
import com.example.myprofile.data.SettingsRepository
import com.example.myprofile.database.DatabaseDriverFactory
import com.example.myprofile.db.NotesDatabase
import com.example.myprofile.platform.BatteryInfo
import com.example.myprofile.platform.DeviceInfo
import com.example.myprofile.platform.NetworkMonitor
import com.example.myprofile.viewmodel.NoteViewModel
import com.example.myprofile.viewmodel.ProfileViewModel
import com.example.myprofile.viewmodel.SettingsViewModel
import com.russhwolf.settings.Settings
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.module

/**
 * Common Koin module — shared across all platforms.
 * Declares singletons for database, repositories, and ViewModels.
 */
val commonModule = module {
    // ── Database ────────────────────────────────────────────────
    single { NotesDatabase(get<DatabaseDriverFactory>().createDriver()) }

    // ── Settings ────────────────────────────────────────────────
    single { Settings() }
    single { SettingsRepository(get()) }

    // ── Repositories ────────────────────────────────────────────
    single { NoteRepository(get()) }

    // ── ViewModels ──────────────────────────────────────────────
    viewModelOf(::NoteViewModel)
    viewModelOf(::SettingsViewModel)
    viewModelOf(::ProfileViewModel)
}

/**
 * Platform-specific Koin module.
 * Each platform provides actual implementations for DeviceInfo,
 * NetworkMonitor, BatteryInfo, and DatabaseDriverFactory via
 * the expect/actual mechanism (platformModule defined per-platform).
 */
expect val platformModule: org.koin.core.module.Module

/** Aggregated list of all app modules for startKoin(). */
val appModules get() = listOf(commonModule, platformModule)
