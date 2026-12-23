# Transformation（化形）— 数据包与扩展编写指南

面向数据包作者与二次开发者：形变 JSON 字段、内置技能与参数、实体标签、模组扩展 API 与已知边界。模组玩法介绍见 [README.md](README.md)；本指南英文版见 [DATAPACK_EN.md](DATAPACK_EN.md)。

## 数据包 JSON

路径：`data/<命名空间>/transformation/morph/<名称>.json`（注册表 key 为 `transformation:morph`，本模组内置 195 份定义位于 `data/transformation/transformation/morph/`：82 个原版生物加 113 份变体，覆盖闪电苦力怕、猫 10 色、狼 8 色、羊 15 色、马 6 色、鹦鹉 4 色、兔子 6 色、青蛙两色、雪狐、美西螈四色、蘑菇牛棕、羊驼/商队羊驼各 3 色、熊猫两型、山羊两型、热带鱼 11 种花纹、潜影贝 16 色、村民与僵尸村民各 9 种）。末影龙与凋灵也包含在内；末影龙碰撞箱按原版龙身核心部位调整为 4×3 格（眼高 2.5），凋灵为 0.9×3.5 格。

**名字本地化**：普通生物不写 `name`，直接沿用原版实体的本地化名（如苦力怕 / Creeper）；只有变体或需要区分基础形态的卡片才写 `name: "transformation.morph.<定义文件名>"`，中英文本由 `gen_morph_data.py` 写进 `assets/transformation/lang/zh_cn.json` 与 `en_us.json`。自定义数据包可写自己的本地化键，也可写直接文本（不含点的名字按原样显示）。

**内置数据代价规则**：41 个生物本体（`category: "animal"`）统一 `xp_points: 100`，动物变体继承同一代价（`xp_points: 100`）；40 个怪物（`category: "monster"`，含闪电苦力怕与潜影贝变色变体）统一 `xp_levels: 1`，僵尸村民等怪物变体继承同一代价；2 个 Boss（`category: "boss"`：末影龙、凋灵）统一 `xp_levels: 1`。不写任何代价字段就是免费形变；`xp_levels`、`xp_points`、`items` 可以同时写，会全部检查并一起扣除。

通用字段（示例把全部字段写齐，实际按需删掉可选字段即可）：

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

### 全部可定义字段

以下与 `MorphDefinition`、`AbilitySpec`、`MorphCost`、`EffectSpec` 的编解码器一一对应，列出当前版本形变 JSON 的所有可写字段、类型与合法取值；未列出的字段会被忽略。

**顶层字段（`data/<命名空间>/transformation/morph/<名称>.json`）**

| 字段                     | 类型        | 默认值 / 范围              | 作用                                                                      |
|------------------------|-----------|-----------------------|-------------------------------------------------------------------------|
| `entity`               | 资源 id 字符串 | 必填                    | 生物类型，如 `minecraft:creeper`                                              |
| `name`                 | 字符串       | 省略 → 取实体原版本地化名        | 显示名；含点且符合本地化键格式时按语言文件翻译，否则按直接文本显示                                       |
| `name_color`           | 字符串       | 省略 → 不着色              | 名字颜色 `#RRGGBB`，`#` 前缀可省略；非法值会导致定义解析失败                                   |
| `category`             | 字符串       | 省略 → 自动归类             | `animal` / `monster` / `boss`；命中 `c:bosses` 标签算 Boss，实现 Enemy 算怪物，其余算生物 |
| `xp_levels`            | 整数        | `0`；0 ~ 1,000,000     | 消耗经验等级                                                                  |
| `xp_points`            | 整数        | `0`；0 ~ 2,147,483,647 | 消耗总经验值点数（按等级曲线换算，可能掉级）                                                  |
| `items`                | 数组        | `[]`                  | 消耗物品列表，元素为 `items[]` 对象                                                 |
| `attributes`           | 对象        | `{}`                  | 形变后玩家属性目标值（绝对值），可用键见下文                                                  |
| `ability`              | 字符串或对象    | 省略 → 按生物类型回退默认技能      | 技能 id；`"none"`（忽略大小写）明确关闭；对象写法见 `ability.*`                             |
| `variant`              | 复合标签对象    | 省略 → 基础形态             | 套在假实体 NBT 上的变体条件，决定变体卡片区分与击杀收录匹配                                        |
| `passive`              | 字符串或字符串数组 | `[]`                  | 额外被动说明，本地化键或直接文本，可与自动推导的被动同时显示                                          |
| `water_breathing_link` | 布尔        | `false`               | 携带水下呼吸效果时，岸上窒息形变也不消耗氧气                                                  |

