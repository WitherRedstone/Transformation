# Transformation（化形）

击杀生物收录其形态，按 `O` 打开「形变 / 图鉴」界面，消耗经验或物品变身，按 `V` 释放该生物的技能。内置 195 种形变（82 种原版生物 + 113 种变体），支持数据包自由扩展。

## 玩法

- **收录**：首次击杀生物解锁其形变，模型化作魂魄飘向击杀者；重复击杀累计该形态的击杀数。
- **界面**：`O` 键打开「形变」（已收录）与「图鉴」（全部生物，未收录显示剪影），按生物 / 怪物 / Boss / 收藏分类，支持收藏、滚轮翻页、记忆上次浏览位置；按住 `Shift` 悬停卡片查看技能、被动与精确击杀数。
- **主动技能**：`V` 键使用当前形态技能——爆炸、瞬移、火球、激光、召唤分身、挤奶、剪羊毛、嗅探挖掘等，各有独立冷却并在动作栏提示。
- **被动特性**：继承对应生物的能力，包括火焰免疫、水下呼吸、飞行（双击空格）、缓降、贴墙攀爬、犰狳蜷缩、骆驼卧下、雪傀儡留下雪层等；受伤、死亡、脚步声与环境音也换成该生物自己的音效。
- **同类免战**：同种生物不会主动攻击形变后的你；主动攻击任意生物后进入 15 秒敌意期，敌对生物恢复追击。
- **创造模式**：无视消耗直接形变；图鉴中未收录的形态也可直接试用，「形变」页仍只显示已收录内容。

## 按键

- `O`：打开形变 / 图鉴界面
- `V`：释放当前形态技能
- 双击 `Space`：切换飞行（可飞行形态）
- `Shift` + 悬停卡片：查看技能、被动与击杀数详情

## 自定义与扩展

所有形变由 JSON 数据包定义，被动特性通过 `transformation:*` 实体标签配置，其他模组可注册新技能与音效覆盖。字段、技能 id、参数与标签清单见 [DATAPACK.md](DATAPACK.md)。

---

# Transformation

Kill mobs to collect their forms. Press `O` to open the Morph / Bestiary menu, spend XP or items to transform, and press `V` to use that mob's ability. Includes 195 built-in forms (82 vanilla mobs + 113 variants), fully extensible with data packs.

## Gameplay

- **Collect**: The first kill of a mob unlocks its form, with a soul drifting toward the killer. Repeat kills still count toward that form's kill tally.
- **Menu**: Press `O` for **Morphs** (unlocked) and **Bestiary** (every mob, silhouettes while locked), sorted into Animal / Monster / Boss / Favorites. Favorites, scroll paging, and remembered scroll position included. Hold `Shift` over a card to see its ability, passive traits, and exact kill count.
- **Abilities**: Press `V` for the active ability — explosions, teleports, fireballs, beams, decoys, milking, shearing, sniff-digging and more, each with its own cooldown shown in the action bar.
- **Traits**: Inherit mob passives such as fire immunity, underwater breathing, flight (double-tap Space), slow falling, wall climbing, armadillo curling, camel kneeling, and snow trails. Hurt, death, footstep, and ambient sounds all use the mob's own.
- **Truce**: Mobs of the same type won't target you while morphed. Attacking any mob triggers a 15-second hostility period during which hostile mobs resume chasing you.
- **Creative Mode**: Transform for free and try locked forms directly from the Bestiary. The Morphs tab still shows only unlocked forms.

## Controls

- `O`: Open the Morph / Bestiary menu
- `V`: Use the current form's ability
- Double-tap `Space`: Toggle flight (for forms that can fly)
- `Shift` + hover over a card: Show ability, passive traits, and kill count

## Customization & Add-ons

Every form is defined by a JSON data pack, passive traits are configured through `transformation:*` entity tags, and other mods can register new abilities and sound overrides. See [DATAPACK_EN.md](DATAPACK_EN.md) for fields, ability IDs, parameters, and the full tag list.
