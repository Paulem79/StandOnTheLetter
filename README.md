> If you are a content creator or a player and you want to support my work, consider buying me a [Coffee!](https://ko-fi.com/paulem)

> Reach me for your crazy video concepts, I can make your mod ;) Discord: paulem

# Stand On The Letter
Stand on the blocks starting with the chosen letter!

[![Icon](https://github.com/Paulem79/StandOnTheLetter/blob/main/assets/banner.png?raw=true)](https://modrinth.com/project/sotl)

## Commands

| Command | Description | Paper permission |
|---|---|---|
| `/sotl start [world]` | Runs the game, everywhere or in one world | `sotl.control` |
| `/sotl stop [world]` | Stops the game and restores the round in progress | `sotl.control` |
| `/sotl status [world]` | Tells where the game is running | `sotl.control` |
| `/sotl reload` | Reloads `config.yml` (Paper only) | `sotl.reload` |

Permissions default to operators, and on Fabric and NeoForge the command is for operators. The game runs in every world when the server starts.

## Youtube video by sanefrog
<iframe width="560" height="315" src="https://www.youtube-nocookie.com/embed/LziK7lvLrDI" title="Lanceur de vidéo YouTube" frameborder="0" allow="accelerometer; autoplay; clipboard-write; encrypted-media; gyroscope; picture-in-picture; web-share" allowfullscreen></iframe>

## Developer API

<details>
    <summary>Click to expand</summary>

Since 1.4.0, other mods and plugins can start and stop the game, trigger rounds and follow them, so you can now make minigame servers!! (youhou)

### Dependency

```kotlin
repositories {
    maven("https://maven.paulem.net/releases")
}

dependencies {
    // Paper, Purpur, Folia
    compileOnly("net.paulem.sotl:sotl-paper:1.5.1")
    // Fabric 26.x
    compileOnly("net.paulem.sotl:sotl-fabric:1.5.1")
    // NeoForge 26.x
    compileOnly("net.paulem.sotl:sotl-neoforge:1.5.1")
    // Fabric 1.21.x (with Loom remapping)
    modCompileOnly("net.paulem.sotl:sotl-fabric-mc1.21:1.5.1")
}
```

Keep only the line of your platform. SOTL has to be installed on the server: don't shade it into your jar!!!

### Paper

Declare the dependency in `plugin.yml`:

```yaml
depend: [StandOnTheLetter]
folia-supported: true # only if your plugin supports Folia
```

Example of a minigame where you decide when rounds happen:

```java
SOTLApi<World> sotl = PaperSOTL.getInstance().api();

// No automatic rounds anywhere
sotl.stop();

sotl.addListener(new SOTLListener<>() {
    @Override
    public void onLetterChosen(World world, Round round) {
        getLogger().info("Letters in " + world.getName() + ": " + round.letters());
    }

    @Override
    public void onRoundEnd(World world, Round round, boolean cancelled) {
        if (!cancelled) {
            // Every block is back: reward the survivors, start the next round...
        }
    }
});

// When your arena is ready
sotl.startRound(arenaWorld);
```

Remove your listener in `onDisable()` with `sotl.removeListener(listener)`.

### Fabric

Add `"sotl": ">=1.4.0"` to `depends` in your `fabric.mod.json`.

```java
// In onInitialize(): listeners can be registered at any time, and survive world changes in singleplayer
FabricSOTL.addListener(new SOTLListener<ServerLevel>() {
    @Override
    public void onDestructionStart(ServerLevel world, Round round) {
        // ...
    }
});

// The API itself needs a running server
ServerLifecycleEvents.SERVER_STARTED.register(server -> FabricSOTL.api().stop());
```

### NeoForge

Declare `sotl` as a required dependency in your `neoforge.mods.toml`, then use `NeoForgeSOTL` like `FabricSOTL` above: `NeoForgeSOTL.addListener(...)` at any time, `NeoForgeSOTL.api()` from `ServerStartedEvent` on.

### Reference

`SOTLApi<W>`, where `W` is `World` on Paper and `ServerLevel` on Fabric and NeoForge:

| Method | Description |
|---|---|
| `start()` / `stop()` | Every world, including the ones created later |
| `start(world)` / `stop(world)` | One world |
| `isRunning(world)` | Whether automatic rounds are enabled |
| `startRound(world)` | Starts a round now, even if the world is stopped. `false` if one is already in progress |
| `isRoundInProgress(world)` | `true` until the world is restored |
| `addListener(listener)` / `removeListener(listener)` | Follows the rounds |

`SOTLListener<W>`, every method being optional:

| Event | When |
|---|---|
| `onLetterChosen(world, round)` | The letters are shown |
| `onDestructionStart(world, round)` | The blocks are about to be destroyed |
| `onRoundEnd(world, round, cancelled)` | The round is over and the world restored |

`round.letter(locale).character()` gives the letter of a client language, such as `fr_fr`.

Good to know:

- Calls take effect on the next tick. `stop` restores blocks over a few ticks: wait for `onRoundEnd` before unloading or resetting a world.
- Listeners are called on the server thread. On Folia it is the global region thread: use the entity or region scheduler before touching a player or a block.
- A round started in a world without any player, spectators aside, is dropped without any event.
- Nothing is saved across restarts: call `stop()` when your plugin or mod starts if you don't want automatic rounds.

</details>
