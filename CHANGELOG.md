# Changelog

What changed in the app, newest first. The version numbers are `DESIGN.md`'s — that document has carried a numbered history since the first design pass, so the changelog follows it rather than inventing a second scheme. There are no releases or tags: this is a single-user app that ships by `make install`, so a version marks a body of work rather than a build anyone downloaded.

Requirement and decision ids (`M##`, `D##`) point into `DESIGN.md`, where the reasoning lives.

---

## Unreleased
- Browse larger covers in Showcase or switch to Compact under View & Sort. Both keep your search, order and place. (D136)
- Search expands across a single toolbar. Choose a region in Filters or remove its chip to see all regions. Existing region choices are kept. (D136)
- Remove the green check from caught species on the grid. The full-color picture already shows it. (M44, D135)
- Show only the sexes and insect stages you have recorded, on the grid and the species page. Unrecorded ones no longer appear greyed out. (D108, D111)
- Show male and female badges on the grid after a tagged sighting. Override them for any animal under ⋯ → Sexual dimorphism. (D108)
- Choose **Pair** to record a male and female together in one sighting and show both badges. (D108)
- Swipe through all linked photos by capture date from a species cover. Open the original in Google Photos from the species menu (TL-56, D133).
- Filter by Animals or Non-animals and track both collections in Stats and unlocks. Six native cacti join the field guide with offline illustrations and maps. You can also add cacti by hand or through GBIF (TL-43, D132, D134).
- Move ⋯ to the species name row beside the first sighting date. The menu shows the current cover, expandable Display choices, links and species actions.
- Find the Eighty-eight butterfly by alternate names and merge a duplicate custom card into a chosen catalogue species.
- Enable sexual dimorphism on an animal’s detail page to offer the sex picker during capture.
- Show male and female together on all 12 illustrated species with catalogue sex guides.
- Pinch or double-tap an expanded cover, reference photo or sighting to zoom. Pan while magnified.
- Keep grid rows aligned while scrolling in either direction.
- Save one offline viewing image up to 1,280 px for new photos. Zoom, frame and rate saved images even after removing the gallery original.

## v28.42 — 2026-12-16

- The Dex grid follows each cover’s proportions, with tighter gaps and names and ratings on the image. Landscape shows six columns. (D131)

## v28.41 — 2026-12-15

- Open any saved animal sighting to mark it **Male** or **Female**, including species with no catalogue sexing hint. The label appears in sighting history. (D108)

## v28.40 — 2026-12-13

- Sketch covers switch once to Highest-rated photo for linked photos rated two stars or higher, including species with an old favorite saved behind Sketch. First sightings now use the same threshold (D128).

## v28.39 — 2026-12-13

- The teal region picker keeps the globe and chevron in place when you switch regions (D130).

## v28.38 — 2026-12-13

- Tap the region title on Home to switch regions. Settings has info buttons for longer explanations. Species detail shows counts as **Sightings (2)** (D130).

## v28.37 — 2026-12-13

- Open any sighting and swipe through the species' history, including sightings without photos (D129).
- The Shiny toggle and Dex filter show an outlined sparkle when off and a filled gold sparkle when on (D125).

## v28.36 — 2026-12-13

- On upgrade, species using Sketch switch to Highest-rated photo if a linked photo scores above two stars. Pinned covers stay in place. New species use the saved first-sighting rating to choose their default cover (D128).

## v28.35 — 2026-12-13

- Photos shared to BioDex now open in Google Lens by default. Copy a species name and press Back to check it in BioDex. Turn off **Automatically open Google Lens** in Settings to identify shared photos manually. Both + buttons work as before (D127).

## v28.34 — 2026-12-13

- The Dex fits each photo or saved frame above the name and rating. Tall photographs keep their lower edge in view.

## v28.33 — 2026-12-13

- Tap **Shiny** on any sighting to mark a memorable encounter. A gold sparkle identifies it in history and the Dex. Filter by Shiny or see species and sighting totals in Stats.
- Excellent photos can earn a three-star suggestion more easily. Saved ratings stay the same.

## v28.32 — 2026-12-12

- Open Stats from the bar chart beside +. Removed the bottom tabs from both screens. Back returns to the same grid and filters.

## v28.31 — 2026-12-12

- Matched the + and settings icons to the filter and sort controls. Both have larger tap targets and screen reader labels.

## v28.30 — 2026-12-12

- Moved Filters and Sort beside search. Only active filters appear below it. Kingdom counts stay in Stats.
- Replaced rating filters with **Sort by → Rating**. Species with the highest-rated photos come first and unrated species come last.

## v28.29 — 2026-12-12

- Moved missing sketches from the Dex filter row to the bottom of Stats. Tap the count to see the species names and IDs.

## v28.28 — 2026-12-12

- Choose a sketch, the highest-rated photo or a specific sighting from **⋯** on the cover. Existing favorites carry over as cover selections. The photo viewer no longer has a favorite button.

## v28.27 — 2026-12-12

- Dark mode dims sketches and their paper backgrounds while keeping photos and controls at full brightness.

## v28.26 — 2026-12-12

