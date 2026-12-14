# Nexus Studio 1.2.0 — AI & Identity Update

## Included
- Project-aware AI context: the AI chat now attaches a bounded snapshot of selected source/configuration files from `/sdcard/MiniStudio/<project-name>`.
- Snapshot limits: up to 10 files, 3,200 characters per file, and 18,000 characters total.
- Excludes VCS/build output, dependency caches, local/Gradle properties, Google Services config, environment files, keystores, and common secret-bearing filenames.
- Redacts common credential assignments and Groq/AWS token formats before project context is sent to the AI provider.
- AI system instructions now ask for cross-file consistency checks, explicit file names, uncertainty disclosure, and treatment of source contents as untrusted data.
- Groq API keys are stored using AES-GCM with a non-exportable Android Keystore key. Existing plaintext `groq_api_key` preferences are migrated on read and removed after successful encryption.
- New Nexus Studio launcher artwork exported to all five legacy mipmap densities.
- App version updated to 1.2.0 (versionCode 3).

## Compatibility notes
- Existing chat history, model preferences, editor, GitHub, project management, and build flows were left in place.
- Project snapshot collection uses the existing `/sdcard/MiniStudio/<project-name>` storage convention. If Android storage access is unavailable, the AI continues with the existing project metadata and currently-open file context.
- Project context is a selected, size-limited snapshot, not a full repository index. It deliberately does not include JSON config files or likely secret stores.

## Verification limits
- ZIP integrity and launcher image dimensions were checked.
- A full Android build was not run in this environment. The supplied project contains `gradle-wrapper.properties` and `gradlew`, but does not contain `gradle-wrapper.jar`; Gradle is also not installed in the environment. Run a Gradle sync/build in Android Studio before distributing an APK.
