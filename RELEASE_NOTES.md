# Aura Weather 0.5.6

New type throughout the app, and the black bar under the header is gone.

## New type

- Temperatures and other numerals are now set in Fjalla One, and names, headers, and other words are set in Barlow Condensed.
- The new type is used throughout the app, on the home-screen widgets, and on the regional-map labels and temperatures, so every screen matches.
- The all-caps presentation is kept, so the look stays true to the classic forecast screens.

## Black bar fixed

- The solid black bar that sat under the header is fixed, so the top of the screen is clean again.

## Notes

- This is an arm64-only APK (`arm64-v8a`); there is no universal build.
- The signed release APK installs straight over 0.5.5 (same signing key) — no uninstall, no data wipe. It will not install over a debug build (different signing key); uninstall the debug build first, which wipes app data.

---

# Aura Weather 0.5.5

The CRT picture is a little sharper now, and scrolling stays clean.

## A lighter CRT softness

- The soft tube blur is gentler across the app and on the radar, so text and map labels read crisper while the glow and scanlines stay as they were.
- Dark lines no longer appear along the tops of cards while you scroll.

## Notes

- This is an arm64-only APK (`arm64-v8a`); there is no universal build.
- The signed release APK installs straight over 0.5.4 (same signing key) — no uninstall, no data wipe. It will not install over a debug build (different signing key); uninstall the debug build first, which wipes app data.

---

# Aura Weather 0.5.4

The CRT look now has real softness and glow, and the header sun mark sits directly on the navy.

## Softer, glowing CRT

- Bright yellows and whites bloom softly now, while dark navy stays clean — the picture has real softness and glow instead of a flat overlay.
- There is no visible grid: the aperture grille is gone, so the screen reads clean at every brightness.

## The header, cleaned up

- The sun mark in the header sits directly on the navy now, with no box around it.

## Notes

- This is an arm64-only APK (`arm64-v8a`); there is no universal build.
- The signed release APK installs straight over 0.5.3 (same signing key) — no uninstall, no data wipe. It will not install over a debug build (different signing key); uninstall the debug build first, which wipes app data.

---

# Aura Weather 0.5.3

The whole app now carries the CRT look, the radar keeps its own tuned version of it, and the moon is fixed.

## The CRT look, everywhere

- The CRT treatment — soft scanlines, aperture grille, warm phosphor tint, a touch of vignette, subtle grain and a hint of colour fringing at the edges — now covers every screen: Home, daily, Sun & Moon, Settings and place search, not just the radar. It sits below the header, ticker and navigation, so text and controls stay crisp.
- The radar keeps its own tuning of the same treatment, so echoes keep their colours and the basemap stays clean.
- The Settings toggle still turns it off, and it is on by default.

## The moon, fixed

- A crescent moon is a thin sliver again: at 1% illuminated the disc showed nearly full bright; the terminator is now drawn on the right side, so a waxing crescent lights only its thin right edge. Quarter, full and new moons look the same as before.
- The full moon's craters are soft shaded detail now instead of flat grey dots: each crater is a gentle shaded bowl with a faint lit rim, quiet against the bright disc.

## Notes

- This is an arm64-only APK (`arm64-v8a`); there is no universal build.
- The signed release APK installs straight over 0.5.2 (same signing key) — no uninstall, no data wipe. It will not install over a debug build (different signing key); uninstall the debug build first, which wipes app data.

---

# Aura Weather 0.5.2

The Sun & Moon tab now matches the Almanac: a shaded moon, the next
four phases with their dates, and tomorrow's sun times beside today's.

## A shaded moon

- The moon is a shaded sphere now, not a flat disc: a true terminator
  curve follows the illuminated fraction, so a crescent, a quarter and
  a gibbous moon each read as they should, and a full moon carries
  crater detail.
- The phase name, the percentage illuminated, and the moonrise and
  moonset times are unchanged.

## The next four phases

