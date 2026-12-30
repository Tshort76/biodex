# BioDex

BioDex is an offline field journal for Android. Take a photo, identify the animal or fungus, and save where and when you saw it. The first sighting brings the species’ sketch into color. Each return visit adds to its history and gives you another chance at a better photo.

<table>
<tr>
<td width="50%" valign="top">
<a href="docs/screenshots/dex-home.png"><img src="docs/screenshots/dex-home.png" width="260" alt="Dex with a regional selector and a grid of illustrated species"></a><br>
<sub><b>Explore the Dex.</b> Search your region or filter for species you have yet to see.</sub>
</td>
<td width="50%" valign="top">
<a href="docs/screenshots/species-detail.png"><img src="docs/screenshots/species-detail.png" width="260" alt="Monarch page with a colored sketch, first sighting date and two sightings"></a><br>
<sub><b>Revisit a species.</b> See your first encounter, browse recent sightings and compare photos.</sub>
</td>
</tr>
</table>

## Start a collection

Share a photo to BioDex from Google Photos. By default, BioDex opens the photo in **Google Lens**. Copy the species name and press Back. BioDex fills in the name and checks it against your collection so you can review the match before registering.

For manual identification, tap **+** in the Dex or turn off **Settings → Automatically open Google Lens** for shared photos. If you're already on a species page, tap **+** beside **Sightings** to skip identification.

- **Rate the photo** from ½ to 3 stars. BioDex suggests a score on your phone. You choose the final rating. Sort the Dex by **Rating** to see each species’ best score.
- **Mark a sighting Shiny** for a remarkable encounter, like an albino animal or an exceptional shot. A gold sparkle marks the species at any rating. Use the sliders beside search to find all your Shinies.
- **Choose a cover** with **⋯** on the species page. Use the sketch, automatically show the highest-rated photo, or pick a specific sighting. The Dex fits the full photo unless you save a closer frame.

See the [sightings guide](docs/SIGHTINGS.md) for identification, framing and photo controls.

## Explore the field guide

| Region | Animals | Non-animals | Total |
| --- | ---: | ---: | ---: |
| Pacific USA | 308 | 60 | 368 |
| Argentina | 273 | 33 | 306 |
| All regions | 564 | 81 | 645 |

Non-animals include 75 fungi and six cacti across both regions. Choose **All**, **Animals** or **Non-animals** in Filters, then narrow the results by class.

The 29 species in both regions share one sighting history. Switch regions in the header or choose **All regions** to browse the whole collection. You can add species beyond the bundled lists.

The field guide includes 645 illustrations for offline use. Open a species to explore its range, habitat and closest relatives in the catalogue. Tap the bar chart beside **+** for progress by collection, class and ecosystem, plus Shiny counts and photo ratings.

> [!IMPORTANT]
> Use authoritative sources and expert guidance for safety and edibility decisions.

## Keep your collection safe

BioDex has no account or server sync. Your collection lives on your device. Browsing, recording sightings and rating photos work offline. Optional tools such as Google Lens, online species lookup and reference photos use external services.

By default BioDex saves a thumbnail and links to the original in your gallery. Turn on **Settings → Keep a local copy** to store full-size copies of new photos. Before changing phones or uninstalling, [export your collection and check the photo counts](docs/SIGHTINGS.md#photo-access-and-backups).

## Build and install

BioDex uses Kotlin, Jetpack Compose and Room and runs on Android 10 or later. With JDK 17 and Android SDK 36 [configured](docs/BUILD.md#prerequisites), run these commands from the repository root.

```bash
make doctor    # Check local setup
make debug     # Build a debug APK
make check     # Run JVM and Python tests without a phone
```

Use [the installation guide](docs/BUILD.md) to install an APK, update a phone over USB or sign a release.

## License and credits

The code is MIT. The bundled catalogue is CC BY-SA 4.0 and uses Wikipedia prose and GBIF data. Commons photo credits appear on each entry. The offline place list is from [GeoNames](https://www.geonames.org/), CC BY 4.0. See [LICENSE](LICENSE) or **Settings → Licenses and attribution**.

<sub>Demo photo credits · <a href="https://commons.wikimedia.org/wiki/File:Monarch_butterfly_on_flower_insect_danaus_plexippus.jpg">Monarch, Laura Perlick / U.S. Fish and Wildlife Service (public domain)</a> · <a href="https://commons.wikimedia.org/wiki/File:American_coot_in_Prospect_Park_(06152).jpg">American Coot, Rhododendrites (CC BY-SA 4.0, dimmed by the app)</a></sub>

## Additional Documentation

- [Sightings guide](docs/SIGHTINGS.md) · identify, rate, frame and back up photos
- [Build guide](docs/BUILD.md) · Android setup, installation and testing
- [Design and requirements](DESIGN.md) · product decisions
- [Architecture](ARCHITECTURE.md) · storage, migrations and implementation
- [Changelog](CHANGELOG.md) · release history
- [Backlog](BACKLOG.md) · proposed work