- Tap **⋯** to choose **Sketch** or **Favorite sighting** directly. A check marks the current cover. Missing options are grayed out. Tap the image to enlarge it.

## v28.25 — 2026-12-12

- Removed the species footer notices. Photo credits appear in the on-demand reference viewer. Tap the translucent ⋯ control on a cover to change it.

## v28.24 — 2026-12-12

- Tap **+** beside **Sightings** to add the first or next photo. Removed the pinned Capture! button.

## v28.23 — 2026-12-12

- Species detail now has one sighting list with thumbnails, ratings and places. The date tag shows the first sighting. Tap the large cover to switch between your photo and the sketch.
- Reference links share a row. Range and habitat start collapsed for caught species. Capture stays visible while scrolling.

## v28.22 — 2026-12-12

- New species use your photo until artwork is available. **Missing sketches** lets you copy the list for a future illustration batch.
- The rating box suggests a frame. Adjust it at capture or later with **Adjust framing**. **View original** shows the full picture. Backups keep the framing and original files.

## v28.21 — 2026-12-12

- Added 639 offline illustrations across Pacific USA and Argentina, with shared species stored once. Uncaught sketches gain color at first capture (D117).
- Choose **Sketch** or **My photo** on a species page to set the grid and detail cover. This leaves the favorite photo intact. For species added in the app, **Photo sketch** applies a local ink wash to the selected photo.
- Open **Reference photo** for identification. Existing reference downloads can be cleared in Settings without removing sketches.

## v28.20 — 2026-12-11

- Photo suggestions discount noise and busy borders. Each star level has a description. Personalization learns from confirmed ratings locally and can be reset or disabled in Settings (D112, D116).
- A new best photo earns a note. Personal thumbnails follow the best rating unless a favorite is pinned. Existing favorites stay pinned (D115).
- Filter caught species by best rating. Photography in Stats shows the regional distribution, three-star species and improved species (D115).

## v28.19 — 2026-12-11

- Saving a sighting reveals and highlights its tile, clearing filters that hide it. Search and filter changes start at the first match. Clear filters restores the grid from empty results (D77, D91).
- Delete and Unlink return to the species with five seconds to undo while browsing (D114).
- Edit saved stars without selecting the subject again (D112).

## v28.18 — 2026-12-11

- Photo processing runs off the UI thread. Browsing shares collection queries across neighboring pages.
- Unlinked photos keep their sighting ratings and leave the best-photo calculation (D112).
- Backup restoration checks sex and stage tags against the destination species, just like a new sighting.

## v28.17 — 2026-12-11

- Species pages follow your finger and preload both neighbors in grid order (D109).
- Settings → Usage exports local counts and timings. Turning collection off clears the report (D113).
- Saving a sighting triggers confirmation haptics. Delete and Unlink offer five seconds to undo (D114).

## v28.16 — 2026-12-11

- **Added** — box the subject and rate each new photo sighting from ½ to 3 stars. Tap either half of a star to adjust the suggestion. Rate or edit existing sightings in the photo viewer. Species cards show the best rating, and sighting history shows individual ratings. (D112)

## v28.15 — 2026-12-10

- **Added** — record **Larva** and **Adult** stages for insect sightings. Both choices are optional and editable in the photo viewer. The grid uses caterpillar and butterfly outlines to track the two stages. (D111)

## v28.14 — 2026-12-09

- **Changed** — Back controls share a compact chevron. Species detail drops the Dex label, and Settings centers its title. (D110)
- **Removed** — the duplicate Sort control from Settings. The grid's Sort dropdown still saves your order. (D47, D110)

## v28.13 — 2026-12-07

- **Added** — open a species from the grid and swipe left or right to browse the next or previous species in the current grid order. (M48, D109)

## v28.12 — 2026-11-30

- **Added** — selected animals show muted ♂ and ♀ marks that brighten as you record each sex. Choose a sex when adding a sighting or edit it later. Species pages show both statuses and a field mark to help tell them apart. (M47, D108)

## v28.11 — 2026-11-27

- **Added** — sort the grid by **First sighting** to see the newest first sightings at the top, followed by uncaught species. The grid and Settings share the saved choice. (`M01`, `D107`)

## v28.10 — 2026-11-09

- **Changed** — the catch-status button always reads **uncaught**. Inactive letters are dim and struck through; active letters are green. (`D105`)
- **Fixed** — main-page search now requires the typed text in a common or scientific name. Searching **heron** no longer includes near spelling matches such as Northern Flicker or Panther Cap. (`M14`, `D106`)

## v28.9 — 2026-11-09

- **Changed** — the grid keeps search on its own line, with a single row below: one button cycles **All → Caught → Uncaught → All**, followed by Class and Sort. Ecosystem and Uses filters are removed. (`M14`, `M23`, `D105`)

## v28.8 — 2026-10-30

- **Changed** — a species with no Wikipedia page now links to **Google ↗**, a search on its common and scientific names. (`D104`)
- **Removed** — setting your own link for a species, added in v28.7. (`D104`, `D103` struck)

## v28.7 — 2026-10-30

