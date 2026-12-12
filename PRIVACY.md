# Privacy

KuwaitStyle **has no accounts, ads, trackers or analytics**, and sends nothing to servers of its own. KuwaitStyle is a free fork of [StradaOS](https://github.com/lordnordic-debug/StradaOS) (GPL-3.0); the original project and its policy belong to its author.

Questions or problems: open an issue in this repository.

## What is used, and why

| Data | Why | Does it leave the device? |
|---|---|---|
| Location (GPS) | Speedometer, map, weather and, if you enable it, the oil change reminder (only the distance travelled is stored, never the places) | For the map, map servers receive which area to download, as with any web map. For speed limit and road alerts, OpenStreetMap Overpass servers receive which street area to download (stored on the device so it is not requested again). For weather, the approximate latitude and longitude go to [Open-Meteo](https://open-meteo.com) and, if the device does not know the city name, to [BigDataCloud](https://www.bigdatacloud.com). |
| Destinations you search (navigation, optional) | Find the place and the route | Yes: the text you type goes to Photon (Komoot) and Nominatim (OpenStreetMap); the route start and destination to OSRM / routing.openstreetmap.de, and to TomTom only if you enter your own key. Your position also goes to Photon for the street name. |
| Now playing | Show the song in the player | No, unless you enable *Settings → Music → Fetch cover art online*: then, if a song arrives without a cover, its title and artist go to [MusicBrainz](https://musicbrainz.org) and, if not found there, to iTunes (Apple). |
| Vehicle photo | Show it on the home screen | No. It is processed and stored on the device. |
| List of installed apps | Shortcuts and the app drawer | No. |
| Engine data (OBD-II), VIN and trouble codes | The "Vehicle" panel and voice alerts, if you connect a scanner | No, unless you configure an AI: when explaining a code, the code, the vehicle you typed and that moment's engine data go to your provider (Anthropic, OpenAI, Google Gemini, Groq, OpenRouter or another compatible one, with your own API key). The VIN is only sent if you enable it. Location is never sent. Answers are stored on the device. |

## Network connections

- **Maps:** OpenStreetMap (community servers), OpenTopoMap and Esri.
- **Weather:** Open-Meteo (and BigDataCloud for the city name).
- **Offline map:** only if you choose *Download a map*, the country file is downloaded from `download.mapsforge.org`. After that the map is drawn on the device, offline.
- **AI for trouble codes (optional):** only if you enter your API key in *Vehicle → ⚙ → Artificial intelligence*: `api.anthropic.com` or the address you enter.
- **Cover art (optional):** only if you enable *Fetch cover art online*: `musicbrainz.org` (title and artist) and `coverartarchive.org` / `archive.org` (the image); if not found there, `itunes.apple.com` (title and artist) and `mzstatic.com` (the image), and if still not, `api.deezer.com` (title and artist) and `dzcdn.net` (the image). Covers are stored on the device. On Android 4.x, if the screen cannot make the secure connection to those servers, that request is repeated unencrypted (http): the same data travels — the title and artist, or the image.
- **Phone screen (optional, StradaOS Link):** only if you turn it on in *Settings → Connection*. KuwaitStyle announces itself on the local (Wi-Fi) network and receives the video of the phone screen you connect with the StradaOS Link app. Everything stays inside your network: it does not go over the internet or through servers, and nothing is stored.
- **Routes and destination search:** Photon (Komoot), Nominatim, OSRM and routing.openstreetmap.de; TomTom only with your own key.
- **Updates:** this repository's GitHub Releases (`api.github.com`, `raw.githubusercontent.com`) and jsDelivr, to check whether a new version exists. It can be turned off in *Settings → About*.

## Permissions

- **Accessibility** ("Android Auto artwork"): only listens to Open Headunit notifications to read the cover art. Optional.
- **Notification access** (Android 5+): only to read the song that is playing. Optional.
- **Storage:** only to find or save the offline map file (`Download/KuwaitStyle`). Optional.

The diagnostic export in *Settings → System → Export diagnostics* is saved on the device and only shared by you, if you choose to.