`xp_levels`、`xp_points`、`items` 可同时写，全部检查并一起扣除；`enableCosts` 关闭或创造模式下不检查也不扣除。

**`items[]` 元素字段**

| 字段      | 类型                | 默认值 / 范围       | 作用                                                                                |
|---------|-------------------|----------------|-----------------------------------------------------------------------------------|
| `item`  | 字符串或原版 Ingredient | 必填             | 物品 id、`#minecraft:logs` 标签，或原版 Ingredient 写法（数组 / `{"item":...}` / `{"tag":...}`） |
| `count` | 整数                | `1`；1 ~ 99,999 | 消耗数量，统计主背包 36 格后逐格扣除                                                              |

**`ability` 对象字段（字符串写法等价于只写 `type`）**

| 字段               | 类型  | 默认值 / 范围                                  | 作用                                                  |
|------------------|-----|-------------------------------------------|-----------------------------------------------------|
| `type`           | 字符串 | 必填                                        | 技能 id，`"none"` 表示关闭技能                               |
| `cooldown_ticks` | 整数  | 省略 → 用该技能默认冷却；0 ~ 1,000,000               | 覆盖冷却，单位游戏刻（20 刻 = 1 秒），`0` 为无冷却                     |
| `params`         | 对象  | `{}`                                      | 技能参数，值可为数字或字符串，按技能 id 读取，见下方技能表                     |
| `effects`        | 数组  | `[]`                                      | 状态效果列表，供 `apply_effects` 使用，元素见 `ability.effects[]` |
| `description`    | 字符串 | 省略 → `transformation.ability.desc.<技能id>` | Shift 悬停显示的主动技能说明，本地化键或直接文本                         |

**`ability.effects[]` 元素字段**

每一项可只写效果 id 字符串（等价于 `duration: 200`、`amplifier: 0`），也可写成对象：

| 字段          | 类型        | 默认值 / 范围            | 作用                             |
|-------------|-----------|---------------------|--------------------------------|
| `effect`    | 资源 id 字符串 | 必填                  | 状态效果 id，如 `minecraft:strength` |
| `duration`  | 整数        | `200`；1 ~ 1,000,000 | 持续刻数                           |
| `amplifier` | 整数        | `0`；0 ~ 255         | 效果等级（0 = I 级，1 = II 级）         |

**`attributes` 可用键**（值为绝对值，默认从生物类型自动继承，不含 `scale` 与 `movement_speed`；写了的键以 JSON 为准）：`max_health`、`movement_speed`、`swim_speed`、`attack_damage`、`attack_speed`、`attack_knockback`、`armor`、`armor_toughness`、`knockback_resistance`、`step_height`、`scale`、`jump_strength`、`entity_interaction_range`、`block_interaction_range`、`safe_fall_distance`、`fall_damage_multiplier`、`gravity`、`luck`。生命上限优先取当前世界 64 格内同类型活体的运行期实际值。

**`variant` 写法**：按原版实体存档 NBT 写需要区分的键（如 `powered`、`Size`、`IsBaby`、`Color`、`Variant`），只写区分字段，不写坐标、`Motion`、`UUID` 等运行时字段；击杀收录按实际 NBT 匹配，条件键越多优先级越高，嵌套复合标签递归比较、数字按数值比较。

**消耗物品 / 组合代价示例**：

```json
// 例 1：只消耗物品——牛：3 个小麦
{
  "entity": "minecraft:cow",
  "category": "animal",
  "items": [
    { "item": "minecraft:wheat", "count": 3 }
  ]
}
```

