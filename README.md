# FriendSystem (Velocity + Paper + MongoDB + optional Nexo)

## Nexo / Resourcepack
Install Nexo on **every Paper backend** where FriendBridge is installed, and make sure the same resource pack is available to players. Configure the Nexo item IDs in `plugins/FriendBridge/config.yml` under `gui.*.nexo-id`. Leave an ID empty to use the configured vanilla material fallback. The plugin uses reflective Nexo API lookup to avoid compiling against a specific Nexo version; confirm the `NexoItems.itemFromId(String)` API exists in your installed Nexo version.

All GUI titles, sizes, friend slots, button slots, materials, Nexo IDs, names, lore, filler and detail actions are configurable in the Paper `config.yml`. `%player%` is supported in `gui.detail.title`. The current GUI code uses the configured friend slot list and displays status/server in the player's hover lore.

## Build
Requires Java 21 and Maven 3.9+. From this folder run `mvn clean package`. Copy `velocity/target/velocity-1.0.0.jar` to Velocity's `plugins/` and `paper/target/paper-1.0.0.jar` to each Paper server's `plugins/`.

Configure MongoDB in `velocity/src/main/resources/config.yml` before first launch. The project is a starter implementation and must be built and integration-tested against your exact Velocity, Paper, MongoDB and Nexo versions before production use.
