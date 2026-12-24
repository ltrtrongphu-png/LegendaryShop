# LegendaryShop — Dual Edition

LegendaryShop is distributed as two separate Minecraft plugin builds from one maintained source tree.

| Build | Plugin name | Version | Maven command | Output |
|---|---|---|---|---|
| Standard | LegendaryShop | 1.0.0 | \`mvn -B clean verify -Pstandard\` | \`target/LegendaryShop-1.0.0.jar\` |
| Premium | LegendaryShop | Pre1.0.0 | \`mvn -B clean verify -Ppremium\` | \`target/LegendaryShop-Pre1.0.0-protected.jar\` |

## Shared foundation

Both editions include the full shop core: category menus, pagination, quantity selection, money and Shards purchasing, SmartSpawner delivery, /sell, /sellall, /sellgui, Vault response checks, XShards fail-closed verification, configuration validation, and compatibility with Bukkit/Spigot API 1.21.x.

Both editions also include the same protection layer:
- Purchase and selling action cooldowns with a rolling per-player rate limit.
- Session cleanup when a player disconnects.
- Asynchronous CSV audit log for successful purchases and selling transactions.
- Safe transaction ordering: money is only credited/debited after the economy provider confirms success; item mutation follows successful payment.

Audit records are written to \`plugins/LegendaryShop/logs/transactions.csv\`. Keep this file with your server backups; it may contain player identifiers and transaction details.

## Standard edition

Standard is the full core product for servers that need a strong configurable shop without Premium administration modules. It retains the previous core integrations and purchase/selling features. Premium implementation classes are excluded from the Standard JAR at packaging time.

## Premium edition

Premium includes everything in Standard, plus:
- Persistent economy analytics: total purchases, gross Money/Shards volume, sales, payouts and unique buyers.
- Item and category performance reports, including the five most purchased items and highest-activity customers.
- Per-player purchase and sell reports through \`/lsadmin analytics [player]\`.
- Signed Ed25519 license verification; Premium refuses to start if required licensing is invalid.
- Premium bytecode obfuscation in the `LegendaryShop-Pre1.0.0.jar` distribution artifact.

Premium commands:
- \`/lsadmin analytics\` — global server report.
- \`/lsadmin analytics [player]\` — individual player report.
- \`/lsadmin license\` — license diagnostics.

Premium deliberately does not include daily spending caps, per-item purchase limits or permission-based discounts. Shared anti-spam protection remains enabled in both editions.

Premium license configuration:
\`\`\`yaml
license:
  public-key: "YOUR_ED25519_PUBLIC_KEY"
  token: "SIGNED_LICENSE_TOKEN"
\`\`\`

### Configure signed licenses before customer distribution

The Premium license verifier uses Ed25519 signatures and performs verification offline. Each token is bound to the target installation fingerprint, derived from the host name, operating-system identity, configured bind address, server port, online-mode setting and absolute plugin data-folder path. No external activation service or network call is made. Moving the server to another host, port or data-folder path requires a newly issued token.

1. Compile the offline helper with Java 21: \`javac tools/license/LicenseTool.java\`.
2. Generate a key pair: \`java -cp tools/license LicenseTool keygen legendaryshop-private.pem legendaryshop-public.pem\`.
3. Keep \`legendaryshop-private.pem\` offline, encrypted and outside Git. Never upload or commit it.
4. Copy the contents of \`legendaryshop-public.pem\` into \`license.public-key\`.
5. Issue a token: \`java -cp tools/license LicenseTool sign legendaryshop-private.pem "Customer Name" 2027-12-31 license.token\`. Use \`NEVER\` instead of a date only when issuing a perpetual license.
6. Copy the token string into \`license.token\`, set \`license.required: true\`, and rebuild the Premium artifact.

When \`license.required: false\`, Premium runs in developer mode so the project owner can test the features before configuring a production signing key. This is not a protected customer distribution mode. The token validates product, licensee, expiry and the target server fingerprint. The fingerprint is a practical copy-deterrent, not hardware attestation: a determined host administrator may spoof system identifiers, and a full server migration requires reissuing the license.

## Obfuscation and intellectual property

The Premium CI build uses ProGuard bytecode obfuscation and removes most useful debug metadata. The public plugin entry point, Bukkit event methods and resources are retained so the server can load the plugin correctly.

Obfuscation is a deterrent, not an absolute anti-decompilation guarantee. Java bytecode can still be inspected by a determined analyst. Copyright and licensing terms provide the legal protection; technical hardening only raises the effort required to copy or modify the compiled artifact. Do not publish the private signing key.

This repository is proprietary. Copyright © 2026 LegendaryShop Project. All rights reserved. No permission is granted to copy, modify, redistribute, sublicense or commercially exploit the source or compiled artifacts without prior written permission. Git hosting access is not a license to reuse the code.

## Server compatibility

- Java 21
- Paper 1.21.x
- Spigot 1.21.x
- Purpur 1.21.x
- Pufferfish 1.21.x
- Other Bukkit/Spigot-compatible 1.21.x distributions

Folia is not declared as supported. Its region-threaded execution model needs a separate implementation and runtime verification.

## Optional integrations

| Plugin | Purpose |
|---|---|
| Vault + economy provider | Money transactions and selling |
| XShards | Shards payments |
| PlaceholderAPI | Verify Shards balance |
| SmartSpawner | Spawner delivery |

The plugin can start without optional integrations. Related shop functions stay unavailable until the dependency is installed.

## Verification

GitHub Actions compiles and tests both editions against Spigot API snapshots 1.21, 1.21.1, 1.21.4 and 1.21.11 with Java 21. It publishes exactly two distribution JARs per successful workflow run: `LegendaryShop-1.0.0.jar` and `LegendaryShop-Pre1.0.0.jar`. Both distribution JARs are built once against the Spigot API 1.21 baseline; the other matrix jobs are compatibility checks only and do not publish duplicate version-specific JARs. The Premium distribution file is the ProGuard-obfuscated output renamed to the requested stable filename.

CI compilation and unit tests do not replace a live runtime smoke test on each server distribution. Before production release, test both JARs on a staging server with the exact Vault economy, XShards and SmartSpawner versions in use.

## Upgrade notes

- Existing category catalogs, item prices, sell prices, GUI titles, sounds and integration commands are retained.
- Legacy \`integrations.xshards.take-command\` remains accepted as a fallback.
- Standard JAR does not contain the Premium-only package.
- Premium analytics are stored in \`plugins/LegendaryShop/premium-data.yml\`.
- Both editions write transaction audit CSV records when enabled.