```json
// 例 2：经验等级 + 物品组合——苦力怕：1 级经验 + 2 个火药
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
// 例 3：经验值 + 物品 + 标签物品——铁傀儡：100 点经验 + 4 个铁锭 + 任意 2 个原木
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
// 例 4：三种代价同时生效——监守者：1 级经验 + 500 点经验值 + 1 个幽匿催发体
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

- `items[].item` 支持物品 id、标签（`"#minecraft:logs"`）或原版 Ingredient 写法（数组 / `{"item":...}` / `{"tag":...}`）；`count` 不写默认 1。
- `xp_levels` 扣当前经验等级；`xp_points` 扣总经验值（不是单个等级内的进度，按「等级累计总经验 + 当前经验条进度」换算，可能掉级）；`items` 按背包内满足条件的物品总数扣除。
- `enableCosts` 为 `false` 或玩家处于创造模式时不检查也不扣除任何代价。
- 内置犰狳额外把 `attributes.movement_speed` 设为 `0.077`：行走比玩家常速慢，疾跑时乘原版 +30% 后约为 `0.1`，正好等于原来的常速。
- 内置美西螈只设 `attributes.swim_speed: 3.0`：1.21.1 的 `LivingEntity.travel` 会把水中加速度直接乘 `swim_speed`，等效普通玩家游泳的约 3 倍；刻意不改 `movement_speed`，否则提高玩家移速会触发视野拉伸的"加速特效"。陆地上由移动注入把水平移动输入乘 `0.5`，等效回落为 `0.05` 的慢爬速度。
- `attributes` 默认从生物类型默认属性自动继承（不含 `scale` 与 `movement_speed`），写了的键以 JSON 为准；可用键：`max_health`、`movement_speed`、`swim_speed`、`attack_damage`、`attack_speed`、`attack_knockback`、`armor`、`armor_toughness`、`knockback_resistance`、`step_height`、`scale`、`jump_strength`、`entity_interaction_range`、`block_interaction_range`、`safe_fall_distance`、`fall_damage_multiplier`、`gravity`、`luck`。
- 生命上限优先取当前世界 64 格内同类型活体的运行期实际值（含难度模组注入的属性修饰），按变体匹配、找不到活体时回退生物默认属性；卡片血量与形变生效血量共用这一来源，且只观察生命上限，不继承活体身上的药水或装备临时增益。

**技能 ability**：形变生物的 V 键技能由 JSON 决定，字段里写技能 id，内部按 id 找处理器调用；冷却刻数、伤害等参数也都在 JSON 里配，不需要改代码。

```json
// 写法 1：只写技能 id，使用内置默认冷却
{ "entity": "minecraft:creeper", "ability": "creeper_explode" }
```

```json
// 写法 2：对象写法，冷却、参数与技能说明全由 JSON 控制（内置带技能的 JSON 都是这种写法）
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
// 写法 3：明确关闭技能，不再回退到按生物类型的默认技能
{ "entity": "minecraft:cow", "ability": "none" }
```

```json
// 写法 4：给任意生物配一个纯 JSON 的伤害技能——伤害射线：最远 12 格、伤害 6、击退 1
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
// 写法 5：状态效果技能 apply_effects——给自己上力量与抗性提升，或对周围生物上缓慢与虚弱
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

`ability.effects` 是一个数组，每一项可以只写效果 id 字符串（默认 200 刻、等级 0），也可以写成对象指定 `duration`（持续刻数，默认 200）与 `amplifier`（等级，默认 0，即 I 级为 0、II 级为 1）。

冷却规则：`ability.cooldown_ticks` 单位为游戏刻（20 刻 = 1 秒），写在对象里就会覆盖该技能的默认冷却，写 `0` 表示无冷却；不写则用技能的默认冷却。内置 12 个带技能的生物 JSON 已全部显式写上 `cooldown_ticks` 与伤害相关参数，直接改数值即可调整。

说明文本：`ability.description` 与顶层 `passive` 都可以写**本地化键**（如 `transformation.ability.desc.creeper_explode`、`transformation.passive.flight`，在 `assets/<命名空间>/lang/zh_cn.json` 等语言文件里定义）或直接写文字；游戏内会先查当前语言是否存在该键，存在就按语言文件翻译显示，不存在就原样显示文本。不写 `ability.description` 时按技能 id 默认查找内置键 `transformation.ability.desc.<技能id>`。`passive` 可写单个字符串或字符串数组，按住 Shift 悬停卡片时与自动推导的被动一起显示（同一本地化键自动去重）。

内置技能 id 与可配参数如下（参数写在 `params` 里，不写用默认值；`cooldown_ticks` 不写用默认冷却）：

