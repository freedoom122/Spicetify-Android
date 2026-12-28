# Security notes

Use the GitHub private vulnerability reporting feature if available. Do not post tokens, private keys or account information in issues.

The app uses browser OAuth with PKCE and a random state value. A temporary callback socket listens on IPv4 loopback during login. Refresh tokens are encrypted using Android Keystore. Account credentials stay in native code. Backups and cleartext HTTP requests are disabled. The WebView displays packaged UI only. Network requests run through native operations with specific endpoints. Remote imports are resolved to a commit before reading source and redirects are refused.

Plugins run as dedicated JavaScript workers. The app sends limited current track data and accepts playback commands, color changes and text notices. No plugin receives a native bridge. The content security policy restricts external connections. A watchdog stops nonresponsive workers. Workers share the WebView's origin and resources and are not an OS security boundary. Malicious code can still cause resource exhaustion, interfere with playback or display misleading notices. Review plugins before enabling them. If a broken plugin prevents startup, Android's clear app storage option removes all plugins and local credentials.

Checks during development included APK signature verification and Chromium UI tests using simulated playback and plugin imports. Live authentication, notification permissions, OEM WebView differences and actual device playback require Android testing. This is a preview build.
