# ChestToShulker

![The result pop-up after a run](docs/thumbnail.png)

**Report issues to:** https://github.com/LeivurGargiulo/ChestToShulker/issues

Fabric mod for Minecraft **26.3** (Java 25). Empties the chests around you into the shulker boxes in your
inventory, sorted and compact, without lagging the server.

Typical use: you stand in a room full of chests with stone, dirt, grass and more. One click, and you end up with
a shulker of only stone, a shulker of only dirt, a shulker of only grass, and so on.

It is meant to be used next to [Easy Shulker Boxes](https://github.com/Fuzss/easy-shulker-boxes) (client and
server), which lets you take items out of shulkers straight from the inventory. It is not a hard dependency.

**Recommends [LeivurUI](https://github.com/LeivurGargiulo/LeivurUI) 0.1.9 or newer** (shared GUI library) on the client for the settings screen and panel. Not needed on a server; without it the mod still works and just skips the GUI. To build from source, put `leivurui-<version>+26.3.jar` (built from the LeivurUI repo) in `libs/`.

## Install

Needs Fabric Loader 0.19.3+, Fabric API, Java 25. The mod must be on **both** the client and the server: the server
does the moving, the client only sends a request and shows progress. In singleplayer it just works.

## Use

- **Inventory button** (chest-to-shulker icon): outside the inventory window, on the left, level with its bottom edge. It follows
  the window when the recipe book opens, and stays out of the way of mods that use the top-right.
- **Keys** (rebindable): `G` runs with your saved settings, `H` opens the panel.
- **Result pop-up**: when a run ends you get a toast with what happened: items moved from how many chests into how
  many shulkers, how many items did not fit (not enough shulker space), and whether items were mixed or not.
- **Panel checks**: item filters turn red and the status line names the bad entry (unknown item, invalid id or tag); Start is disabled until they are fixed or when the server does not have the mod; while a run is active the status line shows live progress and Stop is enabled. Every control has a tooltip.
- The **unload button** (empty full shulkers into an open chest) lives in [StashRange](https://github.com/LeivurGargiulo/StashRange) since StashRange 0.5.0 / ChestToShulker 0.5.1, next to the other tools that move items between your inventory and containers.
- **Options** (button in the panel, or Mod Menu): language (Auto / English / Español) and the pop-up on/off.

![Panel](docs/panel.png)

Panel options (saved in `config/chesttoshulker/client.json`):

| Option | What it does |
| --- | --- |
| Mode | `one item per shulker`, `by category`, or `mixed, compact` |
| Radius | Search radius in blocks (the server caps it) |
| Spill leftovers | When no shulker is left for a group, put the rest into any shulker with room (mixes) |
| Only these items | Move only matching items. Empty means everything |
| Never move these | Items that stay in the chests |

Filter entries are separated by commas or spaces. Use item ids (`minecraft:diamond`) or item tags
(`#minecraft:logs`).

### Modes

- **one item per shulker**: one shulker per item type. A shulker already holding only that item is filled first,
  then empty ones. Never mixes unless "spill leftovers" is on.
- **by category**: one shulker per category (see config). Items that match no rule fall back to `food`, `gear`,
  `blocks` or `misc`.
- **mixed, compact**: fills shulkers one after another, ordered by item, with no separation.

Only chests (also trapped), barrels and, if enabled, placed shulker boxes are touched. Furnaces, hoppers, brewing
stands, crafters and chests with an unopened loot table are left alone.

Stacks are merged into partial stacks first, so shulkers end up full (27/27) instead of full of half stacks.
Shulker boxes themselves are never moved. Items stay in the chest if nothing fits, so nothing is ever lost.

## Server config (`config/chesttoshulker/config.json`)

| Key | Default | Meaning |
| --- | --- | --- |
| `enabled` | true | Master switch: when false every request is refused |
| `disabledDimensions` | `[]` | Dimension ids (e.g. `minecraft:the_nether`) where the mod does nothing |
| `maxRadius` | 12 | Highest radius a client may ask for (max 48) |
| `scanBlocksPerTick` | 4096 | Block positions inspected per tick while scanning |
| `maxStacksPerTick` | 64 | Stacks moved per tick |
| `maxMicrosPerTick` | 1500 | Soft time budget per tick for moving items |
| `cooldownTicks` | 40 | Wait between runs per player |
| `includePlacedShulkers` | false | Also empty placed shulker boxes |
| `blacklist` / `whitelist` | `[]` | Server-wide filter (ids or `#tags`). A non-empty whitelist limits moves to matches |
| `categories` | see below | Rules for the category mode, first match wins |

Categories are a list of `{ "name": "...", "entries": ["minecraft:stone", "#minecraft:logs"] }`. Defaults:
`ores`, `wood`, `stone`, `dirt`, `gear`, `food`, `plants`. Edit the file and run `/chesttoshulker reload` to change them.

### Changing it in game
Operators (permission level 2) can edit the config without restarting: `/chesttoshulker show`, `/chesttoshulker get <option>`,
`/chesttoshulker set <option> <value>` (saved to the file; lists are comma separated, `none` clears them) and
`/chesttoshulker reload` (re-reads the file, including categories). A file that cannot be parsed is never overwritten:
the error is logged and the previous settings stay.

## How it stays light

The work is server side and never opens a chest GUI:

1. **Scan**: the cube around you is read in slices (`scanBlocksPerTick`), only in loaded chunks. Locked chests,
   chests blocked from above, chests opened by others, loot chests and spots you may not interact with are skipped.
2. **Move**: stacks are moved in batches. Each tick stops at `maxStacksPerTick` or `maxMicrosPerTick`, then the
   touched shulkers are written back once and one inventory sync is sent.
3. The job is cancelled if you die, leave the area or change dimension. Only one job per player runs at a time.

## Item safety

Items are never created or destroyed: a stack leaves a chest only in the same tick it is written into a shulker,
and whatever does not fit stays in the chest. Because a run spans several ticks, the job also defends against
things that happen in between:

- Every tick the shulkers are re-read from your inventory, so items you took out of (or put into) a shulker with
  Easy Shulker Boxes are respected, and a shulker you dropped or moved is simply no longer used.
- A chest that was broken or unloaded after the scan is never read again (its old item list would duplicate the
  items it just dropped).
- Stacks of more than one shulker (they would share one contents list) are ignored.
- If anything throws, the job stops; the state is consistent at every tick boundary.

`runServerTest` run 4 breaks 40 chests, takes one shulker out of the inventory, empties another and adds items to a
third **while a job is running**, then checks that every item is still accounted for. Disabling the two guards
above makes that test fail.

## Build and test

```
./gradlew build            # jar in build/libs, runs the JUnit tests
./gradlew runServerTest    # headless dedicated server + Easy Shulker Boxes, 432 chests / ~27.7k items
./gradlew runClientGameTest# windowed client: inventory button, panel, Start, verifies the result
```

`runServerTest` checks that no item is lost or duplicated, that the reported counts are right, that per-item shulkers are never mixed, that running out
of shulkers is handled, and that no tick goes over 50 ms. Screenshots from the client test land in
`build/run/clientGameTest/screenshots`.

Last local run: 432 chests, 27,727 items moved in 17 ticks, worst tick 8 ms, 0 items lost, plus the interference run.

## License

MIT