- `creeper_explode`：默认冷却 200 刻（10 秒）；参数 `power`（3.0）、`fire`（false）、`break_blocks`（true）；原地引发与苦力怕相同的爆炸，受 mobGriefing 规则控制是否破坏方块，`break_blocks` 写 false 则只炸不毁方块；爆炸不会伤害释放者自己，也不会把释放者击退
- `enderman_teleport`：默认冷却 40 刻（2 秒）；参数 `range`（32）；瞬移到准星位置并自动找安全落点
- `endermite_teleport`：默认冷却 80 刻（4 秒）；参数 `range`（8）、`vertical_range`（8）、`attempts`（16）；周围随机瞬移
- `blaze_fireball`：默认冷却 180 刻（9 秒）；参数 `min_count`（3）、`max_count`（5）、`charge_ticks`（60，蓄力 3 秒）、`fire_interval_ticks`（6，每 0.3 秒一颗）；按原版烈焰人节奏逐颗发射 3~5 颗三角分布散射的小火球
- `shoot_arrow`：默认冷却 20 刻（1 秒）；无参数；沿视线射出一支箭矢
- `shoot_wind_charge`：默认冷却 40 刻（2 秒）；无参数；沿视线召唤一颗风弹
- `elder_guardian_beam`：默认冷却 200 刻（10 秒）；参数 `duration_ticks`（100）、`damage_step`（5.0）；锁定视线生物射出原版激光，每秒伤害递增 5 点，无目标则不进冷却
- `guardian_beam`：默认冷却 200 刻（10 秒）；参数 `duration_ticks`（60）、`damage_step`（4.0）；复用原版守卫者激光链路，持续 3 秒且每秒伤害递增 4 点，无目标则不进冷却
- `illusioner_clones`：默认冷却 400 刻（20 秒）；参数 `count`（4）、`duration_ticks`（200）；本体隐身 10 秒，并按原版幻术师方式把本体模型在周围 4 个随机偏移（±3 格，3 刻缓动换位，受伤或每 60 秒重排）处各渲染一遍作为可见分身（不生成实体，与原版分身一样可穿墙）
- `shulker_bullet`：默认冷却 40 刻（2 秒）；无参数；向准星目标发射一颗自动追踪的潜影贝漂浮子弹，无目标则不进冷却
- `wither_skull`：默认冷却 40 刻（2 秒）；无参数；沿视线发射一颗原版凋零头，命中后爆炸并施加凋零
- `dragon_fireball`：默认冷却 200 刻（10 秒）；无参数；从龙首位置吐出一颗原版龙息弹，命中后生成龙息区域效果云
- `ghast_fireball`：默认冷却 60 刻（3 秒）；参数 `explosion_power`（1）；大火球
- `evoker_fangs`：默认冷却 100 刻（5 秒）；参数 `count`（8）；沿视线生成一排尖牙
- `witch_potion`：默认冷却 60 刻（3 秒）；参数 `speed`（0.75）；随机减益喷溅药水
- `snowball_volley`：默认冷却 30 刻（1.5 秒）；参数 `count`（10）、`spread`（10）、`speed`（1.5）；扇形雪球连射
- `llama_spit`：默认冷却 40 刻（2 秒）；参数 `speed`（1.5）；吐口水
- `sonic_boom`：默认冷却 200 刻（10 秒）；参数 `range`（15）、`damage`（10）、`knockback`（2）；音爆射线并击退
- `cow_milk`：默认冷却 100 刻（5 秒）；参数 `hunger_ticks`（200）；手持空铁桶挤奶
- `mooshroom_stew`：默认冷却 100 刻（5 秒）；参数 `hunger_ticks`（200）；无需手持物品，直接得到一碗蘑菇煲（背包满则掉在脚边）并让自身短暂饥饿
- `shear_wool`：默认冷却 7200 刻（6 分钟）；参数 `count`（1）；需手持剪刀，剪下羊毛掉在脚边，未持剪刀则不进冷却
- `sniff_dig`：默认冷却 7200 刻（6 分钟）；需站在 `transformation:sniff_dig_blocks` 标签的方块上，播放嗅探挖掘动画后掉出随机战利品（种子、胡萝卜、马铃薯等），站错方块则不进冷却，嗅探期间水平移动被锁定
- `damage_ray`：默认冷却 40 刻（2 秒）；参数 `range`（15）、`damage`（8）、`knockback`（0.5）、`bypass_armor`（false）；通用伤害射线，沿视线命中射线上所有生物并击退，`bypass_armor` 为 true 时改用无视护甲的魔法伤害
- `damage_area`：默认冷却 60 刻（3 秒）；参数 `radius`（4）、`damage`（6）、`knockback`（0.5）、`bypass_armor`（false）；通用范围伤害，对自身周围半径内生物造成伤害并向外击退，不含释放者自己
- `apply_effects`：默认冷却 200 刻（10 秒）；参数 `target`（self，可写 nearby 对周围生物生效）、`radius`（5，nearby 时作用半径）、`include_self`（false，nearby 时是否也加给自己）；配合 `ability.effects` 数组使用，把列出的状态效果加给目标，未知效果 id 会记一次警告并跳过，没有任何有效效果时不进冷却。内置美西螈用此技能给自己上 1 分钟水下呼吸，并开启 `water_breathing_link` 让效果期间陆地也不窒息
- `give_item`：默认冷却 200 刻；参数 `item`（物品资源 id，必填）、`count`（数量，默认 1，上限 6400）；把物品直接放进背包，背包满时掉在脚下，物品 id 不存在时记一次警告并跳过且不进冷却
- `drop_item`：默认冷却 200 刻；参数同 `give_item`，但物品直接掉在玩家脚下不进背包。内置犰狳形变使用该技能：冷却 7200 刻（6 分钟）掉落 1 片犰狳鳞甲

