# Nexus Studio cleanup notes

This maintenance pass removes files that had no references in the project source/resources.

## Removed
- 49 unused files from `app/src/main/res/drawable/` (including duplicate/unused icon variants).
- `app/src/main/java/com/dev/ministudio/IconAdapter.java` and `IconManager.java`; neither class was referenced by the rest of the app.
- `app/src/main/assets/icons.zip`; it was not referenced by the app and the archive was structurally corrupted (`unzip -t` failed).

## Kept
- All launcher mipmap assets, manifest-declared activities/services/providers, and drawable resources referenced by layouts, menus, or Java code.
- Existing project configuration and dependencies were left unchanged to avoid altering app behavior during a cleanup-only pass.

## Validation
- All 70 Android XML files parsed successfully.
- Remaining app-owned drawable references were checked against the resource directory; apparent unresolved references from `android.R.drawable` are platform resources, not missing app assets.
- A full Gradle build was not run in this environment: the repository does not include `gradle-wrapper.jar`, and no system `gradle` executable is installed. Run `gradle clean assembleDebug` or the included GitHub Actions workflow to verify compilation.
