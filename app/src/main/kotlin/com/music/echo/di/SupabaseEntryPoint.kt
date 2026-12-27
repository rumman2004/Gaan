package iad1tya.echo.music.di

import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import iad1tya.echo.music.db.MusicDatabase
import iad1tya.echo.music.supabase.SupabaseAuthManager

@EntryPoint
@InstallIn(SingletonComponent::class)
interface SupabaseEntryPoint {
    fun supabaseAuthManager(): SupabaseAuthManager
    fun musicDatabase(): MusicDatabase
}