被动说明：按住 Shift 时，被动会优先按实际生效的特性自动推导并显示——夜视（`transformation:night_vision` 标签，默认蝙蝠）、缓降（`transformation:slow_falling` 标签，默认鸡）、水陆速度（`transformation:amphibious_speed` 标签，默认海龟，陆地移速减半、水中游速提升 50%）、挖掘疲劳免疫（`transformation:mining_fatigue_immune` 标签，默认美西螈）、击杀恢复（`transformation:kill_regeneration` 标签，默认美西螈，每次击杀生物 35% 概率获得 5 秒生命恢复 I）、飞行（`transformation:can_fly` 标签）、火焰免疫（`fireImmune` 生物）、水下呼吸（`can_breathe_under_water` 标签）、怕水（`water_sensitive` 标签）、日光燃烧（`burns_in_daylight` 标签）、高温融化（`melts_in_hot_biome` 标签），岸上窒息（`transformation:drowns_on_land` 标签，显示"在岸上会窒息，水下不会消耗氧气"，优先于通用水下呼吸条目）也会自动显示；犰狳蜷缩、美西螈水陆两栖、骆驼卧下等带额外 JSON 说明的被动（`passive` 字段）也会一并显示（美西螈的该说明已覆盖水陆两栖，只显示这一条，不重复展示通用水生条目）。详情里的“该生物拥有被动能力”“该生物拥有技能”两条提示由 `transformation:has_passive` / `transformation:has_ability` 标签驱动，新增形变只需把实体 id 加进对应标签即可显示；只打标签没写具体说明时只显示非 Shift 提示行，Shift 不再重复显示「拥有特殊被动能力」这类空话。想写具体说明时仍在 JSON 里加 `passive` 或 `ability`，例如：

```json
// 单个本地化键或文本
{ "entity": "minecraft:chicken", "passive": "transformation.passive.slow_falling" }

// 多个：本地化键与直接文本混用
{ "entity": "mymod:sky_whale", "passive": ["transformation.passive.flight", "可以在云层上滑翔"] }
```

- 伤害参数：爆炸类用 `creeper_explode.power`、`ghast_fireball.explosion_power`；音爆用 `sonic_boom.damage` / `knockback` / `range`；所有技能都能用 `damage_ray` / `damage_area` 自由配伤害、范围、击退与是否穿甲。原版投掷物与尖牙的伤害由原版类固定（`evoker_fangs` 尖牙 6 点、`llama_spit` 1 点、`snowball_volley` 雪球无直接伤害），需要自定义数值时用 `damage_ray` / `damage_area` 或爆炸参数。
- 内置 12 个带技能的生物（creeper、enderman、endermite、blaze、ghast、evoker、witch、snow_golem、llama、trader_llama、warden、cow）的 JSON 里已经写了 `ability`（闪电苦力怕变体另外配了威力 6 的 `creeper_explode`），其余生物没写也没有默认技能。
- 没写 `ability` 的旧数据包会回退到按生物类型的默认技能（和改之前一致）；写了未登记的技能 id 时只打一次警告并按无技能处理，不影响数据包加载。

**实体变体 variant**：同一个实体类型的特殊状态（如闪电苦力怕）写成独立定义文件，`entity` 仍填基础实体类型，`variant` 写要套在实体 NBT 上的键值（键名与原版实体存档一致，如 `powered`、`Size`、`IsBaby`、`Color`、`Variant` 等），只写需要区分的状态键，不要写坐标、`Motion`、`UUID` 这类运行时字段。

