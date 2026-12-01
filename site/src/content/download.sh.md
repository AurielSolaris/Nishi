# Get Nishi

## Binary downloads coming soon

Downloadable binaries are planned for **Q2 2027**. Check [GitHub Releases](https://github.com/AurielSolaris/Nishi/releases) for official packages when they become available.

## Build from source today

If you want to try the current Kotlin editor, use the source checkout and Gradle wrapper. The first build may download Gradle and its dependencies. Subsequent launches can use the local cache.

### Requirements

- Git and a JDK. The build targets Java 17. The project README records a verification run with JDK 25.
- The Kotlin editor can be built from source on Windows, macOS, and Linux. Terminal profiles depend on the shells installed on your machine.

## Run the editor

Clone the [Nishi repository](https://github.com/AurielSolaris/Nishi) and change into the checkout.

```bash
git clone https://github.com/AurielSolaris/Nishi.git
cd Nishi
```

On Windows, from PowerShell:

```powershell
.\gradlew.bat :desktop:run
```

On macOS or Linux:

```bash
./gradlew :desktop:run
```

## Build a local distribution

```powershell
.\gradlew.bat :desktop:installDist
```

Use `./gradlew :desktop:installDist` with the Unix wrapper. The distribution is generated in `desktop/build/install/desktop/`.

[View the GitHub releases page](https://github.com/AurielSolaris/Nishi/releases) · [Read the editor documentation](/docs/)