- Below the moon, the next First, Full, Last and New moons each show
  with their own little phase disc and their date. A date that cannot
  be determined shows as --, never a made-up one.

## Tomorrow's sun times

- The Sun Times table now shows tomorrow's sunrise and sunset beside
  today's. The golden and blue hour cards and the daylight change are
  unchanged, and so is everything else on the tab.

## Notes

- This is an arm64-only APK (`arm64-v8a`); there is no universal build.
- The signed release APK installs straight over 0.5.1 (same signing key) — no uninstall, no data wipe. It will not install over a debug build (different signing key); uninstall the debug build first, which wipes app data.

---

# Aura Weather 0.5.1

The WeatherStar 4000 pictures now breathe slowly and smoothly
instead of flashing on and off.

## Slower, smoother shimmer

- The shimmer cycle is slower — 800 ms dim, 1600 ms bright, 2400 ms
  in total — and each change eases over 600 ms instead of snapping
  instantly between dim and bright, so the pictures glow and fade
  gently like the originals.
- Rain streaks glide between positions as they shimmer instead of
  jumping, so the rain reads as falling.
- Nothing else changes: same pictures, same places, same forecasts.

## Notes

- This is an arm64-only APK (`arm64-v8a`); there is no universal build.
- The signed release APK installs straight over 0.5.0 (same signing key) — no uninstall, no data wipe. It will not install over a debug build (different signing key); uninstall the debug build first, which wipes app data.

---

# Aura Weather 0.5.0

The weather pictures are redrawn in the classic WeatherStar 4000
style, and the daily rows now spell out the full condition.

## Animated WeatherStar 4000 icons

- Every condition picture — sun, moon, partly cloudy, cloud, fog,
  rain, thunderstorm, snow and wind — is redrawn as a chunky
  illustrated glyph in the WeatherStar 4000 style, with a black
  outline and shading, instead of the flat modern symbols.
- The pictures shimmer gently like the originals: they brighten
  and dim about once a second. Rain streaks shift as they shimmer.
  The shimmer only moves the picture itself, never the rest of
  the screen.
- The same pictures are used everywhere: the hero, the hourly
  strip, the daily rows, the regional map labels, and the Sun &
  Moon cards. The widgets show the same artwork, still (widgets
  cannot animate).

## Daily rows

- The daily rows now show the full condition word — PARTLY CLOUDY
  instead of PT CLDY, THUNDERSTORM instead of T-STORMS — wherever
  it fits. On narrower screens the short code is still used where
  the full word genuinely cannot fit.
- The row icons are bigger now (40dp), and the row text and icon
  always agree with each other.

## Notes

- This is an arm64-only APK (`arm64-v8a`); there is no universal build.
- The signed release APK installs straight over 0.4.3 (same signing key) — no uninstall, no data wipe. It will not install over a debug build (different signing key); uninstall the debug build first, which wipes app data.

---

# Aura Weather 0.4.3

The main widget loads again, the strip keeps its proper size, and
the widget icons and type now match the app.

## Main widget loads again

- The main widget showed a grey box with a "Fix" button instead of
  the weather. The cause was the six spacer views 0.4.2 added to
  spread the rows out: a plain view is not one of the kinds of view
  a home-screen widget is allowed to use, so the launcher could not
  draw the widget at all. The spacers are now image views, which
  are allowed, and the rows still spread evenly. A build check now
  fails if a widget layout ever uses a disallowed view again.

## Strip sizing

- The strip no longer grows its icons and text when it sits in a
  tall spot on the home screen. It is a one-row widget, so it now
  always renders at its proper one-row size — the extra height
  shows as more hours across, not bigger glyphs.
- The place name and the hours now render as one block in the
  middle of the strip, so there is no empty navy band between them
  and none below the temperatures.
- There is real breathing room between each hour's icon and its
  temperature now — they used to nearly touch.

## Icons and type match the app