```json
// creeper_charged.json：闪电苦力怕变体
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

规划与行为：

- 不新增分类按钮或页签：主列表按实体类型聚合，一种生物只显示一张基础形态卡（不写 `variant` 的定义）；点击这张卡进入变体选择子界面，里面按同样卡片样式列出该实体的全部形变，点左上「← 返回」或按 Esc 回到主列表。只有一种定义的生物点击后直接形变，行为和以前一样。
- 分类计数按实体去重，不再把变体重复计入；收藏分类里任一变体被收藏，该生物卡就会显示。
- 主列表里带变体的卡（同一实体有多份定义）在悬停详情里显示「该生物拥有变体」：未按住 Shift 时是一行提示、左键提示改为「选择变体」；按住 Shift 时用「变体：」分组列出该实体全部形变名字（基础形态在前、变体按 id 升序）。变体是数据结构本身决定的，不用标签；变体子界面里每张卡就是具体形态，不再重复提示。
- 变体是完整的一份形变定义：可单独设置名字、颜色、代价、属性、技能，可独立收录、收藏、切换形态；变体子界面里未收录的变体显示带变体外观的锁定卡，创造模式可直接点击形变。
- 击杀收录按实体实际 NBT 匹配：击杀闪电苦力怕解锁 `transformation:creeper_charged`，击杀普通苦力怕解锁 `transformation:creeper`；条件键越多越优先，没有命中任何变体时回退到基础定义。
- 界面卡片预览、物品栏预览、第三人称形变模型与第一人称手臂都会先把 `variant` NBT 套到假实体上再渲染，所以闪电苦力怕的充能发光层会正常显示；没有写 `variant` 的基础定义不受影响。
- 内置变体共 113 份（含闪电苦力怕），字段按 1.21.1 实体存档确认，基础形态（虎斑猫、浅灰狼、白羊、白马、红蓝鹦鹉、棕兔、普通山羊、奶油羊驼、红蘑菇牛、普通熊猫、原生潜影贝、柯布鱼、平原村民、平原僵尸村民等）不写 `variant`，作为通配符兜底，不重复建卡：
  - 注册键字符串：`frog_warm` / `frog_cold`（`variant` 为 `minecraft:warm` / `minecraft:cold`）、`fox_snow`（`Type: snow`）、猫 10 色与狼 8 色（`variant` 为 `minecraft:<键名>`）。
  - 整数枚举：`axolotl_wild/gold/cyan/blue`（`Variant: 1~4`）、羊 15 色（`Color: 1~15`）、马 6 色（`Variant: 1~6`，低 8 位毛色、高 8 位花纹）、鹦鹉 4 色（`Variant: 1~4`）、兔子 6 型（`RabbitType: 1~5, 99`）、羊驼与商队羊驼各 3 色（`Variant: 1~3`）、潜影贝 16 色（`Color: 0~15`）。
  - 复合标签与布尔：`panda_brown/weak`（`MainGene`/`HiddenGene` 均为 `brown`/`weak`）、`goat_screaming`（`IsScreamingGoat: true`）、`goat_hornless`（`HasLeftHorn`/`HasRightHorn: false`）、`mooshroom_brown`（`Type: brown`）、村民与僵尸村民各 9 种（`VillagerData` 的 `type` 群系 5 种与 `profession` 职业 4 种，省略 `level` 以匹配任意等级）。
  - 热带鱼 11 种花纹：`Variant` 为位编码 `patternId | 白身(0)<<16 | 红纹(14)<<24`，只让图案不同。
  - `creeper_charged.json`（闪电苦力怕，`powered: true`，技能威力 6.0）仍走 `EXTRA_DEFINITIONS` 单独配置技能。

## 兼容其他模组与数据包

**标签 JSON 格式**（`data/transformation/tags/entity_type/<标签>.json`）：`replace` 为布尔，默认 `false`（`true` 表示覆盖而非追加），`values` 为实体 id 或 `#子标签` 数组。例：

```json
{
  "replace": false,
  "values": ["mymod:my_mob", "#mymod:my_family"]
}
```

