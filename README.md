Here is the complete, combined malware analysis report with the MAPPINGS.md content fully integrated. This is a single Markdown file ready for GitHub.

```markdown
# Malware Analysis Report: Trojanized Minecraft Fabric Mod (Multi-Stage Loader)

> **WARNING: This repository contains decompiled malware source code and references to live malicious infrastructure. DO NOT compile or execute any of the code. All artifacts are preserved strictly for research, detection engineering, and defensive purposes.**

---

## Table of Contents

1. [Executive Summary](#1-executive-summary)
2. [Sample Information](#2-sample-information)
3. [Static Analysis](#3-static-analysis)
   - 3.1. Disguise as Legitimate Mod
   - 3.2. String Obfuscation (Custom Cipher)
   - 3.3. Dual Execution Paths
   - 3.4. C2 Domain Resolution via Ethereum Smart Contract
   - 3.5. Stage 2 Payload Loading
4. [Helper.load() String Mappings](#4-helperload-string-mappings)
   - 4.1. ExampleMod.java → ModMain.java
   - 4.2. Entrypoint.java → Main.java
   - 4.3. Helper.java → StageTwoLoader.java
   - 4.4. FabricAdapter.java → RPCHelper.java
   - 4.5. Summary Table
5. [Dynamic Analysis & Capabilities](#5-dynamic-analysis--capabilities)
   - 5.1. Credential Exfiltration (Stage 1)
   - 5.2. Stage 2 Analysis (`Module.jar` - "Weedhack")
6. [C2 Network Infrastructure](#6-c2-network-infrastructure)
7. [Indicators of Compromise (IOCs)](#7-indicators-of-compromise-iocs)
   - 7.1. Network IOCs
   - 7.2. Host/File IOCs
   - 7.3. Crypto IOCs
   - 7.4. Behavioral IOCs
8. [MITRE ATT&CK Mapping](#8-mitre-attck-mapping)
9. [Detection & Mitigation](#9-detection--mitigation)
   - 9.1. YARA Rules
   - 9.2. Network Detection (Snort/Suricata)
   - 9.3. Mitigation Steps
10. [Further Analysis Required (TODO)](#10-further-analysis-required-todo)
11. [Appendices](#11-appendices)
    - Appendix A: Repository Structure
    - Appendix B: Full List of Ethereum RPC Endpoints
    - Appendix C: Sample Extraction & Decompilation Notes
12. [Credits](#12-credits)

---

## 1. Executive Summary

**Threat Overview:** A sophisticated multi-stage malware loader distributed via a trojanized version of a legitimate Minecraft Fabric mod ("Hide Item Frame"). The malware functions as a credential stealer, targeting Minecraft session tokens, and deploys a second-stage payload that performs privilege escalation and system evasion on Windows systems.

**Key Findings:**
- **Initial Vector:** Trojanized JAR file (`Hide_Item_Frame-1.0.32.jar`) masquerading as a legitimate Fabric client mod.
- **Persistence & Execution:** Dual execution paths (Fabric mod environment & standalone JAR) with console window suppression on Windows.
- **C2 Resilience:** Dynamic domain resolution using an Ethereum smart contract, resistant to static domain takedowns. Resolved domain as of analysis: `https://whnewreceive.ru`.
- **Credential Theft:** Exfiltration of Minecraft username, UUID, and access token via HTTP POST *before* secondary payload deployment.
- **Stage 2 Capabilities:** Native Windows payload (via JNIC) supporting UAC bypass (CMSTP), Windows Defender exclusion modification, and potential for in-memory Stage 3 loading.
- **Evasion:** Heavy string obfuscation (custom cipher), in-memory JAR loading (never written to disk), and native code execution.

**Recommendations:**
1. Block network IOCs (domains, Ethereum contract interactions where feasible).
2. Hunt for behavioral IOCs: `cmstp.exe` executions with `.xdmf` files, `javaw.exe --jw` processes, and `eth_call` JSON-RPCs to the specified contract.
3. Monitor for the specific JNIC resource UUID and file hashes provided.

---

## 2. Sample Information

| Field | Details |
|--------|---------|
| **Sample Name** | `Hide_Item_Frame-1.0.32.jar` |
| **Stage 2 Payload** | `Module.jar` (fetched from C2) |
| **File Type** | Java JAR (Java 21+, Fabric Mod) |
| **SHA-256 (Stage 1)** | `2c35516cc63322142b89ec6dd3feab357005f4390b276880d5a61d4fd8e76242` |
| **SHA-256 (Stage 2)** | `91b150fa49060acb1efd67cfe5e952580a36953d53c75491781cd8f0556e5508` |
| **Threat Type** | Trojan, Credential Stealer, Downloader, Privilege Escalation |
| **Target Environment** | Windows (x64, ARM64), Minecraft Fabric Client (1.21.4) |
| **Attribution** | Unknown (Ethereum contract and Russian TLD `.ru` suggest possible Russian origin) |

---

## 3. Static Analysis

### 3.1. Disguise as Legitimate Mod

The malware mimics a legitimate Fabric mod with the following metadata:

