package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.nocturneDataStore by preferencesDataStore(name = "nocturne_prefs")

class PreferencesManager(private val context: Context) {
    private val activePersonaKey = stringPreferencesKey("active_persona_id")

    val activePersonaId: Flow<String?> = context.nocturneDataStore.data.map { prefs ->
        prefs[activePersonaKey]
    }

    suspend fun setActivePersonaId(personaId: String?) {
        context.nocturneDataStore.edit { prefs ->
            if (personaId.isNullOrBlank()) {
                prefs.remove(activePersonaKey)
            } else {
                prefs[activePersonaKey] = personaId
            }
        }
    }
}
