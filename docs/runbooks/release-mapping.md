# Reading crash reports from a release

Release builds are minified by R8: unused code and resources are removed and names are shortened.
A crash report then shows names like `le.a`. The **mapping file** made by that exact build turns
them back. It can't be made again later with certainty, so keep one for every release.

## When releasing
Straight after each build, before starting another:

```sh
cd tv-app
./gradlew :app:assembleRelease
scripts/keep_mapping.sh app/build/outputs/apk/release/app-release.apk
```
For a Play release:
```sh
./gradlew :app:bundleRelease -Pfreesail.play
scripts/keep_mapping.sh app/build/outputs/bundle/release/app-release.aab
```

- Both builds write their mapping to the same file (`app/build/outputs/mapping/release/mapping.txt`),
  so the second replaces the first. The script refuses a mapping that isn't the file's own.
- It saves to `~/freesail-mappings/<mapping id>-<file>-<hash>/`, outside the repo and readable only by
  you: the compressed mapping, and `info.txt` with the file's SHA-256 and the commit. Set
  `FREESAIL_MAPPINGS` for another folder.
- **Back that folder up** somewhere private, like the signing key. Keep each one as long as anyone may
  still run that version. About 3 MB each.
- Don't attach mapping files to GitHub releases, commit them, or upload them from CI: this repository
  and its CI files are public. The code is open source, so this is tidiness more than secrecy.
- Play gets its copy inside the bundle and shows readable crash reports by itself.

## Reading a crash
1. Find the mapping. A minified line looks like `at le.a(r8-map-id-de7bdef5…:12)`: the folder whose
   name starts with the same characters is the right one.
2. Run `retrace`, from the Android SDK command-line tools:

```sh
gunzip -k ~/freesail-mappings/<folder>/mapping.txt.gz
~/Library/Android/sdk/cmdline-tools/latest/bin/retrace ~/freesail-mappings/<folder>/mapping.txt crash.txt
```

An older `retrace` warns that "Map version '2.2' is unknown". Its result was still right when tried
(December 2026); updating the command-line tools removes the warning.

Version 0.8.4 and older weren't minified (except the Play bundle): their reports are readable as they are.
