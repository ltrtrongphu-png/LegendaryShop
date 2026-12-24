# LegendaryShop

**LegendaryShop 2.1.0** is a configurable GUI shop and selling plugin for Minecraft Java servers.

## Supported server software

- Paper 1.21.x
- Spigot 1.21.x
- Purpur 1.21.x
- Pufferfish 1.21.x
- Other server distributions that remain compatible with the Bukkit/Spigot 1.21 API

The source is compiled against the Spigot API baseline instead of Paper-only methods. CI compiles and tests against API snapshots for 1.21, 1.21.1, 1.21.4 and 1.21.11.

**Java:** 21

Folia is not currently declared as supported. Its region-threaded execution model needs a separate compatibility implementation and runtime testing.

## Features

- Category-based shop menus with configurable items, prices, icons and display names.
- Multi-page category and Shards menus for large catalogs.
- Purchase confirmation with quantity controls and a configurable per-purchase cap.
- Vault purchases with transaction-response validation.
- XShards payments with optional PlaceholderAPI balance verification and fail-closed defaults.
- SmartSpawner command integration.
- /sell, /sellall and drag-and-drop /sellgui.
- Configurable sell prices, messages, GUI titles and sounds.
- /lsadmin reload, /lsadmin status and /lsadmin help.
- Input validation, player-session cleanup and automated tests.

## Optional integrations

| Plugin | Purpose |
|---|---|
| Vault + an economy provider | Money purchases and selling |
| XShards | Shards purchases |
| PlaceholderAPI | Read and verify the player's Shards balance |
| SmartSpawner | Deliver configured spawners |

LegendaryShop can start without optional integrations. A feature that requires a missing integration is disabled safely.

## Installation

1. Use Java 21 and a Paper, Spigot, Purpur or Pufferfish 1.21.x server.
2. Place LegendaryShop.jar in the server's plugins folder.
3. Install the optional dependencies required by your configured shop sections.
4. Start the server once to generate plugins/LegendaryShop/config.yml.
5. Configure prices, categories, messages, sounds and integration commands.
6. Restart the server or use /lsadmin reload.

## Commands

| Command | Description | Permission |
|---|---|---|
| /shop | Open the main shop | legendaryshop.use |
| /sell | Sell the item in your main hand | legendaryshop.sell |
| /sellall | Sell all configured materials in storage | legendaryshop.sell |
| /sellgui | Open the drag-and-drop sell menu | legendaryshop.sell |
| /lsadmin reload | Reload config and integrations | legendaryshop.admin |
| /lsadmin status | Display integration status | legendaryshop.admin |
| /lsadmin help | Show administration help | legendaryshop.admin |

## Security settings

The existing config is retained. These settings are available under the security section:

```yaml
security:
  max-quantity-per-purchase: 64
  allow-unverified-shard-withdrawal: false
```

By default, Shards purchases are blocked when the balance cannot be read or the reduction cannot be verified. Only enable unverified withdrawals when the configured XShards command is known to enforce the charge correctly.

## Build and verification

Build with Java 21:

```bash
mvn -B clean verify
```

To compile against a specific Spigot API snapshot:

```bash
mvn -B clean verify -Dminecraft.api.version=1.21.4
```

The GitHub Actions workflow runs clean verify against four 1.21 API baselines. This is source/API compatibility verification; a separate smoke test on each actual server distribution is still required before production deployment.

## Upgrade notes

- Existing categories, item prices, sell prices, GUI titles, messages, sounds and integration commands are preserved.
- Legacy integrations.xshards.take-command remains accepted as a fallback; prefer integrations.xshards.remove-command.
- Invalid or non-positive prices are ignored and logged.
- Large shop catalogs now use pagination rather than overflowing inventory slots.

## License

No license has been declared for this repository. Add a license before redistributing the project under an open-source license.
