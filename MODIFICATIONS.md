# Modified version

This is a **modified version of Kvaesitso** for personal use. It is not made or endorsed by the Kvaesitso developers. The original is at https://github.com/MM2-0/Kvaesitso and is licensed under the [GNU General Public License v3](LICENSE.txt), which also covers this version.

## Changes from Kvaesitso

### Search
- **Keyboard filter bar moves with the keyboard**, frame by frame, so the search UI doesn't jump (`LauncherScaffold.kt`).
- **Search bar menu keeps the keyboard open** (`SearchBarMenu.kt`).
- **No help item in the search bar menu** (`SearchBarMenu.kt`).
- **Plain edit button on the search actions row** (`SearchBarActions.kt`).
- **Filters for disabled search types are hidden** unless selected (`AvailableSearchFilters.kt`).
- **Custom search result order** (Settings > Search): drag the result types into any order; apps always come first (`searchResultOrder`, `SearchColumn.kt`, `SearchVM.kt`).
- **Choose which apps can be suggested** (Settings > Search > Favorites > "Frequently used apps") (`FrequentlyUsedAppsSettingsScreen.kt`, `FavoritesService.kt`).
- **Results and favorites stay put when launching something**: launches are only counted once the launcher is off screen, since they change the order (`reportLaunch` / `commitLaunches` in `FavoritesService.kt`).
- **Hide manually sorted favorites above the app grid** (Edit favorites > gear next to "Pinned – manually sorted", or Settings > Search > Favorites); they stay in the dock (`favoritesManuallySortedInSearch`, `FavoritesVM.kt`).
- **No suggestions from a locked private space** (`FavoritesService.kt`, `SearchableDao.kt`).
- **Excluded folders in file search** (Settings > Search > Files > "Excluded folders"): files in these folders are left out of the local file search, `Android` by default (`fileSearchExcludedFolders`, `LocalFileProvider.kt`, `ExcludedFoldersSettingsScreen.kt`).
- **Discreet profile switcher**: the Personal / Work / Private space tabs and Lock button become small icon buttons (`AppResults.kt`).
- **Back to Personal on device lock** in the app drawer (`SearchColumn.kt`).
- **Device settings in search**: system settings pages show up as pinnable shortcuts (`DeviceSettingsShortcut.kt`, `device_settings_strings.xml`).

### Home screen and gestures
- **Dock position** setting (Settings > Home screen): *Middle* (below the clock) or *Bottom* (pinned above the search bar, rows filled from the bottom up) (`ClockAndWidgetsHomeComponent.kt`, `ClockHomeComponent.kt`).
- **Clock fill height** is no longer forced on without home screen widgets (`ClockWidgetSettings.fillHeight`).
- **Swipes from the system gesture area are ignored** (`isTouchInSystemGestureArea` in `LauncherScaffold.kt`).
- **One haptic tap per swipe gesture**, including the notification shade and quick settings gestures (`signalledTargetPage` in `LauncherScaffold.kt`).
- **No sideways bounce** when swiping a page further in the direction it opened (`settleVelocity` in `LauncherScaffold.kt`).
- **Instant drag-and-drop reordering**: items swap as soon as the dragged item passes their center (`DragAndDropList.kt`, `DragAndDropGrid.kt`).
- **Themed icons on the home screen only** (Settings > Icons > "Home screen only") (`IconService`).

