# Vault Party UI

Client-side Forge mod for Vault Hunters (Minecraft 1.18.2) that provides a party management screen.

## Features

- Open a party UI with a keybind (default: `I`, rebindable in Controls).
- Create/leave/disband party actions.
- Invite nearby/all actions.
- Invite handling (accept/decline), including party-switch requests with clickable chat actions.
- Client-only party switch requests use readable private messages, with automatic leave/invite/accept coordination when both players have Vault Party UI.
- Auto-accept modes: off, favorites only, or all.
- Party member list panel.
- Online player list with per-player `Invite` / `Remove` actions.
- Invite Favorites quick action for every available favorite player.
- Optional keybinds for create/invite-all, create/invite-favorites, and invite-nearby.
- Optional Simple Voice Chat integration when the voice chat mod is installed.
- Invite your voice group to your Vault party, invite your party to voice chat, and see microphone icons for players in your current voice group.

## Changelog

### 1.8.3

- Invite to team now creates a team automatically when needed, using the pack’s default name and sharing settings. It waits for the server team sync before inviting the selected player, including after the screen closes. Disconnecting, the target going offline, or a creation timeout cancels the pending invite.

### 1.8.2

- Added Invite to team in Team info on new packs, with a searchable, scrollable online player list. Existing teammates and yourself are excluded; team capacity and invite cooldowns disable unavailable actions. The server checks other players’ team membership.

### 1.8.1

- Removed the invite choice popup. Click Invite to send a normal invite; Shift-click Invite to request a party switch on new packs.

### 1.8

- Supports both the legacy party invite API and the unified party/team API in Remastered Pre-release v3.0.2.
- New packs show Team info with members, sharing settings, and a confirmed Leave team action. Team invites remain under the pack's own controls and are never auto-accepted by Vault Party UI.
- Shows teammate labels and disables known team-restricted Leave, Switch and Disband actions with explanations. Disband is restricted to leaders on new packs; older packs retain their previous behavior.
- New packs offer Send party invite or Request party switch for individual invites, because other players' parties are no longer synced. Bulk actions continue to send normal invites.
- Leaders can right-click party members to request removal on new packs, including offline members whose names the client knows. Unknown offline names require seeing the player online first. The server checks restrictions involving other teams, which clients cannot inspect.
- Removal feedback reports a request instead of claiming success before the server confirms it.

### 1.7.2

- Fixed a crash on entering a world in Remastered Pre-release v3.0.2, which replaced the party invite API with a shared party/team invite API.
- Retained compatibility with the older party invite API. Party invite actions and auto-accept ignore team invites.

### 1.7.1

- Fixed automatic party-member difficulty lookups issuing an unsupported command and showing an error while inside a vault.

### 1.7

- Added client-only party switch requests for players who are already in another party.
- Added clickable Switch Party and Decline actions in private chat for Vault Party UI users.
- Added a secure, expiring one-time handshake before the real party invite is sent.
- Kept readable switch instructions as a fallback for players without Vault Party UI.

### 1.6

- Added each online party member's local Vault difficulty beside their name.
- Added a difficulty picker: click your own difficulty label in the party list to change it.
- Removed party-member HP values from the party list while retaining useful status indicators.
- Fixed party-member names and difficulty labels being unnecessarily clipped at larger GUI scales.

### 1.5.2

- Invite buttons are now available when you are not in a party; they create the party and run the invite action in one click.

### 1.5.1

- Added scrollable party and online player lists so large parties no longer overflow the panels.
- Added an in-memory player name and skin cache so offline party members keep their last seen name/head.
- Offline party members now render gray and show `[Offline]`.

### 1.5

- Added a Restore Previous button next to Create Party that recreates the last remembered party and re-invites previous members.
- Added a hover preview for Restore Previous showing who will be invited.
- Added a footer update indicator that checks GitHub releases and shows an Update available pill when a newer version exists.
- Updated footer links so the version opens the CurseForge mod page and Made by Massuus opens the CurseForge creator page.
- Split more party screen behavior into smaller renderer, controller, footer, snapshot, and update-checker helpers.

### 1.4

- Added optional Simple Voice Chat integration.
- Added voice group actions for inviting voice chat members to your Vault party.
- Added party-to-voice-chat invites, including a create voice group screen when you are not already in a voice group.
- Added microphone indicators for players in your current voice group.
- Reworked the party panel so party members in your voice group are shown first.
- Added per-player actions to invite party members to voice chat or voice group members to the Vault party.
- Updated the top party controls with grouped Manage Party and Invite sections.

### 1.3

- Added persisted auto-accept modes: off, favorites only, and all.
- Added optional keybinds for quick party actions.
- Added a confirmation dialog before disbanding a party.
- Added clickable version and creator credit links in the party screen.
- Added built-in website confirmation flow that closes correctly after open or cancel.
- Swapped the party member HP suffix for a heart glyph.

### 1.2.2

- Removed Runtime.getRuntime() fallback.

### 1.2.1

- Fixed the accept and decline invite buttons so they sit correctly around the Create Party button.

### 1.2.0

- Added favorite players with a clickable star in the online player list.
- Added Invite Favorites to invite every available favorite player at once.
- Reworked the party screen layout to better fit the top controls and both list panels.
- Improved the offline player label shown in the party list.

### 1.1.0

- Added auto-accept invites toggle that works even when the screen is closed.
- Added player heads beside party and online player names.
- Improved row states, invite cooldown handling, and inline UI feedback.
- Refined layout spacing and removed the extra filter button/context text.
- Split party screen logic into helper classes to keep the screen file smaller.

### 1.0.0

- Initial release of the Vault Party UI.
- Added the party management screen, keybind, and core invite/remove actions.

## Requirements

- Minecraft `1.18.2`
- Forge `40.x`
- Vault Hunters modpack (client)

## Development

Build in workspace root:

```powershell
.\gradlew.bat build
```

Compile only:

```powershell
.\gradlew.bat compileJava
```

To compile against another locally staged Vault jar, select its local Maven version with
`-Pvault_hunters_version=<version>` and provide `-Pvault_hunters_jar=<path>`.
The jar and matching POM must exist under `local-maven/dev/massuus/vault/the_vault/<version>/`.

Run the compatibility checks with actual legacy and modern Vault jars:

```powershell
python tests/invite_compat.py <legacy-vault.jar> <modern-vault.jar>
```

These checks exercise the actual invite and team client state with a stubbed network sender,
plus team restrictions and the absence of the team API on legacy packs. Full rendering and
multiplayer flows still require an in-game check.

## Deploy To CurseForge Instance

A helper script is included:

```powershell
powershell -NoProfile -ExecutionPolicy Bypass -File .\scripts\deploy.ps1
```

Or use VS Code task: `build-and-deploy`.

## Notes

- This mod is client-side UI logic.
- Server still enforces party rules and command permissions.
- For real testing, run it inside the Vault Hunters pack client instance.