- The widget icons are now the app's own artwork: the same sun,
  moon, cloud, raindrop, snowflake and storm drawings the app uses
  inside, instead of the widget's own simplified set. Windy and
  unknown-at-night now show the right glyphs too, and a partly
  cloudy hour always shows the sun or the moon for the time of day,
  never the wrong one.
- The main widget's temperature is bigger now — 44sp instead of
  34sp — closer to the app's big hero temperature, so the widget
  reads like the app. The strip's sizes are unchanged.

## The 6 PM icon question

- The 6 PM hour showed a moon-and-cloud icon while 8 and 9 PM
  showed a plain cloud, all three reading "Mostly Cloudy". That
  turned out not to be a mapping bug: the words always map to the
  plain cloud. The app had simply loaded that hour from an older
  forecast, when 6 PM still read partly cloudy, and the later
  forecast changed the words without changing the picture. No
  mapping changed; tests now pin both cases so the next one can be
  told apart from the log alone.

## Notes

- This is an arm64-only APK (`arm64-v8a`); there is no universal build.
- The signed release APK installs straight over 0.4.2 (same signing key) — no uninstall, no data wipe. It will not install over a debug build (different signing key); uninstall the debug build first, which wipes app data.

---

# Aura Weather 0.4.2

The home-screen widgets fill their space, stop repeating themselves,
resize properly, and the radar widget is easier on the eyes.

## Main widget

- The main widget's content now spreads evenly from the logo to the
  ticker — no more big empty navy band between the updated line and
  the ticker bar. Nothing new was added; the same rows just use the
  space.
- The ticker no longer repeats what the body already shows. The body
  carries the high/low and the condition, so the ticker now rotates
  only between the updated line and the next hour's forecast.

## Resizing

- Widgets now re-render when you resize them. Dragging one bigger
  grows the icons and text; dragging it smaller shrinks everything
  to fit, so icons and text are never cut off at the edges. The
  strip still shows fewer hours when it is narrow, and the radar
  widget re-bakes its picture at the new size instead of cropping
  the old one.

## Radar widget

- The baked CRT is lighter: the scanlines are half as strong and
  the grille is gone, so the picture no longer reads as black
  striping on the dark basemap. The in-app radar filter is
  untouched.
- The label bar is solid navy now — the radar picture no longer
  bleeds through it.

## Notes

- This is an arm64-only APK (`arm64-v8a`); there is no universal build.
- The signed release APK installs straight over 0.4.1 (same signing key) — no uninstall, no data wipe. It will not install over a debug build (different signing key); uninstall the debug build first, which wipes app data.

---

# Aura Weather 0.4.1

The radar names places again, and you can zoom in closer.

## Radar city labels

- The radar map shows city labels and boundaries again — the rebuild had dropped them, so places were bare terrain under the radar. They sit on top of the radar picture and under the place blip, on the live loop and the forecast loops. They stay off the satellite layers, which carry their own labels.

## Radar zoom

- You can now zoom the radar in to 12 (was 9), with the pinch gesture and the +/- buttons agreeing. The picture softens a little at the closest zooms — the single-image live source upscales past 10 — and the fallback source stops fetching new detail past 7, so the closest zooms reuse the same tiles.

## Notes

- This is an arm64-only APK (`arm64-v8a`); there is no universal build.
- The signed release APK installs straight over 0.4.0 (same signing key) — no uninstall, no data wipe. It will not install over a debug build (different signing key); uninstall the debug build first, which wipes app data.

---

# Aura Weather 0.4.0

You can now add a place by typing its exact street address, and the
radar marks your place with the classic blinking dot.

## Exact addresses

- In Settings, under Saved Places, ADD still opens the same search
  box. Type a street address starting with a house number — "20
  Ferguson Blvd, Dry Ridge, KY" — and it searches OpenStreetMap's
  Nominatim, which returns the actual named place, not just a point
  on the street. Cities, "city, state" and zip codes work exactly as
  before. Pick the right match from the list; the address you typed
  is saved as the place name.
