# Arquitectura Técnica - Frieren Magic Mod

## 1. Identificación y Metadatos
* **Mod ID**: `frieren_magic`
* **Base Package**: `com.frieren.magic`
* **Loader**: NeoForge (Minecraft 1.21.1 / última generación con Data Components & Attachments)
* **Java Version**: 21 (vía `C:\Program Files\Java\jdk-21.0.12.1`)

## 2. Componentes Clave de NeoForge

### 2.1 Datos Persistentes del Jugador (Attachments)
* Utilizaremos la API moderna de **Attachments** de NeoForge (`AttachmentType`), reemplazando las antiguas Capabilities:
  * `MANA_DATA`:
    * `currentMana` (float)
    * `maxMana` (float)
    * `manaRegenRate` (float)
    * `isSuppressingMana` (boolean)
    * `activeCastTime` (int ticks)
    * `activeSpell` (ResourceLocation)
  * `LEARNED_SPELLS_DATA`:
    * Lista de `ResourceLocation` con los hechizos dominados por el jugador.

### 2.2 Red y Sincronización (Networking)
* Nueva API de redes de NeoForge con `CustomPacketPayload`:
  * **S2C (Server to Client)**:
    * `SyncManaPacket`: Sincroniza `currentMana`, `maxMana` y `isSuppressingMana` hacia el cliente para actualizar la barra del HUD.
    * `SpellCastFeedbackPacket`: Notifica al cliente sonidos, efectos de partículas y estado del casteo.
  * **C2S (Client to Server)**:
    * `StartCastPacket`: Notifica al servidor que el jugador comenzó a canalizar un hechizo seleccionado.
    * `ReleaseCastPacket`: Libera el hechizo canalizado según el tiempo de carga acumulado.
    * `ToggleConcealmentPacket`: Alterna la supresión de maná.

### 2.3 Registro de Contenido (DeferredRegister)
* `ModItems`: Báculos (`StaffItem`), Grimorios (`GrimoireItem`), Piezas de canalización.
* `ModSpells`: Registro extensible de hechizos con interfaz `Spell`.
* `ModEntities`: Proyectil de Zoltraak, Proyectil de Vollzanbel, Entidad del Escudo Defensivo.
* `ModParticles`: Partículas geométricas hexagonales, estela de maná, destello de Zoltraak.
* `ModSounds`: Efectos de sonido de concentración, liberación y colisión mágica.

## 3. Flujo de Trabajo para Subagentes (Worker Agents)
* Cuando asignemos trabajo a un subagente ligero (`flash` o `flash_lite`):
  1. Recibe la especificación exacta de la clase a implementar (ej. `ManaData.java` o `ZoltraakEntity.java`).
  2. Implementa el código sin necesidad de razonar sobre la arquitectura global.
  3. Ejecuta la verificación de compilación.