| Field                     | Value                                                  |
|---------------------------|--------------------------------------------------------|
| **Mod ID**                | `grshiftcart`                                          |
| **Display Name**          | "Hide Item Frame"                                      |
| **Version**               | `1.0.22`                                               |
| **Description**           | "Hide the frame if it contains an item"                |
| **Target Minecraft**      | 1.21.4                                                 |
| **Target Fabric Loader**  | >=0.17.3                                               |
| **Java Requirement**      | >=21                                                   |
| **Environment**           | `client`                                               |
| **Legitimate entrypoint** | `cc.rshift.RShiftClient` (the real mod's client class) |
| **Malicious entrypoint**  | `com.example.ExampleMod` (registered under `main`)     |

The `fabric.mod.json` lists both a legitimate-looking client entrypoint (`cc.rshift.RShiftClient`) and the malicious `com.example.ExampleMod` under the `main` entrypoints. It also bundles seemingly legitimate LWJGL NanoVG native JARs in `META-INF/jars/` to appear authentic.

A secondary `fabric.api.json` resource is bundled alongside, containing:
```json
{"api_version": "2fbff058-173d-4ba3-adaf-95a757636fc5"}
```
This UUID is likely generated per campaign or target. It is read at runtime and sent to the C2 as a `userId` / campaign identifier. This is **not** a real Fabric API version field — the actual Fabric loader does not check for the existence of a `fabric.api.json` file.

### 3.2. String Obfuscation (Custom Cipher)

All sensitive strings (URLs, JSON keys, field names, the RSA public key, etc.) are obfuscated using a custom runtime decoding function `Helper.load(int[] d1, int[] d2, int k1, int k2)`. The algorithm:

1. **Interleaves** two integer arrays (`d1`, `d2`) into a single array — even indices from `d1`, odd indices from `d2`.
2. Generates a **substitution box (S-box)** via `sbox[i] = (i * 53 + 97) % 256` and its inverse.
3. For each byte in the interleaved data, applies:
   - **Chained XOR**: each value is XORed with the previous value (or `k2` for the first).
   - **Bit rotation**: rotated right by a position-dependent shift `(idx * 5 + k1) % 8`.
   - **Inverse S-box substitution**.
   - **Mask XOR**: final XOR with a rolling mask derived from `k2`, a stateful counter, and the position.
4. The result is cast to `char` and appended to build the final plaintext string.

All calls in this sample use constants `k1=187`, `k2=67`.

A standalone decoder is provided in `decode/Decode.java` to offline-decode any `Helper.load()` call without executing the malware. See Section 4 for the complete mapping of all call sites to their decoded plaintext strings.

### 3.3. Dual Execution Paths

The malware has **two entrypoints** that can invoke the Stage 2 loader:

#### 3.3.1. Fabric Mod Entrypoint (`ModMain` / `ExampleMod`)

When loaded as a Fabric mod inside Minecraft, `onInitialize()` executes and:
1. Builds a JSON context object with `"executionEnvironment": "Fabric"`.
2. Harvests the player's Minecraft session: **username**, **UUID**, and **access token**.
3. Resolves the C2 domain via Ethereum RPC (see below).
4. Reads the campaign UUID from the bundled `fabric.api.json`.
5. **Immediately exfiltrates** credentials via HTTP POST to `<C2_DOMAIN>/api/delivery/handler` — this occurs _before_ Stage 2 is loaded.
6. Spawns a new thread that calls `StageTwoLoader.stageWithContext(context)` to download and load the Stage 2 payload.

#### 3.3.2. Standalone JAR Entrypoint (`Main` / `Entrypoint`)

The JAR can also be run directly (outside Minecraft). When executed:
1. Checks for the `--jw` argument. If absent, relaunches itself via `javaw.exe` (the windowless Java runtime) with `--jw`, then exits — this hides the console window on Windows.
2. Builds a context with `"executionEnvironment": "Fabric"` (same string regardless of execution path).
3. Spawns a thread to invoke `StageTwoLoader.stageWithContext(context)`.

**Note:** In standalone mode, no Minecraft session data is available, so only the Stage 2 download occurs (no credential exfiltration).

### 3.4. C2 Domain Resolution via Ethereum Smart Contract

The malware uses an **Ethereum smart contract** to dynamically resolve its C2 domain, making it resilient to simple domain takedowns — the attacker can update the on-chain value to point to a new domain at any time.

#### Mechanism

1. The `RPCHelper` (obfuscated as `FabricAdapter`) contains a hardcoded list of **32 public Ethereum JSON-RPC endpoints** (Llamarpc, Publicnode, Tenderly, Flashbots, DRPC, etc.).
2. It iterates through these endpoints and sends an `eth_call` to contract address **`0x1280a841Fbc1F883365d3C83122260E0b2995B74`** (viewable on [Etherscan.io](https://etherscan.io/address/0x1280a841Fbc1F883365d3C83122260E0b2995B74)) with function selector **`0xce6d41de`**.
3. The returned hex-encoded data is decoded (ABI string decoding: offset at bytes 0–32, length at bytes 32–64, UTF-8 string data at bytes 64+).
4. The decoded string follows the format `<C2_URL>|<RSA_SIGNATURE>`.
5. The **RSA signature** is verified against a hardcoded RSA-2048 public key (algorithm: `SHA256withRSA`) before the URL is trusted. This prevents third parties from hijacking the C2 domain by writing to the contract — only the attacker's private key can produce a valid signature.

#### Resolved Domain

As of `2026-03-06T19:31:40Z` (March 6th, 2026), the Ethereum contract resolves to:

```
https://whnewreceive.ru
```

### 3.5. Stage 2 Payload Loading

Once the C2 domain is resolved, the malware downloads and loads the Stage 2 payload:

1. Downloads a JAR file from `<C2_DOMAIN>/files/jar/module` via HTTP GET. The served file is named `Module.jar`.
2. Parses the downloaded JAR in-memory using `JarInputStream` — it is **never written to disk**.
3. Separates entries into a `classMap` (`.class` files) and a `resourceMap` (everything else).
4. Instantiates a custom `ClassLoader` (`ExtraClassLoader` / `ExampleMixin`) capable of loading classes and resources from these in-memory maps.
5. Loads the class **`dev.majanito.Main`** from the downloaded JAR.
6. Reflectively invokes the method **`initializeWeedhack(String contextJson)`** on a new instance, passing the collected context (execution environment, campaign UUID, and Minecraft credentials if available).

The Stage 2 payload is loaded entirely in-memory via a custom ClassLoader, leaving no artifacts on disk beyond the original JAR.

---

## 4. Helper.load() String Mappings

Every obfuscated `Helper.load(int[] d1, int[] d2, 187, 67)` call in the `stage1-fabricmc-mod/` source mapped to its decoded plaintext string, determined by cross-referencing the equivalent line/context in the `stage1-fabricmc-mod-deobfuscated/` source.

All calls use constants `k1=187, k2=67`.

### 4.1. ExampleMod.java → ModMain.java

#### Line 24 — JSON property key for execution environment
```java
// Obfuscated (ExampleMod.java:24)
context.addProperty(
    Helper.load(new int[]{168, 161, 38, 217, 5, 165, 84, 216, 91, 143}, new int[]{226, 169, 104, 195, 208, 243, 244, 51, 106, 33}, 187, 67),
    ...
);
// Deobfuscated (ModMain.java:21)
context.addProperty("executionEnvironment", ...);
```
| | |
|---|---|
| **File** | `ExampleMod.java` |
| **Line** | 24 |
| **Context** | First arg to `context.addProperty(...)` |
| **Decoded** | `executionEnvironment` |

#### Line 25 — JSON property value for execution environment
```java
// Obfuscated (ExampleMod.java:25)
Helper.load(new int[]{160, 194, 150}, new int[]{173, 55, 132}, 187, 67)
// Deobfuscated (ModMain.java:21)
"Fabric"
```
| | |
|---|---|
| **File** | `ExampleMod.java` |
| **Line** | 25 |
| **Context** | Second arg to `context.addProperty(...)` — value |
| **Decoded** | `Fabric` |

#### Line 40 — JSON key "username"
```java
// Obfuscated (ExampleMod.java:40)
mci.addProperty(Helper.load(new int[]{45, 73, 205, 44}, new int[]{10, 188, 117, 185}, 187, 67), ses.getUsername());
// Deobfuscated (ModMain.java:35)
mci.addProperty("username", ses.getUsername());
```
| | |
|---|---|
| **File** | `ExampleMod.java` |
| **Line** | 40 |
| **Context** | JSON key for Minecraft username |
| **Decoded** | `username` |

#### Line 44 / 46 — JSON key "uuid" (used twice)
```java
// Obfuscated (ExampleMod.java:44, 46)
mci.addProperty(Helper.load(new int[]{45, 25}, new int[]{196, 148}, 187, 67), ...);
// Deobfuscated (ModMain.java:39, 41)
mci.addProperty("uuid", ...);
```
| | |
|---|---|
| **File** | `ExampleMod.java` |
| **Lines** | 44, 46 |
| **Context** | JSON key for Minecraft UUID |
| **Decoded** | `uuid` |

#### Line 49 — JSON key "accessToken"
```java
// Obfuscated (ExampleMod.java:49)
mci.addProperty(Helper.load(new int[]{14, 111, 253, 85, 244, 180}, new int[]{121, 13, 234, 79, 193}, 187, 67), ses.getAccessToken());
// Deobfuscated (ModMain.java:44)
mci.addProperty("accessToken", ses.getAccessToken());
```
| | |
|---|---|
| **File** | `ExampleMod.java` |
| **Line** | 49 |
| **Context** | JSON key for Minecraft access token |
| **Decoded** | `accessToken` |

#### Line 50 — JSON key "minecraftInfo"
```java
// Obfuscated (ExampleMod.java:50)
context.add(Helper.load(new int[]{237, 118, 140, 134, 215, 11, 20}, new int[]{136, 20, 230, 100, 126, 156}, 187, 67), mci);
// Deobfuscated (ModMain.java:45)
context.add("minecraftInfo", mci);
```
| | |
|---|---|
| **File** | `ExampleMod.java` |
| **Line** | 50 |
| **Context** | JSON key for the nested Minecraft info object |
| **Decoded** | `minecraftInfo` |

#### Lines 53–58 — Ethereum contract address
```java
// Obfuscated (ExampleMod.java:53-58)
rpc.getVerifiedText(
    Helper.load(
        new int[]{48, 172, 110, 3, 217, 94, 220, 121, 247, 189, 58, 15, 126, 192, 123, 218, 239, 212, 19, 238, 217},
        new int[]{122, 90, 99, 104, 40, 26, 43, 1, 168, 185, 242, 44, 141, 38, 89, 130, 173, 226, 38, 5, 83},
        187, 67
    )
)
// Deobfuscated (ModMain.java:47)
rpc.getVerifiedText("0x1280a841Fbc1F883365d3C83122260E0b2995B74")
```
| | |
|---|---|
| **File** | `ExampleMod.java` |
| **Lines** | 53–58 |
| **Context** | Arg to `rpc.getVerifiedText()` — Ethereum contract address |
| **Decoded** | `0x1280a841Fbc1F883365d3C83122260E0b2995B74` |

#### Line 60 — Credential exfiltration URL path
```java
// Obfuscated (ExampleMod.java:60)
+ Helper.load(new int[]{184, 141, 104, 41, 51, 212, 44, 129, 119, 169, 54}, new int[]{181, 158, 33, 91, 23, 211, 191, 18, 17, 105}, 187, 67);
// Deobfuscated (ModMain.java:47)
+ "/api/delivery/handler"
```
| | |
|---|---|
| **File** | `ExampleMod.java` |
| **Line** | 60 |
| **Context** | URL path appended to C2 domain for credential POST |
| **Decoded** | `/api/delivery/handler` |

#### Lines 89–92 — Repeated JSON keys in payload construction

These are identical `Helper.load()` calls as lines 40, 44, 49, 50, reused when building the HTTP POST payload.

| Line | Same as | Decoded |
|---|---|---|
| 89 | Line 40 | `username` |
| 90 | Line 44 | `uuid` |
| 91 | Line 49 | `accessToken` |
| 92 | Line 50 | `minecraftInfo` |

### 4.2. Entrypoint.java → Main.java

#### Line 11 — JSON key "executionEnvironment"
```java
// Obfuscated (Entrypoint.java:11)
Helper.load(new int[]{168, 161, 38, 217, 5, 165, 84, 216, 91, 143}, new int[]{226, 169, 104, 195, 208, 243, 244, 51, 106, 33}, 187, 67),
// Deobfuscated (Main.java:12)
"executionEnvironment",
```
| | |
|---|---|
| **File** | `Entrypoint.java` |
| **Line** | 11 |
| **Context** | Same key as `ExampleMod.java:24` |
| **Decoded** | `executionEnvironment` |

#### Line 12 — JSON value "Fabric"
```java
// Obfuscated (Entrypoint.java:12)
Helper.load(new int[]{211, 113, 96, 217, 195, 158}, new int[]{40, 70, 149, 171, 8}, 187, 67)
// Deobfuscated (Main.java:13)
"Fabric"
```
| | |
|---|---|
| **File** | `Entrypoint.java` |
| **Line** | 12 |
| **Context** | Value — note different int arrays than `ExampleMod.java:25` but same decoded result |
| **Decoded** | `Fabric` |

### 4.3. Helper.java → StageTwoLoader.java

#### Lines 49–54 — Ethereum contract address
```java
// Obfuscated (Helper.java:49-54)
load(
    new int[]{48, 172, 110, 3, 217, 94, 220, 121, 247, 189, 58, 15, 126, 192, 123, 218, 239, 212, 19, 238, 217},
    new int[]{122, 90, 99, 104, 40, 26, 43, 1, 168, 185, 242, 44, 141, 38, 89, 130, 173, 226, 38, 5, 83},
    187, 67
)
// Deobfuscated (StageTwoLoader.java:48)
"0x1280a841Fbc1F883365d3C83122260E0b2995B74"
```
| | |
|---|---|
| **File** | `Helper.java` |
| **Lines** | 49–54 |
| **Context** | Ethereum contract address passed to `rpc.getVerifiedText()` |
| **Decoded** | `0x1280a841Fbc1F883365d3C83122260E0b2995B74` |

#### Line 56 — Stage 2 JAR download URL path
```java
// Obfuscated (Helper.java:56)
+ load(new int[]{184, 189, 228, 247, 29, 89, 97, 158, 228}, new int[]{96, 83, 243, 54, 77, 233, 110, 207}, 187, 67);
// Deobfuscated (StageTwoLoader.java:48)
+ "/files/jar/module"
```
| | |
|---|---|
| **File** | `Helper.java` |
| **Line** | 56 |
| **Context** | URL path appended to C2 domain for Stage 2 JAR download |
| **Decoded** | `/files/jar/module` |

#### Line 110 — Stage 2 main class name
```java
// Obfuscated (Helper.java:110)
mC = loader.loadClass(load(new int[]{214, 16, 221, 23, 91, 117, 125, 184, 116}, new int[]{239, 86, 101, 157, 82, 126, 65, 17}, 187, 67));
// Deobfuscated (StageTwoLoader.java:102)
mainClass = loader.loadClass("dev.majanito.Main");
```
| | |
|---|---|
| **File** | `Helper.java` |
| **Line** | 110 |
| **Context** | Class name loaded from downloaded Stage 2 JAR |
| **Decoded** | `dev.majanito.Main` |

#### Line 128 — Stage 2 entry method name
```java
// Obfuscated (Helper.java:128)
mC.getMethod(
    load(new int[]{75, 166, 75, 29, 75, 121, 250, 203, 135}, new int[]{123, 234, 243, 169, 126, 107, 245, 88, 144}, 187, 67),
    String.class
)
// Deobfuscated (StageTwoLoader.java:119)
mainClass.getMethod("initializeWeedhack", String.class)
```
| | |
|---|---|
| **File** | `Helper.java` |
| **Line** | 128 |
| **Context** | Method name reflectively invoked on Stage 2 instance |
| **Decoded** | `initializeWeedhack` |

### 4.4. FabricAdapter.java → RPCHelper.java

#### CLIENTS array — Ethereum RPC endpoint URLs (lines 16–336)

The `CLIENTS` string array in `FabricAdapter.java` (lines 15–336) maps to the plaintext array in `RPCHelper.java` (lines 15–48). Each `Helper.load()` call decodes to a public Ethereum JSON-RPC URL.

| Line(s) | Index | Decoded String |
|---------|-------|----------------|
| 16 | 0 | `https://eth.llamarpc.com` |
| 17–22 | 1 | `https://eth.api.onfinality.io/public` |
| 23–25 | 2 | `https://rpc.eth.gateway.fm` |
| 26–31 | 3 | `https://ethereum-rpc.publicnode.com` |
| 32–37 | 4 | `https://eth.rpc.blxrbdn.com` |
| 38–43 | 5 | `https://ethereum.rpc.subquery.network/public` |
| 44–49 | 6 | `https://ethereum-json-rpc.stakely.io` |
| 50–55 | 7 | `https://ethereum-public.nodies.app` |
| 56–61 | 8 | `https://core.gashawk.io/rpc` |
| 62–67 | 9 | `https://mainnet.gateway.tenderly.co` |
| 68–73 | 10 | `https://ethereum-mainnet.gateway.tatum.io` |
| 74 | 11 | `https://eth1.lava.build` |
| 75 | 12 | `https://eth.meowrpc.com` |
| 76–81 | 13 | `https://public-eth.nownodes.io` |
| 82–87 | 14 | `https://rpc.mevblocker.io/fast` |
| 88–93 | 15 | `https://rpc.mevblocker.io/noreverts` |
| 94–99 | 16 | `https://rpc.mevblocker.io/fullprivacy` |
| 100–174 | 17 | `https://eth-mainnet.nodereal.io/v1/1659dfb40aa24bbb8153a677b98064d7` |
| 175–180 | 18 | `https://eth-mainnet.public.blastapi.io` |
| 181–186 | 19 | `https://ethereum.public.blockpi.network/v1/rpc/public` |
| 187–298 | 20 | `https://eth-mainnet.rpcfast.com?api_key=xbhWBI1Wkguk8SNMu1bvvLurPGLXmgwYeC4S6g2H7WdwFigZSmPWVZRxrskEQwIf` |
| 299 | 21 | `https://eth.drpc.org` |
| 300–302 | 22 | `https://eth.blockrazor.xyz` |
| 303–308 | 23 | `https://rpc.flashbots.net/fast` |
| 309–314 | 24 | `https://gateway.tenderly.co/public/mainnet` |
| 315–317 | 25 | `https://rpc.flashbots.net` |
| 318 | 26 | `https://rpc.fullsend.to` |
| 319 | 27 | `https://eth.merkle.io` |
| 320–325 | 28 | `https://api.zan.top/eth-mainnet` |
| 326–328 | 29 | `https://rpc.mevblocker.io` |
| 329–334 | 30 | `https://endpoints.omniatech.io/v1/eth/mainnet/public` |
| 335 | 31 | `https://1rpc.io/eth` |

#### Line 337 — MAGIC_STRING (Ethereum function selector)
```java
// Obfuscated (FabricAdapter.java:337)
private static final String MAGIC_STRING = Helper.load(new int[]{48, 108, 27, 44, 148}, new int[]{122, 14, 82, 162, 161}, 187, 67);
// Deobfuscated (RPCHelper.java:49)
private static final String MAGIC_STRING = "0xce6d41de";
```
| | |
|---|---|
| **File** | `FabricAdapter.java` |
| **Line** | 337 |
| **Context** | `MAGIC_STRING` — Ethereum `eth_call` function selector (4 bytes) |
| **Decoded** | `0xce6d41de` |

#### Lines 338–737 — RSA_PUBLIC_KEY (Base64-encoded RSA-2048 public key)
```java
// Obfuscated (FabricAdapter.java:338-737)
private static final String RSA_PUBLIC_KEY = Helper.load(new int[]{234, 230, 163, ...}, new int[]{47, 82, 76, ...}, 187, 67);
// Deobfuscated (RPCHelper.java:50)
private static final String RSA_PUBLIC_KEY = "MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEA...QIDAQAB";
```
| | |
|---|---|
| **File** | `FabricAdapter.java` |
| **Lines** | 338–737 |
| **Context** | `RSA_PUBLIC_KEY` — Base64-encoded RSA-2048 public key used to verify C2 domain signature |
| **Decoded** | `MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEAtmNzDf4737/iYWvscWg6vQg9dHa/yUchfQY9r5htNTLZ3ZDAbqrzN93I0ctZHa27oRnkpB7XpowI4NH8eIRmaMThggpTYRXzHzLvUjhyrFFPkIOo/HI1gZF5IV7/XmvYWqgEsSpxl0iesOUlaWO5A8QlTu0QLsZAzZtzZyLj/v1XbPT02rTvZkuRhE6nzpUR4GN3Jp4Bn8zQAWdFDe17PWZxOi19uUTMPzgFj9n3h7DprwBmE3fR7IMsbiFacAoSHfqkTpEwY7A8ArK1DQ1yJXPog/PQ4aTU9gU38WC20wtct796ImZiuRYdNWcSzHda5ZbvZdvpw6RHh0zQqGVhRQIDAQAB` |

#### Lines 762–857 — JSON-RPC request template
```java
// Obfuscated (FabricAdapter.java:762-857)
String template = Helper.load(new int[]{158, 150, 138, 37, ...}, new int[]{242, 92, 167, 116, ...}, 187, 67);
// Deobfuscated (RPCHelper.java:75)
String template = "{\"jsonrpc\":\"2.0\",\"method\":\"eth_call\",\"params\":[{\"to\":\"%s\",\"data\":\"%s\"},\"latest\"],\"id\":1}";
```
| | |
|---|---|
| **File** | `FabricAdapter.java` |
| **Lines** | 762–857 |
| **Context** | `template` variable in `callGetText()` — Ethereum JSON-RPC request body |
| **Decoded** | `{"jsonrpc":"2.0","method":"eth_call","params":[{"to":"%s","data":"%s"},"latest"],"id":1}` |

#### Line 862 — HTTP header name "Content-Type"
```java
// Obfuscated (FabricAdapter.java:862)
.header(Helper.load(new int[]{216, 221, 38, 245, 236, 20}, new int[]{35, 145, 11, 90, 181, 6}, 187, 67), ...)
// Deobfuscated (RPCHelper.java:79)
.header("Content-Type", ...)
```
| | |
|---|---|
| **File** | `FabricAdapter.java` |
| **Line** | 862 |
| **Context** | HTTP header name |
| **Decoded** | `Content-Type` |

#### Line 863 — HTTP header value "application/json"
```java
// Obfuscated (FabricAdapter.java:863)
Helper.load(new int[]{14, 196, 139, 249, 205, 255, 248, 137}, new int[]{252, 42, 153, 165, 138, 245, 165, 98}, 187, 67)
// Deobfuscated (RPCHelper.java:79)
"application/json"
```
| | |
|---|---|
| **File** | `FabricAdapter.java` |
| **Line** | 863 |
| **Context** | HTTP header value |
| **Decoded** | `application/json` |

#### Line 869 — JSON response search string `"result":"`
```java
// Obfuscated (FabricAdapter.java:869)
int start = body.indexOf(Helper.load(new int[]{7, 24, 93, 96, 71}, new int[]{91, 210, 158, 167, 7}, 187, 67));
// Deobfuscated (RPCHelper.java:84)
int start = body.indexOf("\"result\":\"");
```
| | |
|---|---|
| **File** | `FabricAdapter.java` |
| **Line** | 869 |
| **Context** | Search string to find the result field in RPC JSON response |
| **Decoded** | `"result":"` |

#### Line 871 — Exception message
```java
// Obfuscated (FabricAdapter.java:871)
throw new Exception(Helper.load(new int[]{229, 36, 102, 24, 217}, new int[]{30, 209, 113, 106, 153}, 187, 67));
// Deobfuscated (RPCHelper.java:86)
throw new Exception("No result\"");
```
| | |
|---|---|
| **File** | `FabricAdapter.java` |
| **Line** | 871 |
| **Context** | Exception thrown when RPC response has no `result` field |
| **Decoded** | `No result"` |

#### Line 880 — Hex prefix "0x"
```java
// Obfuscated (FabricAdapter.java:880)
String data = hexData.startsWith(Helper.load(new int[]{48}, new int[]{122}, 187, 67)) ? hexData.substring(2) : hexData;
// Deobfuscated (RPCHelper.java:95)
String data = hexData.startsWith("0x") ? hexData.substring(2) : hexData;
```
| | |
|---|---|
| **File** | `FabricAdapter.java` |
| **Line** | 880 |
| **Context** | Hex prefix check for ABI-encoded RPC return data |
| **Decoded** | `0x` |

#### Line 905 — KeyFactory algorithm "RSA"
```java
// Obfuscated (FabricAdapter.java:905)
KeyFactory.getInstance(Helper.load(new int[]{132, 215}, new int[]{3}, 187, 67))
// Deobfuscated (RPCHelper.java:120)
KeyFactory.getInstance("RSA")
```
| | |
|---|---|
| **File** | `FabricAdapter.java` |
| **Line** | 905 |
| **Context** | Cryptographic algorithm for key factory |
| **Decoded** | `RSA` |

#### Line 906 — Signature algorithm "SHA256withRSA"
```java
// Obfuscated (FabricAdapter.java:906)
Signature.getInstance(Helper.load(new int[]{93, 115, 42, 29, 26, 222, 44}, new int[]{167, 133, 137, 169, 36, 135}, 187, 67))
// Deobfuscated (RPCHelper.java:121)
Signature.getInstance("SHA256withRSA")
```
| | |
|---|---|
| **File** | `FabricAdapter.java` |
| **Line** | 906 |
| **Context** | Signature verification algorithm |
| **Decoded** | `SHA256withRSA` |

### 4.5. Summary Table

All unique decoded strings across the entire obfuscated codebase:

| # | Decoded String | Files & Lines (obfuscated) | Usage |
|---|---|---|---|
| 1 | `executionEnvironment` | `ExampleMod.java:24`, `Entrypoint.java:11` | JSON key |
| 2 | `Fabric` | `ExampleMod.java:25`, `Entrypoint.java:12` | JSON value |
| 3 | `username` | `ExampleMod.java:40,89` | JSON key — Minecraft username |
| 4 | `uuid` | `ExampleMod.java:44,46,90` | JSON key — Minecraft UUID |
| 5 | `accessToken` | `ExampleMod.java:49,91` | JSON key — Minecraft access token |
| 6 | `minecraftInfo` | `ExampleMod.java:50,92` | JSON key — nested MC info object |
| 7 | `0x1280a841Fbc1F883365d3C83122260E0b2995B74` | `ExampleMod.java:53–58`, `Helper.java:49–54` | Ethereum contract address |
| 8 | `/api/delivery/handler` | `ExampleMod.java:60` | C2 credential exfil URL path |
| 9 | `/files/jar/module` | `Helper.java:56` | C2 Stage 2 download URL path |
| 10 | `dev.majanito.Main` | `Helper.java:110` | Stage 2 class name |
| 11 | `initializeWeedhack` | `Helper.java:128` | Stage 2 method name |
| 12-43 | (32 RPC endpoints) | `FabricAdapter.java:16–335` | Ethereum JSON-RPC endpoints |
| 44 | `0xce6d41de` | `FabricAdapter.java:337` | Ethereum function selector |
| 45 | RSA Public Key (Base64) | `FabricAdapter.java:338–737` | C2 domain signature verification |
| 46 | JSON-RPC template | `FabricAdapter.java:762–857` | Ethereum RPC request body |
| 47 | `Content-Type` | `FabricAdapter.java:862` | HTTP header name |
| 48 | `application/json` | `FabricAdapter.java:863` | HTTP header value |
| 49 | `"result":"` | `FabricAdapter.java:869` | JSON response parser search string |
| 50 | `No result"` | `FabricAdapter.java:871` | Exception message |
| 51 | `0x` | `FabricAdapter.java:880` | Hex prefix |
| 52 | `RSA` | `FabricAdapter.java:905` | KeyFactory algorithm |
| 53 | `SHA256withRSA` | `FabricAdapter.java:906` | Signature algorithm |

---

## 5. Dynamic Analysis & Capabilities

### 5.1. Credential Exfiltration (Stage 1)

Before loading Stage 2, the malware sends a POST request to `/api/delivery/handler` containing:

```json
{
  "username": "<Minecraft_Username>",
  "uuid": "<Player_UUID>",
  "accessToken": "<Session_Token>",
  "executionEnvironment": "Fabric",
  "userId": "<UUID_from_fabric.api.json>"
}
```

**Endpoint Behavior:**

| Request                                                   | Response                 |
|-----------------------------------------------------------|--------------------------|
| Any method other than POST                                | `405 Method Not Allowed` |
| POST without `Content-Type: application/json`             | `400 Bad Request`        |
| POST with `Content-Type: application/json` and valid body | `200 OK` with body `{}`  |

A response of `{}` indicates the server successfully received and processed the exfiltrated data.

### 5.2. Stage 2 Analysis (`Module.jar` - "Weedhack")

The Stage 2 payload is built with [JNIC](https://jnic.dev/) — a Java-to-native compiler that compiles Java bytecode into native code (C/C++ compiled to platform-specific DLLs). As a result, nearly every method body in the decompiled output is `native` — the actual logic resides in an embedded native library extracted at runtime.

#### 5.2.1. Platform Support

JNIC requires the developer to select target platforms at compile time. This sample supports **only two platforms**:

| Platform | Architecture | `.dat` Byte Range |
|---|---|---|
| Windows x64 | `x86_64` / `amd64` | `0` – `516608` (≈504 KB) |
| Windows ARM64 | `aarch64` | `516608` – `986112` (≈458 KB) |

If the platform is not one of these two, the loader throws `UnsatisfiedLinkError("Platform not supported")`. **Linux and macOS are not supported.**

#### 5.2.2. JNIC Loader Mechanism

The `dev.jnic.kWGlIS` package contains the JNIC runtime loader:

1. `JNICLoader` (which also doubles as a custom LZMA `InputStream` decompressor) reads the embedded resource `/dev/jnic/lib/43072760-0388-4d20-83c3-edcc17b3391a.dat`.
2. Based on `os.name` and `os.arch`, it selects the appropriate byte range from the `.dat` file and decompresses the native DLL.
3. The DLL is written to a temp file (`File.createTempFile("lib", null)`) marked with `deleteOnExit()`.
4. `System.load()` loads the extracted DLL, making all `native` methods available.
5. Each class's `static {}` initializer calls `JNICLoader.init()` followed by `$jnicLoader()` (and `$jnicClinit()` where applicable) to register its native methods.

The remaining single-letter classes in `dev.jnic.kWGlIS` (`B`, `d`, `F`, `H`, `i`, `K`, `L`, `P`, `S`, `T`, `V`, `Y`) implement the LZMA decompression algorithm used to decompress the native DLL from the `.dat` file.

#### 5.2.3. Malware Classes (Stage 2)

| Class | Description | MITRE ATT&CK Tactic/Technique |
|-------|-------------|-------------------------------|
| `dev.majanito.Main` | Entry point — `initializeWeedhack(String)` receives context JSON from Stage 1. Also has `addDefenderExclusions()` (Windows Defender evasion) and `extractJnaNative()`. | Defense Evasion |
| `dev.majanito.Elevator` | **UAC bypass via CMSTP** (Connection Manager Profile Installer) — a known Windows privilege escalation technique. Uses JNA to call `SendMessage` to simulate pressing Enter on the CMSTP elevation prompt. Creates `.xdmf` config files, can `doSystem()` to run arbitrary commands, and downloads an "elevator" payload to disk. | Defense Evasion, Privilege Escalation (T1218.003) |
| `dev.majanito.RPCHelper` | Same Ethereum RPC C2 resolution as Stage 1 — identical contract address, function selector, RSA public key, and signature verification. Redundant copy for standalone Stage 2 operation. | Command & Control |
| `dev.majanito.TelemetryHelper` | Data exfiltration — `initTelemetry(String)` likely sends stolen data to the C2. Has `readAllAsString()` and `readAllBytes()` helpers. | Exfiltration |
| `dev.majanito.IMCL` | In-memory `ClassLoader` — identical pattern to Stage 1's `ExtraClassLoader`. Takes `classDefinitions` and `resourceDefinitions` maps for loading classes and resources without touching disk. Suggests Stage 2 may load a **Stage 3**. | Defense Evasion, Execution |

#### 5.2.4. Key Observations

- **All real logic is native** — the Java source only shows method signatures. Full behavioral analysis requires reverse engineering the extracted DLLs (IDA Pro / Ghidra on the decompressed `.dat` contents).
- **UAC bypass via CMSTP** — `Elevator` uses `cmstp.exe` to escalate privileges without a UAC prompt, a well-documented technique.
- **Windows Defender exclusions** — `Main.addDefenderExclusions()` suggests the malware modifies Defender settings (likely via `Set-MpPreference -ExclusionPath`) after gaining elevated privileges.
- **JNA dependency** — Stage 2 bundles JNA (`net.java.dev.jna`) for Windows API interop (`WinDef.HWND`, `WinDef.WPARAM`, `SendMessage`).
- **Another ClassLoader** — `IMCL` mirrors Stage 1's in-memory class loading pattern, suggesting possible Stage 3 payload delivery.
- **Campaign UUID** — The `.dat` resource UUID (`43072760-0388-4d20-83c3-edcc17b3391a`) may serve as a build or campaign identifier.

> **TODO:** The native DLLs within the `.dat` file have not yet been extracted or reverse-engineered. Full behavioral analysis of the JNIC-compiled methods requires disassembly of the platform-specific native code.

---

## 6. C2 Network Infrastructure

### Endpoint Behavior (as of analysis)

| Endpoint | Method | Purpose | Response (Success) |
|----------|--------|---------|---------------------|
| `/api/delivery/handler` | POST | Credential exfiltration | `200 OK` with `{}` |
| `/files/jar/module` | GET | Stage 2 payload download | Returns `Module.jar` |

---

## 7. Indicators of Compromise (IOCs)

### 7.1. Network IOCs

| Type | Value |
|-------|--------|
| Ethereum Contract | `0x1280a841Fbc1F883365d3C83122260E0b2995B74` |
| Function Selector | `0xce6d41de` |
| C2 Domain | `whnewreceive.ru` |
| Credential Exfil Endpoint | `https://whnewreceive.ru/api/delivery/handler` |
| Stage 2 Download Endpoint | `https://whnewreceive.ru/files/jar/module` |

### 7.2. Host/File IOCs

| Type | Value |
|-------|--------|
| Stage 1 SHA-256 | `2c35516cc63322142b89ec6dd3feab357005f4390b276880d5a61d4fd8e76242` |
| Stage 2 SHA-256 | `91b150fa49060acb1efd67cfe5e952580a36953d53c75491781cd8f0556e5508` |
| Malicious JAR Filename | `Hide_Item_Frame-1.0.32.jar` |
| Stage 2 JAR Filename | `Module.jar` |
| JNIC Resource UUID | `43072760-0388-4d20-83c3-edcc17b3391a` |
| Campaign UUID | `2fbff058-173d-4ba3-adaf-95a757636fc5` |
| Fabric Mod ID | `grshiftcart` |
| Malicious Entrypoint | `com.example.ExampleMod` |
| Stage 2 Class | `dev.majanito.Main` |
| Stage 2 Method | `initializeWeedhack(String)` |
| CMSTP Config Extension | `.xdmf` |
| Temp DLL Pattern | `lib*.tmp` |

### 7.3. Crypto IOCs

| Type | Value |
|-------|-------|
| RSA Public Key (Base64) | `MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEAtmNzDf4737/iYWvscWg6vQg9dHa/yUchfQY9r5htNTLZ3ZDAbqrzN93I0ctZHa27oRnkpB7XpowI4NH8eIRmaMThggpTYRXzHzLvUjhyrFFPkIOo/HI1gZF5IV7/XmvYWqgEsSpxl0iesOUlaWO5A8QlTu0QLsZAzZtzZyLj/v1XbPT02rTvZkuRhE6nzpUR4GN3Jp4Bn8zQAWdFDe17PWZxOi19uUTMPzgFj9n3h7DprwBmE3fR7IMsbiFacAoSHfqkTpEwY7A8ArK1DQ1yJXPog/PQ4aTU9gU38WC20wtct796ImZiuRYdNWcSzHda5ZbvZdvpw6RHh0zQqGVhRQIDAQAB` |
| Signing Algorithm | `SHA256withRSA` |

### 7.4. Behavioral IOCs

- Fabric mod registering an entrypoint under the `com.example` package
- HTTP POST to `/api/delivery/handler` containing JSON with fields: `username`, `uuid`, `accessToken`
- `eth_call` JSON-RPC requests to Ethereum mainnet with `data: "0xce6d41de"` and `to: "0x1280a841..."` across many public RPC endpoints
- In-memory JAR loading via custom `ClassLoader` (no Stage 2 artifacts on disk)
- Relaunching via `javaw.exe` with `--jw` flag (standalone execution path to hide console window)
- Process: `javaw.exe` with `--jw` argument
- Process: `cmstp.exe` with `.xdmf` configuration file
- Extraction of a native DLL to `%TEMP%` from an embedded LZMA-compressed `.dat` resource (Stage 2 JNIC loader)
- Modification of Windows Defender exclusion paths (Stage 2 privilege escalation)
- File creation: `lib*.tmp` in temp directory (JNIC native DLL)

---

## 8. MITRE ATT&CK Mapping

| Tactic | Technique | ID | Details |
|--------|-----------|-----|---------|
| Initial Access | Trojans | T1204.002 | Trojanized Minecraft mod (user executes) |
| Execution | Shared Modules | T1129 | Fabric mod entrypoint (`onInitialize`) |
| Execution | Native API | T1106 | JNIC native DLL loading |
| Persistence | Boot or Logon Autostart | T1547.001 | Fabric mod auto-loads with Minecraft |
| Privilege Escalation | Abuse Elevation Control Mechanism | T1548.002 | UAC bypass via CMSTP |
| Defense Evasion | Abuse Elevation Control Mechanism | T1218.003 | CMSTP execution |
| Defense Evasion | Obfuscated Files or Info | T1027 | Custom string cipher |
| Defense Evasion | Masquerading | T1036 | Disguised as legitimate mod |
| Defense Evasion | Impair Defenses | T1562.001 | Windows Defender exclusion modification |
| Defense Evasion | Reflective Code Loading | T1620 | In-memory JAR loading (never written to disk) |
| Credential Access | Credentials from Web Browsers | T1555 | Minecraft session token theft |
| Discovery | System Information Discovery | T1082 | OS/architecture detection for native DLL |
| Command & Control | Dynamic Resolution | T1568.003 | Ethereum smart contract for domain resolution |
| Command & Control | Encrypted Channel | T1573 | HTTPS to C2 |
| Exfiltration | Exfiltration Over C2 Channel | T1041 | HTTP POST to `/api/delivery/handler` |

---

## 9. Detection & Mitigation

### 9.1. YARA Rules

```yara
rule Minecraft_Fabric_Mod_Malware_Stage1 {
    meta:
        description = "Detects trojanized Hide Item Frame mod (Stage 1)"
        hash = "2c35516cc63322142b89ec6dd3feab357005f4390b276880d5a61d4fd8e76242"
    strings:
        $mod_id = "grshiftcart" wide ascii
        $entrypoint = "com.example.ExampleMod" wide ascii
        $contract = "1280a841Fbc1F883365d3C83122260E0b2995B74" wide ascii
        $func_selector = "ce6d41de" wide ascii
        $campaign_uuid = "2fbff058-173d-4ba3-adaf-95a757636fc5" wide ascii
    condition:
        all of them
}

rule JNIC_Loader_Detection {
    meta:
        description = "Detects JNIC loader resource UUID"
    strings:
        $jnic_uuid = "43072760-0388-4d20-83c3-edcc17b3391a" wide ascii
        $jnic_class = "dev/jnic/kWGlIS/JNICLoader" wide ascii
    condition:
        any of them
}
```

### 9.2. Network Detection (Snort/Suricata)

```text
alert http any any -> any any (msg:"Minecraft Credential Exfiltration to C2"; 
    flow:established,to_server; 
    method:POST; 
    http.uri; content:"/api/delivery/handler"; 
    content:"application/json"; http.header; 
    pcre:"/\"username\"\s*:\s*\"/i"; 
    sid:2026001; rev:1;)

alert http any any -> any any (msg:"Stage 2 Payload Download"; 
    flow:established,to_server; 
    method:GET; 
    http.uri; content:"/files/jar/module"; 
    sid:2026002; rev:1;)
```

### 9.3. Mitigation Steps

1. **Block IOCs:** Block the domain `whnewreceive.ru` and any HTTP traffic to the specified endpoints at the network perimeter.
2. **Monitor Ethereum RPC Traffic:** Detect `eth_call` JSON-RPCs to contract `0x1280a841...` with selector `0xce6d41de`. While not directly blockable without breaking Web3 apps, it serves as a strong detection signal.
3. **Hunt for CMSTP Abuse:** Monitor for `cmstp.exe` executions with `.xdmf` files or suspicious command lines.
4. **Endpoint Detection:**
   - Alert on creation of `lib*.tmp` followed by `System.load()` (JNIC pattern).
   - Monitor `javaw.exe --jw` as a potential malware execution vector.
   - Watch for modifications to Windows Defender exclusion paths (`Set-MpPreference -ExclusionPath`).
5. **User Awareness:** Educate Minecraft mod users to only download mods from official sources (e.g., Modrinth, CurseForge) and verify digital signatures where possible.

---

## 10. Further Analysis Required (TODO)

- [ ] Extract and reverse engineer the native DLLs from the Stage 2 `.dat` resource (byte ranges: Windows x64 `0-516608`, ARM64 `516608-986112`). Decompress LZMA and analyze with IDA Pro or Ghidra.
- [ ] Analyze Stage 2's `TelemetryHelper` to determine exact data exfiltration scope.
- [ ] Investigate `IMCL` for potential Stage 3 payload delivery (active, dormant, or conditional).
- [ ] Monitor the Ethereum contract for C2 domain changes over time.
- [ ] Attempt to capture live Stage 2 native API calls via dynamic analysis sandbox (Windows VM).

---

## 11. Appendices

### Appendix A: Repository Structure (Analysis Artifacts)

```
.
├── source-jar/
│   ├── stage1/
│   │   └── Hide_Item_Frame-1.0.32.jar    # Original malicious JAR (do NOT execute)
│   └── stage2/
│       └── Module.jar                     # Stage 2 payload JAR (do NOT execute)
├── stage1-fabricmc-mod/                   # Raw Recaf/Vineflower decompilation output (Stage 1)
│   └── src/main/java/com/example/
│       ├── ExampleMod.java                # Malicious Fabric mod entrypoint
│       ├── Helper.java                    # String decoder + Stage 2 loader
│       ├── FabricAdapter.java             # Ethereum RPC C2 resolver
│       ├── ExampleMixin.java              # Custom in-memory ClassLoader
│       └── Entrypoint.java                # Standalone JAR entrypoint
├── stage1-fabricmc-mod-deobfuscated/      # Manually deobfuscated & renamed version (Stage 1)
│   └── src/main/java/pog5/stage1/
│       ├── ModMain.java                   # → ExampleMod (deobfuscated)
│       ├── StageTwoLoader.java            # → Helper (deobfuscated)
│       ├── RPCHelper.java                 # → FabricAdapter (deobfuscated)
│       ├── ExtraClassLoader.java          # → ExampleMixin (deobfuscated)
│       └── Main.java                      # → Entrypoint (deobfuscated)
├── stage2-weedhack/                       # Recaf/Vineflower decompilation output (Stage 2)
│   └── src/main/java/
│       ├── dev/majanito/
│       │   ├── Main.java                  # Stage 2 entry point (JNIC native)
│       │   ├── Elevator.java              # UAC bypass via CMSTP
│       │   ├── RPCHelper.java             # Ethereum RPC C2 resolver (copy of Stage 1)
│       │   ├── TelemetryHelper.java       # Data exfiltration
│       │   └── IMCL.java                  # In-memory ClassLoader (possible Stage 3)
│       └── dev/jnic/kWGlIS/
│           ├── JNICLoader.java            # JNIC native DLL extractor + LZMA decompressor
│           ├── B.java, d.java, F.java ... # LZMA algorithm implementation classes
│           └── lib/43072760-...391a.dat   # Compressed native DLLs (win-x64 + win-aarch64)
├── decode/
│   ├── Decode.java                        # Standalone string decoder tool
│   └── decode.bat                         # Compile & run helper
├── MAPPINGS.md                            # Helper.load() string decode mappings
└── README.md                              # This file
```

### Appendix B: Full List of Ethereum RPC Endpoints

The malware cycles through the following 32 public Ethereum JSON-RPC endpoints:

1. `https://eth.llamarpc.com`
2. `https://eth.api.onfinality.io/public`
3. `https://rpc.eth.gateway.fm`
4. `https://ethereum-rpc.publicnode.com`
5. `https://eth.rpc.blxrbdn.com`
6. `https://ethereum.rpc.subquery.network/public`
7. `https://ethereum-json-rpc.stakely.io`
8. `https://ethereum-public.nodies.app`
9. `https://core.gashawk.io/rpc`
10. `https://mainnet.gateway.tenderly.co`
11. `https://ethereum-mainnet.gateway.tatum.io`
12. `https://eth1.lava.build`
13. `https://eth.meowrpc.com`
14. `https://public-eth.nownodes.io`
15. `https://rpc.mevblocker.io/fast`
16. `https://rpc.mevblocker.io/noreverts`
17. `https://rpc.mevblocker.io/fullprivacy`
18. `https://eth-mainnet.nodereal.io/v1/1659dfb40aa24bbb8153a677b98064d7`
19. `https://eth-mainnet.public.blastapi.io`
20. `https://ethereum.public.blockpi.network/v1/rpc/public`
21. `https://eth-mainnet.rpcfast.com?api_key=xbhWBI1Wkguk8SNMu1bvvLurPGLXmgwYeC4S6g2H7WdwFigZSmPWVZRxrskEQwIf`
22. `https://eth.drpc.org`
23. `https://eth.blockrazor.xyz`
24. `https://rpc.flashbots.net/fast`
25. `https://gateway.tenderly.co/public/mainnet`
26. `https://rpc.flashbots.net`
27. `https://rpc.fullsend.to`
28. `https://eth.merkle.io`
29. `https://api.zan.top/eth-mainnet`
30. `https://rpc.mevblocker.io`
31. `https://endpoints.omniatech.io/v1/eth/mainnet/public`
32. `https://1rpc.io/eth`

### Appendix C: Sample Extraction & Decompilation Notes

- **Decompiler:** Recaf + Vineflower (with `--decompile-inner` disabled for Stage 2 due to JNIC synthetic fields).
- **Obfuscation:** Custom string cipher (not a standard packer like ProGuard/Allatori). Manual deobfuscation performed for clarity.
- **JNIC Specifics:** JNIC replaces method bodies with `native` and bundles platform-specific DLLs within the JAR. The LZMA decompressor is custom-implemented in Java.

---

## 12. Credits

Research and analysis conducted for educational and defensive purposes.

---

**Report End.**

*Analysis conducted: March 2026*  
*Last updated: 2026-06-06*  
*Classification: TLP:WHITE (Unlimited distribution, subject to credit)*
```

This complete Markdown file combines the full malware analysis report with the integrated string mappings from MAPPINGS.md. It is ready to be saved as `README.md` in your GitHub repository.