### Widgets
- **Stock-style widgets** (replaces upstream's widget system): the home screen below the clock and the four widget pages are cell grids of Android app widgets, edited like the stock launcher (`WidgetGrid.kt`, `WidgetGridLayout.kt`).
  - Widgets are sized and clipped like the stock launcher (`AppWidgetHost.kt`, `LauncherAppWidgetHost.kt`).
  - Add widgets by long pressing an empty spot or with the "Add widget" button; the picker shows real previews (`WidgetPickerSheet.kt`).
  - Long press a widget to move it; tap it to resize, remove or configure it.
  - Upstream's built-in widgets and their styling options are gone. The clock's style editor is "Edit clock" in the home screen's long-press menu.
  - Existing widgets are cleared once by the migration (`Migration_34_35`); backups use `widgets3.*` files.
- **Dock on widget pages**: the dock is drawn once by the scaffold and stays put between pages that show it (`PinnedDockLayer` in `LauncherScaffold.kt`, `ScaffoldComponent.showsPinnedDock()`).
- **Home screen gestures on widget pages**, with the widget page standing in for home (`baseGesture` in `LauncherScaffold.kt`).
- Widget pages show the wallpaper, like the home screen.

### Clock
- **Fixed clock tones** with "Use theme colors" (`ClockLightTone` / `ClockDarkTone` in `ClockPill.kt`).
- **Plain black / white clock** without "Use theme colors".
- **Clock text shadow** (clock settings, on by default) (`ClockTextShadow.kt`).
- **Background pill** (clock settings: none, light, dark) behind the weather line and clock parts (`ClockPill.kt`).
- **Compact clock parts** with shared text styles; one-line music and a countdown for the alarm (`ClockPartText.kt`).
- **Next event under the date** (`TodayEvent` in `DatePartProvider.kt`).
- **Tapping the battery part** opens the battery settings.
- **No music playback controls** below the clock (`MusicPartProvider.kt`).
- **Music part only shows while playing** (`MusicPartProvider.kt`).
- **Media apps are selected by hand** in Media control (`MusicService.kt`, `MediaIntegrationSettingsScreenVM.kt`).
- **Clock loading animations** (`ClockWidget.kt`, `WeatherGlance.kt`, `ClockWidgetVM.kt`).

### Weather
- **Weather below the clock** (clock settings, on by default): an "At a Glance" style line with the provider's summary for now, today/tonight or tonight/tomorrow; tapping it opens the weather app (`WeatherGlance.kt`, `WeatherSummary.kt`). Needs Breezy Weather.
- **Rain on the weather line**: expected rain or snow for the next 12 hours (`WeatherGlance.kt`).
- **Breezy Weather through its data sharing provider** instead of the Gadgetbridge broadcast (`BreezyWeatherProvider.kt`). Needs the "Read Breezy Weather data" permission.
- **More currencies** from open.er-api.com when the ECB doesn't have a rate (`SupplementaryExchangeRates.kt`). Note: one extra daily request to a third party.

### Fixes and performance
- **Fix: crash after opening Settings > Search > App shortcuts** (missing `@Serializable` on `AppShortcutsSettingsRoute`).
- **Fix: scheduled weather updates being skipped** (`WeatherRepository.kt`).
- **Fix: clock parts couldn't be tapped** with the dock pinned above the search bar.
- **Fix: crashes when the launcher isn't the default home app** (shortcut search and favorites).
- **Pinned calendar events** show up with the other favorites and in the dock.
- **Performance**: fewer home screen recompositions, remembered settings flows, larger icon cache.
- **Faster cold start**: the home screen doesn't wait for the apps assigned to gestures (`LauncherScaffoldVM.kt`), and the last dock is drawn from disk until the real one has loaded (`DockIconCache.kt`, `FavoritesPartProvider.kt`).
- **Icon caches are freed in the background** when Android asks for memory (`onTrimMemory` in `SharedLauncherActivity.kt`).
- **Permissions after restoring a backup**: the "Restored" screen lists missing permissions with Grant buttons (`RestoredPermissions.kt`).

### Build
- A `personal` build flavor (`assemblePersonalRelease`): app ID `de.mm20.launcher2.personal`, named "Kvaesitso Personal", installs next to the official app, signed with the local debug key.
- **GitHub Actions release workflow** (`.github/workflows/personal-release.yml`): every push to `personal` publishes a numbered release (`personal-004`) with the new commits as notes. Needs the `DEBUG_KEYSTORE` secret (base64 of `~/.android/debug.keystore`).
- Personal strings live in `strings_personal.xml` so upstream string changes merge cleanly.
