#pragma once

#ifdef __cplusplus
extern "C" {
#endif

/**
 * Configures OpenAL Soft for Android (AAudio / OpenSL ES) and loads `libopenal.so`
 * from filesDir/natives/audio/ (or nativeLibraryDir) if present.
 */
bool openal_bridge_init(const char* custom_openal_path);
bool openal_bridge_is_loaded();
void* openal_bridge_get_symbol(const char* name);

#ifdef __cplusplus
}
#endif