- The search box credits OpenStreetMap contributors when its results
  come from Nominatim. Typing an address sends it to Nominatim's
  servers, the same kind of lookup the city search already sends to
  Open-Meteo. Entering latitude and longitude by hand is still there.

## Radar blip

- The radar now marks your selected place with the classic
  Weather Channel blip: a white dot with a thin ring, blinking in
  time with the radar loop. It sits on the map itself, under the CRT
  filter, and follows your place when you pan or zoom. It shows on
  the live loop and the forecast loops, and a still version of the
  dot is baked into the radar widget picture. Always on — there is
  no setting for it, because it is the point of the radar.

## Notes

- This is an arm64-only APK (`arm64-v8a`); there is no universal build.
- The signed release APK installs straight over 0.3.5 (same signing
  key) — no uninstall, no data wipe. It will not install over a debug
  build (different signing key); uninstall the debug build first, which
  wipes app data.

---

# Aura Weather 0.3.5

Fixes the radar range-switch bug: going from a forecast range (IN 6H)
back to Live left the forecast frame on top of the map while the live
loop advanced underneath it, so the screen said LIVE while the map
still showed the forecast. Switching ranges now always hides the
outgoing range's picture first, so only the range you picked is ever
on screen. The same fix covers forecast-to-forecast switches (IN 24H
to IN 6H) and coming back to radar from satellite, which could leave
the satellite picture on top of the live radar. A test now pins the
rule down: for every range and radar source, exactly one picture
family may be visible.

## Notes

- This is an arm64-only APK (`arm64-v8a`); there is no universal build.
- The signed release APK installs straight over 0.3.4 (same signing
  key) — no uninstall, no data wipe. It will not install over a debug
  build (different signing key); uninstall the debug build first, which
  wipes app data.

---

# Aura Weather 0.3.4

Fixes the 0.3.3 launch crash. 0.3.3 would not open at all: the
header logo loaded the launcher icon, and on modern Android that
icon is an adaptive icon — a kind of picture the UI toolkit cannot
draw — so the app crashed before anything appeared on screen. The
logo box now loads the sun mark from a plain picture file, exactly
as 0.3.3 intended it to look. Two guards stop it coming back: a
test that loads the logo the same way the app does, and a build
check that fails if any picture is ever loaded from the launcher
icons again.

## Notes

- This is an arm64-only APK (`arm64-v8a`); there is no universal build.
- The signed release APK installs straight over 0.3.3 (same signing
  key) — no uninstall, no data wipe. It will not install over a debug
  build (different signing key); uninstall the debug build first, which
  wipes app data.

---

# Aura Weather 0.3.3

A UI and font audit, and the header is navy now. The orange-red
gradient is gone: the header is solid navy like the rest of the era
screens, and the little logo box in its corner shows our sun mark
instead of the words AURA WEATHER. The big temperature is centred
properly under the moon now — it used to sit a touch to the left. The
air-quality numbers read properly too: the pollutant units said
"G/M", because the tiny µ and ³ characters draw as nothing in the
retro type; they now read "UG/M3" in plain letters, and every visible
string has been checked for characters the type cannot draw. The
14-day rows no longer clip long words — "PARTLY" and "DRIZZLE" used
to lose their last letters. The UV card says NIGHT after dark
instead of showing the daytime maximum at midnight, and in daylight
it says TODAY'S MAX so you know what the number is. The wind arrow
now points where the wind is blowing to, not where it came from. And
the air-quality gauge is an era-style segmented bar instead of a
modern semicircle, with a CURRENT HOUR label on the pollutant
numbers so the overall index and the per-pollutant pills stop
looking like they disagree. The all-clear alerts card is tighter,
so it no longer leaves half the screen empty.

## Notes

- This is an arm64-only APK (`arm64-v8a`); there is no universal build.
- The signed release APK installs straight over 0.3.2 (same signing
  key) — no uninstall, no data wipe. It will not install over a debug
  build (different signing key); uninstall the debug build first, which
  wipes app data.

---

# Aura Weather 0.3.2

