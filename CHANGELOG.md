# AdminUtilz Changelog

## [Unreleased] — GUI Overhaul

### GUI System (100X UI improvement)
- **Themed menu system** (`GuiTheme`): 7 distinct themes — MAIN (gold), SERVER (redstone), PLAYERS (aqua), STAFF (void), GRAVES (bone), ACTIONS (orange), CONFIRM (red/green) — each with dedicated border glass, accent block, and color palette so every menu reads as one cohesive product.
- **Consistent layout** (`GuiLayout`): fixed slot maps per menu size (54-slot hubs, 54-slot lists, 36-slot submenus, 27-slot confirms). Back / Refresh / Close always in the same slots (45/48/50 or 27/31/34).
- **`GuiEngine` overhaul**: theme-aware item factories (`primaryItem`, `successItem`, `dangerItem`, `warningItem`, `infoItem`, `navItem`), status dots (lime/gray glass for active/inactive), full-frame borders (top + bottom + sides), click sound on every interaction, open sound on menu open.
- **`ConfirmGui`**: confirmation dialogs for destructive actions — clear inventory, kick, claim grave items, restore grave.
- **Empty states** on list menus when no results match the filter.
- **`navBar()`**: standardized Back / Refresh / Close on every submenu, no more inconsistent placement.

### Main Menu (`/au gui`)
- Premium gold/aqua theme with color-coded status row (staff mode / vanish / spectating, ping, TPS).
- Glowing player head when in staff mode.

### Server Menu
- Redstone/tech theme, danger-styled Reload button.

### Player Manager (`/au gui` → Players)
- **Added search** via anvil input with clear-filter button (was missing from this menu).
- Pagination with empty state when no players match.

### Player Actions (click a head → submenus)
- Four submenus (Movement & View, Player State, Moderation, Troll) each with consistent nav bar.
- **Confirmations** before Clear Inventory and Kick.
- Current gamemode highlighted green in Gamemode submenu.

### Staff Panel (`/au panel`)
- Dark void theme, consistent navigation bar.

### Announcement Wizard
- 3-step wizard with consistent Back / Refresh / Close placement on every page.
- Book & Quill highlighted as success action.

### Graves GUI
- **Added search** by owner name with clear-filter button (was missing).
- Pagination with empty state when no graves match.
- Spooky bone/obsidian theme.
- **Confirmations** before Claim Items and Restore.

## [1.1.0]

### Announcements
- **Fixed flag parsing**: `-m` only worked after `-t`; `/announce -m bossbar Hi` broadcast the literal text `bossbar Hi` to chat. Flags now parse in any order with long forms (`--mode`, `--time`, `--sound`), comma-separated modes (`-m chat,title,bossbar`), a `--` message separator, and proper validation with usage errors instead of silent misfires.
- `-s <sound>` plays a sound to all recipients.
- `-t <seconds>` repeats chat announcements on a configurable interval (`announce.repeat-interval-ticks` in `modules/utilities.yml`).
- Titles use proper fade timings; boss bars honor the chosen duration.
- Sender gets a confirmation of which modes were used; tab-completion covers flags, modes, and sounds.
- **Multi-line support**: literal `\n` in text becomes real line breaks everywhere; the wizard adds an "Add Another Line" step and a **Book & Quill** input mode (real multi-page writing via `PlayerEditBookEvent`).
- **Sender-only preview**: before broadcasting, the composed announcement is echoed back to the sender only, labeled "Preview (only you see this)".
- **Markdown-lite formatting**: `**bold**`, `__underline__`, `*italic*`, `~~strike~~`, `` `code` ``, and `[text](url)` clickable links — works in `/au announce`, the wizard, and staff→player messages. Existing MiniMessage tags still pass through.

### Update Notifier & Auto-Updater
- Checks Modrinth (`api.modrinth.com/v2/project/<slug>/version`, Paper loader) async on enable, then every `updater.check-interval-hours` (default 6h).
- When a newer version exists, staff/admins (`adminutilz.admin` / `adminutilz.notify`) get a boxed reminder on join — clickable Modrinth link with hover tooltip — plus one to staff already online.
- `updater.auto-download: true` saves the new jar to `plugins/update/` for swap-on-restart. Disabled by default.
- Config: `updater.enabled`, `updater.auto-download`, `updater.check-interval-hours`, `updater.project-slug` in `config.yml`.

### GUI System
- **`/au gui` is now a main menu hub** (`MainMenuGui`) instead of the raw player list: category cards (Players, Server Management, Staff Panel, Graves when enabled), Quick Actions (random spectate, player/IP lookup, quick announce), and a live Your Status row (staff mode / vanish / spectating, ping, TPS).
- **`ServerMenuGui`** — server stats head (online/max, TPS, worlds, uptime) with categorized sections: Moderation & Safety (panic toggle with active-state glow, clear drops), Communication (announcement composer, personal mute, global announcements toggle), System (module status, storage status, reload), Data (graves, player lookup).
- **`AnnounceWizardGui`** — guided announcement flow: choose delivery type (chat / title / action bar / boss bar) → choose duration (once, 5s/10s/15s/30s presets, or custom seconds via anvil input) → choose input method (anvil with `\n` line breaks, or Book & Quill for real multi-page text) → **chat preview with clickable `[Confirm]` (green) / `[Rewrite]` (red)** → broadcast. Drafts expire after 5 minutes; hidden `/au _confirm` / `/au _rewrite` handlers keep the flow invisible in help.
- **`GuiEngine.openInput`** — anvil-based text input reused for search, messaging, announcement text, custom durations, and player lookup.
- Right-click action support on GUI items (right-click a player head = instant teleport).

### Player Manager (`/au gui` → Players)
- **Name search** via anvil input — type to filter the player list, with a clear-filter button.
- Status lore per player: staff mode, in-combat, frozen, vanished (glowing heads when flagged).
- Right-click a head to quick-teleport.

### Player Actions (click a head)
Categorized 54-slot menu:
- **Management**: teleport to, bring, spectate, view live inventory, view ender chest, IP/alt lookup, death compass.
- **Player State**: heal, feed, flight toggle, gamemode submenu (survival/creative/spectator/adventure), clear inventory + ender chest, send a MiniMessage message via anvil input, cure potion effects.
- **Troll**: starve, blind, nausea, launch, random teleport, visual lightning, cobweb trap.
- **Moderation**: freeze/unfreeze, chat mute/unmute (10 min), kick (Discord alert), give rule book.

### Staff Panel (`/au panel`)
- 54-slot categorized layout: viewer head with live stats, Self toggles (staff mode, vanish, announcement mute, random spectate), Server actions (panic, clear drops, announcement wizard, graves), Info & Tools (module status, storage status, rule book), Navigation (player manager, player lookup).

### Graves GUI
- `/au graves gui` opens a real inventory browser: paginated grave list (glowing heads, claimed/unclaimed, protection state, live despawn countdown) → per-grave actions (info, teleport, claim, restore) via a new `GraveGui` integration.

### Plumbing
- `ChatMonitor.unmute()` added.
- Consistent navigation: every submenu has Main Menu / Back / Refresh / Close; shared `— Category —` headers via `GuiEngine.putHeader`.