- **全部自定义实体类型标签已 datagen 化**：标签键统一在 `com.chinaex123.transformation.init.MODEntityTags` 注册，内容由 `MODEntityTagsProvider` 生成到 `src/generated/resources/data/transformation/tags/entity_type/`。改内置名单时改 provider 里的常量表后跑 `gradlew runData`，不要去编辑生成目录；源码 `src/main/resources` 下不再保留手写标签。其他模组/数据包仍可往同名标签追加自己的生物（`data/transformation/tags/entity_type/<标签>.json`，`replace` 用 `false`）：
  - `transformation:burns_in_daylight`（默认：skeleton、stray、zombie、zombie_villager、drowned、phantom）——白天阳光燃烧。
  - `transformation:water_sensitive`（默认：blaze、enderman、strider、snow_golem）——接触水受伤。
  - `transformation:melts_in_hot_biome`（默认：snow_golem）——在 `snow_golem_melts` 群系持续受伤。
  - `transformation:can_fly`（默认：allay、bat、bee、blaze、ender_dragon、ghast、parrot、phantom、vex、wither）——形变后保留飞行能力（双击空格切换飞行）。
  - `transformation:drowns_on_land`（默认：axolotl、cod、dolphin、elder_guardian、glow_squid、guardian、pufferfish、salmon、squid、tadpole、tropical_fish、turtle）——岸上会窒息：水中/雨中/气泡柱里回满氧气且不显示氧气条，上岸后每刻消耗 1 点氧气（约 15 秒耗尽），耗尽后按原版美西螈的干涸方式造成 2 点伤害；这些内置水生形变都开启了 `water_breathing_link`，带着水下呼吸效果时陆地也不窒息。
  - `transformation:undrownable`（默认为空）——在水中和陆地上都不会窒息，优先级高于 `drowns_on_land`；给任意实体 id 打上该标签即可让对应形变完全跳过氧气机制。
  - `transformation:night_vision`（默认 bat）、`transformation:slow_falling`（默认 chicken）——形变后的虚拟夜视与缓降，原先写死在代码里的类型判断已改为标签。
  - `transformation:amphibious_speed`（默认 turtle）——形变后陆地移速减半、水中游泳速度提升 50%。陆地用移动输入缩放实现，水中靠 `swim_speed` 属性提升，两者都在 `MorphTraits.AMPHIBIOUS_LAND_SPEED_FACTOR` / `AMPHIBIOUS_WATER_SPEED_FACTOR` 常量里调整；该标签同时自动带出两条被动说明。
  - `transformation:mining_fatigue_immune`（默认 axolotl）、`transformation:kill_regeneration`（默认 axolotl）——形变后免疫挖掘疲劳，以及每次击杀生物 35% 概率获得 5 秒生命恢复 I；概率与时长在 `MorphTraits.KILL_REGEN_CHANCE` / `KILL_REGEN_TICKS` 常量里调整。
  - `transformation:poison_on_attack`（默认 bee）——攻击命中时 30% 概率给目标中毒 30 秒，成功时自身扣半颗心；参数在 `MorphTraits.BEE_POISON_*` 常量里调整。
  - `transformation:camel_regeneration`（默认 camel）——每游戏刻 1/900 概率回复半颗心；分母与回血量在 `MorphTraits.CAMEL_REGEN_*` 常量里调整。
  - `transformation:cat_traits`（默认 cat、ocelot）——驱赶 6 格内苦力怕与 16 格内幻翼、可见隐身生物、步行 +25% 且疾跑 +75% 三项一起生效；倍率在 `MorphTraits.FELINE_WALK_FACTOR` / `FELINE_SPRINT_FACTOR` 常量里调整。
  - `transformation:flops_on_land`（默认 cod、pufferfish、salmon、tropical_fish、tadpole）——形变在陆地时复刻对应鱼类的扑腾跳跃与音效，只影响客户端假实体外观。
  - `transformation:fast_swimmer`（默认 dolphin）——水中移动输入 ×1.5，并由 `swim_speed` 属性同步放大水中加速度；倍率在 `MorphTraits.FAST_SWIMMER_WATER_SPEED_FACTOR`。
  - `transformation:mount_speed`（默认 donkey、horse、mule）——陆地步行输入 ×1.2，倍率在 `MorphTraits.MOUNT_WALK_FACTOR`。
  - `transformation:fox_terrain`（默认 fox）——穿过甜浆果丛不减速不受伤，站在细雪上不陷入。
  - `transformation:frog_traits`（默认 frog）——陆地移动输入 ×0.4 并同步慢速动画；常态腮部鼓动、潜行伸舌；击杀岩浆怪 25% 概率掉落对应变体蛙明灯，概率在 `MorphTraits.FROGLIGHT_DROP_CHANCE`，温带/温暖/寒冷分别掉落翠绿/赭黄/珍珠蛙明灯。
  - `transformation:parrot_traits`（默认 parrot）——附近唱片机开始播放时跳舞，吃曲奇获得 45 秒中毒 V（时长/等级在 `MorphTraits.PARROT_COOKIE_POISON_*`）。
  - `transformation:rabbit_jump`（默认 rabbit）——持续给予跳跃提升 III。
  - `transformation:snow_trails`（默认 snow_golem）——行走时像原版雪傀儡一样在脚边四个偏移格放置真实雪层，服务端执行并受 canEntityGrief 约束。
  - `transformation:strider_traits`（默认 strider）——离开岩浆时切冷色发紫纹理并打寒颤、熔岩外移动输入 ×0.5（岩浆内正常），倍率在 `MorphTraits.STRIDER_LAND_SPEED_FACTOR`。
  - `transformation:villager_discount`（默认 villager）/ `transformation:wanderer_markup`（默认 wandering_trader）——与村民/流浪商人交易价格分别 -20% / +10%，对两类商人交易都生效。
  - `transformation:spider_climb`（默认 spider、cave_spider）——贴着实心墙时视作可攀爬，复用原版攀爬移动与防摔落逻辑；`transformation:cave_spider_poison`（默认 cave_spider）——攻击生物必定给予 30 秒中毒；`transformation:breeze_projectile_immune`（默认 breeze）——免疫除 `minecraft:wind_charge` 以外的弹射物直接伤害；`transformation:hoglin_launch`（默认 hoglin、zoglin）——攻击把目标抛飞约 4 格高并击退约 4 格；`transformation:husk_hunger`（默认 husk）——攻击附加 30 秒饥饿；`transformation:ravager_knockback`（默认 ravager）——攻击击退约 6 格；`transformation:shulker_projectile_immune`（默认 shulker）——免疫弹射物直接伤害；`transformation:shulker_teleport_on_hurt`（默认 shulker）——受伤后有 25% 概率随机瞬移到附近。
  - `transformation:has_passive`、`transformation:has_ability`、`transformation:has_extra_action`——只控制详情提示是否显示“该生物拥有被动能力”“该生物拥有技能”“该生物拥有额外动作”，默认收录当前所有内置被动/技能形变，extra_action 默认有 allay 与 fox；新增形变加标签即可显示，和 JSON 的 `passive` / `ability` 是或的关系，不会让旧数据包失效。额外动作的详细文案按实体路径查 `transformation.extra_action.<实体路径>`（如 `transformation.extra_action.allay`），没有则 Shift 不显示额外动作详情。按住 Shift 展开的说明会自动按中文分号、英文分号、顿号、竖线或换行拆条：只有一条时仍是「标题：内容」单行，两条及以上改成标题单独一行、每条前面加「- 」各占一行；主动技能、被动、额外动作三处都适用。
  - `transformation:goat_horn_blocks`（方块标签，默认 stone、packed_ice、iron_ore、coal_ore、copper_ore、emerald_ore 与各原木/去皮原木，不含深层矿石与菌柄）——山羊冲撞撞到这些方块时掉一只角，最多两只；可通过数据包覆写该标签增删方块。
  - `transformation:sniff_dig_blocks`（方块标签，默认 dirt、grass_block、mycelium、coarse_dirt、rooted_dirt、moss_block、mud、muddy_mangrove_roots）——嗅探兽形变站在这些方块上才能嗅探挖掘；苍白苔藓块在 1.21.1 不存在故未收录，可通过数据包覆写该标签增删方块。
  - 火焰免疫直接读 `EntityType.fireImmune()`，水下呼吸读原版 `#minecraft:can_breathe_under_water` 标签，模组生物只要类型注册时设置或数据包打标签即可生效。
