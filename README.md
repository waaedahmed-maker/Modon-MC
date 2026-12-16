# Modon MC

An Android app that gets Minecraft Bedrock packs onto your phone, hands them to Minecraft through the game's own import flow, and keeps a library of everything you have imported.

- Download the latest APK from the [GitHub Releases page](https://github.com/waaedahmed-maker/Modon-MC/releases).
- Version 1.1.1 (versionCode 6)
- Application ID `com.modonmc.app`
- Android 8.0 (API 26) and later

## What it does

- **Import a file.** Pick a `.mcpack`, `.mcaddon` or `.mcworld` file from Downloads or a file manager. The app copies it into its own storage, records it in the library, then sends it to Minecraft.
- **Import several files at once.** The picker takes a whole batch. Every selected file is imported and added to the library in one pass, the first one is handed to Minecraft, and the rest wait their turn with a **Send the next one** button. Minecraft takes one file per intent, so the app sends them one at a time instead of firing several intents and pretending they all landed.
- **Download from a link.** Paste a direct link to a pack file. The app shows percentage, current speed, downloaded size and a cancel while downloading, then runs it through the same import and handoff. If the link turns out to be a web page instead of a file, the app says so instead of saving a broken file.
- **Share to the app.** Share a file or a link from a browser, a chat app or a file manager and pick Modon MC. A shared file is imported; a shared link is downloaded. The same path either way.
- **Hand it to the game.** The pack opens through Minecraft's own import flow, so the game does the installing. If Minecraft is not installed, the app says so and keeps the pack in the library.
- **Library.** Every imported pack with its name, type, size, import date, and whether it has been sent to the game. Tap a row to send it again, offline. The row menu deletes it from the library. Each row shows the pack's own icon when it has one.
- **Worlds.** `.mcworld` files get their own tab instead of sitting in the pack list. Open one to see its name, size, the date it was added, how many files are inside it, and to save a copy out to the phone's Downloads folder.
- **English by default.** The app opens in English, with Arabic one tap away in Settings. The stored default, the Settings screen and the activity's own fallback all read the same value, so Settings shows English selected on a fresh install.

No account and no sign-in. The app asks for one permission, `INTERNET`, and uses it for exactly one thing: fetching the link you paste or share. There is no catalogue, no browsing and no tracking.

## Worlds

A `.mcworld` is a whole save, not a pack that gets enabled inside one, so it does not belong in the pack list. Importing or downloading one puts it in the **Worlds** tab, and the app never treats it as an add-on.

Opening a world shows:

- the world's own name, read from `levelname.txt` inside the archive (the same file the game writes next to `level.dat`), with the file's name underneath;
- the size of the stored file, the date it was added, and the number of files inside the archive;
- whether it has been sent to the game;
- **Save a copy to Downloads**, which writes the `.mcworld` into the phone's public Downloads folder so it can be moved to a computer or another phone.

### The limit, stated plainly

Minecraft keeps its own worlds under `Android/data/com.mojang.minecraftpe`. Android 11 and later blocks every app from reading that folder, so this app cannot see, list, describe or export a world that only exists inside the game.

The Worlds tab therefore lists **only the worlds this app holds**: the ones imported or downloaded through it. It does not pretend to mirror the game. A world that has been imported into Minecraft is still in this app's library, and opening it here hands the file to the game again.

Exporting is the one write the app makes outside its own storage, and it goes to Downloads, never to the game folder:

- Android 10 and later: `MediaStore.Downloads`, with the entry written as pending and published when complete. No permission is needed.
- Android 8 and 9: the public Downloads directory directly, which needs `WRITE_EXTERNAL_STORAGE`. The permission is declared with `android:maxSdkVersion="28"` and requested only on those versions.

The copy in Downloads is a file. It is not an installed world: import it into the game, or into this app and open it, to play it.

## App icon

The launcher icon is built from one piece of artwork into a proper adaptive icon.

- **Foreground layer**, `mipmap-*/ic_launcher_foreground.png`, 108dp square with a transparent surround. The artwork is scaled by a single factor (it is never stretched) to 0.68 of the canvas, which puts the cube's half-diagonal at 33dp: everything that matters stays inside the 66dp safe zone, so no launcher mask clips it. Its own background fades out over the last few percent, so the edge of the bitmap never shows.
- **Background layer**, a flat colour sampled from the artwork itself (`#EFDAB9`, the median of the artwork's outer ring, stored as `modon_launcher_background` in `values/colors.xml`).
- **Legacy icons**, `mipmap-*/ic_launcher.png` and `ic_launcher_round.png` at all five densities, for launchers that do not use adaptive icons.
- `mipmap-anydpi-v26/ic_launcher.xml` and `ic_launcher_round.xml` put the two layers together. There is no vector fallback: the icon is the artwork, and a vector redraw would not be the same icon.

## Pack icons

Each library row shows the pack's own `pack_icon.png` as its thumbnail.

- The icon is extracted **once, at import**, from the pack's zip and cached as `filesDir/icons/<row id>.png`. The list reads a small PNG from the cache, so scrolling never opens an archive.
- A `.mcaddon` that bundles several packs has one icon per inner folder; the shallowest `pack_icon.png` in the archive wins.
- The stored pack file is never rewritten. The cached icon is separate from it, so it can never end up inside the `.mcpack`, `.mcaddon` or `.mcworld`, nor in a world exported to Downloads.
- A pack with no icon, or one whose archive cannot be read, draws the type chip instead. There is no broken image and no empty square.
- Deleting a library entry deletes its cached icon with it. **Clear old files** keeps the icons, because it keeps the rows.
- The extraction is bounded: at most 4000 entries scanned, at most 2 MB per icon, and the bytes must start with the PNG signature.

## Why it hands files to Minecraft instead of writing into the game folder

Android 11 and later block every app from `Android/data/com.mojang.minecraftpe`. An app cannot write a pack into the game folder, and cannot read what the game has installed.

The supported route is an `ACTION_VIEW` intent carrying a `content://` URI from a `FileProvider`. Minecraft's own filter matches on the path suffix (`.mcpack`, `.mcaddon`, `.mcworld`, `.mctemplate`), so the URI must end with the real filename and its extension:

```
content://com.modonmc.app.fileprovider/packs/desert_creatures.mcaddon
```

A MediaStore URI does not carry the name that way. That is why the app keeps its own copy under `filesDir/packs` and serves it from there (see `res/xml/file_paths.xml` and `PackImporter.handToMinecraft`).

Details of the handoff:

- The intent names `com.mojang.minecraftpe` directly instead of showing a chooser, because several apps claim `application/octet-stream`.
- Read permission is granted twice: with `FLAG_GRANT_READ_URI_PERMISSION` and with an explicit `grantUriPermission` call, since some OEM builds drop the flag grant when the target package is named.
- The URI is also attached as clip data, for pickers that only honour that.
- `AndroidManifest.xml` declares `<queries>` for the game so the package resolver can see it on Android 11+.
- If the game refuses the URI, the app falls back to the unrestricted intent, and a failure is reported instead of being swallowed.

So the library is the app's own record, not a mirror of the game. Deleting a row here leaves anything already inside Minecraft untouched. Whether a pack is enabled is only visible in the game.

## Downloading from a link

A link is fetched by `data/LinkDownloader.kt`, which is one `HttpURLConnection` and no library. The rules it enforces:

- **http and https only.** Any other scheme, including a redirect to one, is refused. Redirects are followed by hand, at most five, so each hop can be checked.
- **The real filename comes first from the response, then from the URL.** The name is read from `Content-Disposition` (both `filename` and the RFC 5987 `filename*` form) on the final response and on every redirect hop, and only then from the URL path. Share links hide the filename behind a redirect, and the final response usually states it.
- **Only three extensions.** `.mcaddon`, `.mcpack` and `.mcworld`. Anything else is refused, even when the bytes arrived, because Minecraft matches on the extension in the URI path.
- **A web page is reported as a web page.** If the response is `text/html`, or its first bytes are an HTML document whatever the server called it, the app stops and explains that the link opened a page rather than a file, and what to do instead: download it in the browser and import the file, or share the file to the app. Most hosting sites answer a paste with a page, so this is the common case, not an edge case.
- **A size cap.** 200 MB, checked against `Content-Length` before the body is read and against the running total while it streams, so a server that lies about the size cannot fill the phone.
- **A timeout.** 20 seconds to connect, 30 seconds for each read.
- **App storage.** The download is written to the app's own `filesDir/packs`, the same place a picked file lands, so the FileProvider handoff to Minecraft is unchanged.
- **Cancel.** The background thread polls a cancel flag between chunks, and a cancelled or failed download deletes its partial file.

## Sharing to the app

`MainActivity` accepts both share-sheet shapes:

- `ACTION_SEND` with `EXTRA_STREAM` is a file shared from another app. It goes straight into the import path, exactly like a picked file.
- `ACTION_SEND_MULTIPLE` with several `EXTRA_STREAM` URIs is a batch shared from a file manager or a browser. Every stream is imported, and the ones after the first wait in the library.
- `ACTION_SEND` with only `EXTRA_TEXT` is a link shared from a browser or a chat. The link is pulled out of the text, since a browser's share text is usually the page title followed by the URL, and downloaded.
- `ACTION_VIEW` with a `content://` or `file://` URI is "open with", and is imported. An `http`/`https` URI is downloaded.

The `ACTION_SEND` and `ACTION_SEND_MULTIPLE` filters use the wildcard MIME type `*/*` on purpose: Android has no reliable MIME type for these three extensions, and a narrower filter would hide the app for exactly the files it wants. The `ACTION_VIEW` filter is narrower, limited to `application/octet-stream`, `application/zip` and `application/x-zip-compressed` on `content` URIs, plus path patterns for the three extensions on `file` URIs, so the app does not offer itself for every file on the phone. Anything shared that is not a pack is refused with a message saying so.

## How an import runs

1. You tap **Add add-on**, **Add resource pack** or **Add world** on the Import screen, or you paste a link and tap **Download**, or you share one or more files to the app from another app.
2. The system file picker opens with `EXTRA_ALLOW_MULTIPLE`, so several files can be selected at once. It is opened with the wildcard type `*/*` on purpose: Android has no reliable MIME type for these extensions, and filtering would grey out the files we want. The app checks each extension itself and rejects anything else.
3. Every picked file, or the downloaded one, is copied into the app's private storage, under a sanitised filename that keeps the original extension. A name that already exists gets a `-2`, `-3` suffix.
4. `PackInspector` opens each copy as a zip and reads its `manifest.json` to find out what the file really contains, and to take the pack's display name from the manifest header.
5. Every row is written to `filesDir/library.json`. Then the **first** file is handed to Minecraft and the rest are written to `filesDir/handoff-queue.json`, in the order they were picked.
6. The Import screen reports what happened: how many files were imported, which one went to the game, how many are waiting, and whether any selected file could not be imported at all. A waiting file can be sent with **Send the next one**, and the same button sits at the top of the Library and Worlds lists while the queue is not empty.

## Screens

Four tabs along the bottom (Library, Worlds, Import, Settings), plus a help dialog reachable from the Library and Settings screens.

**Library** (`ui/LibraryScreen.kt`)
The list of imported packs and add-ons, newest first, with a count. Worlds are not here: they live in their own tab. Each row shows the pack's icon (or its type chip when it has none), the pack name, its type, its size, the import date, and a chip saying whether it has been sent to the game. Tapping a row sends it to Minecraft again; the overflow menu also offers deleting it, behind a confirmation. An empty library offers the import action. While a batch import still has files waiting, a card at the top says how many and offers **Send the next one**, and those rows say **Waiting to open** instead of **Not sent yet**. A note at the top says that enabling happens inside the world, with a link to the steps.

**Worlds** (`ui/WorldsScreen.kt`)
The list of worlds this app holds, each with its icon or type chip, its name, size, date added and file count. Tapping a row opens the world: its name from `levelname.txt`, size, date added, files inside, status, a **Save a copy to Downloads** action, **Open in Minecraft**, and **Delete from library**. A card at the top of the list states the Android limit on the game's own world folder.

**Import** (`ui/ImportScreen.kt`)
A **From a file** card with three entry points: add-on, resource pack, and a smaller button for worlds, each with a one-line hint about what that kind of file contains, and the supported extensions below them. Then a **From a link** card: a field for a direct link, a download button, and a note that most download pages are pages rather than files. The screen then shows the state of the last import: preparing, downloading with percentage, speed, size and a cancel, a success card with the follow-up steps, or one of the failure cards, each with the right next action.

**Settings** (`ui/SettingsScreen.kt`)
Language (Arabic, English, or follow system), theme (light, dark, or follow system), the space the library uses, an action that deletes the saved copies and keeps the list behind a confirmation, a how-it-works entry, and an About block with the version, the repository link and the licence.

**How it works** (`ui/HelpDialog.kt`)
Why enabling happens inside the game, why the app has no access to the game folder, what the library is and is not, and the four steps for enabling a pack in Minecraft.

The app ships its strings in English and Arabic, with **English as the default**:

- `res/values/strings.xml` holds the English strings. This is the default resource set, so the app opens in English and a phone whose system language is neither English nor Arabic still gets English.
- `res/values-ar/strings.xml` holds the Arabic ones.
- Settings offers **English**, **Arabic** and **Follow system**. The choice is stored in `SharedPreferences` and applied in `attachBaseContext` before the activity builds its resources, so the whole UI and its layout direction follow it. Changing it recreates the activity.
- Every key exists in both files, with matching format specifiers. Three keys are marked `translatable="false"` and live only in the default: `app_name`, `repo_url_display` and `license_name`.

## What a pack is, and how the app tells them apart

`PackKind` comes from the extension and decides how the file is stored and labelled: `.mcworld`, `.mcaddon`, `.mcpack`.

The extension cannot tell you what the file contains, so `PackInspector` reads the `manifest.json` inside the zip and looks at `modules[].type`:

| Module types found | Reported as |
|---|---|
| `world_template` | World |
| `resources` and `data`/`script` | Full add-on (behaviour and resources together) |
| `data` or `script` | Behaviour pack |
| `resources`, or `skin_pack` | Resource pack |
| nothing readable | Unknown, labelled from the extension |

It handles the layouts packs actually use: a single `manifest.json` at the root with several modules, a zip of folders that each carry their own manifest, and a `.mcaddon` that is a zip of nested `.mcpack` files. Reading is capped by entry count and byte size so a large or hostile archive cannot stall the import. A pack it cannot read is still handed to Minecraft, because the game is the only real authority on what it accepts.

The tapped button is only an expectation. If the file turns out to be something else, the app still sends it and adds a note saying so.

## Building it

### On GitHub Actions

The workflow in `.github/workflows/build.yml` builds on every push, and can also be started by hand from the Actions tab with **Run workflow**.

It runs on `ubuntu-latest` and:

1. Checks out the repo.
2. Installs Temurin JDK 17.
3. Installs a pinned Gradle 9.6.0 with `gradle/actions/setup-gradle`.
4. Runs `gradle assembleDebug --no-daemon --stacktrace`.
5. Runs `gradle assembleRelease --no-daemon --stacktrace` as a separate step, allowed to fail so a release-only problem never costs you the debug APK.

### On your own machine

You need JDK 17 and an Android SDK with platform 37 installed. There is deliberately no committed Gradle wrapper: the workflow installs Gradle itself so no `gradle-wrapper.jar` has to live in the repo. Locally, use any Gradle 9.6.0 install:

```
gradle assembleDebug
```

The APK lands in `app/build/outputs/apk/debug/`.

### The two artifacts

Each run uploads:

- **`modon-mc-debug-apk`** from `app/build/outputs/apk/debug/`. This is the one to install on a phone. The run fails if no APK is produced.
- **`modon-mc-release-apk`** from `app/build/outputs/apk/release/`. CI has no keystore, so this one falls back to the debug key. It is a build check, not the file to install.

Install by opening the APK on the phone and allowing installs from that source.

**A signed release is built where the keystore is**, not in CI. See below.

## Release signing

Until 1.1.0 every build was debug-signed, which meant uninstalling the old app before installing a new one, because the debug key is generated per machine.

A release keystore now exists and is kept **outside the repository**:

- The keystore is stored in the vault as the login entry **`Modon MC release keystore`**: the base64 of the `.jks` file in the username field, and the store/key password in the password field. The keystore uses PKCS12, RSA 2048, alias `modon`, valid for 10000 days, and one password for both the store and the key.
- `signingConfigs.release` in `app/build.gradle.kts` reads `keystore.properties` from the project root. That file is gitignored, as is the `.jks` itself.
- With no `keystore.properties` the release build type falls back to the debug key, so a fresh clone and CI still produce an installable file instead of failing.

`keystore.properties` looks like this (`keystore.properties.example` in the repo shows the shape, with no secrets):

```
storeFile=modon-release.jks
storePassword=<the vault password>
keyAlias=modon
keyPassword=<the vault password>
```

To build a signed release on a fresh machine:

1. Retrieve the keystore from the vault. Its first use needs a one-time approval from the user for sandbox access, then:
   `tools vault write-file --key username --name "Modon MC release keystore"` gives a private file holding the base64, and `--key password` gives the password.
2. `base64 -d < that file > modon-release.jks` in the project root.
3. Write `keystore.properties` from the template, with that password in both password fields.
4. `gradle assembleRelease`. The APK in `app/build/outputs/apk/release/` is signed with `CN=Modon MC`; `apksigner verify --print-certs` shows it.
5. Delete `modon-release.jks` and `keystore.properties` when done. The vault entry is the only copy that matters.

Because 1.1.0 is the first build with this key, installing it over a debug-signed 1.0.3 needs one uninstall first. After that, later releases install over each other.

Never commit `keystore.properties`, the `.jks`, or the password. Losing the keystore means the next build cannot update an installed copy.

## Stack

| | |
|---|---|
| Language | Kotlin with Jetpack Compose and Material 3 |
| Modules | one `:app` module |
| minSdk / targetSdk / compileSdk | 26 / 37 / 37 |
| Android Gradle Plugin | 9.5.3, with its built-in Kotlin |
| Gradle | 9.6.0 |
| Kotlin Compose plugin | 2.2.10 |
| Compose BOM | 2025.10.01 |
| Java level | 17 |
| Storage | `filesDir/library.json` for the index, `filesDir/packs/` for the copies |
| Font | IBM Plex Sans Arabic, bundled in `res/font` |

## Project layout

```
app/src/main/
├── AndroidManifest.xml            package queries, FileProvider, single activity
├── java/com/modonmc/app/
│   ├── MainActivity.kt            tabs, import flow, language and theme
│   ├── data/
│   │   ├── PackItem.kt            PackKind and PackContent models, library row
│   │   ├── PackRequest.kt         which entry point was tapped
│   │   ├── PackInspector.kt       manifest.json reading, classification, levelname.txt
│   │   ├── PackIcon.kt            pack_icon.png extraction into the icon cache
│   │   ├── WorldExporter.kt       copy a world out to Downloads (MediaStore, or legacy)
│   │   ├── LinkDownloader.kt      direct-link download: redirects, filename, HTML check, cap, cancel
│   │   ├── PackImporter.kt        copy, FileProvider URI, ACTION_VIEW handoff
│   │   ├── LibraryStore.kt        library.json read/write, delete, storage totals
│   │   └── SettingsStore.kt       language and theme in SharedPreferences
│   └── ui/
│       ├── LibraryScreen.kt       the list and its row menu
│       ├── WorldsScreen.kt        worlds list, world detail, export action
│       ├── ImportScreen.kt        entry points and import result cards
│       ├── SettingsScreen.kt      language, theme, storage, about
│       ├── HelpDialog.kt          how it works, and the enabling steps
│       ├── Components.kt          shared cards, chips, buttons, formatters
│       └── theme/Theme.kt         colours, type, light and dark schemes
└── res/
    ├── values/strings.xml         English strings (default locale)
    ├── values-ar/strings.xml      Arabic strings
    ├── xml/file_paths.xml         the FileProvider path that keeps the filename
    └── font/                      bundled font family
```

## What changed in 1.1.1

- **New launcher icon**, an adaptive icon built from the artwork, with the background colour sampled from it and legacy square and round PNGs kept.
- **Settings shows the language the app is actually using.** `SettingsStore.language()` defaulted to Arabic while the activity's own fallback was English, so a fresh install opened in English with Arabic highlighted in Settings. There is one default now (`DEFAULT_LANGUAGE = "en"`), used by every reader. The theme selector got the same treatment (`DEFAULT_THEME = "system"`, which is what it already displayed).
- **Multi-file import.** The picker allows several files, the share sheet accepts several streams, every file is imported in one pass, and the extra files wait in a queue with a clear way to send the next one. Worlds use the same path.

## Limits in this version

- **Direct links only.** The link must point at the file itself. A download page is detected and reported, not scraped: the app does not try to guess the file behind a page, so the browser's download button is still the route for most sites.
- **200 MB per download.** Bigger files are refused with a message. Worlds are the ones that come close.
- **Cleartext http is allowed,** because some pack hosts still serve over http. It is the one place the app relaxes a default, and it is limited to the link you paste or share.
- **No reading of the game's state.** The library records what this app imported and whether it handed the file over; it cannot see what Minecraft has installed or enabled.
- **Enabling and removing stay in the game.** Open the world, tap Edit, open Packs, pick the pack and activate it.
- **The picker shows every file,** because the platform filters by MIME type rather than extension. The app rejects anything that is not `.mcpack`, `.mcaddon` or `.mcworld`.
- **The game takes one file at a time.** A multi-file import sends the first file and queues the rest. That is the honest version of a batch: the app does not fire one intent per file, because Minecraft would only see the last one.
- **No pack detail screen and no history of past imports** beyond the row status. Worlds do have a detail screen.
- **The Worlds tab only knows this app's worlds.** The game's own worlds are in a folder Android 11+ will not let any app read, so they cannot be listed or exported from here.
- **A world copied to Downloads is a file,** not an installed world. It still has to be imported into the game.

## Licence

MIT. See [LICENSE](LICENSE).
