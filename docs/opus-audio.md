# Opus sounds and music

VERA plays an Ogg Opus file in place of a sound or a music track of the same
name. gamemd has nothing like it: it plays WAV and AUD files and the IMA ADPCM
sounds of `audio.bag`. A package can use this to make the game's audio much
smaller (a "miniHD" install drops `audio.bag`/`audio.idx` and the music
archives and ships every sound as `.opus`), and a mod can use it to replace a
few sounds without building a new `audio.bag`.

The original game has no `.opus` files, so with retail data nothing changes:
the same files are read and decoded, the same samples play.

## Naming

The override of a name is that name with `.opus`; a name ending in `.wav` or
`.aud` loses that extension first.

| Sound | Plays from |
|---|---|
| a `Sounds=` sample in `soundmd.ini`, such as `igisea` (unit voices, effects and EVA) | `igisea.opus` |
| a `[Themes]` track in `thememd.ini`/`theme.ini` with `Sound=Drok` | `Drok.opus` |
| a country taunt, `taunts\tauam01.wav` | `taunts\tauam01.opus` |

The file goes where the game finds its other files: loose in the game folder
or the mod's folder (a taunt in its `Taunts` folder), or inside any MIX
archive the game mounts. Names are not case sensitive. An override wins over
the original file; the game looks for it once per name.

Theme playlists may also refer to loose audio files nested below the selected
mod folder. The engine builds a bounded, filename-only index on the first
playlist miss, then opens only the selected track for playback. It reads the
mod file in place: it does not copy a soundtrack into shared storage or stage
the music library. Existing direct-file and mounted-archive resolution keeps
its normal precedence, and files in an unselected mod are not visible.

## The files

Ogg Opus as `opusenc` or `ffmpeg -c:a libopus` writes it, mono or stereo.
Surround streams are not played. The game decodes it at 48 kHz, Opus's own
rate, applies the header's output gain, and trims the encoder delay and the
end padding, so a looping sound loops without a gap. For example:

```
ffmpeg -i igisea.wav -c:a libopus -b:a 48k igisea.opus
```

A sound's pitch shift (`FShift=`) and volume work as for the original sample.
When a sound plays several of its samples back to back in one playout, each
plays at the first one's rate, as the original does with samples of mixed
rates, so replace either all of a sound's samples or none of them.

## Without audio.bag or THEME.MIX

Without `audio.idx`/`audio.bag` (neither `audiomd.mix` nor `audio.mix`),
every `Sounds=` name in `soundmd.ini` is kept and plays from its `.opus` file
(or from a loose WAV or AUD of that name, as before). A sample with neither
plays nothing. With the bag present, a `Sounds=` name must still be in it to
be kept, as in the original; its `.opus` then plays instead of the bag's
sample.

Without the music archives, a `[Themes]` entry whose `<Sound>.opus` exists is
available, plays, and lists its length in the music list. The installer check
counts a track's `.opus` as present, and does not report the missing sound
bank when the sounds ship as `.opus`.

## Custom music

The player's own music library (switched on by `musics/music.ini`,
`enable=yes`) accepts `.wav`, `.aud`, `.opus`, `.mp3`, `.ogg` (Ogg Vorbis), and
`.flac`. MP3, Vorbis, and FLAC use Symphonia; WAV and Opus keep the existing
stream decoders, and AUD keeps VERA's AUD decoder. Imported files are indexed
by path and metadata; the engine reads the selected encoded file when it starts
playing instead of retaining every library file in RAM. The selected track is
decoded incrementally where its decoder supports streaming.
Compressed streams use one initial sample rate and channel layout. If the
decoder reports a reset that changes its audio specification, playback ends
that track safely instead of continuing with incorrect timing or channels.

On Android, Iron Harbor stores this shared library at
`Documents/RA2Harbor/musics`, outside the per-profile `Config` folder, so the
same user tracks and selection are available to vanilla Yuri's Revenge and
supported mods. The launcher imports individual tracks into the library root
and folders under `Packs/<folder name>/`, preserving their relative layout.
Launcher previews use Android's media decoder and can fail for a format the
device does not expose there; in-game playback uses VERA's audio decoders.
Its `music.ini` is written atomically and contains:

```ini
[Music]
enable=yes
Mode=Original
```

`Original` leaves the active game's/mod's theme playlist alone. `Combined`
adds the shared root and all packs to that playlist. `Imported` uses shared
tracks without the active game's random in-match playlist. `Pack` uses only
the named pack from `SelectedPack` (for example, `SelectedPack=Mental Omega`).
These are presentation settings and apply at the next game launch. Explicit
menu, loading, campaign, and credits themes continue to resolve through the
active game's/mod's `theme.ini`/`thememd.ini` and normal loose-file or mounted
MIX paths. On Android, soundtrack management requires direct filesystem access
because Rust cannot read a SAF `content://` URI as a filesystem path; the
launcher reports revoked access instead of writing an engine-invisible choice.

## Online play

Sound is presentation only: what plays, and the draws it makes for random
samples, never reach the simulation, so players with and without overrides
play together.