- **同类免战**：`json` 里写任意模组生物，形变成该生物后同 `EntityType` 的模组生物自动免战，无需额外适配。除了原版 `NearestAttackableTargetGoal` 与 `TargetGoal` 两处拦截，还在 `Mob.setTarget` 入口统一过滤，Brain 驱动（猪灵、疣猪兽等）与模组自定义索敌只要走 `setTarget` 也会被拦下。需要“同族跨类型”“捕食者/猎物”等规则时用 API 追加：
  ```java
  // 返回 true 表示该生物无视该形变玩家（玩家处于 15 秒敌意期时不生效）
  MorphTraits.registerTruceRule((mob, player) -> mob.getType() == EntityType.ZOMBIFIED_PIGLIN
          && MorphTraits.currentType(player) == EntityType.ZOMBIE);
  ```
- **技能扩展**：其他模组可以注册新的技能 id，然后直接在自己的形变 JSON 的 `ability.type` 里写这个 id；也可以继续按生物类型登记默认技能：
  ```java
  // 注册可被 JSON 调用的技能处理器：params 来自 JSON 的 ability.params
  MorphAbilities.registerHandler("my_ability", params -> new MyAbility(params.getInt("count", 1)));
  // 按生物类型登记默认技能（JSON 没写 ability 时生效）
  MorphAbilities.register(myMobType, new MyAbility());
  MorphAbilities.registerSimple(myMobType, 60, player -> { ... return true; });
  ```
- **音效覆盖**：模组生物重写了原版受伤/死亡/落地/脚步声/环境音方法的会自动生效；如果它的音效不走这些方法或需要换声音，注册覆盖即可（未填的字段回退默认读取）：
  ```java
  MorphSounds.registerOverride(myMobType, new MorphSounds.SoundOverride(
          SoundEvents.BLAZE_HURT, SoundEvents.BLAZE_DEATH, SoundEvents.BLAZE_AMBIENT,
          SoundEvents.BLAZE_BURN, 1.0F, 1.0F));
  ```
- 仍有边界的部分：技能不会凭空生成，没有注册技能的模组生物按 V 只提示没有技能；
- 音效走生物自身 `tick` 触发的特殊音、GeckoLib 动画音不会复刻；
- 不在上述两个索敌入口也不调用 `setTarget` 的极端自定义 AI 无法拦截。
