# Vault Party UI

A client-side Forge addon for Vault Hunters that puts party management in one screen. Press **I** to open **PARTY UI**; the keybind can be changed in Minecraft's Controls menu.

Version **2.0.0** rebuilds the interface with native Vault Hunters elements and follows the player's active VH theme.

## Features

- Two panels show your party and online players together, with player heads, favorites, leader/self labels, and offline status.
- Search and scroll the player lists. Use Up/Down to select an online player and Enter for their party action when search is not focused.
- Create, leave, disband, and restore the previous party. Leaders can remove members, including offline members whose names are known.
- Invite individual players, nearby players, all online players, favorites, or your current voice group.
- Accept or decline incoming party invitations. Click Auto accept to cycle through Off, Favorites, and All; it also works while the screen is closed.
- Invite a player already in another party to switch. Individual invites try normally first and send a switch request after matching VH's rejection. Bulk invitations do not send switch requests.
- View party-member difficulty and click your own to change it. Other players' values are the last queried values; difficulty changes are blocked inside vaults.
- Optional quick-action keybinds, update checking, and links to the mod and creator pages.

Disbanding and switching parties require confirmation. Member removal does not. The server remains responsible for permissions and the final outcome of every action.

## Optional Simple Voice Chat integration

- Invite your voice group to your Vault party, or your Vault party to your voice group.
- Invite individual online players to voice chat, including players outside your party.
- Create an Open, Normal, or Isolated group with an optional password; Open is the default.
- Join an available party member's voice group or leave your current group.
- See microphone icons beside players in your voice group.
- Use the Vault Party shortcut in Simple Voice Chat's group screen.

Voice controls are unavailable while voice chat is disconnected. The addon also loads when Simple Voice Chat is absent.

## Requirements and installation

- Minecraft **1.18.2** and Forge **40.x**.
- Java **17** for the game and build.
- Vault Hunters **`1.18.2-22.0.2-remastered.7275` or newer**. Compatibility has been checked against this build and `1.18.2-22.0.3-remastered.7285`; newer builds are allowed to load.
- Optional: Simple Voice Chat **2.6.16** for voice features.

Place the Vault Party UI jar in the **client instance's `mods` folder**, remove any older Vault Party UI jar from that folder, and restart Minecraft. The server does not need this addon.

For automatic switch coordination, both players need Vault Party UI. Players without it receive a readable private message explaining how to leave their party and request another invite. Other players' party membership is not available to the client, so the addon relies on VH's invitation response.

## Saved preferences

Settings, favorite UUIDs, and remembered party members are stored in `config/vaultpartyui.json`. On first use, existing `vaultpartyui-party-settings.txt`, `vaultpartyui-favorites.txt`, and `vaultpartyui-previous-party.txt` files are imported if the JSON file does not exist. The original text files are kept.

The saved preferences are shared by worlds and servers in that client instance. Pending invitations, switch requests, and session caches are cleared on disconnect.

## Building from source

Use Java 17 to run the included Gradle wrapper. The pinned Vault Hunters jar is not distributed in this repository; stage your copy and a matching POM here:

```text
local-maven/dev/massuus/vault/the_vault/1.18.2-22.0.3-remastered.7285/
  the_vault-1.18.2-22.0.3-remastered.7285.jar
  the_vault-1.18.2-22.0.3-remastered.7285.pom
```

The POM should contain:

```xml
<project xmlns="http://maven.apache.org/POM/4.0.0">
  <modelVersion>4.0.0</modelVersion>
  <groupId>dev.massuus.vault</groupId>
  <artifactId>the_vault</artifactId>
  <version>1.18.2-22.0.3-remastered.7285</version>
</project>
```

Build on Windows:

```powershell
.\gradlew.bat build
```

Or on Linux/macOS:

```sh
sh ./gradlew build
```

The resulting mod jar is in `build/libs/`. The mod version, VH compile version, and minimum VH runtime version are defined in `gradle.properties`.

The optional voice-chat compile dependency can be supplied with `-Pvoicechat_jar=<path-to-voicechat-jar>`. If omitted, the build checks the developer's local Remastered (4) instance. Runtime integration remains optional.

## Release history

See [CHANGELOG.md](CHANGELOG.md) for the 2.0 changes and previous releases.
