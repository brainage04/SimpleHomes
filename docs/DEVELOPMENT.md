# Development

This page covers only what differs from [Building and GameTests](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/GRADLE_RUN_TASKS.md).

Use the BrainageLib revision pinned by `ci_prepare_siblings` in `gradle.properties`. It includes the safer teleports missing from the original 3.3.0 tag and the GameTest fixtures (`brainagelib-gametest`) missing from Maven Central. Build it beside the checkout, as CI does:

```shell
git clone https://github.com/brainage04/BrainageLib.git ../BrainageLib
git -C ../BrainageLib checkout 02e5ac49c0b62ac46486d060e7d513dc1ef36a9c
../BrainageLib/gradlew -p ../BrainageLib publishAllPublicationsToLocalRepository
```

`runAllGameTests` runs the command, persistence, teleport and access-control GameTests on both loaders.
