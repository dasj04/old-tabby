# Contributing

Ideas, bug reports and changes are welcome.

## Report a bug or suggest something

[Open an issue](https://github.com/dasj04/old-tabby/issues/new/choose). For a bug, include the tablet
model, the Android version and what you did just before it happened.

## Make a change

1. Fork the repository, or clone it if you own it.
2. Make a branch: `git switch -c my-change`
3. Edit the code, then build and test:

   ```sh
   bash tools/build.sh
   bash tools/test.sh
   ```

4. Try it on a tablet or an Android 5.0 emulator with a 1024 × 600 screen.
5. Save and upload it:

   ```sh
   git add .
   git commit -m "Say what changed"
   git push -u origin my-change
   ```

6. Open a pull request on GitHub.

GitHub builds and tests every pull request and every push to `main`.

## Guidelines

- **Keep it light.** The target has 1 GB of RAM. Use plain Java, with no libraries.
- **Keep it smooth.** Do not allocate inside `onDraw` unless you have to, and avoid clipping to curves.
- **Keep the look.** Use the shared colours, corner sizes and glass panels in `Ui` and `GlassDrawable`.
- **A new widget** needs a class that extends `WidgetView` and one line in `Kind`.

## Licences matter

- Do not add fonts, icons, sounds, wallpapers or artwork from Apple, Lenovo or any other product.
- Use only material whose licence allows it. List it in [THIRD_PARTY.md](THIRD_PARTY.md) and put the
  licence text in `licenses/`.
- Never commit `keystore/`, passwords or API keys.
- By contributing, you agree that your work is released under the [MIT licence](LICENSE).

## Release a version (maintainer)

1. Raise both numbers in `version.properties` and update [CHANGELOG.md](CHANGELOG.md).
2. Build with the **same** `keystore/` as the last release. With a different key, people cannot update.
3. Create a GitHub release with a tag such as `v1.0.1`, and attach `out/OldTabby.apk` and
   `out/OldTabbyLink.apk`. Keep those file names, because the download links depend on them.
