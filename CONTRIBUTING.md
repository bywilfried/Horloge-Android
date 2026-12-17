# Contributing to Horloge – Clock for Android

Thank you for helping improve Horloge! This guide applies to the [bywilfried/Horloge-Android](https://github.com/bywilfried/Horloge-Android) fork, including its Spotify integration. Please report issues and submit changes here rather than to the upstream Clock project.

## Reporting issues

- Check existing reports in [this repository's issues](https://github.com/bywilfried/Horloge-Android/issues) when issue reporting is enabled.
- Test the latest available release or DEV build and identify the version or commit you used.
- Keep each report focused on one topic. English or French is welcome.
- Use the relevant issue template and include the steps to reproduce, expected behavior, actual behavior, device and Android version.
- For Spotify-related issues, indicate whether Spotify was selected, whether its connection had been validated, and whether the local fallback played. Never include your Spotify credentials, Client ID or other personal data.
- For common alarm and notification issues, see the [README troubleshooting guide](README.md#autorisations-et-dépannage).

### Sharing logs

1. On a RELEASE build, open **About** and tap the version number five times to enable diagnostics. On a DEV build, the diagnostic icon is already available.
2. Reproduce the problem.
3. Return to **About**, tap the bug icon and save the generated ZIP file.
4. Review the logs and remove any personal information before attaching them to a report.
5. For alarm issues, specify the time of the affected alarm, whether the phone was locked, and the behavior observed.

## Translation

The original translations were inherited from the upstream project. Translation corrections and new text specific to Horloge can be submitted directly to this fork through a pull request. Android string resources are in `app/src/main/res/values*/`.

For new strings, include the default English version and French when possible. Keep placeholders, formatting and resource names intact.

## Code contribution

### Getting started

Install [Android Studio](https://developer.android.com/studio), JDK 17 and Android SDK Platform 36.

```bash
git clone https://github.com/bywilfried/Horloge-Android.git
cd Horloge-Android
bash gradlew :app:assembleDebug
```

Local builds use your own signing configuration. For Spotify tests, follow the [README setup instructions](README.md#spotify-setup) using the package name and SHA-1 fingerprint of your actual build. Never commit signing keys, credentials or personal Spotify Client IDs.

### Guidelines

- Keep changes focused, readable and consistent with the existing architecture.
- Preserve reliability of conventional alarms and the local fallback, especially when working on Spotify playback.
- Consider privacy, accessibility, translations, Android version compatibility and battery restrictions.
- Preserve existing copyright and license notices and document any new third-party dependencies and their terms.
- Explain dependency upgrades and test the behavior affected by your changes.

### Pull requests

1. Fork this repository and create a feature branch.
2. Commit your changes with clear, descriptive messages.
3. Open a pull request against the appropriate branch of this repository. For Spotify-specific development, check the active development branch with the maintainer.
4. Explain the motivation, changes, testing performed and known limitations.

For larger changes, discuss the proposal with the maintainer before starting development.

## License and credits

See [LICENSE](LICENSE), [LICENSE-Apache-2.0](LICENSE-Apache-2.0) and the [README license and credits](README.md#license--licence). The original project and its contributors remain credited.
