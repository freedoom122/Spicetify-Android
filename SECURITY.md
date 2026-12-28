# Security notes

Use the GitHub private vulnerability reporting feature if available. Do not post tokens, private keys or account information in issues.

Spotify sign-in and audio run in a dedicated WebView without a JavaScript interface. The player restricts top-level navigation to selected HTTPS Spotify hosts. A native prompt can grant protected media ID access for open.spotify.com only. Cookies stay in WebView storage. No notification listener is registered.

Only the packaged settings page has a native bridge. Network loads and file access are disabled there. The native importer uses HTTPS GitHub endpoints, refuses redirects and resolves repository content to a specific commit. The packaged adapter checks the player origin and skips password forms. Only fixed commands and validated hex colors are sent to the player. Imported scripts never execute inside Spotify.

Plugins run as dedicated JavaScript workers. The app sends limited current track data and accepts playback commands, color changes and text notices. No plugin receives a native bridge. The content security policy restricts external connections. A watchdog stops nonresponsive workers. Workers share the WebView's origin and resources and are not an OS security boundary. Malicious code can still cause resource exhaustion, interfere with playback or display misleading notices. Review plugins before enabling them. If a broken plugin prevents startup, Android's clear app storage option removes all plugins and local credentials.

Checks during development included APK signature verification and Chromium UI tests using simulated playback and plugin imports. Live authentication, protected media support, OEM WebView differences and actual device playback require Android testing. This is a preview build.
