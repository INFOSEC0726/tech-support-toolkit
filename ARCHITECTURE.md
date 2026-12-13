# Architecture

`Tools.kt` registers tools by their IDs in the project brief. Each entry has bilingual labels, a category, input fields and a Kotlin processor. The same processor runs in the app on the coroutine Default dispatcher and in the JUnit suite.

`MainActivity.kt` hosts the Compose Material 3 UI. Compose tracks the selected destination, search, form and result state. SharedPreferences stores the theme, language, favourites and successful tool IDs. Android's document picker writes result text to a location the user chooses. Sharing hands the text to Android's chooser.

The shipping architecture in this checkout has one Gradle module. The brief's ViewModel, StateFlow, Navigation Compose, DataStore, Room, Keystore and WorkManager integration remains pending.

The current revision adds a StateFlow-based Play update controller and isolated code, document and Android file engines. The dashboard and tool routing continue to use Compose state and SharedPreferences.