A widget audit, done properly. The widgets now actually show the
Star4000 type (the font files were in the last build, but the home
screen would not use them — the text is now drawn with the type baked
in, so what you see is the retro face on all three widgets). The
hourly strip is the right height again instead of nearly twice as
tall, and its first cell shows the same temperature as the app — it
used to disagree with the main widget about right now. The radar
widget no longer goes blank when its newest picture is not ready: it
uses the most recent frame that works and says so on the label, and
if the very first picture fails it tries again two minutes later
instead of waiting a quarter of an hour. There is a new row in
Settings, "Background updates", which opens the system's
battery-exemption prompt for Aura — your tap only, nothing
automatic — so the widgets stay fresh while the app is closed.
Weather icons are fixed too: snow shows a snowflake instead of a
raindrop, fog shows a cloud with lines instead of a plain overcast
cloud, and a partly-cloudy night shows a moon with a small cloud
instead of a bare moon. The 14-day row's words and its icon now
always agree with each other.

## Notes

- This is an arm64-only APK (`arm64-v8a`); there is no universal build.
- The signed release APK installs straight over 0.3.1 (same signing
  key) — no uninstall, no data wipe. It will not install over a debug
  build (different signing key); uninstall the debug build first, which
  wipes app data.

---

# Aura Weather 0.3.1

Today's high is honest now. The hero used to show the current
temperature as the day's high whenever the real high was missing —
at 12:43 AM it read "H: 37°" when 37° was just the temperature right
then, not the day's high. It now shows "H: --" until a real high
exists, the same way the low already did. The 14-day outlook had the
same kind of problem the other way round: it labelled its first row
"TODAY" by position, and after midnight that row was still yesterday
— its daytime high long gone — while the real today sat one row down
mislabelled as tomorrow. The outlook now starts at today, so TODAY
is actually today and Monday is actually Monday.

## Notes

- This is an arm64-only APK (`arm64-v8a`); there is no universal build.
- The signed release APK installs straight over 0.3.0 (same signing
  key) — no uninstall, no data wipe. It will not install over a debug
  build (different signing key); uninstall the debug build first, which
  wipes app data.

---

# Aura Weather 0.3.0

Six-hour future radar, a lighter CRT vignette, and widgets that finally
look like the app — including a radar widget.

## IN 6H future radar

- A new IN 6H range on the radar tab, next to LIVE, IN 24H and IN 48H.
  It plays the next six hours of HRRR simulated reflectivity in
  15-minute steps (24 frames), labelled FORECAST like the other future
  ranges. Six hours is the range where the model is at its best — its
  first hour or two are its weakest, so there is no 2-hour range.

## Lighter CRT vignette

- The radar's CRT vignette is now very slight, as intended: the picture
  stays clear until 55% of the way to the corner, then darkens gently
  to the edge. Before, it darkened gradually from the centre. Scanlines,
  grille and phosphor tint are unchanged.

## Widgets rebuilt (classic RemoteViews)

- The home-screen widgets are rebuilt without Glance, so they can use
  the Star4000 faces like the rest of the app — the old widgets were
  stuck on the system font. The main widget is square (2×2) by default
  now and can still be resized up to 4×2; the hourly strip stays 4×1.
  Both still show cached data and refresh on the same hourly schedule.

## Radar widget

- A new 4×2 radar widget: a still radar picture for your place, with
  the CRT look baked in, refreshed every 15 minutes. Each refresh steps
  through now, +15 minutes and +30 minutes, and the label says which
  frame you are looking at ("LIVE NOW · 8:00 PM", "IN 15M · 8:15 PM").
  Tap it to open the radar tab. There are no controls on the widget
  itself — it is a picture, not a player — and if a refresh fails it
  keeps showing the last picture, labelled stale.
- The 15-minute refresh is for this widget only. The other widgets
  still refresh hourly, and nothing else in the app runs on a schedule.

## Notes

