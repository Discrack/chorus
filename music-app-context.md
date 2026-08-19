# Music Discovery App — Project Context

## Concept
A music platform that combines **discovery** (how people find new songs) with a **community/career layer** for music people, built on the observation that songs now go viral through short-form video, not radio or editorial playlists.

## Core user flow
1. User opens the app and is shown songs as **hook clips** (the catchiest ~1 minute segment, not the intro) — similar to how Instagram surfaces music when picking a song for a Story. No ads, plays immediately.
2. If the user likes it, tapping **redirects to the full song** on Spotify/Apple Music/etc.
3. Song detail page shows:
   - Deep, detailed genre info (like everynoise.com's genre taxonomy — not just "Pop/Rock")
   - Related short-form videos (TikTok/Reels/etc.) that used the song, since users often discover a song via viral video first and then look for the original
4. **Genre tagging is crowdsourced** — contributors can add/correct genre tags, similar to collaborative contribution on GitHub.
5. Beyond discovery, a **community layer**:
   - Feed/social like Instagram
   - Upload/underground vibe like SoundCloud
   - Professional networking specifically for the music industry (DJs, producers, mixers, songwriters) like LinkedIn — portfolio and career building

## MVP scope (decided)
- **First feature to build: the Discovery Player** (hook playback + redirect to full song). Genre database, contributor system, and community layer are later phases, built only after the player proves people like it.

## Key technical constraint discovered
- **Spotify's `preview_url` endpoint is dead for new developer apps** (deprecated late 2024), along with the Audio Features endpoint (BPM/energy/mood). New apps get `null` for previews — this breaks the "official API" plan for hook audio.
- Workaround for MVP: **Apple iTunes Search API** (free, no auth required) still returns ~30-second previews for most commercial tracks. Deezer API is a secondary option.
- Important nuance: third-party preview APIs return a **fixed segment** chosen by the platform (usually mid-song), not a custom-selected "hook" timestamp. True control over hook start-point requires either full audio licensing or contributor-submitted timestamps — which is why the contributor system may end up being load-bearing for the hook feature too, not just a "nice to have" for genre tags.

## Recommended MVP stack
| Part | Recommendation |
|---|---|
| UI | Kotlin + Jetpack Compose (native Android) |
| Audio playback | Media3 (ExoPlayer) |
| Song search & metadata | Spotify Web API (search, metadata, artwork — not preview) |
| Audio hook source (MVP) | iTunes Search API (free, no auth) |
| Backend | Firebase/Supabase to start (fast for solo dev) — store song ↔ custom hook-timestamp mapping for future contributor feature |
| Redirect to full song | Deep links via Spotify/Apple Music/YouTube Music URI schemes |

## Project constraints
- Solo developer, no team currently
- Long-term plan: prove out Android first, consider iOS expansion later — native Android (not cross-platform) chosen for the MVP specifically because of solo-dev bandwidth and the need for precise audio-timing control (ExoPlayer > cross-platform audio abstraction layers for this use case)

## Open / not yet decided
- Exact contributor-system design (how tagging/timestamp submission and moderation works)
- Platform name (in progress)
- Backend choice: Firebase vs Supabase vs custom, not finalized
- Monetization model not yet discussed
