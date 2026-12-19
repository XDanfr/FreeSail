# 0011 Browse: one screen with category chips, sorting and pages

Date: 2026-12-18. Status: accepted.

Sources: Phase 1 plan §3.11, roadmap 0.10 item 17 ("Browse with category chips (existing mapping) and sort, paged"), and assessment A6 and A7.

## What changed

- Browse and Categories are one screen. The Categories tab, its cards and their texts are gone.
- A row of category chips: All, then the 9 categories.
- A row of sort chips: Popular (the default), New, Recently updated, A–Z.
- The apps load 30 at a time from `search_apps` with an empty query. Browse no longer downloads the whole catalog.
- Category chips on Search open Browse on that category.

## Behaviour

- **Choosing:** OK on a chip chooses it; moving across the chips does not, so passing over them makes no requests.
- **Loading:**
  - A new choice shows the skeleton, never the previous choice's apps.
  - A choice made in the last minute shows at once from the memory cache (decision 0009).
  - Only the latest choice's answer is shown.
- **Back:** as on the other tabs (SPEC §7): to the Browse tab, then Home. The chosen category stays. From an app page it returns to the same app in the same list.
- **Focus:** Down from the top bar lands on the chosen category.
- **Returning after a minute:** the list is fetched again as far as it was loaded, then replaced at once, so the place in it isn't lost.
- **Long languages:** a chip row that doesn't fit scrolls to the focused chip. English, German, French and Portuguese fit without scrolling.
- **Empty categories** keep their chip and show a message. Counting apps per category would need another request.

## Categories

The server alone decides which tags make a category (`search_apps`). The TV's copy of the tag lists is removed, and it only names the category. `CategoriesTest` compares the TV's names with the migration, and `search_test.sql` covers the tag mapping.

The roadmap defers the `categories` table out of Phase 1.

## Still reading the whole catalog

My apps (to match installed packages) and the side panel on Charts still use `allApps()`.

## Release order

The TV needs `search_apps` on the server. Migration 20261217007000 must be applied in production before a TV version with Search and Browse is released; until then both show the offline message.
