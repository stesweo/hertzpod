# HertzPod

An iPod Classic-style music player for Android, built on [Hertz](https://github.com/stesweo/music) (a fork of BitChord). The look is inspired by [ClassiPod](https://github.com/adeeteya/Classipod); no ClassiPod code or assets are included.

- Click wheel navigation with click sounds and vibration
- Songs, artists, albums, playlists, Liked songs, Cover Flow
- Now Playing with wheel volume and scrubbing, lyrics, Up Next, shuffle, repeat, sleep timer
- Body colors and a dark screen
- The full Hertz interface (equalizer, AutoMix, tag editor, Replay, all settings) from **Hertz** on the main menu; the **iPod** pill brings you back

## Build

Push to `main`. The Check workflow builds an arm64-v8a APK and publishes it under the `latest` release.

## License

GPL-3.0, same as Hertz. All iPod-interface code is in `app/src/main/java/com/music/bitchord/ipod/`.
