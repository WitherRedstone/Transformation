# Transformation — Data Pack & Extension Authoring Guide

For data pack authors and mod developers: morph JSON fields, built-in abilities and parameters, entity tags, the mod's extension API, and known limitations. For the gameplay overview, see [README.md](README.md). For the Chinese version of this guide, see [DATAPACK.md](DATAPACK.md).

## Data Pack JSON

Path: `data/<namespace>/transformation/morph/<name>.json` (registry key `transformation:morph`). The mod ships 195 built-in definitions in `data/transformation/transformation/morph/`: 82 vanilla mobs plus 113 variants, covering Charged Creeper, 10 cat colors, 8 wolf colors, 15 sheep colors, 6 horse colors, 4 parrot colors, 6 rabbit types, 2 frog colors, snow fox, 4 axolotl colors, brown mooshroom, 3 colors each of llama and trader llama, 2 panda types, 2 goat types, 11 tropical fish patterns, 16 shulker colors, and 9 types each of villager and zombie villager. The Ender Dragon and Wither are included as well; the Ender Dragon's hitbox is adjusted to the vanilla dragon's core body parts at 4×3 blocks (eye height 2.5), and the Wither's is 0.9×3.5 blocks.

**Name localization**: Base mobs omit `name` and directly use the vanilla entity's localized name (e.g. Creeper). Only variants or cards that need to distinguish a base form set `name: "transformation.morph.<definition filename>"`, with Chinese and English text written into `assets/transformation/lang/zh_cn.json` and `en_us.json` by `gen_morph_data.py`. Custom data packs may use their own translation keys or plain text (names without a dot are displayed verbatim).

**Built-in cost rules**: The 41 base animals (`category: "animal"`) all use `xp_points: 100`, and animal variants inherit the same cost (`xp_points: 100`); the 40 monsters (`category: "monster"`, including Charged Creeper and Shulker color variants) all use `xp_levels: 1`, and monster variants such as zombie villagers inherit the same cost; the 2 bosses (`category: "boss"`: Ender Dragon, Wither) both use `xp_levels: 1`. Omitting every cost field makes the morph free. `xp_levels`, `xp_points`, and `items` can be combined — all of them are checked and deducted together.

