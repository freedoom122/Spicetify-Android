# Verse for Spotify Android

This is a native extension built into a custom version of the [Spicetify Android patches](https://github.com/spicetify/morphe-patches/tree/a4741a4f71a01f35c1b99d6a29db5ed12269d05e). It is independent of Spotify, Spicetify, Spicy Lyrics and Morphe. The WebView app and desktop JavaScript plugins are separate.

## Install

1. Open [Morphe Manager](https://morphe.software/) and add the built .mpp file as a local patch source. Alternatively use [Morphe Desktop](https://github.com/MorpheApp/morphe-desktop). Select this source alone to avoid duplicate Spicetify patches.
2. Select your own **Spotify 9.2.4.2644 ARM64** stock APK or matching split archive. Choose **Spicetify extensions**, **Hide Home and Browse ads** and **Hide player ad cards**. The last two hide visual ad placements. Audio ads and account restrictions remain.
3. Patch locally and install. If Android refuses an update because the signing keys differ, uninstalling Spotify first removes local data and downloads. Keep your patcher's signing key for future updates.
4. Sign in normally in Spotify. Open Settings → Spicetify → Marketplace → Extensions. Turn on **Verse · synced lyrics**. Use the same switch to turn it off.
5. Play a song, open its … → Spicetify → Synced lyrics menu, then paste your own LRC text. Every line starts with a timestamp like [00:01.50]. Save and adjust the offset with the ±250 ms buttons. Edit → Clear deletes that song's lyrics.

Verse stores text and timing locally per track. It reads playback position through the upstream extension interface. It does not retrieve lyrics or audio. A full desktop extension runtime is not included.

## Rebuild

Clone the upstream revision linked above into upstream, then run `bash native/apply.sh upstream` from this repository. Follow the [upstream build instructions](https://github.com/spicetify/morphe-patches/blob/a4741a4f71a01f35c1b99d6a29db5ed12269d05e/CONTRIBUTING.md) or use the Native Spotify patches workflow. The upstream source plus the native directory are the corresponding source. Changes include Verse, its tests, its registry entry and the bundle attribution.

Licensed under [GPL-3.0](https://github.com/spicetify/morphe-patches/blob/a4741a4f71a01f35c1b99d6a29db5ed12269d05e/LICENSE). See upstream [NOTICE](https://github.com/spicetify/morphe-patches/blob/a4741a4f71a01f35c1b99d6a29db5ed12269d05e/NOTICE) and [third-party notices](https://github.com/spicetify/morphe-patches/blob/a4741a4f71a01f35c1b99d6a29db5ed12269d05e/THIRD_PARTY_NOTICES.md).
