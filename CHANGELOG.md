# Changelog

Detailed notes for each release are on the [Releases](https://github.com/BoFawziQ8/KuwaitStyle/releases) page.

## KuwaitStyle 1.0.32
- **StradaOS Link removed completely**: the «Phone screen» feature is gone from the app — Settings → Connection no longer has the Phone screen section or the StradaOS Link download row, the phone panel and its edge tab are removed, and the «Phone» option is gone from the dock button function picker. The StradaOS Link app, its local-network permission, its settings texts and its privacy note were removed as well.
- **Mirage Glass map window**: the side window in the Mirage Glass theme now always shows the live map (left or right), with no phone window. Its setting is now called «Map window» with «Where the live map window sits», and the theme description was updated to match.

## KuwaitStyle 1.0.31
- **«Audio» instead of «Music», with a generic speaker icon**: the app's own audio player is now called Audio (صوتيات) everywhere — the settings sidebar and its section title, the dock button and its function picker, the player cards and the empty-player screen in every theme, and the theme names and descriptions — and the music-note icon was replaced everywhere by a speaker icon. References to external music apps (Music app, Bluetooth music, YouTube Music…) are unchanged.

## KuwaitStyle 1.0.30
- **All audio pauses during a call**: as soon as a call rings or is answered, KuwaitStyle pauses everything it is playing — Quran recitation, Radio 51, YouTube and video windows, the home video card, the adhan, and navigation voice. When the call ends, only what the call itself paused resumes where it left off; anything you had paused yourself stays paused. Covers the incoming ring, answered calls and missed calls, and the car media keys cannot restart audio while the call is on.
- **Phone-state permission asked once for every theme**: so KuwaitStyle can tell when a call starts, it asks once for the phone-state permission right after the home screen is ready, on all themes (not only the OTIS ones). If you decline, nothing else changes.

## KuwaitStyle 1.0.29
- **No «SPORT» badge on the OTIS gauges**: the word SPORT and its pill were removed from the OTIS Style speedometer and from the tachometers of OTIS Style 1 and OTIS Style 2, and from the OTIS Style theme description — the gauges show only real readings: speed, the RPM scale and the units.
- **OTIS Style 1 no longer stops on a blank carbon screen**: after the 1.0.27 update some car units opened OTIS Style 1 (and the other OTIS themes) on the carbon background with nothing else drawn. The theme is now assembled piece by piece: if one piece fails, the failure is saved to the crash log and the rest of the home screen still appears, so the theme can never freeze half-built again.
- **Phone-state permission asked after the screen is ready**: in the OTIS themes the phone-state request (needed for the real network type and signal) could arrive together with the first-run location request while the screen was still being built. It now waits until the home screen has finished drawing, then asks once.
- **Signal and network read off the main thread**: the real network type and signal level are now measured on a background thread and the last reading is reused, so a slow or missing modem on the unit can no longer hold up the launch.
- **Safe redraws while the screen is building**: a redraw requested mid-build (for example when the next prayer changes) now waits until the current build finishes instead of nesting one build inside another.
- **Crash log**: if anything still misbehaves on a unit, the screen keeps working and the details are written to the crash log (**Settings → About → Crash log**, also copied to `StradaDiag/fallos.txt`).

## KuwaitStyle 1.0.28
- **OTIS Style 1 no longer stops on a blank carbon screen**: after the 1.0.27 update some car units opened OTIS Style 1 (and the other OTIS themes) on the carbon background with nothing else drawn. The theme is now assembled piece by piece: if one piece fails, the failure is saved to the error log and the rest of the home screen still appears, so the theme can never freeze half-built again.
- **Phone-state permission asked after the screen is ready**: in the OTIS themes the phone-state request (needed for the real network type and signal) could arrive together with the first-run location request while the screen was still being built. It now waits until the home screen has finished drawing, then asks once.
- **Signal and network read off the main thread**: the real network type and signal level are now measured on a background thread and the last reading is reused, so a slow or missing modem on the unit can no longer hold up the launch.
- **Safe redraws while the screen is building**: a redraw requested mid-build (for example when the next prayer changes) now waits until the current build finishes instead of nesting one build inside another.
- **Error log**: if anything still misbehaves on a unit, the screen keeps working and the details are written to the crash log (**Settings → About → Crash log**, also copied to `StradaDiag/fallos.txt`).

## KuwaitStyle 1.0.27
- **Required updates**: an update can now be marked as mandatory in its notes: when it is, the «New version» notice cannot be closed, skipped or postponed — its only button is «Download and install», and it comes back on every check until KuwaitStyle is updated. This 1.0.27 release is itself marked required, so the notice appears on the screen as soon as the home screen opens and keeps returning until the unit is updated.
- **OTIS prayer card flips to the iqama**: in the three OTIS themes the prayer card now flips sideways like the rest of the themes. Swipe it to move from the prayer times page to the iqama page — nearest mosque with the refresh button, the iqama countdown (bar or ring according to your setting), the day's iqama times and the hint when no mosque is chosen — and swipe back to return; the last page you chose is saved.
- **Real network type and signal in OTIS**: the top bar of the OTIS themes now shows the real state of the SIM: the network type from the device (5G, 4G, H+, 3G, E, G, «No SIM», «No service») and signal bars that light up to the real signal level. It hides itself in airplane mode and on devices without a cellular modem, and asks once for the phone-state permission it needs.
- **No more fictional gauges**: the fake fuel and battery icons and the «P / D» gear indicator were removed from the OTIS speedometer and tachometer, and the car pill under the OTIS Style 2 tachometer is gone too — only real readings remain (speed, RPM and the SPORT badge).
- **The KuwaitStyle settings button is back in OTIS**: the gear at the top right of the OTIS themes now opens KuwaitStyle's own Settings, so after applying any OTIS theme you can go back to Personalization → Premium themes and change it. The Wi-Fi and Bluetooth icons sit beside it at the right edge, and the status cluster only appears where it fits.
- **Quran and split-screen in the OTIS and Mirage top bar**: the Quran and one-button split buttons now sit in the top bar of all three OTIS themes (beside the clock and weather, in landscape and portrait, also when the dock is hidden) and in Mirage beside the clock; the glass tab narrows on smaller screens and the compact pills were slimmed so nothing is clipped.

## KuwaitStyle 1.0.26
- **Two new OTIS themes: OTIS Style 1 and OTIS Style 2**: in **Settings → Personalization → Premium themes** you now find three OTIS themes, free like every theme and each in dark and light — **OTIS Style** (deep night blue with gold trim: glowing golden line and glass tab with the clock, date and weather, slim app rail, gold-framed map, prayer card with the golden mosque, next prayer and iqama countdown, player with the glowing waveform, neon speedometer with gear and SPORT badge, and the oil box), **OTIS Style 1** (carbon sport-luxury: red glowing line and glass tab with the date and time, 0–8 tachometer with red and cyan arcs, night map with search, compass and zoom, prayer card with the next prayer and iqama countdown, and the player with the cover flanked by cyan and red waveforms and the oil strip below) and **OTIS Style 2** (carbon sport: clock and weather at the top left, the 0–8 tachometer with the vehicle pill under it, prayer card with the next prayer highlighted and the amber iqama box, and the player with a centered two-tone waveform, the progress row and the big round pause button).
- **OTIS windows fill the screen at any size**: in all three OTIS themes every card, gauge and panel now fills its full height and width dynamically — with no leftover empty gaps — in landscape and portrait and at every screen resolution.
- **Resize the windows by pressing and holding the border, then dragging**: press and hold the gap between two windows for a moment until «Drag to resize» appears, then drag; both windows resize live while the neighbouring windows follow. The sizes are saved for each layout and screen orientation, and dragging the border back to its place restores the default layout. Works in Aurora, Cobalto, Faro, Cards, Sport Cockpit, Carbono, Mirage Glass, the three OTIS themes and the Home from scratch grid.
- **The nearest mosque renews with the prayer day and can follow your destination**: the automatic nearest mosque — and its iqama — is now looked up again each new prayer day with that day's iqama table. The new **Settings → Prayer times → Nearest mosque based on** setting chooses **Car's location** (default) or **Navigation destination**: the nearest mosque is searched around the destination set in the built-in map navigation, its iqama comes from the official «Kuwait Mosques» app inside Kuwait, and when the route ends or is cancelled it goes back to following the car.
- **Live visualiser for the audio player and the Quran**: in the OTIS themes the player's tile with no album cover is now a live waveform — animated teal-to-gold bars that move while the audio plays — instead of a still image. And while a Quran surah is playing, loading or paused, the home audio card shows the same live animated visualiser in every theme (Classic, Home from scratch, Aurora, Cobalto, Faro, Cards, Sport Cockpit, Carbono, Mirage Glass and the OTIS themes) instead of the static music-note logo. Everything in 1.0.25 is included.

## KuwaitStyle 1.0.25
- **Quran progress in the top bar**: the Quran button now carries a thin progress line under the surah name that fills with the recitation in every theme with a top bar — Classic, home from scratch, OTIS skin, Aurora, Cobalto, Faro, Cards, Sport Cockpit, Carbono and the free themes. It moves live while the recitation plays, keeps the saved point after leaving the app so you can see where you stopped, and fills from the right in Arabic.
- **The Quran in the home audio card**: while a surah is playing, loading or paused, the audio player card on the home screen shows the Quran as the source, the surah name, the reciter, the elapsed and total time with the progress line and the pause button, in every theme. The card's play/pause button pauses and resumes the recitation and previous/next move between surahs; the position and duration are saved automatically and when leaving the app so it resumes where it stopped.
- **Weather warnings readable in light theme**: the weather warnings panel (the orange title and the alert lines on its dark panel) now uses fixed amber colours, so it stays legible in light themes and after switching themes.
- **Progress bars fill from the right in Arabic**: the Quran progress line in the top bar and the iqama countdown bar in the prayer card now fill from the right when the interface is Arabic instead of from the left.
- **Prayer card fits every built-in theme**: when the home audio card shows prayer times (the default), the layout now adapts to the card's real size — «Prayer times» and the place name sit at the card's right edge for Arabic, the wide and narrow strips in Aurora, Carbono, Sport Cockpit and Faro no longer clip or squeeze, and the counter fits in both ring and bar shapes and with large fonts. Everything in 1.0.24 is included.

## KuwaitStyle 1.0.24
- **One-button split**: a new «Split screen» button in the top bar divides the whole screen between two apps of your choice with one tap, using the screen's own split-screen (the same way Android boxes like CarlinKit do, with no extra permissions and nothing installed). The system keeps both apps live side by side with its own divider. The button sits next to the Quran and playlist buttons in every theme that has a top bar — Classic, Home from scratch, OTIS skin, Aurora, Cobalto, Faro, Cards, Sport Cockpit and Carbono — and in Mirage Glass it is available as the «One-button split» button of the app bar.
- **Choose the two apps in Settings**: **Settings → Home screen → One-button split** has **Left app** and **Right app** (pick any installed app), **Swap sides** (turn it on if the apps open on the opposite side on your screen) and **Open the split now**. If no apps are chosen yet, tapping the button tells you and opens that section. Needs Android 12L (12.1) or newer on the screen — on Android 13 boxes such as CarlinKit it works; on older versions the button shows a clear notice.
- **Settings uses the whole screen and grows with it**: on wide displays (such as 1920×720) the Settings screen now fills the full width and height and its whole interface — text, rows, icons and the side list — grows with the available width, up to 30 % larger, instead of leaving empty bands on both sides with small text. The extra width is shared between the side list and the cards. On 1024×600 everything looks the same as before. Everything in 1.0.23 is included.

## KuwaitStyle 1.0.23
- **Home from scratch: rearrange the windows by dragging**: press and hold a cell for a moment and it lifts under your finger; drag it over another cell and that cell slides smoothly into the freed place, so the windows line up again while you drag. Release and the new order is saved. It works on every kind of cell — prayer times, map, audio player, vehicle card, YouTube and apps — and releasing without moving still opens the «Change window» list.
- **Change any window with a long press**: a long press on any window of the home-from-scratch grid now opens «Change window» with every window type — Navigation, Vehicle card, Prayer times, Audio player and YouTube — and choosing one replaces the cell. It also works when the cell is an app, the YouTube window, the map or the audio player, which ignored the long press before.
- **Classic and free themes: change windows with a long press**: a long press on the extra window beside the map offers Off, Prayer times, Audio player, YouTube or a Widget; the right card swaps between Prayer times and Audio player; the vehicle card can be hidden (and shown again from Settings → Appearance) or have its photo changed.
- **The prayer-times window fits its cell**: in wide and tall cells of the home-from-scratch grid the prayer-times card now uses the whole space — a two-column layout, a readable table, the iqama countdown (ring or bar), the full mosque name and the iqama timeline — at every font size, including Extra Large.
- **No duplicate prayer bar in the YouTube window**: when the home-from-scratch grid already has a Prayer-times cell, the YouTube window no longer repeats the prayer and iqama strip above the video.
- **Idle screen fits large fonts**: with Large or Extra Large text, every element of the screensaver — clock and date, prayer times, iqama, speed and the audio line — now scales to fit the screen with its margin, with nothing cut off, overlapped or moved out of place. Everything in 1.0.22 is included.

## KuwaitStyle 1.0.22
- **Audio on the idle screen**: the screensaver clock now shows what audio is playing, right under the time and date — the Radio 51 station with its live connection state (Live, Connecting…, Paused or a connection error), the music track title, artist and source (Bluetooth, USB, Android Auto…), or the Quran surah with its reciter and state (Playing, Loading…, Paused). When nothing is playing it says «Nothing playing», and it updates live while the screen is on.
- **Option in Settings**: **Settings → System → Idle screen → Audio on the idle screen** turns the audio line on or off (on by default), right under the idle speed option; the same section still has «Preview now» to see the idle screen immediately. Everything in 1.0.21 is included.

## KuwaitStyle 1.0.21
- **Navigation keeps the screen awake**: while a route is active — on the home screen or anywhere else in the app — the screensaver no longer starts. When navigation ends, the screensaver goes back to its normal countdown.
- **Radio 51 in the audio player**: while Radio 51 is playing, the audio player shows the station name, its live connection state (Live, Connecting…, Paused or a connection error) and an animated visualiser where the cover art sits, in every theme. The player's play/pause button pauses and resumes the stream, previous/next switch stations, and the car's media buttons follow the same controls when they are set to Audio player.
- **Full screen map**: a new full screen button on the map expands the map to fill the whole screen, and the same button (or Back) returns it to its card exactly as it was, keeping the active route, the guidance banner, the camera position and the zoom. In full screen the guidance banner stays at the top with the exit button beside it, and the PACI · Kuwait Finder credit stays visible. Everything in 1.0.20 is included.

## KuwaitStyle 1.0.20
- **The home map is now the official Kuwait Finder map**: the home screen, split screen and map card now draw the official PACI Kuwait Finder map itself, the same vector map the Kuwait Finder app shows, with the same official styles imported from Kuwait Finder: the light and dark base styles and the Arabic and English label styles. Roads and their widths, highway route shields, land use, water, landmark icons, street direction arrows, area names and block and parcel numbers all match the official map again, with parcel fills and the Kuwait Bay blue that the old raster tiles had lost. Labels follow the app language (Arabic labels in Arabic, English labels in English).
- **Automatic day and night map colours**: the map switches between the official light and official dark styles by the time of day on its own, by default. **Settings → Map & weather → Map mode** is now **Auto** by default, and you can still choose Same as the interface, Dark, Light, Auto or System; the «Dark map from» time stays adjustable.
- **Fixed the map silently changing or going dark**: the home map no longer drops to another map source when Kuwait Finder is reachable, and the official map is no longer darkened by a night filter — the official dark style is used instead. Cached tiles remain available offline, and the PACI · Kuwait Finder credit stays on the map. Everything in 1.0.19 is included.

## KuwaitStyle 1.0.19
- **Radio 51 built-in radio**: the Radio button can now play Kuwaiti radio without installing anything. In **Settings → App bar → App for each function → Radio** (or press and hold the Radio button on the home screen) choose **★ Radio 51 (built-in)**, and the Radio button opens a panel with the ten stations of the official 51 service (51.com.kw/radio-live): Main Program, EASY 92.5, Kuwait FM, Al Dana, Super Station, Old Arabic Songs, Holy Quran, Al Dhikr Al Hakim, Second Program and Dar Al Itha'a. Tap a station to play it and tap it again to stop; **Close** keeps the radio playing while you use the launcher and **Stop** stops it. No account is needed, the About page credits the 51 service with its link, and KuwaitStyle is not affiliated with it.
- **Voice search on the map**: a microphone button in the search box on the map lets you say an address or place in Arabic or English instead of typing it. If the phrase isn't caught or finds nothing in one language, it listens once more in the other (Arabic ↔ English) and the results work like a typed search; with Kuwait Finder, a place outside Kuwait offers to switch the map provider to a worldwide map. The first use asks for microphone permission, and if the device has no speech recognition it says so.
- **Home from scratch**: **Settings → Home screen → Home from scratch** replaces the home layout with a grid of one to eight cells. Tap a cell to make it a **Window** (Prayer times, Audio player or YouTube), an Android **Widget** or an **App**, and use **Arrange cells** to change the number of cells with − / + and tap the check to finish; **Reset cells** empties the grid. Changes show on the home screen right away, and turning it off brings back the usual home screen.
- **Android widgets on home cards**: widgets are extra pages inside a home card that you swipe to, never a replacement for the card's content. In **Settings → Map & weather** the **Widgets on home cards** row shows where each widget is shown — **Center card**, **Extra window**, **Right card** or **Vehicle card** — and lets you move or remove it. The Extra window (with a Widget window) is available in free themes, since custom theme styles build their own home screen. Android only allows widgets if KuwaitStyle is set as the home screen.
- **YouTube app as the window player**: **Settings → Personalization → YouTube window player** now has a third option, **YouTube app**: the window's search box and links open the video in the YouTube app installed on the device — ReVanced when it is installed, otherwise the official YouTube app. Android does not let one app draw another inside its own window, so the video opens in the app's own window. The About page credits ReVanced with its official link.
- **TikTok with TikTok Lite**: when TikTok is the video source, the search box and links now open the installed **TikTok Lite** app instead of the website; if TikTok Lite is not installed, the window tells you and explains where to install it. KuwaitStyle does not include or redistribute TikTok Lite, is not affiliated with TikTok, and the app opens in its own window.
- **Prayer and iqama bar at the top of the home screen (YouTube theme)**: **Settings → Personalization → Prayer & iqama bar** chooses **In the window** (default: prayer times, countdown and iqama bar at the top of the YouTube window) or **Pinned at the top**, which moves them to the top of the home screen above the map and the window; swipe or tap it to switch between the prayer times and the iqama. Everything in 1.0.18 is included.

## KuwaitStyle 1.0.18
- **YouTube plays inside the window**: the YouTube window now has its own player — it searches and plays YouTube right inside the window, with no account and nothing to install. Only the video is shown (no title, uploader, «Up next» or related list); the video keeps its real proportions, a tall video takes the full height without cropping or stretching, and in fullscreen the controls hide by themselves after a few seconds and come back with a tap. In **Settings → Personalization → YouTube window player** you can choose **In the window** (default) or **Web page** (the YouTube mobile site).
- **Kuwait TV channels inside the YouTube window**: the window's home lists the eight official channels of the Kuwait Ministry of Information (Kuwait TV, Kuwait News, Kuwait Sports, Kuwait Sports 2, Ethraa, Al Arabi, Al Qurain, KTV2) and plays them live in the same window; live channels show «Live» instead of the seek bar and the last channel is remembered.
- **Prayer times with the video**: in the YouTube theme the prayer board sits under a horizontal video, and a tall video moves it beside the video as a column while the docked window narrows to the video's width, so the map gets the rest and there are no black side bars.
- **Car buttons**: **Settings → Music → Car buttons** chooses what the car's own steering-wheel and panel media buttons control: **Audio player** (default, the same as before), **YouTube** (next/previous through search results, related videos and history; play/pause) or **Quran** (next/previous surah and play/pause).
- **TikTok as a video source**: the video source chooser now lists **YouTube** and **TikTok** at the top along with the local video folders. With TikTok the window opens TikTok's website to search or paste a link, and a TikTok video link is handed to the installed TikTok app when available. Local video files stay the default.
- **Weather and warnings from the official Kuwait Meteorological Department**: inside Kuwait, the current conditions, the five-day official forecast and the weather warnings now come from the official met.gov.kw website; when an alert is published a «Warning» chip appears in the top bar and the weather window shows a «Weather warnings» banner. Outside Kuwait — or if the official site does not answer — the weather switches automatically to the open-source Open-Meteo service, and back to the official source when the car returns to Kuwait. The About page credits both sources with their links, along with the new player libraries and Kuwait TV channels.
- **YouTube window controls fit every size**: the toolbar now stacks and scales in narrow, side-docked and floating windows, so the search box and all buttons stay visible even in the side dock. Everything in 1.0.17 is included.

## KuwaitStyle 1.0.17
- **YouTube theme improvements**: the YouTube window now saves the current video and the exact playback time (minute and second) and resumes from the same place when KuwaitStyle or the theme is reopened. The fullscreen button and the video player's own fullscreen button now expand YouTube to fill the whole screen instead of only the YouTube pane (Back returns to the previous layout), and in Split mode YouTube and the map share the width in two equal halves.
- **Navigation on Kuwait Finder is now 3D and more precise**: starting a route automatically switches the map to the tilted 3D view pointing in the direction of travel (and returns to your Map view choice when navigation ends). While a route is active the car arrow follows the route line smoothly and takes its heading from the road instead of jittery GPS readings, and inaccurate or far-off fixes are not snapped.
- **Quran recitation reconnects instead of giving up**: when the stream server is slow or the connection drops mid-surah, the Quran player now retries the same surah up to four times, alternating between its two audio providers with short pauses, and resumes from the same place (a second or two earlier) instead of stopping or restarting from the beginning. The connection error message appears only after all retries fail.
- **Prayer bar above YouTube is swipeable**: swiping the prayer bar (or tapping it) switches between today's prayer times and a second page with the next iqama (time and countdown) and the nearest mosque. In the floating YouTube window, dragging the bar still moves the window and tapping switches the page.
- **Every feature works across themes**: the YouTube window and the prayer bar work in all free themes (beside the map) and premium themes (as a floating window, with a notice where docking is not possible); the Quran bar appears in the Aurora, Cobalto, Faro, Premium Cards, Sport Cockpit and Carbono top bars (Mirage Glass shows a notice in Quran settings because it has no top bar); the YouTube window toolbar, fonts and icons now adapt to narrow, floating and full-screen sizes, and incompatible extra windows show a clear notice. Everything in 1.0.16 is included.

## KuwaitStyle 1.0.16
- **Built-in navigation is more resilient when a route server fails**: if the main route server (OSRM) rejects the connection, KuwaitStyle automatically asks a second independent route server (Valhalla, FOSSGIS) and starts navigation with the result. If Valhalla cannot be reached either, it asks a third independent route server (**BRouter**, brouter.de) and builds the turn-by-turn steps (left/right/U-turn/arrive) from the route geometry, so the home-screen HUD, arrows and voice guidance keep working. The «No route found» window now says **Couldn't reach the server** instead of the technical error name and adds a **Try again** button. Route requests no longer include an option the public server rejects, so the first calculation is faster. Everything in 1.0.15 is included.
- **Kuwait Finder is Kuwait-only**: search with Kuwait Finder now returns places inside Kuwait only (no more mixing Kuwait and outside-Kuwait results), and the favorites and recents shown in «Where to?» are limited to Kuwait too. If a destination is outside Kuwait (search, coordinates, shared map link, saved place or stop) a notice explains that Kuwait Finder covers Kuwait only and offers **Change map provider**, which switches to the worldwide map (Google-like Esri) and continues. If the vehicle leaves Kuwait (by GPS), the same notice appears once and offers the same switch. When the vehicle comes back into Kuwait after an automatic switch, **Kuwait Finder is restored as the default map** by itself (a map style picked by hand in Settings stays as chosen).
- **Prayer times and the nearest mosque refresh every minute by default, with a new real-time option**: **Settings → Prayer times → Refresh rate** now offers **Real-time (every second)**, **Every minute** (the default), **Every 5 minutes**, **Every 15 minutes** and **Every hour**. Every minute the prayer times table, the iqama, the nearest mosque and the place name refresh together with the countdowns; in **Real-time (every second)** the countdowns, prayer times, iqama and nearest mosque update every second.
- **Iqama page redesigned so it no longer looks like the prayer times table**: the iqama page now shows a countdown to the next iqama and the day's iqama times as a dotted timeline instead of a grid of cards. **Settings → Prayer times → Iqama counter shape** lets you choose **Bar** (default: a horizontal countdown bar that drains as the iqama approaches, with the remaining time above it) or **Ring** (a circular countdown ring).
- **Quran recitation continues after closing the program**: the top recitation bar saves the surah, the reciter and the exact position. When KuwaitStyle is closed or the screen is turned off and opened again, recitation resumes by itself from the same place (if it was playing) and continues surah by surah until the Holy Quran is completed (khatm), then shows a **Completed the Holy Quran (khatm)** message. The bar shows **Resume · surah** when a recitation can be continued, and tapping it resumes right away; if you paused it yourself it waits for your tap, and the saved point stays even when the connection is off.
- **New full «YouTube» theme**: **Settings → Personalization → Themes → Free themes** now includes **YouTube**: the map on one side and a YouTube window on the other (in vertical, map and YouTube side by side on top with the music bar below), with the vehicle card hidden. On top of the YouTube window a bar shows today's five prayer times and the next prayer with the remaining countdown, updated with the prayer refresh rate. The window has its own search box or pasted link, back, reload and a popup button; **Popup** turns it into a floating window you can drag from the prayer bar (position remembered) and **Split** docks it back, while **✕** closes it and returns to the normal layout. A play button next to the bar opens the current video in **NewPipe** if installed, otherwise in the YouTube app or the browser. The theme is also selectable from **Settings → Personalization → Extra window next to the map → YouTube**.
- **Stop-adhan button in the top bar**: while the adhan is playing, a red **Stop the adhan** button appears in the top bar next to the Quran pill and disappears when the adhan ends or is stopped; the stop action in the notification stays available.
- **Checks for updates at device startup**: with **Check for updates automatically** on (default), KuwaitStyle now looks for a new version as soon as the device starts (the network is retried for about a minute if it is not ready yet) and shows the new-version window when the home screen is ready; it still checks once a day when the app opens with internet.

## KuwaitStyle 1.0.15
- **Kuwait Finder is now the default map**: **Settings → Map & weather → Map style** lists **Kuwait Finder (PACI)** first and uses it by default as the live map and the main navigation map on the home screen. It is the official Kuwait Finder basemap from the Public Authority for Civil Information: bilingual Arabic and English road, block and building names, down to the closest zoom level, with built-in live navigation (route, voice, guidance) running on it inside KuwaitStyle without opening any other app. Kuwait Finder covers Kuwait only; outside the country the map switches to the standard street map by itself, and its tiles are cached like the other styles. **Navigation method** is also the **Built-in map** by default (another app can still be picked). Also fixed the **Night (dark)** style, which could fall back to the daytime streets because the tile cache mixed up the map source with the look.
- **New default home layout**: the center window is the **Kuwait Finder live map with built-in live navigation**, the right card shows the **prayer times and iqama**, the vehicle card on the left has the **car photo and the mixed speedometer**, and the **audio player moves to the extra window** next to the map. **Settings → Personalization → Extra window next to the map** now offers **Off**, **Prayer times** or **Audio player** (the default).
- **Open Google Maps links with Kuwait Finder**: navigation links shared from WhatsApp or any other app (Google Maps links, `geo:` and `google.navigation:`) now offer **Kuwait Finder** in Android's *Open with* list. Choosing it opens the home screen with the live map and immediately starts the built-in route to the shared destination (coordinates, place name or address, including short `maps.app.goo.gl` links); it works when KuwaitStyle is closed or already open (even from Settings).
- **Other themes keep their layout and prayer times stay live everywhere**: **Music on the left**, **Wide map** and **Minimal** keep the audio player in their own place and open the prayer times and iqama in the extra window beside the map; the custom theme styles (Aurora, Cobalt, Faro, Carbono, Premium Cards, Sport Cockpit, Mirage Glass) show the prayer card by default, as a compact strip with the next prayer countdown and the iqama on short or wide cards (Faro's player bar, Carbono, Aurora…) and the full table with the iqama page on the tall ones. Countdowns, next prayer, iqama and place update every 2 seconds, and the next prayer change and area move refresh the card. Switching off OTIS restores the Classic extra window.

## KuwaitStyle 1.0.14
- **The nearest mosque now updates by itself with the prayer times and the area**: as the car moves, the nearest mosque is re-checked with the same position update (every kilometre checked, and replaced when the car is more than 5 km from it), instead of waiting for the hourly check or a tap on refresh. Mosques saved by versions before 1.0.12 are treated as automatic again (a mosque picked by hand from the list in 1.0.12 or later stays fixed). The prayer-times table on the screen is also rebuilt when the area changes, so times, area and mosque refresh together. Everything in 1.0.13 is included.

## KuwaitStyle 1.0.13
- **Long place names fit again**: on the prayer card and in the extra prayer-times window, a long place name (for example an area or province outside Kuwait) now gets its own line in the narrow window or is shortened at its end, instead of overlapping «Prayer times». Everything in 1.0.12 is included.

## KuwaitStyle 1.0.12
- **Riding du'a corrected and clearer**: the verse now reads «وَإِنَّا إِلَى رَبِّنَا لَمُنْقَلِبُونَ» (it was printed «لمنقلبين»); the whole du'a is bold, clearer and centered, with the hadith narration in gold and the source in green.
- **The extra prayer-times window now works**: the live map really shrinks and the prayer window opens beside it, including with the map card; with custom theme styles a clear message asks to switch to Classic instead of doing nothing.
- **Nearest mosque and iqama refresh fixed**: the refresh button searches with the car's real location; inside Kuwait it uses the official Kuwait mosques data, outside Kuwait (or when the official data does not answer) it uses OpenStreetMap, and it shows the saved mosque's name. OpenStreetMap mosques have no iqama times.
- **Location, weather, prayer times and iqama at startup**: the app reads the car's location as soon as it starts and imports the weather, the prayer times and the nearest mosque's iqama with it; the prayer location follows the car automatically (or stays fixed to Kuwait/coordinates), the weather is refetched after moving to another area, and the automatic mosque changes when the car moves more than 5 km away.

## KuwaitStyle 1.0.11
- **Fixed the startup crash on Android 13 boxes**: an adhan alarm saved for an older time (for example after the screen corrected its clock) started the adhan service without its ongoing notification, and Android closed the whole app right after the home screen appeared. Such an alarm is now ignored and rescheduled before the service is started, and the adhan service posts its notification first in every case.
- **The iqama refresh imports the nearest mosque** from the official Kuwait mosques data and updates the iqama; it no longer opens the maps app by itself. The mosque name and **Open in maps** still open it when you ask.

## KuwaitStyle 1.0.10
- The quick refresh on the iqama card now shows the **circular-arrows icon**, so its job is clear at a glance.
- **Text scales with each screen and each window**: the prayer table, the iqama, the ring digits and Settings labels shrink or grow to fit their space instead of being cut off (on Android 8+ they also shrink themselves to the space available).
- **Removed the Google account row**: it could not embed Google Maps. KuwaitStyle's own live map stays on the home screen with the other windows, and **Settings → Map & weather → Prayer times beside the map** now turns it on with one tap: the prayer window (countdown ring and iqama) stays next to the map while you drive or navigate, with no account.
- The iqama ring now prints the **countdown digits inside it**, in the card's text color and scaled to the ring size.

## KuwaitStyle 1.0.9
- **Nearest mosque refresh now follows the prayer times**: it is updated every day and with each refresh, and a **quick refresh** button (on the iqama card and in **Settings → Prayer times**) searches again with your location, updates the iqama and opens the mosque directly in maps.
- **Quran**: added a second provider (**quranicaudio.com**); if mp3quran does not respond, the same surah continues from the second source.
- **Riding du'a** plays every time: it retries when the audio is not ready and also appears when the screen wakes before the window has focus.
- **Wrong-time adhan fixed**: alarms are rebuilt after clock or time-zone changes, and an alarm that fires more than 10 minutes off its prayer is ignored and rescheduled.
- **The iqama table has its own design**: a countdown ring with the nearest mosque name, the next iqama and the five iqamas in cards, plus quick refresh and a YouTube shortcut.
- **Player card** in Settings now clearly says it is also the **prayer times card**, so it is not hidden by mistake.
- **Language**: the whole app language is in **Settings → System → Language**; the prayer table, iqama and mosque name have their own **Table language** (app language, العربية or English) in **Settings → Prayer times**.
- **OTIS moved to Settings → Themes** and is now a **split home screen**: navigation on one side and prayer times on the other. The Classic style can use the extra window too.
- **Shrink the live map for an extra window** (today: prayer times with the countdown ring and iqama).
- **Floating stop button while the adhan plays**, plus a stop action in the notification.
- **The adhan pauses other audio** (radio, Bluetooth, in-app Quran) and they resume when it ends.

## KuwaitStyle 1.0.8
- Fixed the **riding du'a** not appearing after the 1.0.7 update: **Settings → At startup** now always shows the «Riding dua at startup» choice, even with the master switch off; it is enabled by default, and the master switch turns the du'a on and off together with the welcome.
- **Prayer times** table and next-prayer highlight refresh by themselves; new **Refresh rate** in **Settings → Prayer times** (every minute, 5, 15 minutes or hour).
- The place on the prayer card is now the **area name** (السالمية، الجابرية…) read from OpenStreetMap area data, instead of «Kuwait»; it follows the prayer-times location and is cached per area.
- The prayer table now includes the **Islamic midnight** and the **last third of the night**, has a decorated rounded frame in the accent color, and its rows adapt to the available height.
- If no mosque is chosen, the nearest one is chosen **automatically** once a day (using the prayer-times location) and its iqama appears without opening the list.
- **About the program** now shows the **BoFawzi** logo.
- **Quran** and **map**: a clear message when the screen has no internet; if the built-in route cannot be calculated, the destination is offered in **Google Maps**.
- **Google account**: the option now shows the accounts already on the screen; if Android says the account is already on the device, it is signed in. Google Maps opens its own screen for the destination.

## KuwaitStyle 1.0.7
- **Riding dua at startup** (optional, **Settings → Startup**): the welcome can now be the full du'a of riding — «سبحان الذي سخر لنا هذا…» with the narration of Ali ibn Rabi'a, from **Sahih Abi Dawud** — printed on the cockpit background in the Amiri typeface, while the recorded du'a plays. Choose what you want at startup: **no dua, the sound only, the screen only, or both**; the sound-only mode lets you drive straight in while the du'a plays. Tap the screen to skip; the included recording is the voice of **Ibrahim Fawzi Al-Abduljalil**, and you can choose your own audio file. The name greeting does not play while the du'a screen is shown.
- New bundled assets: the recorded du'a (MP3 128 kbps), the cockpit background and the **Amiri** font (SIL OFL 1.1, credited in **About → Credits & licenses**).

## KuwaitStyle 1.0.6
- **Navigation method** choice in **Settings → Map**: «Built-in map» (routes, voice and alerts inside KuwaitStyle, also without internet) or «Google Maps» (the Google app with its live traffic and alerts). When Google Maps is chosen, the map button on the home screen opens it directly, with no menu in between; if it is not installed, a clear message is shown and the current method stays.
- The built-in map entry in the app picker is now named after KuwaitStyle instead of StradaOS.
- Fixed the **«Google-like (Esri)»** map style from 1.0.5: its tile address returned «not found», so the map stayed as an empty grid; it now loads the Esri streets again.
- On full Android 13 boxes with Google Play (e.g., CarlinKit): the notifications permission is asked once at first start, so the adhan and alerts are allowed before you drive; adhan alarms now also fire while the system is in power saving; **About → Compatibility** shows whether Google Maps is installed and whether notifications are allowed.

## KuwaitStyle 1.0.5
- Fixed **«Google-like»** and **«Night»** map styles: CARTO stopped serving free raster tiles and now returns an «API KEY REQUIRED» image, so both use Esri layers, which need no key. Tiles saved from the broken source are deleted from the cache on first launch.

## KuwaitStyle 1.0.4
- Optional **«OTIS» theme style** in **Settings → Appearance**: deep dark cockpit colors with mint accents, in dark and light mode. «Classic» keeps the previous colors; switching back restores your accent color.
- The OTIS style is only a look: name, icon, package and update channel stay the same.

## KuwaitStyle 1.0.3
- **Google account** option in **Settings → Map & weather**: opens Android's own sign-in screen for a Google account, used only by Google Maps. KuwaitStyle never sees the password and stores no credentials.
- **«Navigate with Google Maps»** in the route menu sends the current destination straight to Google Maps turn-by-turn from the home screen, then ends the built-in route.

## KuwaitStyle 1.0.2
- Map style: choose «Google-like (CARTO)», «Night (CARTO dark)», «Standard (OpenStreetMap)» or «Terrain (OpenTopoMap)» in **Settings → Map & weather**. The live navigation (routes, voice, rerouting) stays the built-in one.
- With connection the chosen online look is used; without it the stored `.map` (with «Use the internet map when connected») or the last source that worked is used.
- Map credits now name CARTO, with its attribution on the map.

## KuwaitStyle 1.0.1
- The in-car update check now offers this build (the updater compares version numbers, so every release bumps them).
- Weather shows «Clear sky» and the maintenance action «Mark as done», each with its own Arabic wording again.
- The OBD fault-code table is stored in English and translated like the rest of the UI.

## KuwaitStyle 1.0.0
- Free fork of [StradaOS](https://github.com/lordnordic-debug/StradaOS) 2.9.4 (GPL-3.0): no purchases, no premium locks, no ads.
- Prayer times on the home card and on the screensaver, with calculation method, Asr and location settings, the place name and live countdowns to the next prayer and the next iqama.
- Optional Hijri date (Umm al-Qura) under the prayer times and on the screensaver, each switchable in **Settings → Prayer times → On screen**.
- The prayer card swipes to the nearest mosque and its iqama times; tap the mosque name to open it in the maps app. The center card accepts several widgets and swipes between them.
- Quran recitation: a top-bar bar opens a player with play/pause, previous/next surah, seek slider, 114 surahs and 18 reciters, streamed from mp3quran.net (not stored). It keeps playing with the screen off and moves to the next surah automatically; a **Corán** page in Settings hides the bar and shows the source and credits.
- Adhan sound, on by default: a bundled full adhan (voice of Salah Al-Ruwaili Al-Anzi) and short adhan (CC0), a bundled Fajr adhan (voice of Muhammad Sultan Al Zaabi) or the spoken «حان وقت الصلاة», playing with the screen off. Fajr can use its own audio file; *No sound* turns it off.
- Official Kuwait data: the Ministry of Awqaf adhan table is built in and works offline; pick the nearest mosque from the official «Kuwait Mosques» app to show its iqama next to each prayer. The mosque data updates daily by default, with weekly, monthly or manual options and an *Update now* button.
- A dedicated **Prayer times** page in Settings, with today's table, mosque and iqama.
- Fixed the Asr calculation and time-zone handling, and the prayer card now follows the chosen location.
- The live map can be replaced with any installed Android widget.
- Full Arabic (right-to-left) and English, with English as the base language so untranslated text never falls back to Spanish; Portuguese, Italian, German, Malay, Turkish, French, Chinese, Hungarian, Polish and Russian are also included. Spanish is available only as an explicit choice in Settings → Language. Islamic greeting at startup, with an optional voice greeting and dua.
- Branded as KuwaitStyle, with the update channel pointing at this repository's Releases.

## StradaOS history (original project)

### 2.9.4 — Ready for F-Droid stores
- When installed from F-Droid/IzzyOnDroid it updates through the store; GitHub notices are optional and explained.

### 2.9.3 — Home is the first thing you see again
- "Bluetooth Audio" no longer opens by itself at startup.
- Automatic switch to Bluetooth: in test and off by default; ▶ on the home screen moves the sound to Bluetooth.
- Review which app each button opens (assistant and Access & apps).

### 2.9.2 — Reliable updates and compatibility
- Checks all update sources and uses the newest one; shows the result of each.
- Automatic Bluetooth audio also when coming from the radio.
- Compatibility table by Android version and brand (Settings → System).

### 2.9.1 — Bluetooth audio fix
- Play after pause works again with automatic audio.
- If the sound is not Bluetooth when the phone starts playing, opens "Bluetooth Audio" for a moment and returns to where you were.

### 2.9.0 — Bluetooth audio without opening the factory app
- Phone music plays on play, without opening the "Bluetooth Audio" app (automatic on Clinkway/Autochips).
- Other brands: option to open the Bluetooth music app for a moment when the phone connects.
- The home ▶ button enables Bluetooth audio. Bluetooth diagnostics.

### 2.8.0 — First public version
- Project opened on GitHub (GPL-3.0).
- Update notices from GitHub, with direct download or QR code.
- *About*: check for updates, star on GitHub, donate and report problems.

### 2.7
- Settings redesigned with a sidebar and categories.
- Dark / light / automatic mode.
- Weather (°C/°F) and map brightness.

### 2.1 – 2.6 · StradaOS
- New name and icon, and compatibility with modern Android (permissions and installation on Android 7+, music on Android 5+).
- Live map with several sources compatible with Android 4.x, and diagnostics.
- Android Auto and CarPlay buttons, and a choice of phone connection method.
- Protection against mirroring apps (EasyConnection) that block USB.

### 2.0
- Universal version: first-run wizard, vehicle photo with background removal and accent color.

### 1.0 – 1.9 · Picanto Launcher (prototype)
- Home screen, player with cover art, track reading over Bluetooth (Autochips) and Android Auto, and Android 4.1 compatibility.
