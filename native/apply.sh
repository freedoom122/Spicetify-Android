#!/bin/bash
set -eu
base="$1"
src="$base/extensions/extension/src"
pkg=java/app/spicetify/extension/spotify/extensions
target="$src/main/$pkg"
grep -q 'add(Bookmark::new);' "$target/Extensions.java"
cp native/Verse.java "$target/"
cp native/VerseTest.java "$src/test/$pkg/"
if ! grep -q 'add(Verse::new);' "$target/Extensions.java"; then
  sed -i '/add(Bookmark::new);/a\        add(Verse::new);' "$target/Extensions.java"
fi
sed -i 's/Spicetify Android patches/Veyrion Verse for Spicetify/;s|https://github.com/spicetify/morphe-patches|https://github.com/freedoom122/Spicetify-Android|g;s/author = "Spicetify"/author = "Spicetify and Veyrion"/' "$base/patches/build.gradle.kts"
