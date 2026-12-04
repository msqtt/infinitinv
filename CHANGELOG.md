# Changelog

All notable changes to this project are documented here.
The format is based on [Keep a Changelog](https://keepachangelog.com/).

## [1.2.5] - 2026-12-03

### Fixed
- **Items were destroyed when placed into an empty store cell.** `ExtendedSlot`
  ignored writes to a display position that mapped to no absolute index, while
  vanilla cleared the cursor / shrank the source stack right afterwards. Both
  clicking an empty cell and shift-clicking from the hotbar into the main
  inventory therefore deleted the item. Empty cells now append to the store.
- **Items taken out of the store vanished or became unreachable.** The `REMOVE`
  action used `Inventory.add`, which fills the invisible vanilla main-inventory
  slots 9-35 first and silently drops the stack when the inventory is full.
  Taken items now go to the hotbar only, and whatever does not fit is dropped
  at the player's feet instead of being deleted.
- **The dedicated screen hid its own controls (1.20.1 / 1.21.1).** The panel
  background was painted after `super.render`, covering the search box and all
  buttons. It is now drawn in `renderBackground`, before the widgets.
- **The dedicated screen was off-screen (1.12.2).** The panel origin was computed
  from the raw pixel size (`displayWidth`/`displayHeight`) instead of the scaled
  GUI size, pushing it outside the visible area at any GUI scale above 1.
- **The store looked empty after joining (1.12.2).** No snapshot was ever sent
  on login. Login, respawn and dimension-change events now push the store on
  all three versions, so the mirror is also refilled after death.
- **Picked-up and /given items were stranded.** `Inventory.add` still filled the
  invisible vanilla main-inventory slots 9-35. A new `InventoryMixin`
  (`InventoryPlayerMixin` on 1.12.2) fills the hotbar first and routes everything
  else into the store, so picking items up works again.
- Emptied store entries are removed instead of leaving `EMPTY` holes, so the
  list stays compact and absolute indices do not drift.
- Slot stack limits respect the item's own maximum (16 / 1) instead of always
  allowing 64.
- The 1.21.1 mixin config declares `JAVA_21` compatibility, matching the class
  file version of the game.
- The 1.12.2 inventory page buttons no longer overlap the boots armour slot.

## [1.2.4] - 2026-10-25

### Fixed
- The page button handler now uses `CallbackInfoReturnable<Boolean>`.
  `mouseClicked` returns a boolean, and Mixin requires a
  `CallbackInfoReturnable` for a target that returns a value - with a plain
  `CallbackInfo` the client aborted with *"Invalid descriptor ...
  CallbackInfoReturnable is required!"*.
- `tools/check_mixin_targets.py` also verifies that the callback type
  matches the return type of the target.

## [1.2.3] - 2026-10-25

### Fixed
- The vanilla inventory screen no longer injects into `mouseScrolled`. That
  method comes from the `GuiEventListener` interface, and the refmap records
  the mixin target as the owner of every injected method, so the lookup
  failed at runtime with *"could not find any targets matching"*. The page
  buttons of the inventory screen now use `mouseClicked`, which
  `InventoryScreen` declares itself.
- Added `tools/check_mixin_targets.py`, a static check that every mixin
  injection targets a method the mixin target declares, and wired it into
  the CI workflow.

## [1.2.2] - 2026-10-25

### Fixed
- The vanilla inventory screen mixin no longer shadows `leftPos`/`topPos`
  from `AbstractContainerScreen`. The refmap only carries the method
  mappings, so the field was renamed by the obfuscation mapping at runtime
  and could not be found in the target class, which aborted the client with
  *"Mixin apply failed ... @Shadow field f_97735_ was not located"*. The
  panel origin is now derived from the window size instead.

## [1.2.1] - 2026-10-25

### Fixed
- `mods.toml` had an empty `description`, which made nightconfig abort the
  mod scan with *"Invalid value containing only whitespaces"*. The mod
  could not be loaded at all on 1.20.1 and 1.21.1.
- The `MixinConfigs` manifest attribute pointed at a file that was not in
  the jar for the modern versions, and the shared mixin config listed the
  modern mixin class names in the 1.12.2 jar. Each version now ships the
  mixin config that matches its own mixin classes, and the manifest
  attribute points at a file that really exists.
- The store snapshot is now pushed to the client when the player joins, so
  the 27 main slots are not empty until the player performs an action.
- The channel is registered in the mod constructor instead of a late setup
  event.
- Only the server migrates the vanilla 27 slots into the store; the client
  mirror is filled from the server snapshot instead.
- The client asks for a fresh snapshot when the store screen is opened.

## [1.2.0] - 2026-10-25

### Added
- Minecraft 1.21.1 support (Forge 52.0.28): the port uses the data
  component item serialisation, `ChannelBuilder` and the
  `CustomPayloadEvent` based networking of the 1.21 payload API.
- The build now produces all three versions at once, and the CI workflow
  builds them in a matrix with a JDK 8, 17 and 21 toolchain each.
- Complete `mods.toml` metadata with the supported Minecraft and Forge
  version ranges.

## [1.1.0] - 2026-10-25

### Added
- Minecraft 1.20.1 support (Forge 47.3.0): the modern API port of the mod
  with `net.minecraft.world.item` classes, `GuiGraphics` based rendering
  and Forge `SimpleChannel` networking.

## [1.0.0] - 2026-10-24

### Added
- Unbounded, NBT-persisted item store that replaces the 27 main inventory
  slots. Items in the vanilla main slots are migrated into the store the first
  time the mod sees a player.
- Search box filtering the store by registry id or item name.
- Automatic sorting by `ID`, `Name` or `Type`.
- Pagination: 27 items per page in the vanilla inventory, 45 per page in the
  dedicated screen.
- An `All items` mode that lists every item registered in the game.
- A dedicated infinite inventory screen (key `K`, rebindable) with a search
  box, sort button, mode toggle, pagination and item tooltips.
- A page indicator and page buttons in the vanilla inventory screen.
- Server-authoritative networking: a full NBT snapshot to the client and
  action messages carrying absolute indices back.

### Infrastructure
- Stonecutter + Unimined build, so several Minecraft versions can share one
  source tree. 1.12.2 is ported and built by default.
- Gradle wrapper included for reproducible builds.
- GitHub Actions workflow that builds the mod on every push.
