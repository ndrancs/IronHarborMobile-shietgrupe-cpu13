# Fleet Command V5 launcher (B84 candidate)

The launcher remains native Android. Its home screen uses the approved Fleet Command ship art, a build badge read from the installed package, circular pinned deployment shortcuts, the selected deployment summary, and a floating circular command hub. The hub routes to the existing game, mod, map, music, settings, diagnostics, filesystem, and about screens. Touch gestures and floating HUD controls remain under Settings.

Deployment profiles store their display name, selected data mod, INI root, Ares mode, home pin, and optional custom circular artwork independently. Applying a profile writes through the existing engine configuration path; choosing Red Alert 2 is an INI-root choice within Vanilla YR. Artwork is selected with Android's document picker and decoded to a bounded thumbnail. The five named launcher themes and the reduced-motion and low-power preferences persist on device.

The shell keeps system-bar and cutout insets, uses a bounded content width with scrolling for compact windows, and bounds the profile and command-hub dialogs to the available screen height. Launcher transitions are short and turn off under reduced motion or low-power mode. On compact screens the cinematic banner is sampled to a 720×480 RGB565 bitmap; expanded windows use the source resolution.

The launcher test job exercises profile creation, theme persistence, command-hub navigation, and the existing touch/HUD route. It writes home, profile, settings, diagnostics, and command-hub screenshots to `android/app/build/launcher-screenshots/`, which the Android workflow uploads with its test report.