Common fields (the example below includes every field; simply drop the optional ones you don't need):

```json
{
  "entity": "minecraft:creeper",
  "name": "transformation.morph.custom_creeper",
  "name_color": "#7CFC8A",
  "category": "monster",
  "xp_levels": 1,
  "xp_points": 100,
  "items": [
    { "item": "minecraft:gunpowder", "count": 2 }
  ],
  "attributes": {
    "max_health": 20.0
  },
  "ability": "creeper_explode",
  "variant": {
    "powered": true
  },
  "passive": "transformation.passive.kill_regeneration",
  "water_breathing_link": true
}
```

### Complete Field Reference

The tables below correspond one-to-one with the codecs in `MorphDefinition`, `AbilitySpec`, `MorphCost`, and `EffectSpec`, listing every writable field, its type, and its valid values in the current version. Unlisted fields are ignored.

**Top-level fields (`data/<namespace>/transformation/morph/<name>.json`)**

| Field | Type | Default / Range | Purpose |
|---|---|---|---|
| `entity` | Resource location string | Required | Entity type, e.g. `minecraft:creeper` |
| `name` | String | Omitted → vanilla entity's localized name | Display name; if it contains a dot and matches a translation key format, it is looked up in the language files, otherwise shown as literal text |
| `name_color` | String | Omitted → uncolored | Name color `#RRGGBB`, leading `#` optional; an invalid value causes definition parsing to fail |
| `category` | String | Omitted → auto-detected | `animal` / `monster` / `boss`; matches `c:bosses` → Boss, implements Enemy → Monster, otherwise Animal |
| `xp_levels` | Integer | `0`; 0 ~ 1,000,000 | XP levels to consume |
| `xp_points` | Integer | `0`; 0 ~ 2,147,483,647 | Total XP points to consume (converted along the level curve, can drop levels) |
| `items` | Array | `[]` | List of consumed items; each element is an `items[]` object |
| `attributes` | Object | `{}` | Target values (absolute) for player attributes while morphed; see the key list below |
| `ability` | String or object | Omitted → fall back to the mob type's default ability | Ability ID; `"none"` (case-insensitive) explicitly disables the ability; object form documented under `ability.*` |
| `variant` | Compound tag object | Omitted → base form | Variant condition applied to the dummy entity's NBT; determines variant card identity and kill-unlock matching |
| `passive` | String or string array | `[]` | Extra passive description; translation key or literal text, shown alongside auto-derived passives |
| `water_breathing_link` | Boolean | `false` | When carrying the Water Breathing effect, forms that drown on land do not consume oxygen |

`xp_levels`, `xp_points`, and `items` can all be specified at once; all are checked and deducted together. Costs are neither checked nor deducted when `enableCosts` is `false` or the player is in Creative mode.

**`items[]` element fields**

| Field | Type | Default / Range | Purpose |
|---|---|---|---|
| `item` | String or vanilla Ingredient | Required | Item ID, tag (`#minecraft:logs`), or vanilla Ingredient syntax (array / `{"item":...}` / `{"tag":...}`) |
| `count` | Integer | `1`; 1 ~ 99,999 | Amount to consume; counted across the 36 main inventory slots and deducted slot by slot |

**`ability` object fields (the string form is equivalent to specifying only `type`)**

| Field | Type | Default / Range | Purpose |
|---|---|---|---|
| `type` | String | Required | Ability ID; `"none"` disables the ability |
| `cooldown_ticks` | Integer | Omitted → the ability's default cooldown; 0 ~ 1,000,000 | Overrides cooldown in game ticks (20 ticks = 1 second); `0` means no cooldown |
| `params` | Object | `{}` | Ability parameters; values may be numbers or strings, interpreted by ability ID (see ability table below) |
| `effects` | Array | `[]` | Status effect list for `apply_effects`; elements documented under `ability.effects[]` |
| `description` | String | Omitted → `transformation.ability.desc.<ability id>` | Active ability description shown on Shift-hover, translation key or literal text |

**`ability.effects[]` element fields**

Each entry may be just a status effect ID string (equivalent to `duration: 200`, `amplifier: 0`), or an object:

| Field | Type | Default / Range | Purpose |
|---|---|---|---|
| `effect` | Resource location string | Required | Status effect ID, e.g. `minecraft:strength` |
| `duration` | Integer | `200`; 1 ~ 1,000,000 | Duration in ticks |
| `amplifier` | Integer | `0`; 0 ~ 255 | Effect tier (`0` = I, `1` = II) |

**Available `attributes` keys** (values are absolute; by default inherited from the mob type, excluding `scale` and `movement_speed`; any key present in JSON takes precedence): `max_health`, `movement_speed`, `swim_speed`, `attack_damage`, `attack_speed`, `attack_knockback`, `armor`, `armor_toughness`, `knockback_resistance`, `step_height`, `scale`, `jump_strength`, `entity_interaction_range`, `block_interaction_range`, `safe_fall_distance`, `fall_damage_multiplier`, `gravity`, `luck`. Max health prefers the runtime actual value of a living mob of the same type within 64 blocks in the current world.

**`variant` syntax**: Write the vanilla entity NBT keys you need to distinguish (e.g. `powered`, `Size`, `IsBaby`, `Color`, `Variant`), only the distinguishing keys — never coordinates, `Motion`, `UUID`, or other runtime fields. Kill-unlocking matches against the mob's actual NBT; more condition keys mean higher priority, compound tags are compared recursively, and numbers are compared numerically.

**Item cost / combined cost examples**:

```json
// Example 1: item-only cost — Cow: 3 wheat
{
  "entity": "minecraft:cow",
  "category": "animal",
  "items": [
    { "item": "minecraft:wheat", "count": 3 }
  ]
}
```

```json
// Example 2: XP levels + items — Creeper: 1 XP level + 2 gunpowder
{
  "entity": "minecraft:creeper",
  "category": "monster",
  "xp_levels": 1,
  "items": [
    { "item": "minecraft:gunpowder", "count": 2 }
  ]
}
```

```json
// Example 3: XP points + items + tag item — Iron Golem: 100 XP points + 4 iron ingots + any 2 logs
{
  "entity": "minecraft:iron_golem",
  "category": "animal",
  "xp_points": 100,
  "items": [
    { "item": "minecraft:iron_ingot", "count": 4 },
    { "item": "#minecraft:logs", "count": 2 }
  ]
}
```

```json
// Example 4: all three cost types — Warden: 1 XP level + 500 XP points + 1 sculk catalyst
{
  "entity": "minecraft:warden",
  "category": "monster",
  "xp_levels": 1,
  "xp_points": 500,
  "items": [
    { "item": "minecraft:sculk_catalyst", "count": 1 }
  ]
}
```

- `items[].item` accepts an item ID, a tag (`"#minecraft:logs"`), or vanilla Ingredient syntax (array / `{"item":...}` / `{"tag":...}`); `count` defaults to `1`.
- `xp_levels` deducts current XP levels; `xp_points` deducts total XP points (not just progress within the current level — computed as "cumulative XP for current level + current XP bar progress", so it can drop levels); `items` deducts from the total count of matching items in the inventory.
- When `enableCosts` is `false` or the player is in Creative mode, no cost is checked or deducted.
- The built-in Armadillo additionally sets `attributes.movement_speed` to `0.077`: walking is slightly slower than the player's normal speed, and sprinting multiplies it by vanilla's +30% to about `0.1`, exactly matching the original base speed.
- The built-in Axolotl only sets `attributes.swim_speed: 3.0`: in 1.21.1 `LivingEntity.travel` multiplies underwater acceleration directly by `swim_speed`, giving roughly 3× a normal player's swimming speed. `movement_speed` is deliberately left untouched, since raising player movement speed triggers the FOV "speed effect". On land, movement injection multiplies horizontal input by `0.5`, effectively slowing it to `0.05`.
- `attributes` is inherited from the mob type's default attributes (excluding `scale` and `movement_speed`), and any key present in JSON takes precedence. Available keys: `max_health`, `movement_speed`, `swim_speed`, `attack_damage`, `attack_speed`, `attack_knockback`, `armor`, `armor_toughness`, `knockback_resistance`, `step_height`, `scale`, `jump_strength`, `entity_interaction_range`, `block_interaction_range`, `safe_fall_distance`, `fall_damage_multiplier`, `gravity`, `luck`.
- Max health prefers the runtime actual value of a living mob of the same type within 64 blocks in the current world (including attribute modifiers injected by difficulty mods), matched by variant, falling back to the mob's default attributes if none is found. The card's displayed health and the applied morph health use this same source, observing only max health and not inheriting temporary potion or equipment bonuses from the living mob.

**Ability (`ability`)**: A morphed mob's `V` ability is determined by JSON — write the ability ID in the field and the mod looks up the corresponding handler internally. Cooldown ticks, damage, and other parameters are also configured in JSON; no code changes are needed.

```json
// Form 1: ability ID only, using the built-in default cooldown
{ "entity": "minecraft:creeper", "ability": "creeper_explode" }
```

```json
// Form 2: object form — cooldown, parameters, and description all controlled by JSON
// (all built-in JSONs with abilities use this form)
{
  "entity": "minecraft:ghast",
  "ability": {
    "type": "ghast_fireball",
    "description": "transformation.ability.desc.ghast_fireball",
    "cooldown_ticks": 60,
    "params": { "explosion_power": 1 }
  }
}
```

```json
// Form 3: explicitly disable the ability, preventing fallback to the mob type's default
{ "entity": "minecraft:cow", "ability": "none" }
```

```json
// Form 4: give any mob a pure-JSON damage ability — damage ray: 12-block range, 6 damage, 1 knockback
{
  "entity": "minecraft:zombie",
  "category": "monster",
  "xp_levels": 1,
  "ability": {
    "type": "damage_ray",
    "cooldown_ticks": 80,
    "params": { "range": 12, "damage": 6, "knockback": 1, "bypass_armor": false }
  }
}
```

```json
// Form 5: status effect ability apply_effects — buff yourself with Strength and Resistance,
// or debuff nearby mobs with Slowness and Weakness
{
  "entity": "minecraft:cow",
  "ability": {
    "type": "apply_effects",
    "cooldown_ticks": 400,
    "params": { "target": "self" },
    "effects": [
      { "effect": "minecraft:strength", "duration": 200, "amplifier": 0 },
      "minecraft:resistance"
    ]
  }
}
```

`ability.effects` is an array whose entries may be plain effect ID strings (default 200 ticks, tier 0) or objects specifying `duration` (ticks, default 200) and `amplifier` (tier, default 0 — I is `0`, II is `1`).

Cooldown rules: `ability.cooldown_ticks` is in game ticks (20 ticks = 1 second). When set inside the object it overrides that ability's default cooldown; `0` means no cooldown; omitting it uses the ability's default cooldown. The 12 built-in mob JSONs with abilities all explicitly specify `cooldown_ticks` and damage-related parameters, so you can tune them by editing the numbers directly.

Description text: both `ability.description` and top-level `passive` accept **translation keys** (e.g. `transformation.ability.desc.creeper_explode`, `transformation.passive.flight`, defined in `assets/<namespace>/lang/zh_cn.json` and other language files) or literal text. In-game the current language is checked first; if the key exists it is translated, otherwise the text is shown verbatim. If `ability.description` is omitted, the built-in key `transformation.ability.desc.<ability id>` is looked up by default. `passive` may be a single string or a string array, shown alongside auto-derived passives when holding `Shift` over a card (duplicate translation keys are deduplicated).

Built-in ability IDs and their configurable parameters (put parameters in `params`; omit them to use defaults; omit `cooldown_ticks` to use the default cooldown):

- `creeper_explode`: default cooldown 200 ticks (10s); params `power` (`3.0`), `fire` (`false`), `break_blocks` (`true`); triggers a Creeper explosion at your position, block destruction governed by mobGriefing, `break_blocks: false` makes it explosion-only; does not damage or knock back the caster
- `enderman_teleport`: default cooldown 40 ticks (2s); param `range` (`32`); teleports to the crosshair position with automatic safe-landing search
- `endermite_teleport`: default cooldown 80 ticks (4s); params `range` (`8`), `vertical_range` (`8`), `attempts` (`16`); random nearby teleport
- `blaze_fireball`: default cooldown 180 ticks (9s); params `min_count` (`3`), `max_count` (`5`), `charge_ticks` (`60`, 3s charge), `fire_interval_ticks` (`6`, one every 0.3s); fires 3~5 small fireballs in a triangular spread following the vanilla Blaze rhythm
- `shoot_arrow`: default cooldown 20 ticks (1s); no params; shoots an arrow along your look direction
- `shoot_wind_charge`: default cooldown 40 ticks (2s); no params; conjures a wind charge along your look direction
- `elder_guardian_beam`: default cooldown 200 ticks (10s); params `duration_ticks` (`100`), `damage_step` (`5.0`); locks onto the mob under the crosshair and fires the vanilla laser, damage increasing by 5 per second; no target means no cooldown
- `guardian_beam`: default cooldown 200 ticks (10s); params `duration_ticks` (`60`), `damage_step` (`4.0`); reuses the vanilla Guardian laser chain for 3 seconds, damage increasing by 4 per second; no target means no cooldown
- `illusioner_clones`: default cooldown 400 ticks (20s); params `count` (`4`), `duration_ticks` (`200`); turns invisible for 10 seconds and renders the player's own model at 4 random nearby offsets (±3 blocks, 3-tick easing swap, reshuffled on damage or every 60 seconds) as visible decoys (no entities spawned, pass through walls like vanilla clones)
- `shulker_bullet`: default cooldown 40 ticks (2s); no params; fires a homing Shulker bullet at the crosshair target; no target means no cooldown
- `wither_skull`: default cooldown 40 ticks (2s); no params; fires a vanilla Wither skull along your look direction, exploding and applying Wither on hit
- `dragon_fireball`: default cooldown 200 ticks (10s); no params; spits a vanilla Dragon Fireball from the dragon's head position, creating an area effect cloud on impact
- `ghast_fireball`: default cooldown 60 ticks (3s); param `explosion_power` (`1`); large fireball
- `evoker_fangs`: default cooldown 100 ticks (5s); param `count` (`8`); summons a row of evoker fangs along your look direction
- `witch_potion`: default cooldown 60 ticks (3s); param `speed` (`0.75`); random debuff splash potion
- `snowball_volley`: default cooldown 30 ticks (1.5s); params `count` (`10`), `spread` (`10`), `speed` (`1.5`); fan-shaped snowball burst
- `llama_spit`: default cooldown 40 ticks (2s); param `speed` (`1.5`); spits
- `sonic_boom`: default cooldown 200 ticks (10s); params `range` (`15`), `damage` (`10`), `knockback` (`2`); sonic boom ray with knockback
- `cow_milk`: default cooldown 100 ticks (5s); param `hunger_ticks` (`200`); milk yourself while holding an empty iron bucket
- `mooshroom_stew`: default cooldown 100 ticks (5s); param `hunger_ticks` (`200`); no item required, directly gives a bowl of mushroom stew (dropped at your feet if inventory is full) and briefly makes you hungry
- `shear_wool`: default cooldown 7200 ticks (6 min); param `count` (`1`); requires shears in hand, shears wool to your feet; no cooldown if not holding shears
- `sniff_dig`: default cooldown 7200 ticks (6 min); requires standing on a block in the `transformation:sniff_dig_blocks` tag, plays the sniffer dig animation and drops random loot (seeds, carrots, potatoes, etc.); no cooldown on wrong blocks; horizontal movement is locked while sniffing
- `damage_ray`: default cooldown 40 ticks (2s); params `range` (`15`), `damage` (`8`), `knockback` (`0.5`), `bypass_armor` (`false`); generic damage ray, hits and knocks back every mob along your look direction; `bypass_armor: true` uses armor-ignoring magic damage
- `damage_area`: default cooldown 60 ticks (3s); params `radius` (`4`), `damage` (`6`), `knockback` (`0.5`), `bypass_armor` (`false`); generic area damage, hits and knocks back mobs within the radius around you, excluding yourself
- `apply_effects`: default cooldown 200 ticks (10s); params `target` (`self`, or `nearby` for surrounding mobs), `radius` (`5`, radius when `nearby`), `include_self` (`false`, whether to also buff yourself with `nearby`); used with the `ability.effects` array to apply listed status effects; unknown effect IDs log a warning and are skipped, and no cooldown is consumed if no valid effect remains. The built-in Axolotl uses this to give itself 1 minute of Water Breathing and enables `water_breathing_link` so it doesn't suffocate on land while the effect lasts
- `give_item`: default cooldown 200 ticks; params `item` (item resource ID, required), `count` (amount, default `1`, max `6400`); puts the item directly into your inventory, drops it at your feet if full; invalid item IDs log a warning and are skipped without cooldown
- `drop_item`: default cooldown 200 ticks; same params as `give_item`, but drops the item directly at your feet without entering inventory. The built-in Armadillo form uses this with a 7200-tick (6 min) cooldown to drop 1 armadillo scute

**Passive descriptions**: Holding Shift auto-derives and displays passives from the traits actually in effect — Night Vision (`transformation:night_vision`, default bat), Slow Falling (`transformation:slow_falling`, default chicken), land/water speed (`transformation:amphibious_speed`, default turtle: half land speed, +50% swim speed), Mining Fatigue immunity (`transformation:mining_fatigue_immune`, default axolotl), Kill Regeneration (`transformation:kill_regeneration`, default axolotl: 35% chance per mob kill for 5 seconds of Regeneration I), Flight (`transformation:can_fly`), Fire Immunity (`fireImmune` mobs), Water Breathing (`can_breathe_under_water` tag), Water Sensitivity (`water_sensitive` tag), Daylight Burning (`burns_in_daylight` tag), Melting in Hot Biomes (`melts_in_hot_biome` tag), and Drowning on Land (`transformation:drowns_on_land`, displays "Suffocates on land; does not consume oxygen underwater", taking priority over the generic Water Breathing line). Passives with extra JSON descriptions such as armadillo curling, axolotl amphibiousness, and camel kneeling (`passive` field) are also shown (the axolotl's description overrides amphibiousness so only that single line is shown, without duplicating the generic aquatic line). The two detail hints "This mob has passive abilities" and "This mob has an ability" are driven by the `transformation:has_passive` / `transformation:has_ability` tags — simply add new entity IDs to the relevant tags. Tagging without a concrete description shows only the non-Shift hint line; Shift no longer repeats empty phrases like "has special passive abilities". To write concrete descriptions, still add `passive` or `ability` in JSON, for example:

```json
// A single translation key or literal text
{ "entity": "minecraft:chicken", "passive": "transformation.passive.slow_falling" }

// Multiple: mixing translation keys and literal text
{ "entity": "mymod:sky_whale", "passive": ["transformation.passive.flight", "Can glide above the clouds"] }
```

- Damage parameters: use `creeper_explode.power` and `ghast_fireball.explosion_power` for explosions; `sonic_boom.damage` / `knockback` / `range` for sonic boom; every ability can use `damage_ray` / `damage_area` for fully custom damage, range, knockback, and armor bypass. Vanilla projectile and fang damage is fixed by vanilla classes (`evoker_fangs` 6, `llama_spit` 1, `snowball_volley` snowballs deal no direct damage); use `damage_ray` / `damage_area` or explosion parameters for custom values.
- The 12 built-in mobs with abilities (creeper, enderman, endermite, blaze, ghast, evoker, witch, snow_golem, llama, trader_llama, warden, cow) already specify `ability` in their JSON (the Charged Creeper variant additionally configures `creeper_explode` with power 6); all other mobs have neither a field nor a default ability.
- Older data packs that omit `ability` fall back to the default ability by mob type (same as before this feature); an unregistered ability ID logs a single warning and is treated as no ability, without breaking data pack loading.

**Entity variants (`variant`)**: Special states of the same entity type (such as Charged Creeper) are written as separate definition files. `entity` still holds the base entity type, while `variant` holds the NBT key/value pairs to apply to the entity (key names matching vanilla entity saves, e.g. `powered`, `Size`, `IsBaby`, `Color`, `Variant`). Write only the keys needed to distinguish states — never coordinates, `Motion`, or `UUID`-like runtime fields.

```json
// creeper_charged.json: Charged Creeper variant
{
  "entity": "minecraft:creeper",
  "name": "transformation.morph.creeper_charged",
  "name_color": "#55FFFF",
  "category": "monster",
  "xp_levels": 1,
  "variant": { "powered": true },
  "ability": { "type": "creeper_explode", "cooldown_ticks": 200, "params": { "power": 6.0 } }
}
```

Design and behavior:

- No new category buttons or tabs: the main list groups by entity type, showing one base-form card per mob (the definition without `variant`); clicking it opens a variant selection submenu listing all morphs of that entity in the same card style, with "← Back" in the top-left or `Esc` to return. Mobs with only one definition still morph directly on click, as before.
- Category counts deduplicate by entity type and no longer count variants repeatedly; a mob card appears in Favorites if any of its variants is favorited.
- Cards with variants in the main list (multiple definitions for one entity) show "This mob has variants" in the hover details: without Shift it is a single hint line and the left-click hint changes to "Select variant"; with Shift it groups all morph names of that entity under "Variants:" (base form first, variants sorted ascending by ID). Variants come from the data structure itself and need no tag; inside the variant submenu each card is a concrete form and the hint is not repeated.
- A variant is a full morph definition: it can set its own name, color, cost, attributes, and ability, and can be unlocked, favorited, and switched to independently. Locked variants in the submenu show a locked card with the variant's appearance; Creative mode can click them to morph directly.
- Kill-unlocking matches the mob's actual NBT: killing a Charged Creeper unlocks `transformation:creeper_charged`, killing a normal Creeper unlocks `transformation:creeper`; more condition keys take priority, and if no variant matches it falls back to the base definition.
- Menu card previews, inventory previews, third-person morph models, and first-person arms all apply the `variant` NBT to the dummy entity before rendering, so the Charged Creeper's glowing charge layer displays correctly; base definitions without `variant` are unaffected.
- There are 113 built-in variants (including Charged Creeper), with fields verified against 1.21.1 entity saves. Base forms (tabby cat, light gray wolf, white sheep, white horse, red/blue parrot, brown rabbit, normal goat, cream llama, brown mooshroom, normal panda, default shulker, plains villager, plains zombie villager, etc.) omit `variant` and act as wildcard fallbacks, avoiding duplicate cards:
  - Registered key strings: `frog_warm` / `frog_cold` (`variant`: `minecraft:warm` / `minecraft:cold`), `fox_snow` (`Type: snow`), 10 cat colors and 8 wolf colors (`variant`: `minecraft:<key>`).
  - Integer enums: `axolotl_wild/gold/cyan/blue` (`Variant: 1~4`), 15 sheep colors (`Color: 1~15`), 6 horse colors (`Variant: 1~6`, low 8 bits coat color, high 8 bits markings), 4 parrot colors (`Variant: 1~4`), 6 rabbit types (`RabbitType: 1~5, 99`), 3 colors each of llama and trader llama (`Variant: 1~3`), 16 shulker colors (`Color: 0~15`).
  - Compound tags and booleans: `panda_brown/weak` (`MainGene`/`HiddenGene` both `brown`/`weak`), `goat_screaming` (`IsScreamingGoat: true`), `goat_hornless` (`HasLeftHorn`/`HasRightHorn: false`), `mooshroom_brown` (`Type: brown`), 9 villager and zombie villager types each (5 `VillagerData.type` biomes and 4 `profession` jobs, omitting `level` to match any level).
  - 11 tropical fish patterns: `Variant` is bit-encoded as `patternId | white body (0) << 16 | red pattern (14) << 24`, differing only in pattern.
  - `creeper_charged.json` (Charged Creeper, `powered: true`, ability power 6.0) still configures its ability separately through `EXTRA_DEFINITIONS`.

## Compatibility with Other Mods & Data Packs

**Tag JSON format** (`data/transformation/tags/entity_type/<tag>.json`): `replace` is a boolean, default `false` (`true` overwrites instead of appending), `values` is an array of entity IDs or `#subtag` references. Example:

```json
{
  "replace": false,
  "values": ["mymod:my_mob", "#mymod:my_family"]
}
```

- **All custom entity type tags are datagen-driven**: tag keys are registered in `com.chinaex123.transformation.init.MODEntityTags`, and contents are generated by `MODEntityTagsProvider` into `src/generated/resources/data/transformation/tags/entity_type/`. To change the built-in lists, edit the constant tables in the provider and run `gradlew runData` — do not edit the generated directory; no handwritten tags remain under `src/main/resources`. Other mods and data packs can still append their own mobs to the same tag names (`data/transformation/tags/entity_type/<tag>.json`, with `replace: false`):
  - `transformation:burns_in_daylight` (default: skeleton, stray, zombie, zombie_villager, drowned, phantom) — burns in daylight.
  - `transformation:water_sensitive` (default: blaze, enderman, strider, snow_golem) — takes damage on contact with water.
  - `transformation:melts_in_hot_biome` (default: snow_golem) — takes continuous damage in `snow_golem_melts` biomes.
  - `transformation:can_fly` (default: allay, bat, bee, blaze, ender_dragon, ghast, parrot, phantom, vex, wither) — retains flight while morphed (double-tap Space to toggle).
  - `transformation:drowns_on_land` (default: axolotl, cod, dolphin, elder_guardian, glow_squid, guardian, pufferfish, salmon, squid, tadpole, tropical_fish, turtle) — suffocates on land: oxygen refills and the air bar is hidden in water, rain, or bubble columns; on land it drains 1 oxygen per tick (~15 seconds) and deals 2 damage on depletion using the vanilla Axolotl drying logic. All built-in aquatic forms enable `water_breathing_link`, so carrying Water Breathing also prevents land suffocation.
  - `transformation:undrownable` (default: empty) — never suffocates in water or on land; takes priority over `drowns_on_land`; tag any entity ID to bypass the oxygen mechanic entirely for that morph.
  - `transformation:night_vision` (default: bat), `transformation:slow_falling` (default: chicken) — virtual Night Vision and Slow Falling while morphed; the former hardcoded type checks are now tag-driven.
  - `transformation:amphibious_speed` (default: turtle) — half land movement speed and +50% swim speed while morphed. Land uses movement input scaling, water uses the `swim_speed` attribute; both are tuned via `MorphTraits.AMPHIBIOUS_LAND_SPEED_FACTOR` / `AMPHIBIOUS_WATER_SPEED_FACTOR`. This tag also yields two passive description lines automatically.
  - `transformation:mining_fatigue_immune` (default: axolotl), `transformation:kill_regeneration` (default: axolotl) — immunity to Mining Fatigue, and a 35% chance per mob kill of 5 seconds of Regeneration I; chance and duration are tuned via `MorphTraits.KILL_REGEN_CHANCE` / `KILL_REGEN_TICKS`.
  - `transformation:poison_on_attack` (default: bee) — 30% chance on hit to poison the target for 30 seconds, costing the caster half a heart on success; parameters in `MorphTraits.BEE_POISON_*`.
  - `transformation:camel_regeneration` (default: camel) — 1/900 chance per tick to recover half a heart; denominator and amount in `MorphTraits.CAMEL_REGEN_*`.
  - `transformation:cat_traits` (default: cat, ocelot) — repels Creepers within 6 blocks and Phantoms within 16 blocks, reveals invisible mobs, +25% walk speed and +75% sprint speed; multipliers in `MorphTraits.FELINE_WALK_FACTOR` / `FELINE_SPRINT_FACTOR`.
  - `transformation:flops_on_land` (default: cod, pufferfish, salmon, tropical_fish, tadpole) — replicates the corresponding fish's flopping jumps and sounds on land; client dummy appearance only.
  - `transformation:fast_swimmer` (default: dolphin) — water movement input ×1.5, with `swim_speed` scaled to match underwater acceleration; multiplier in `MorphTraits.FAST_SWIMMER_WATER_SPEED_FACTOR`.
  - `transformation:mount_speed` (default: donkey, horse, mule) — land walking input ×1.2; multiplier in `MorphTraits.MOUNT_WALK_FACTOR`.
  - `transformation:fox_terrain` (default: fox) — no slow-down or damage from sweet berry bushes, no sinking in powder snow.
  - `transformation:frog_traits` (default: frog) — land movement input ×0.4 with matching slow animation; normally puffs its throat and extends its tongue while sneaking; 25% chance to drop the matching froglight variant on killing a Magma Cube (`MorphTraits.FROGLIGHT_DROP_CHANCE` — temperate/warm/cold drop verdant/ochre/pearl froglights).
  - `transformation:parrot_traits` (default: parrot) — dances when a nearby jukebox starts playing; eating a cookie gives 45 seconds of Poison V (duration/tier in `MorphTraits.PARROT_COOKIE_POISON_*`).
  - `transformation:rabbit_jump` (default: rabbit) — permanently grants Jump Boost III.
  - `transformation:snow_trails` (default: snow_golem) — places real snow layers in the four offset blocks around your feet while walking, executed server-side and subject to `canEntityGrief`.
  - `transformation:strider_traits` (default: strider) — switches to a cold purple-tinted texture and shivers outside lava; movement input ×0.5 outside lava (normal inside); multiplier in `MorphTraits.STRIDER_LAND_SPEED_FACTOR`.
  - `transformation:villager_discount` (default: villager) / `transformation:wanderer_markup` (default: wandering_trader) — -20% / +10% trade prices with villagers and wandering traders, applying to both trader types.
  - `transformation:spider_climb` (default: spider, cave_spider) — treated as climbable when against a solid wall, reusing vanilla climbing movement and fall protection; `transformation:cave_spider_poison` (default: cave_spider) — attacks always inflict 30 seconds of Poison; `transformation:breeze_projectile_immune` (default: breeze) — immune to direct projectile damage except `minecraft:wind_charge`; `transformation:hoglin_launch` (default: hoglin, zoglin) — attacks launch targets ~4 blocks up and knock them back ~4 blocks; `transformation:husk_hunger` (default: husk) — attacks inflict 30 seconds of Hunger; `transformation:ravager_knockback` (default: ravager) — attacks knock back ~6 blocks; `transformation:shulker_projectile_immune` (default: shulker) — immune to direct projectile damage; `transformation:shulker_teleport_on_hurt` (default: shulker) — 25% chance to randomly teleport nearby when hurt.
  - `transformation:has_passive`, `transformation:has_ability`, `transformation:has_extra_action` — control only whether the detail hints "This mob has passive abilities", "This mob has an ability", and "This mob has an extra action" are shown; default to all built-in passive/ability morphs, with extra_action defaulting to allay and fox. Add new morphs to the tags to show the hints; these are OR'd with JSON `passive` / `ability` and never break older data packs. Extra action descriptions are looked up by entity path at `transformation.extra_action.<entity path>` (e.g. `transformation.extra_action.allay`); if missing, Shift shows no extra action detail. Shift-expanded descriptions are automatically split on Chinese/English semicolons, enumeration commas, vertical bars, or newlines: a single entry stays on one line as "Title: Content", while two or more put the title on its own line and prefix each entry with "- ". This applies to abilities, passives, and extra actions alike.
  - `transformation:goat_horn_blocks` (block tag, default: stone, packed_ice, iron_ore, coal_ore, copper_ore, emerald_ore, and all logs/stripped logs, excluding deepslate ores and fungus stems) — a goat charging into these blocks drops a horn, up to two; override this tag via a data pack to add or remove blocks.
  - `transformation:sniff_dig_blocks` (block tag, default: dirt, grass_block, mycelium, coarse_dirt, rooted_dirt, moss_block, mud, muddy_mangrove_roots) — the Sniffer morph must stand on one of these blocks to sniff-dig; pale moss blocks do not exist in 1.21.1 and are therefore excluded; override this tag via a data pack to add or remove blocks.
  - Fire immunity reads `EntityType.fireImmune()` directly and Water Breathing reads the vanilla `#minecraft:can_breathe_under_water` tag; modded mobs work as long as their type sets this at registration or is tagged by a data pack.
- **Same-type truce**: Write any modded mob into a JSON and morphing into it automatically makes mobs of the same `EntityType` peaceful toward you, with no extra integration needed. Besides intercepting vanilla `NearestAttackableTargetGoal` and `TargetGoal`, `Mob.setTarget` is also filtered at the entry point, so Brain-driven mobs (piglin, hoglin, etc.) and custom mod AI are stopped as long as they go through `setTarget`. For rules like "same family across types" or "predator/prey", extend via the API:
  ```java
  // Return true to make the mob ignore the morphed player (inactive during the 15-second hostility period)
  MorphTraits.registerTruceRule((mob, player) -> mob.getType() == EntityType.ZOMBIFIED_PIGLIN
          && MorphTraits.currentType(player) == EntityType.ZOMBIE);
  ```
- **Ability extension**: Other mods can register new ability IDs and reference them directly in their morph JSON's `ability.type`, or continue registering default abilities by mob type:
  ```java
  // Register an ability handler callable from JSON: params comes from ability.params
  MorphAbilities.registerHandler("my_ability", params -> new MyAbility(params.getInt("count", 1)));
  // Register a default ability by mob type (used when JSON omits ability)
  MorphAbilities.register(myMobType, new MyAbility());
  MorphAbilities.registerSimple(myMobType, 60, player -> { ... return true; });
  ```
- **Sound overrides**: Modded mobs that override vanilla hurt/death/fall/footstep/ambient sound methods work automatically; if sounds don't go through those methods or need replacing, register an override (unspecified fields fall back to the defaults):
  ```java
  MorphSounds.registerOverride(myMobType, new MorphSounds.SoundOverride(
          SoundEvents.BLAZE_HURT, SoundEvents.BLAZE_DEATH, SoundEvents.BLAZE_AMBIENT,
          SoundEvents.BLAZE_BURN, 1.0F, 1.0F));
  ```
- Known limitations: abilities cannot be conjured from nothing — pressing `V` as a modded mob with no registered ability simply tells you it has none;
- Special sounds triggered inside a mob's own `tick` and GeckoLib animation sounds are not replicated;
- Extremely custom AI that neither uses the two vanilla targeting entry points nor calls `setTarget` cannot be intercepted.
