# T2 Keyboard

An Android keyboard for the **Unihertz Titan 2**, forked from [Plektra](https://github.com/pkb-rocks/plektra) on 20 December 2026. The first changes simplify setup and settings while keeping Plektra’s input engine.

## Find a setting

- **Physical keys** covers the Titan 2 layout, Alt symbols, modifiers, navigation, app shortcuts and Enter behaviour.
- **Typing** covers capitalisation, spacing, snippets, autocorrect, languages and voice input.
- **Keyboard bar** controls suggestions, buttons, colours and sizing.
- **App and system** includes appearance, accessibility, advanced options and key diagnostics.

Search is available from the home screen. Some detail screens still use Plektra terminology.

## Build and try it

Use JDK 17 and Android SDK 36. Run the following from the project root.

```sh
./gradlew :app:assembleStableNoAccessibilityDebug
```

The debug APK is in `app/build/outputs/apk/stableNoAccessibility/debug/`. This variant omits the Clicks launcher accessibility service. Its application ID is `uk.t2.keyboard`, so it can coexist with Plektra and keeps its own preferences.

Open T2 Keyboard and tap **Enable keyboard**. Enable T2 Keyboard in Android, return to the app and tap **Select keyboard**. Choose T2 Keyboard in the system picker. You can switch back using the same Android keyboard picker.

## Credits and licence

T2 Keyboard is a modified version of Plektra, which grew out of Pastiera by Andrea Palumbo. See the [upstream documentation and acknowledgements](UPSTREAM.md), [GPLv3 licence](LICENSE) and [third-party notices](THIRD_PARTY_NOTICES.md). The downloads linked in the upstream documentation are for Plektra.