- This is an arm64-only APK (`arm64-v8a`); there is no universal build.
- The signed release APK installs straight over 0.2.0 (same signing
  key) — no uninstall, no data wipe. It will not install over a debug
  build (different signing key); uninstall the debug build first, which
  wipes app data.

---

# Aura Weather 0.2.0

You can now add a place by searching for it, and remove places you no
longer need.

## Place search

- In Settings, under Saved Places, ADD now opens a search box. Type a
  city, a city and state (like "Crittenden, KY"), or a zip code, and
  pick the right place from the list.
- A zip code is looked up first on Zippopotam.us, with Open-Meteo as
  the backup if that fails. City names are searched on Open-Meteo.
- Entering latitude and longitude by hand is still there — it is the
  "ENTER COORDINATES" button in the search box.

## Remove a location

- Every saved place now has a remove button in Settings. Tap it and
  the place is gone right away, along with its saved weather.
- If you remove the place you are currently looking at, another saved
  place is selected instead — or the app goes back to the empty state
  if that was the last one.
- Current Location cannot be removed: it is your phone's GPS location,
  and it comes back every time you tap "use current location".

## Notes

- This is an arm64-only APK (`arm64-v8a`); there is no universal build.
- The signed release APK will not install over a debug build (different
  signing key). Uninstall the debug build first — that wipes app data,
  including places and settings, which need re-adding afterwards.

---

# Aura Weather 0.1.1

Fixes the first-launch crash in 0.1.0. That release crashed every time it
was opened: after the first forecast loaded, the app tried to save it to
its offline cache and crashed, so it never got past the first load. The
cause was the release build's code shrinker (R8) renaming the
weather-condition names — ClearDay, Rain, and the rest — that Moshi reads
when saving the forecast cache. The build now tells R8 to leave those
names alone, and to leave the forecast-cache models' fields alone too, so
the cache save works and the app stays open.

## Notes

- This is an arm64-only APK (`arm64-v8a`); there is no universal build.
- The signed release APK will not install over a debug build (different
  signing key). Uninstall the debug build first — that wipes app data,
  including places and settings, which need re-adding afterwards.

---

# Aura Weather 0.1.0

First release. The radar tab is rebuilt from the ground up, the retro look
gets its finishing touch, and the in-app updater goes live with this release.

## Rebuilt radar

- New MapLibre Native engine (Vulkan) replaces the old tile screen entirely.
- Live 10-frame composite radar loop (~50 minutes of history). MRMS is the
  primary source, with LibreWXR tiles and IEM NEXRAD tiles as fallbacks; the
  loop stays source-locked until RETRY.
- Satellite layers: NASA GIBS GOES-East ABI — Visible GeoColor and Clean
  Infrared, one WMS image per visit with a WMTS fallback.
- Future radar: IN 24H and IN 48H ranges show HRRR simulated reflectivity,
  labelled FORECAST and never mixed with the live loop. Future 72h is not
  offered — HRRR caps at 48h.
- Play/pause, frame scrub with timestamps, 150 ms crossfades, and a
  source + data-cost panel naming the loop's locked source with the actual
  bytes fetched.

## 90s CRT filter

- The radar map gets a period-CRT treatment: scanlines, aperture grille,
  warm phosphor tint and vignette — no glow, no curvature, and it never
  touches the radar pixels themselves.
- On by default; Settings has a CRT FILTER toggle to turn it off.

## Fixes

- Radar tab bottom chrome no longer floats mid-screen; it sits at the
  bottom of the screen where it belongs.
- Pinch-out no longer triggers an unwanted auto-zoom on the radar map.

## Notes

- This is an arm64-only APK (`arm64-v8a`); there is no universal build.
- The signed release APK will not install over a debug build (different
  signing key). Uninstall the debug build first — that wipes app data,
  including places and settings, which need re-adding afterwards.
- The in-app updater (Settings → APP UPDATES → CHECK FOR UPDATES) now
  finds this release; it installs only a release whose SHA-256 digest
  matches the one GitHub reports and whose signing certificate matches
  the installed app.