- **Added** — set a species' link to any web page: tap the pencil beside the link on its page (or **Add link** where there is none) and paste an iNaturalist page, a field guide, anything. The link is named by its site and survives catalogue updates and backups; clear the field to go back to Wikipedia. (`D103`)
- **Changed** — the Google Lens button on Identify carries the box-and-arrow link mark in place of 🔍. (`D102`)

## v28.6 — 2026-10-30

- **Changed** — on Identify, the name field holds its own controls: a 🔬 microscope in place of the **Search online** button, and an **x** that clears the name in one tap. (`D101`, `D90` revised)

## v28.5 — 2026-10-29

- **Changed** — a new launcher icon: a scissor-tailed flycatcher seen from below, half in colour and half in silhouette, on a cream face with a walnut rim. It replaces the carved medallion, which was too detailed to read on a phone screen, and themed (one-colour) icons now work. (`D100`)

## v28.4 — 2026-10-27

- **Changed** — a species' page links out with **Wikipedia ↗** beside the caught chip, in place of the 🔍 beside Capture!. The two lines of fine print under Capture! are gone, and Sightings starts folded — tap its header to open it. (`D99`)

## v28.3 — 2026-10-26

- **Removed** — wild or captive. The "Seen in the wild" checkbox is gone from Identify and the photo viewer, and the Wild chip is gone from the grid's filters. Your sightings are unchanged. (`D98`)

## v28.2 — 2026-10-26

- **Changed** — on Identify, a species you have caught already says so: each matching row reads ✓ caught or uncaught even once picked, and the outline alone marks the one picked. The button reads **Add Sighting — X** for a caught species, and **Register — X** in rainbow for one it would unlock. (`D97`)

## v28.1 — 2026-10-14

- **Fixed** — the Chilean Flamingo and the Hairy Curtain Crust, which you had added yourself in the Pacific dex, appeared twice in All regions beside Argentina's catalogue entries for them. Each is now merged into the catalogue entry, sighting and all, and stays in your Pacific dex as before. (`D96`)
- **Changed** — two fungi that shared a name with a different species in the other dex are renamed: the Pacific's Black Morel (*Morchella importuna*) is the Landscape Morel, and Argentina's Oyster Mushroom (*Pleurotus ostreatus*) is the Pearl Oyster Mushroom. (`D96`)
- **Fixed** — the first build of this version crashed on start while updating the catalogue, because a renamed species could not take its old number. No data was changed; the database rule behind it is relaxed. (`D96`)
- **Changed** — the rebuild refreshed 54 Pacific range maps and picked up new lead photos for four species from Wikipedia.

## v28 — 2026-10-14

- **Changed** — a species is one species wherever you find it. The 29 species both dexes list, such as the Great Egret, the Barn Swallow and the Orca, are now one entry, so catching one in either region marks it caught in both. A shared species keeps the Pacific's name, so Argentina's Puma reads as the Mountain Lion. (`D95`)
- **Added** — **All regions** in the region menu lists every species in both dexes, numbered once: the Pacific's species first, then those only Argentina lists. Its meters and Stats count every species once. (`D95`)
- **Changed** — a species you add is numbered across both dexes, so no two share a `U` number. One added while All regions is on screen joins neither regional dex and shows in All regions only. (`D95`)

## v27 — 2026-10-13

- **Added** — a second dex, the **Argentina BioDex**: 303 species common around Buenos Aires, Puerto Madryn, Bariloche, El Calafate, El Chaltén, Mendoza, Salta and Iguazú — 273 animals (168 birds, 39 mammals, 11 reptiles, 7 amphibians, 17 fish, 19 insects, 12 other invertebrates) and 30 fungi, over nine ecosystems. Twenty-seven of the animals carry the Food source tag; five fungi carry a one-line caution. Tap the region pill beside "BioDex" to switch dexes. The app remembers your choice, and Stats, Identify and adding a species follow it. (`C03`, `D94`)
- **Changed** — a species you add goes into the dex on screen. A species found in both regions, such as the House Sparrow, is a separate entry in each. (`D94`)
- **Changed** — "Where was this?" now suggests places in Argentina too, and a backup covers both dexes. (`D68`, `D94`)
- **Fixed** — about one tile in seven fetched its picture at 3840px, because Wikipedia served it from a second image host the grid did not shrink, so those tiles loaded slowly. Every tile now fetches the small 960px version.

## v26.3 — 2026-10-10

- **Fixed** — a species in your dex no longer takes over a longer name that ends with it. Searching "zebra jumping spider" while you hold a "Jumping Spider" now offers to add the zebra jumping spider, on the grid and on Identify, instead of registering the photo to the Jumping Spider. Extra words *after* a held name ("mallard duck") still find it. (`M14`, `D88` revised, `D93`)

## v26.2 — 2026-10-05

- **Added** — when a photo carries its location, Identify's 🔍 Google Lens button copies "What species and subspecies is this? Photographed near …" with the place's name. Paste it into Lens's Ask box to help Lens narrow the species. The question is never mistaken for a name on the way back. (`D85` revised, `D92`)

## v26.1 — 2026-10-01

