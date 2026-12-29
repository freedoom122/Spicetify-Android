# Security notes

Use the GitHub private vulnerability reporting feature if available. Do not post tokens, private keys or account information in issues.

## Studio and native patches

Studio can inspect installed packages and request package installation or removal. It inherits advanced installer integrations from the upstream manager. Use the normal Android installer. Leave root and privileged integrations disabled. Review every install prompt. Studio excludes broad storage management, disables automatic app backup, and keeps its internal patcher and player activities private. The launcher can open the system document picker.

The archived patch source is checked against a pinned digest at build time. The CI fallback builds from a pinned Git revision with the local Verse changes when the archive is unavailable. The Studio APK picker sends files directly to APK inspection and checks the package and supported version. The advanced Sources screen is separate. Any additional native patch sources can run code with the manager's permissions or change the resulting Spotify installation. Only use sources you have verified. Never share patch signing keys. The Android package name and version alone cannot establish that an APK is genuine. A modified Spotify client can access account data and may lose service compatibility.

## Web player and JavaScript plugins

Spotify sign-in and audio run in a dedicated WebView without a JavaScript interface. The player restricts top-level navigation to selected HTTPS Spotify hosts. A native prompt can grant protected media ID access for open.spotify.com only. Cookies stay in WebView storage. No notification listener is registered.

Only the packaged settings page has a native bridge. Network loads and file access are disabled there. The native importer uses HTTPS GitHub endpoints, refuses redirects and resolves repository content to a specific commit. The packaged adapter checks the player origin and skips password forms. Only fixed commands and validated hex colors are sent to the player. Imported scripts never execute inside Spotify.

Plugins run as dedicated JavaScript workers. The app sends limited current track data and accepts playback commands, color changes and text notices. No plugin receives a native bridge. The content security policy restricts external connections. A watchdog stops nonresponsive workers. Workers share the WebView's origin and resources and are not an OS security boundary. Malicious code can still cause resource exhaustion, interfere with playback or display misleading notices. Review plugins before enabling them. If a broken plugin prevents startup, Android's clear app storage option removes all plugins and local credentials.

Checks during development included APK signature verification and Chromium UI tests using simulated playback and plugin imports. Live authentication, protected media support, OEM WebView differences and actual device playback require Android testing. This is a preview build.

## Verse lyrics

The web player stores timed text and offsets in the private storage of this installation. The app does not fetch song lyrics or send the text to JavaScript plugin workers. The view renders lyrics as text, including untrusted markup. Local lyrics persist across Spotify account changes on this device. Delete sensitive entries before sharing the app with another person.
