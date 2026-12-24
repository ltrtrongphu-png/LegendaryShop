# LegendaryShop Premium

**LegendaryShop Premium 2.0.0** is a configurable GUI shop and selling system for Paper servers. It supports Vault economy purchases, XShards purchases, SmartSpawner delivery, category menus, quantity selection, and a configurable sell GUI.

> Target platform: Paper 1.21.4 · Java 21

## Core features

- Category shop menus with configurable materials, display names, prices, and default quantities.
- Purchase confirmation GUI with quantity controls and a configurable per-transaction limit.
- Vault purchases that check the economy provider's transaction response.
- XShards purchases with balance verification through PlaceholderAPI.
- SmartSpawner delivery for configured spawner types.
- \`/sell\`, \`/sellall\`, and drag-and-drop \`/sellgui\`.
- Configurable sell prices and menu sounds.
- Administrative configuration reload and integration diagnostics.
- Player session cleanup on disconnect.
- Maven unit tests and GitHub Actions verification.

## Requirements and integrations

| Component | Requirement | Purpose |
|---|---|---|
| Paper | 1.21.4 | Server API |
| Java | 21 | Runtime and build |
| Vault + economy provider | Optional | Money shop and selling |
| XShards | Optional | Shards shop |
| PlaceholderAPI | Recommended with XShards | Verify a player's Shards balance |
| SmartSpawner | Optional | Deliver configured spawners |

The plugin can start without optional integrations. A feature requiring a missing integration is unavailable rather than silently reporting a successful transaction.

## Installation

1. Build with Java 21 and Maven, or download the artifact from a successful GitHub Actions run.
2. Place \`LegendaryShop.jar\` in the server's \`plugins\` directory.
3. Install the optional dependencies required by the shop sections you use.
4. Start the server once to generate \`plugins/LegendaryShop/config.yml\`.
5. Configure prices, categories, messages, sounds, and integration commands.
6. Restart the server or run \`/lsadmin reload\`.

## Commands

| Command | Description | Permission |
|---|---|---|
| \`/shop\` | Open the main shop | \`legendaryshop.use\` |
| \`/sell\` | Sell the item in your main hand | \`legendaryshop.sell\` |
| \`/sellall\` | Sell configured materials in storage | \`legendaryshop.sell\` |
| \`/sellgui\` | Open the drag-and-drop sell menu | \`legendaryshop.sell\` |
| \`/lsadmin reload\` | Reload configuration and providers | \`legendaryshop.admin\` |
| \`/lsadmin status\` | Display integration and sell-price status | \`legendaryshop.admin\` |
| \`/lsadmin help\` | Show administration help | \`legendaryshop.admin\` |

## Important configuration

Existing category definitions, sell-price sections, GUI titles, sounds, and messages are retained. The following security settings are appended to the generated config:

\`\`\`yaml
security:
  max-quantity-per-purchase: 64
  allow-unverified-shard-withdrawal: false
\`\`\`

When using XShards, set the command templates and balance placeholder to match the exact syntax exposed by the installed XShards version:

\`\`\`yaml
integrations:
  xshards:
    check-balance-before-purchase: true
    balance-placeholder: "%xshards_playershards%"
    remove-command: "xshards take %player% %amount%"
    give-command: "xshards give %player% %amount%"
\`\`\`

**Security note:** this integration drives XShards through configured console commands because the plugin does not use an XShards Java economy provider. By default, LegendaryShop requires a readable balance and verifies that it decreased by the requested amount before delivering the purchased item. If you set \`allow-unverified-shard-withdrawal: true\`, only command dispatch can be checked; the shop cannot guarantee that the other plugin actually charged the player.

## Build and test

\`\`\`bash
mvn -B clean verify
\`\`\`

This runs unit tests and packages \`target/LegendaryShop.jar\`. GitHub Actions runs the same verification for premium-branch pushes and pull requests targeting \`main\`.

## Compatibility notes

- Existing category items, sale prices, GUI configuration, and integration command templates are preserved.
- The legacy \`integrations.xshards.take-command\` key remains supported as a fallback; migrate it to \`remove-command\` when convenient.
- Invalid, zero, negative, NaN, or infinite sell prices are skipped and reported to the server log.
- Shards purchases are blocked when the balance cannot be verified unless the administrator explicitly opts into unverified withdrawals.

## License

No license has been declared for this repository. Add a license file before redistributing the project under an open-source license.
