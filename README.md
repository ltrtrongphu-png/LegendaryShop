# AetherisShop 1.0.0

AetherisShop is a single, unified Minecraft shop plugin. Drop the JAR into `plugins/` and start the server. **No license, activation, token, key or extra file is required.**

## Features

- Configurable category shop, paginated menus and quantity selector.
- Cross-category inventory search GUI with pagination; search by item, material or category, including Shards spawners.
- `/price` lookup for configured buy and sell prices, plus `/worth` inventory sell-value estimates.
- Money purchases through Vault and whole-number Shards purchases through XShards.
- SmartSpawner delivery integration.
- `/sell`, `/sellall` and drag-and-drop `/sellgui`.
- Configurable sell prices for a wide range of materials.
- Persistent player purchase and sale history, with chat and inventory-GUI views, filters and pagination.
- Persistent economy analytics: purchase/sale volume, most purchased items, categories, customers and per-player reports.
- Asynchronous CSV transaction history at `plugins/AetherisShop/logs/transactions.csv`.
- Transaction cooldown and rolling action-rate protection.
- Inventory capacity checks, validated prices, fail-closed Shards verification and payment-before-delivery ordering.
- Region-aware scheduler integration for Folia.

## Commands

| Command | Description |
|---|---|
| `/shop` | Open the shop |
| `/shop search <keyword> [page]` | Search all configured shop categories and Shards spawners |
| `/price [material or hand]` | View configured buy and sell prices for a material or held item |
| `/worth` | Estimate the total sell value of sellable items in your inventory (does not sell anything) |
| `/sell` | Sell the item in your main hand |
| `/sellall` | Sell all configured items in storage |
| `/sellgui` | Open the sell interface |
| `/history` | View your recent buys and sells in chat |
| `/history gui [all|buy|sell] [page]` | Open the interactive history GUI with filters, pagination and transaction details |
| `/history buy [page]` | View purchases only in chat |
| `/history sell [page]` | View sales only in chat |
| `/ashopadmin status` | Integration and scheduler status |
| `/ashopadmin analytics [player]` | Economy and player reports |
| `/ashopadmin history [player] [page]` | View global or player transaction history |
| `/ashopadmin history [player] buy|sell [page]` | Filter history by transaction type |
| `/ashopadmin reload` | Reload configuration and providers |

Legacy aliases such as `/lsadmin` and permission nodes `legendaryshop.*` remain accepted when explicitly granted. Legacy permission nodes default to false so an old default grant cannot override an administrator's explicit denial of an Aetheris permission.

## Supported server software

- Paper 1.21.x
- Folia 1.21.x
- Spigot 1.21.x
- Purpur 1.21.x
- Pufferfish 1.21.x

Java 21 is required. Folia support uses the global and player entity schedulers for integrations and async history callbacks. The economy provider and optional third-party plugins must themselves be safe to call on Folia; test exact provider versions on a staging server before production use.

The build tests the source against Spigot API 1.21, 1.21.1, 1.21.4 and 1.21.11. The release workflow publishes one artifact, compiled against the newest API in that matrix. Compile success does not replace live testing on each server fork.

## Build

Run `mvn -B clean verify`.

Single distributable: `target/AetherisShop-1.0.0.jar`.

The un-obfuscated intermediate JAR is only a build input and is not the distributable.

## History and data

Successful purchases and sales are appended to `plugins/AetherisShop/logs/transactions.csv`. The history command reads this file asynchronously so file I/O does not block player or region threads. GUI views use inventory holders rather than title-only matching, and late query results are ignored when a player has switched menus. History is persisted across restarts. Set `history.enabled: false` to disable it; the separate audit log setting can be controlled under `security.audit-log-enabled`.

History records include the transaction timestamp, event type, player UUID/name, item, quantity, currency and total. Malformed, non-finite, non-positive or unsupported transaction rows are ignored. Player history is private to the player. Use `/history gui` to open the inventory interface, switch between BUY, ALL and SELL, navigate pages, and click a record to inspect its details. The chat commands remain available. Administrators with `aetherisshop.admin` can query one player or the global history.

## Migration from LegendaryShop

On first start, AetherisShop copies the old `LegendaryShop/config.yml`, analytics file and transaction log into the new data folder when the corresponding new file does not already exist. When the legacy config is copied, its main GUI title is changed to AetherisShop and the old default quantity ceiling of 64 is raised to 2,304; category names, prices and other custom settings are preserved. Back up `plugins/LegendaryShop` before upgrading.