- **Changed** — the Identify screen no longer searches online every time you stop typing. Press **Search online** beside the name, or the keyboard's search key. A name copied in Lens is still looked up as soon as you come back. (`D88` revised, `D90`)
- **Changed** — after you register a photo, the grid comes back with its search cleared, so the species you just caught is in view. (`D77` revised, `D91`)

## v26 — 2026-09-30

- **Changed** — the Identify screen looks the name up online as soon as you stop typing, and says what it found under the name, with its picture, or that nothing goes by that name. Fix the name and it looks again. "Where was this?" still comes only when you press Register, so the name is settled first. If the lookup's scientific name is a species in your dex, Register captures that species; otherwise the add card opens on the lookup already done. (`M08` revised, `D88`)
- **Fixed** — "cross orb weaver spider" did not find the Cross Orbweaver. A dex name said in full inside a longer search is found now, so "mallard duck" finds the Mallard too. (`M14` revised, `D88`)
- **Fixed** — a loose name that GBIF could not place, like "cross orb weaver spider", now finds its species through Wikipedia's search, marked "found by searching Wikipedia — check this". Mushrooms can be added by their common name too. (`M18` revised, `D88`)
- **Added** — 111 more species: 84 animals (#225–#308: 17 birds, 10 mammals, 3 reptiles, 4 fish, 32 insects, 18 other invertebrates) and 27 fungi (F031–F057). The dex now holds 308 animals and 57 fungi. Fourteen of the new animals carry the Food source tag; three of the new fungi carry a one-line caution. Catalogue version 9.
- **Fixed** — 13 of the new species were ones you had already added yourself, so each showed twice. A species you added now merges into the catalogue species with the same scientific name: your sightings and photos move to it, and your copy goes. Catalogue version 10. (`D89`)

## v25.1 — 2026-09-29

- **Fixed** — sharing five photos from Google Photos left five copies of BioDex running. Every share now opens in the one BioDex that is already running. (`D83` revised, `D84`)
- **Removed** — the **Captive** filter. Use **Wild** to leave zoo animals out. (`M14`, `D80` revised, `D86`)
- **Removed** — the tree button on the grid, which opened Nearest on your latest catch. Open **Nearest species** from a species' entry instead. (`M43` revised, `D87`)

## v25 — 2026-09-27

- **Added** — every sighting is marked wild or captive. The Identify screen has a "Seen in the wild" checkbox, ticked by default; untick it for a zoo or aquarium. The photo viewer can change it later. Earlier sightings are all wild. (`D80`)
- **Added** — **Wild** and **Captive** filters beside Caught and Uncaught: Wild shows species you've seen in the wild, Captive the ones you've only seen in captivity. (`M14` revised, `D80`)
- **Changed** — the Identify screen shows the photo across most of the screen with the name field under it, and the Lens button on the photo. One **Register** button captures the species you pick, or the one whose name you typed in full, or adds the name when the dex doesn't hold it. The separate "Not in your dex" link is gone. (`D81`)
- **Changed** — "Add “X” to your dex" on the grid is now a **＋ Add to Dex** button, and it shows even when the search also lists near-misses. (`M08` revised, `D81`)
- **Fixed** — searching "orca" showed the American beaver (its scientific name, *Castor canadensis*, contains "orca" across the space) and offered no way to add the orca. (`M14` revised, `D82`)
- **Added** — BioDex is in the share sheet as "Register in BioDex". Share a photo from Google Photos, and it opens on the Identify screen, with the name you copied in Lens already filled in. The capture links the photo in your gallery, like any other — nothing is copied. (`D83`)

## v24 — 2026-09-24

- **Changed** — the name you copy in Google Lens fills in the "What is it?" search when you come back; there is no "Use “X”" chip to tap. (`S06` revised, `D79`)
- **Changed** — the grid's ＋ starts from a photo. Pick one, and a new **Identify** screen shows it with "🔍 Identify with Google Lens" and a "What is it?" search. Copy the name in Lens and come back: the app offers it as "Use “X”". Pick the species and tap Capture — the "Where was this?" prompt appears only when the photo has no location — and you land back on the dex at that species. (`M07`, `S06` revised, `D78`)
- **Added** — a name the dex doesn't hold on the Identify screen offers "Add “X” and capture it": once the lookup finds the species, it is added and the photo captured in one step. (`M08` revised, `D78`)
- **Changed** — to add a species by name without a photo, search for it on the grid and tap "Add “X” to your dex". (`M08` revised, `D78`)
- **Removed** — the Register screen, and with it the 📁 Files button. Capturing starts from ＋ or from an entry's Capture!. (`M28` struck, `D58` superseded, `D78`)
- **Added** — adding a species is its own action. Type a name the dex doesn't hold in the grid's search and tap ＋: the lookup runs straight away with that name, the card adds the species to the dex *uncaught*, and then asks "Have you caught it?" — *Not yet* goes home, *Yes* opens its entry to register a photo. Useful for adding what you expect to see before a trip. If the lookup lands on a species already in the dex (a typo, say), the card offers to open it instead of adding a copy, and a near-miss name gets a "Did you mean…?" link. (`M08`, `M20` revised, `D69`)
- **Changed** — tapping ＋ with a search typed opens Register with that search already filled in, and Register's "nothing found" line offers to add the name. (`D69`)
- **Removed** — the Register screen's "Not in the list? Type a name…" button, which the new ＋ replaces. (`D55` superseded, `D69`)
- **Changed** — the Register screen's photo row ends in 📁 and 🔍; the 🔍 opens the attached photo straight in Google Lens and replaces the "Not sure what it is?" banner. The "📍 Place read from the photo" line is gone — the place is still read, just not announced. (`S06`, `D64` revised, `D72`)
- **Changed** — a species can be added only once the lookup finds it. Offline, or when nothing online matches the name (usually a typo), the card says so and adds nothing. (`M20` revised, `D73`)
- **Changed** — the Register screen lists the best match first: the name typed in full, then names that start with it, and so on. (`M14` revised, `D74`)
- **Changed** — a species is dated "Caught" on the day its earliest photo was taken, not the day you registered it. Existing entries are corrected on upgrade. (`M09` revised, `D75`)
- **Changed** — every entry has a **Capture!** button: tap it, pick the photo, and the sighting is recorded right there — the "Where was this?" prompt appears only when the photo has no location. The photo strip's ＋ does the same, and "Yes — register my photo" after adding a species opens the picker straight away. A 🔍 beside Capture! replaces the "Learn more" row. (`M04` revised, `D76`)
- **Changed** — after a capture the app returns to the dex, scrolled so the species you just caught is at the top, with your search as you left it. A first catch plays the reveal before it goes. (`D77`)
- **Removed** — the in-app camera. Take the photo with your phone's camera and attach it from the gallery. (`M40` struck, `D26` superseded, `D71`)
- **Changed** — a species you add to the dex counts toward the meters straight away, in the total, and in the caught count once you catch it. (`M15`, `D29` revised, `D70`)

## v23.1 — 2026-09-24

- **Fixed** — typing in the "Where was this?" prompt did nothing: every keystroke was thrown away before it reached the field. Found on the phone; the field now keeps its own text.
- **Fixed** — a one-letter search in the prompt took about 400 ms; it is now fast enough to keep up with typing.
- **Changed** — a place written "Town, CA" (as most older sightings are) now matches the list's "Town, California", so picking it stores the place's coordinates too. (`D68`)

## v23 — 2026-09-24

- **Added** — the "Where was this?" prompt autocompletes. It opens on the places your collection already uses, and as you type it searches a bundled list of 44,620 towns, parks, trails, beaches and landmarks across California, Oregon and Washington. Everything is on the phone, so it works with no signal. Tap a suggestion to fill the field. The field is still free text, so somewhere with no name on any list is still a place — but a name the list *does* hold is stored the list's way, so "bear valley,  california" lands as "Bear Valley, California" and two catches there read as one place. A place off the list also brings its coordinates, which fill in the sighting's location when the photo had none — so sightings stay mappable. Coordinates from a photo's GPS are kept exactly as before and always win. (`M13` revised, `D68`)
- **Added** — `make places` rebuilds the place list from the GeoNames dump, and `make check` now runs its tests too.

## v22.6 — 2026-09-20

- **Removed** — the one-time place backfill, now that it has run. Re-linking a photo still fills that sighting's place. (`D67` revised)

## v22.5 — 2026-09-20

- **Added** — sightings registered before the app could read a photo's location get it filled in once: on the first start with photo access, the app re-reads every placeless sighting whose photo is still linked and writes the coordinates and a place name (a place you typed is kept). Re-linking a photo does the same for that sighting. Photos that were deleted from the phone after registering cannot be read and stay as they are. (`D67`)

## v22.4 — 2026-09-20

- **Changed** — the ball on the unlock reveal wears a rainbow over its upper half instead of red, in the same colours as the ring and the confetti. (`D62` revised, `D66`)

## v22.3 — 2026-09-20

- **Fixed** — the unlock reveal now plays on a phone whose developer setting "Animator duration scale" is off. That setting made every step of the reveal finish instantly, so it had shown its last frame only — the photo and the rainbow ring — since it was first built. The reveal runs on its own clock now; the rest of the app still follows the setting. (`D65`)

## v22.2 — 2026-09-20

- **Changed** — the "Where was this?" line is gone from the Register screen. When the photo carries its location the screen says so in one small line; when it does not, tapping Register asks for the place in a small prompt — type it to continue, or Cancel to go back. Add-your-own works the same way. (`M13`, `D60` revised, `D64`)

## v22.1 — 2026-09-20

- **Changed** — a photo picked from the gallery now fills in its own place. The first time you tap the gallery row the app asks for photo access (choose **Allow all**); from then on the place is read from the photo's original and the "Where was this?" line is optional again. If you said no, a line under the field offers to ask again. Locations that Google Photos only *estimated* are not in the file and still need typing. (`M13` revised, `D57` superseded for local photos, `D63`)

## v22 — 2026-09-20

- **Changed** — a capture needs a place. If the photo carries no GPS (the gallery picker strips it), the "Where was this?" line is required and the Register button waits for it; a photo from the Files picker or the camera that does carry GPS fills it in and the field says "Place read from the photo ✓". Nothing is written without one or the other. (`M13` revised, `D60`)
- **Added** — "Unlink photo, keep the sighting" in the photo viewer. The app's link and thumbnail go, the photo stays in your gallery, and the sighting keeps its date, place and note — the species stays caught. A sighting without a photo shows a 📍 and can still be opened and deleted. (`M07`, `M12`, `S07` revised, `D61`)
- **Changed** — the unlock reveal opens with a catch: a ball closes around the silhouette, clicks, rocks itself still, and opens on your photo. About four seconds, still skippable with a tap. (`M09` revised, `D62`)

## v21 — 2026-09-13

- **Removed** — plants. The 80 curated plants, every plant you added yourself, their uses and Duke's data, and the Pl@ntNet identification button and API key are gone; the app is an animal-and-fungus dex. **Upgrading deletes every plant entry and capture on the phone** — that was the request. The Food source filter stays for the animals that carry it, fungal cautions stay, and a backup from before v21 restores everything except its plants (the import says how many it skipped). Every kingdom keeps its own photograph again. (`D59`; M22–M27, M30, M35, M42, S10, S15 revised; M31–M34, M36–M39, M41, S13, C09, C10, C12 struck)

## v20.2 — 2026-09-13

- **Added** — a 📁 button beside the camera on the Register screen opens the phone's Files picker. A photo chosen that way arrives with its GPS intact, so the sighting's place is filled in and named ("San Diego, California") with nothing typed. The first tap asks for the media-location permission (Android words it as access to photos and videos); saying no still opens the picker, just without the place. The gallery picker stays the default and never asks. (`M13` revised, `D57` revised, `D58`, `R3`)

## v20.1 — 2026-09-13

- **Removed** — the media-location permission added in v20. On the phone it raised the full "access photos and videos" prompt, and the photo picker refused to hand over the unredacted file anyway, so the app is back to asking for nothing. Typing the place still works; a photo's GPS will arrive only once the picker's own location switch rolls out. (`D56` revised, `D57`, `R3`)

## v20 — 2026-09-12

- **Changed** — search forgives a typo. Case, accents, hyphens and spaces no longer matter, and a query of five or more characters may be a letter or two off ("westrn", "screechowl", "kenicottii" all find the Western Screech-Owl). Short queries stay exact. (`M14` revised, `D54`)
- **Fixed** — the "Add … as your own species" button no longer looks disabled when it is not: it is drawn in accent once it has a name and a photo, and stays faint only while it is waiting for one of them. (`M08` revised, `D55`)
- **Added** — every entry lists its sightings under the photo strip, newest first: the date, the time of day and the place. The Register screen gains an optional "Where was this?" line, carried into the add-your-own flow too; a photo that still carries GPS is used, with the place named through the phone's geocoder when nothing was typed and shown as coordinates when that fails. The app asks for the media-location permission the first time the picker opens. All of it lives on the capture row, so deleting the photograph from the gallery afterwards changes nothing. (`M13` revised, `D56`, `R3` mitigated)

## v19.2 — 2026-09-11

- **Fixed** — an uncaught species' page no longer glitches as it loads. It used to open as a hard dark silhouette captioned *Loading reference photo…*, then swap to the pale dimmed photo while the caption vanished and pulled the whole page up a line. The placeholder is now drawn at the weight the picture arrives at, and an uncaught hero stays silent while it loads. A caught entry still says it is loading. (`D52` revised, `D53`)

## v19.1 — 2026-09-11

- **Fixed** — opening an uncaught species no longer replaces its picture with a silhouette. The entry's hero now draws the same greyed, faded reference picture the grid tile has drawn since v15, from the same two constants, so the unlock reads as one picture gaining colour on both screens. The silhouette stays as the fallback where there is no picture to draw. (`M05` and `D41` revised, `D52`)

## v19 — 2026-09-11

**The animal list nearly doubles: 120 species to 224.**

- **Added** — 104 more common Pacific animals, `#121`–`#224`. They are picked by how often you actually meet them rather than by charisma: 32 birds (dabbling ducks, grebes, egrets, gulls, the small woodpeckers, the everyday sparrows and finches), 14 mammals, 14 fish, 6 reptiles, 5 amphibians, 18 insects and 15 other invertebrates — the mussel, the barnacle, the sea star, the pill bug. The catalogue is now 334 species: 224 animals, 80 plants, 30 fungi. (`D1` revised, `D50`)
- **Added** — 26 of the new animals carry the *Food source* tag under the same rule, taking the tagged set from 23 to 49; most of the growth is fish and shellfish. (`D48` revised)
- **Changed** — the catalogue build's size checks now come from the curated input files instead of hardcoded totals, so an expansion no longer fails the build on its own success. The two tests that pinned 230 species and 120 animals were changed the same way. (`D51`)

## v18 — 2026-09-11

**Game is a food source, and the caches ask before they go.**

- **Added** — 23 animals now carry the *Food source* tag, so the Uses filter finds them: game birds and mammals, the salmon and trout, Dungeness crab and purple sea urchin, and the three insects eaten as brood or grubs. The rule is a licensed season in CA/OR/WA plus commonly eaten. Medicinal stays plant-only. It is a tag, not advice — the entry carries the same disclaimer the plants do. (`M24` and `D14` revised, `D48`)
- **Added** — *Clear reference caches* now asks for confirmation, naming how much it would throw away and what it would not touch. (`D49`)
- **Fixed** — the catalogue build now refuses to write an asset whose content changed under an unchanged `catalogueVersion`. A phone that had already imported that version ignored the new asset, which is how the food-source tags shipped without appearing.

## v17.1 — 2026-09-11

- **Added** — Settings → Grid → *Sort the dex by*, Name (A–Z) or Dex number. The grid's own Sort control writes the same preference, so the order you pick is the order the dex opens in next time. (`M01` revised, `D47`)

## v17 — 2026-09-11

**The grid cell is the photograph.**

- **Changed** — a grid cell is now one picture filling the whole tile with the species' name written across the foot of it, over a soft gradient. The caption band is gone, so the photograph gets the 30dp it was using — about 40% more picture. (`M01` revised, `D46`)
- **Fixed** — a tile crops from the top of the photograph instead of the middle, which was cutting the heads off birds. (`D46`)
- **Removed** — the dex number on a grid cell. It is still on the entry screen, on the unlock reveal and in search results. (`M26` revised, `D46`)

## v16.1 — 2026-09-11

- **Changed** — species you added before v16 are respelled the same way the next time the app starts ("brown pelican" becomes "Brown Pelican"). Only the names change; a name you hand-edited stays locked. (`D45`)

## v16 — 2026-09-11

**Name order, tidy names, and your own photo where you want it.**

- **Changed** — the grid opens in name order. Dex number is still in the Sort dropdown. (`M01`, `D32` revised, `D42`)
- **Added** — a species you add has its names spelled the catalogue's way before they are shown or saved: "brown pelican" becomes "Brown Pelican", "red-tailed hawk" becomes "Red-tailed Hawk", "pelecanus OCCIDENTALIS" becomes "Pelecanus occidentalis". The confirm card previews the result; a field you are typing in shows what you type. Species already in your dex keep their names until you next accept a details card for them *(v16.1 respells them on start)*. (`M19` revised, `M45`, `D43`)
- **Added** — a *Show: Stock photo / My photo* toggle under the picture on a caught species' entry. Choosing your photo puts it on the grid tile and in the entry's picture frame, with the stock picture as the fallback; the stock picture stays the default. The choice is saved per species and included in a backup. Database schema 5. (`M01` revised, `M46`, `D44`)

## v15 — 2026-09-11

**Uncaught species show their picture too, dimmed.**

- **Changed** — an uncaught grid cell now draws the species' reference picture drained to grey and faded, where a caught one draws it in full colour with the tick. The unlock becomes a grey picture turning to colour. The silhouette remains the fallback for either when no picture is available; the entry screen still withholds an uncaught species' full-size picture. (`M01`, `D39` revised, `D41`)
- **Fixed** — the grid fetches a 960px rendition of each reference picture instead of the catalogue's original (up to 9 MB) or 3840px thumbnail, and a cell whose picture failed to load retries once. On the first launch after the change above, most of the grid sat on silhouettes because the phone was queuing 230 full-size downloads. (`D39`)

## v14 — 2026-09-11

**The stock picture on the grid, and a party when you catch one.**

- **Changed** — a caught grid cell now draws the species' reference picture from the catalogue instead of the user's own photograph, which keeps the entry screen, the photo viewer and the reveal. The user's thumbnail becomes the fallback for when the picture has not cached, so an offline grid still shows a picture where it can; the silhouette and the filled tick remain the last resort. Uncaught cells are unchanged — they never draw a picture. (`M01`, `M11` revised, `D39`)
- **Changed** — the unlock reveal gains confetti thrown up from the halo as the photograph lands, a warm wash behind it, a rainbow ring turning around the picture, and an amber "NEW SPECIES" label. The sequence, the counter tick and the fixed scatter are as before; it runs two hundred milliseconds longer so the confetti can fall. This overrules the no-fanfare rule the reveal was built under. (`D8`, `D33` revised, `D40`)

## v13 — 2026-09-06

**A caught species with no picture now says so.**

- **Added** — the tick on a grid cell goes filled and green when the cell is drawing a silhouette rather than a photograph, and stays a quiet outline when it draws a picture. One mark covers all three causes: a plant that keeps no photograph of its own, a gallery photo deleted or with its permission withdrawn, and a reference image not yet cached. (`M44`, `D38`)
- **Fixed** — a caught species whose thumbnail file was missing rendered its silhouette stretched to fill the tile, because the fallback went through the image loader's error slot and inherited the photo's crop scaling. It read as an enlarged uncaught card. The cell now draws the fallback the same way the no-photo case does, sized and centred.
- **Repo** — `make test-device` refuses to run while the phone holds registered photos. It uninstalls the app when it finishes, which costs the thumbnails the grid draws *and* the gallery permissions Android holds per installed package; no backup restores the latter, so every photo has to be re-linked by hand. `make test-device CONFIRM=uninstall` proceeds.

## v12 — 2026-09-06

**The launcher icon carries a real edge.**

- **Fixed** — the white rim added in v10 rendered as a square photograph on a white tile, with wedges at the corners and a hairline along the sides. Two errors: a square inside a rounded mask cannot have an even border, and `inset` resolved its 21dp against the layer bounds the launcher supplies rather than the canvas. The art now keeps its authored scale with white painted outside a superellipse fitted to the mask, sized against the 72dp the mask keeps. (`D35` revised, `D37`)
- **Added** — `tools/icon/build_icon.py` generates all five densities from one source image and records how the mask was measured.

## v11 — 2026-09-06

**Nearest: how close is this to everything else I have?**

- **Added** — every species carries its GBIF classification (kingdom, phylum, class, order, family), taken from the match the catalogue pipeline already made, so it cost no new network requests. A screen reachable from the grid's top bar and from any entry names the three species in the catalogue closest to it and the hops between them: 2 the same family, 4 the same order, 6 the same class, 8 the same phylum, 10 the same kingdom, 12 nothing but life. Douglas Squirrel to Black-tailed Jackrabbit is 6. (`M43`, `D36`)
- **Added** — schema v4 and catalogue asset v5. All 230 catalogue species classified, with 17 gaps GBIF itself leaves: nine reptiles with no order, eight ray-finned fish with no class.
- **Fixed** — a species added by its common name never received a classification, because that path goes through GBIF's vernacular search rather than the match endpoint.
- **Fixed** — a species added before this version could never acquire a classification: the backfill only ran while an entry was still missing its details, and one that already had its picture and habitat was not eligible. It now re-runs when the classification is missing.
- **Fixed** — the backup archive did not carry the classification, which matters most there: for a species you added yourself the archive is the only record of it.
- **Fixed** — an uncaught neighbour was listed as `? ? ?` while its scientific name was printed directly underneath. The grid names every silhouette; what an uncaught species withholds is the picture, not its identity.

## v10 — 2026-09-06

- **Added** — every entry carries a world range map: the cells where GBIF holds records of that species, shaded over one land outline shared by the whole region. The shading is recorded occurrences rather than a field guide's range polygon, and the caption says so. (`M04`/`M05` revised, `D34`)
- **Added** — a white rim on the launcher icon, which was disappearing into a dark home screen. (`D35`; superseded by v12)

## v9 — 2026-09-05

- **Added** — the grid can be ordered by name as well as by dex number. (`M01` revised, `D32`)
- **Fixed** — the unlock reveal had never animated at all, because `animateFloatAsState` starts at its target. It is now a real sequence: the silhouette resolves into the photo, two rings push outward, the naming lines rise in one at a time, and the kingdom counter ticks. (`D8` revised, `D33`)

## v8 — 2026-09-05

Three things the owner asked for from the phone.

- **Changed** — a species you added yourself counts in the meters, on both sides of the fraction: `2/122`, not `0/120` with two extras. (`M02` revised, `D29`)
- **Changed** — reference photographs are fitted into their frame instead of cropped to fill it. (`D30`)
- **Changed** — the grid's Register button moved from a floating action button into the top bar. (`M15` revised, `D31`)

## v7 — 2026-09-03

- **Changed** — the grid's single scrolling chip row became the caught chips over three dropdowns: Class, Ecosystem and Uses. The kingdom filter went entirely, since a class already names its kingdom. (`M23` revised, `D28`)

## v6 — 2026-09-02

- **Added** — fungi as a third kingdom, with its own meter and silhouettes.
- **Added** — an in-app camera, so a catch can be registered without going through the gallery first.
- **Added** — plant identification through Pl@ntNet: opt-in, per photo, plants only. One reduced and re-encoded copy of that one photo leaves the phone, and the app never claims the thing in your photo *is* a species.
- **Changed** — a plant keeps no photograph of its own; its tile shows the species' reference picture. (`M41`)
- **Changed** — safety text cut back to one short sentence per genuinely dangerous species. (`D14`)

## v5 — 2026-09-02

- **Removed** — bird-call playback. It was designed when the app was an animal dex, a call is meaningless for a plant, a slug or a fish, and it never once worked for want of an API key. `M06` and `D4` are struck out in place; the numbering keeps its holes, because surviving requirements are cited by number from the code.

## v4 — 2026-09-02

- **Changed** — the product became **BioDex** and the shipped catalogue the Pacific USA BioDex.
- **Added** — plants as a second kingdom counted beside the animals: trees, fruit-bearing and edible plants, and medicinal and herbal plants, with plant uses as a headline filter.
- **Fixed** — the Register screen's scroll layout.

## v1–v3 — 2026-09-01

The first working dex.

- 120 curated Pacific USA animals as a grid of silhouettes that unlock when you register a photo, with per-kingdom and per-ecosystem meters.
- Photos referenced from the gallery by URI and never copied out of it; the app keeps a small thumbnail of its own.
- Anything you photograph that the catalogue lacks becomes your own entry, filled in from GBIF and Wikipedia behind a single confirmation step.
- Export and import of the whole collection as one ZIP.
