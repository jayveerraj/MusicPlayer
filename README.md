# Music Player

A simple, offline-first music player for Android.

## Features

- Browse your library by songs, albums, artists, genres, playlists and folders
- Synced lyrics from embedded tags
- Home feed with top songs, playlists, genre mixes and favourite artists
- Music folders and `.m3u`/`.m3u8` files show up as playlists
- Optional online synced lyrics from LRCLIB, cached on the device
- Lyrics from `.lrc` files next to songs, with timing adjustment and text size
- Voice clarity audio processing for following lyrics and speech
- Private by design: no tracking, no logging, no app-data backups

## Building

Requires JDK 21 and the Android SDK with NDK.

```sh
git clone --recursive https://github.com/jayveerraj/MusicPlayer.git
cd MusicPlayer
./gradlew app:assembleRelease
```

GitHub Actions builds the APK on every push to `dev`.

## License

Music Player is free software, licensed under the GNU General Public License v3.0 (see [LICENSE](LICENSE)). It is a modified version of [Auxio](https://github.com/OxygenCobalt/Auxio) (GPL-3.0).
