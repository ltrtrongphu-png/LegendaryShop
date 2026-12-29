# AetherisShop 1.0.0

AetherisShop is a single, unified Minecraft shop plugin. There is no separate Standard edition. Every installation receives the same feature set and the same distributable JAR.

## Features

- Configurable category shop, paginated menus and quantity selector.
- Money purchases through Vault and Shards purchases through XShards.
- SmartSpawner delivery integration.
- /sell, /sellall and drag-and-drop /sellgui.
- Configurable sell prices for a wide range of materials.
- Persistent economy analytics: purchase/sale volume, most purchased items, categories, customers and per-player reports.
- Asynchronous CSV transaction audit at plugins/AetherisShop/logs/transactions.csv.
- Transaction cooldown and rolling action-rate protection.
- Inventory capacity checks, validated prices, fail-closed Shards verification and payment-before-delivery ordering.
- Ed25519-signed installation license. The license is checked when the plugin starts; it is not checked, consumed or decremented for individual purchases or sales.
- Obfuscated distribution artifact.

## Commands

| Command | Description |
|---|---|
| /shop | Open the shop |
| /sell | Sell the item in your main hand |
| /sellall | Sell all configured items in storage |
| /sellgui | Open the sell interface |
| /ashopadmin status | Integration and configuration status |
| /ashopadmin analytics [player] | Economy and player reports |
| /ashopadmin license | License status and installation fingerprint |
| /ashopadmin reload | Reload configuration and revalidate the license |

Legacy aliases such as /lsadmin and permission nodes legendaryshop.* remain accepted for existing servers.

## Supported server software

- Paper 1.21.x
- Folia 1.21.x
- Spigot 1.21.x
- Purpur 1.21.x
- Pufferfish 1.21.x

Java 21 is required. Folia support is implemented with region-aware scheduling for console-dispatched XShards and SmartSpawner commands. The economy provider and optional third-party plugins must themselves be safe to call on Folia; verify the exact provider versions on a staging server before production use.

The build tests the source against Spigot API 1.21, 1.21.1, 1.21.4 and 1.21.11. The release workflow publishes one artifact, compiled against the newest API in that matrix. Compile success is not a substitute for live testing on each server fork.

## Build

Run: mvn -B clean verify

Single distributable: target/AetherisShop-1.0.0.jar

The un-obfuscated intermediate JAR is only a build input and is not the distributable.

## License setup

The license uses Ed25519 and binds to a persistent installation ID stored in the plugin data folder. Reboots and ordinary server restarts do not change it. Recreating the plugin data folder creates a new installation ID and requires a reissued token.

1. Compile the helper with Java 21: javac tools/license/LicenseTool.java
2. Create the signing keys once: java -cp tools/license LicenseTool keygen aetheris-private.pem aetheris-public.pem
3. Keep aetheris-private.pem offline and outside the repository. Never put it in the plugin JAR or on the Minecraft server.
4. Put the complete contents of aetheris-public.pem in license.public-key in plugins/AetherisShop/config.yml.
5. Read the installation fingerprint from the server console, then sign a token:
   java -cp tools/license LicenseTool sign aetheris-private.pem "Customer Name" NEVER <fingerprint> license.token
6. Put the one-line token in license.token and restart the server.

The token is verified once at startup and when an administrator reloads the plugin configuration. It is not linked to the number or value of in-game transactions. Never share the private key. The public key and signed token are safe to distribute to the intended server.

### Migration from LegendaryShop

On first start, AetherisShop copies the old LegendaryShop/config.yml, analytics file and transaction log into the new data folder when the corresponding new file does not already exist. When the legacy config is copied, its main GUI title is changed to AetherisShop and the old default quantity ceiling of 64 is raised to 2,304; existing category names, prices and other custom settings are preserved. Back up plugins/LegendaryShop before upgrading. The new product identifier and installation fingerprint format require a newly signed AetherisShop token.

## Integrations

| Plugin | Purpose |
|---|---|
| Vault + economy provider | Money purchases and selling |
| XShards | Shards payments |
| PlaceholderAPI | Shards balance verification |
| SmartSpawner | Spawner delivery |

Optional integrations are detected dynamically. Their features remain unavailable when the corresponding dependency is missing. Shards withdrawals fail closed when the balance cannot be verified unless security.allow-unverified-shard-withdrawal is explicitly enabled.

## Data and performance

Analytics persistence is batched on a dedicated writer thread. Transaction audit CSV writes are queued asynchronously. Inventory and world operations remain in the owning player/region context. No Bukkit world or player objects are accessed by the analytics or audit writer threads.

A transaction is recorded only after payment and item delivery succeed. External economy providers still control their own transaction behavior; administrators should test the configured provider and command templates before opening the shop to players.