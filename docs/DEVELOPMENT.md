# Development

This page covers only what differs from [Building and GameTests](https://github.com/brainage04/MinecraftModConventions/blob/main/docs/GRADLE_RUN_TASKS.md).

The GameTests use BrainageLib's test fixtures (`brainagelib-gametest`), which are not on Maven Central. `ci_prepare_siblings` in `gradle.properties` makes CI clone BrainageLib at commit `fc9f60ad951533d891e455c03b95969c4112105c` beside the checkout, as `../BrainageLib`, and publish it to its local repo. A local build needs the same:

```shell
git clone https://github.com/brainage04/BrainageLib.git ../BrainageLib
git -C ../BrainageLib checkout fc9f60ad951533d891e455c03b95969c4112105c
../BrainageLib/gradlew -p ../BrainageLib publishAllPublicationsToLocalRepository
```

`runAllGameTests` runs the command, persistence, teleport and access-control GameTests on both loaders.
