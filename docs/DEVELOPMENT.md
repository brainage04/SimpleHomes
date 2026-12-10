# Development

This page covers only what differs from [Building and GameTests](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/GRADLE_RUN_TASKS.md).

The GameTests use BrainageLib's test fixtures (`brainagelib-gametest`), which are not on Maven Central. `ci_prepare_siblings` in `gradle.properties` makes CI clone BrainageLib at commit `d783aa0a761aa6523fbf3ed291d7b5ca288fbffc` (the `v2.0.0` tag) beside the checkout, as `../BrainageLib`, and publish it to its local repo. A local build needs the same:

```shell
git clone --branch v2.0.0 https://github.com/brainage04/BrainageLib.git ../BrainageLib
../BrainageLib/gradlew -p ../BrainageLib publishAllPublicationsToLocalRepository
```

`runAllGameTests` runs the command, persistence, teleport and access-control GameTests on both loaders.
