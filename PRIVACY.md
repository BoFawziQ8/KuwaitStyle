# Privacy

KuwaitStyle **has no accounts, ads, trackers or analytics**, and sends nothing to servers of its own. KuwaitStyle is a free fork of [StradaOS](https://github.com/lordnordic-debug/StradaOS) (GPL-3.0); the original project and its policy belong to its author.

Questions or problems: open an issue in this repository.

## What is used, and why

| Data | Why | Does it leave the device? |
|---|---|---|
| Location (GPS) | Speedometer, map, weather, the prayer location if you choose GPS, and, if you enable it, the oil change reminder (only the distance travelled is stored, never the places) | For the map, map servers receive which map tiles to download for the area shown, as with any web map; the default Kuwait Finder map is served by the Public Authority for Civil Information (PACI, `kuwaitportal.paci.gov.kw`), which receives only tile requests for the displayed area, not route, stop or position points. For speed limit and road alerts, OpenStreetMap Overpass servers receive which street area to download (stored on the device so it is not requested again). For weather, the approximate latitude and longitude go to [Open-Meteo](https://open-meteo.com) and, if the device does not know the city name, to [BigDataCloud](https://www.bigdatacloud.com). |
| Destinations you search (navigation, optional) | Find the place and the route | Yes: the text you type goes to Photon (Komoot) and Nominatim (OpenStreetMap); the route start, stops and destination go to OSRM / routing.openstreetmap.de and, if those route servers cannot be reached, to Valhalla (FOSSGIS, `valhalla1.openstreetmap.de`) and, if that also fails, to BRouter (`brouter.de`), and to TomTom only if you enter your own key. Your position also goes to Photon for the street name. |
| Now playing | Show the song in the player | No, unless you enable *Settings → Music → Fetch cover art online*: then, if a song arrives without a cover, its title and artist go to [MusicBrainz](https://musicbrainz.org) and, if not found there, to iTunes (Apple). |
| Prayer times and mosque iqama (optional) | Show the official Kuwait prayer table and the iqama of the mosque you pick | The daily table is built into the app and works offline. When you tap the mosque row, the approximate latitude and longitude and the app language go to the official Kuwait Ministry of Awqaf service (`masajedq8.awqaf.gov.kw`). Afterwards, if you keep automatic updates on (daily by default; weekly, monthly or only when choosing are also options), the app asks the same service for that mosque's data and iqama at the chosen frequency, and updates at once when you tap *Update now*. The chosen mosque and its iqama are stored on the device. |
| Adhan sound (optional) | Play the adhan at prayer time, also with the screen off | No. The full, short and Fajr adhan are included in the app. If you choose your own audio file for Fajr, it stays on the device and is only played by KuwaitStyle. |
| Quran recitation (optional) | Play a surah with the chosen reciter, also with the screen off | Yes, only when you press play: each surah is streamed from `cdn.mp3quran.net` (mp3quran.net). Nothing is stored on the device; the chosen reciter and surah are saved locally. No account, no listening history. |
| YouTube window (optional, «YouTube» theme) | Search and play YouTube inside the home screen beside the map | Yes, while the window is open: the embedded web player loads pages from `m.youtube.com` (Google/YouTube), which receives what you search or open as in a browser. The last page address is saved on the device so the window reopens there; cookies set by YouTube stay inside the app's WebView storage. Opening the current video in the YouTube app or NewPipe (if installed) or in the browser follows that app's own privacy policy. |
| Vehicle photo | Show it on the home screen | No. It is processed and stored on the device. |
| List of installed apps | Shortcuts and the app drawer | No. |
| Engine data (OBD-II), VIN and trouble codes | The "Vehicle" panel and voice alerts, if you connect a scanner | No, unless you configure an AI: when explaining a code, the code, the vehicle you typed and that moment's engine data go to your provider (Anthropic, OpenAI, Google Gemini, Groq, OpenRouter or another compatible one, with your own API key). The VIN is only sent if you enable it. Location is never sent. Answers are stored on the device. |

## Network connections

- **Maps:** **Kuwait Finder**, the official map of the Public Authority for Civil Information (PACI), is the default style; it serves the map tiles of the area shown inside Kuwait, and the only requests it receives are for those tiles (no route, stop or position points). Other map styles use OpenStreetMap (community servers), OpenTopoMap and Esri.
- **Weather:** Open-Meteo (and BigDataCloud for the city name).
- **Offline map:** only if you choose *Download a map*, the country file is downloaded from `download.mapsforge.org`. After that the map is drawn on the device, offline.
- **AI for trouble codes (optional):** only if you enter your API key in *Vehicle → ⚙ → Artificial intelligence*: `api.anthropic.com` or the address you enter.
- **Cover art (optional):** only if you enable *Fetch cover art online*: `musicbrainz.org` (title and artist) and `coverartarchive.org` / `archive.org` (the image); if not found there, `itunes.apple.com` (title and artist) and `mzstatic.com` (the image), and if still not, `api.deezer.com` (title and artist) and `dzcdn.net` (the image). Covers are stored on the device. On Android 4.x, if the screen cannot make the secure connection to those servers, that request is repeated unencrypted (http): the same data travels — the title and artist, or the image.
- **Phone screen (optional, StradaOS Link):** only if you turn it on in *Settings → Connection*. KuwaitStyle announces itself on the local (Wi-Fi) network and receives the video of the phone screen you connect with the StradaOS Link app. Everything stays inside your network: it does not go over the internet or through servers, and nothing is stored.
- **Routes and destination search:** Photon (Komoot), Nominatim, OSRM and routing.openstreetmap.de. If the OSRM servers cannot be reached or reject the request, the same route request — start, stops and destination coordinates — is sent to Valhalla (FOSSGIS, `valhalla1.openstreetmap.de`) and, if that also fails, to BRouter (`brouter.de`). TomTom only with your own key.
- **Quran recitation (optional):** only while you play, `cdn.mp3quran.net` (mp3quran.net) sends the audio file of the surah. The app sends no account or history; the reciter and surah you last chose stay on the device.
- **YouTube window (optional):** only when the «YouTube» theme is active, the embedded web player loads and plays pages from `m.youtube.com` (Google/YouTube); KuwaitStyle sends nothing else on its own. The last page address is saved on the device; cookies from YouTube stay in the app's WebView storage.
- **Prayer times and mosques (optional):** when you pick a mosque, `masajedq8.awqaf.gov.kw` (Kuwait Ministry of Awqaf) receives the approximate latitude, longitude and app language to list the nearest mosques. If automatic updates stay on, it also receives only the id of your mosque and the app language at the frequency you choose (daily by default; weekly, monthly or manual). *Update now* makes one request at that moment. The adhan table is included in the app; no request is needed for daily times.
- **Updates:** this repository's GitHub Releases (`api.github.com`, `raw.githubusercontent.com`) and jsDelivr, to check whether a new version exists. It can be turned off in *Settings → About*.

## Permissions

- **Accessibility** ("Android Auto artwork"): only listens to Open Headunit notifications to read the cover art. Optional.
- **Notification access** (Android 5+): only to read the song that is playing. Optional.
- **Storage:** only to find or save the offline map file (`Download/KuwaitStyle`). Optional.

The diagnostic export in *Settings → System → Export diagnostics* is saved on the device and only shared by you, if you choose to.
