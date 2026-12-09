---
name: neoforge-1211
description: Minecraft 1.21.1 NeoForge modding guidelines (Java 21, DeferredRegister, Mod/Game EventBus separation, ClientAccess dist safety, 1.21 data/resource paths, and Data Components).
---

# Minecraft NeoForge 1.21.1 Modding Skill

## 1. Environment & Stack
- **Target**: Minecraft `1.21.1` with **NeoForge** and **Java 21**.
- **Mod ID**: `frieren_magic` (`com.frieren.magic`).
- **Build & Verify**: Run `.\gradlew.bat build` in `C:\Users\adri1\Documents\FrierenMagic` after changes.

## 2. Registration & Event Bus
- Always use `DeferredRegister` (`DeferredRegister.Items`, `DeferredRegister.create(...)`) registered on `IEventBus`.
- **Mod Bus**: `RegisterPayloadHandlersEvent`, `FMLCommonSetupEvent`, `RegisterKeyMappingsEvent`, `RegisterMenuScreensEvent`.
- **Game Bus**: `@EventBusSubscriber(modid = FrierenMagic.MOD_ID)` for gameplay events (`ServerTickEvent`, `RegisterCommandsEvent`, `PlayerLoggedInEvent`).

## 3. Dedicated Server Safety (Client vs Common)
- Never reference `net.minecraft.client.*` classes directly inside common classes (such as `Item.use(...)` or `AonServerManager`) without guarding with `level.isClientSide` and routing through `ClientAccess`.
- Client-only event subscribers must use `value = Dist.CLIENT`.

## 4. Minecraft 1.21.1 Resource & Data Paths (Singular!)
- Recipes: `data/<modid>/recipe/*.json` (`"result": { "id": "...", "count": 1 }`)
- Advancements: `data/<modid>/advancement/*.json`
- Loot tables: `data/<modid>/loot_table/**/*.json`
- Models / Textures / Lang: `assets/<modid>/{models,textures,lang}/...`

## 5. Networking & Persistence
- Use `CustomPacketPayload` + `StreamCodec` registered via `PayloadRegistrar` (`playToClient` / `playToServer`) in `ModNetworking`.
- Use `AttachmentType` with `Codec` + `.copyOnDeath()` in `ModAttachments` for persistent per-player data (`ManaData`, `WizardProfileData`, `AonKnowledgeData`).
