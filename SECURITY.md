# Security notes

Use the GitHub private vulnerability reporting feature if available. Do not post tokens, private keys or account information in issues.

Spotify sign-in and audio run in the browser. The app opens fixed HTTPS Spotify URLs in a browser from an explicit package list. The settings callback is immutable and receives no authentication data. Browser cookies stay separate from the local WebView. No Spotify developer credentials or OAuth tokens are required by the launcher. Android notification access is optional and broad. Browser controls can expose unrelated media metadata to enabled plugins when another tab becomes active. Leave this option disabled unless you accept that tradeoff.

The companion WebView only displays packaged content. Backups and cleartext HTTP requests are disabled. The native importer uses HTTPS GitHub endpoints, refuses redirects and resolves repository content to a specific commit.

Plugins run as dedicated JavaScript workers. The app sends limited current track data and accepts playback commands, color changes and text notices. No plugin receives a native bridge. The content security policy restricts external connections. A watchdog stops nonresponsive workers. Workers share the WebView's origin and resources and are not an OS security boundary. Malicious code can still cause resource exhaustion, interfere with playback or display misleading notices. Review plugins before enabling them. If a broken plugin prevents startup, Android's clear app storage option removes all plugins and local credentials.

Checks during development included APK signature verification and Chromium UI tests using simulated playback and plugin imports. Live authentication, notification permissions, OEM WebView differences and actual device playback require Android testing. This is a preview build.
