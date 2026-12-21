# Transformation（形变）— Minecraft 1.21.1 / NeoForge

击杀生物收录其形变，按 `O` 打开「形变 / 图鉴」界面，消耗配置好的代价切换形态。
所有形变由 JSON 数据包定义；代码按 API / 数据 / 网络 / 客户端分层，便于二次开发与附加包扩展。

## 玩法

- 首次击杀生物：收录该形变（`requireKillToUnlock` 可关），生物模型化作半透明魂魄、从死亡位置直线飘向击杀者并淡出；重复击杀不再播放。
- `O` 键打开界面：
  - 顶部页签：**形变**（已收录，可切换） / **图鉴**（游戏内所有生物，未收录显示剪影）。
  - 左侧分类：**生物** / **怪物**（形变页在怪物下方多一个 **收藏**）。
  - 卡片：生物模型、名字、血量；模型朝向跟随鼠标视角（转角按体型自适应：限制最宽处横向摆动 ≤6px，最大转角 15°~60°，俯仰 ≤±20°；宽长体型如蜘蛛转得小、窄高体型转得多）；左键形变为该生物（当前形态则取消形变），右键收藏 / 取消收藏；滚轮按行翻页，也可按住右侧滚动条上下拖拽。
- 被动特性：火焰免疫类生物（烈焰人、岩浆怪、炽足兽等）免疫火焰与岩浆；水生生物（鱼、鱿鱼、溺尸、守卫者等）可在水下呼吸；烈焰人、末影人、炽足兽、雪傀儡接触水会受伤。
- 音效：形变后受伤、死亡、落地音效与脚步声改用形变生物自己的音效（通过假实体调用生物音效逻辑，脚步声按玩家位置播放）；有环境音的生物按环境音间隔随机播放环境音。
- 环境与温度：骷髅、流浪者、僵尸、僵尸村民、溺尸、幻翼形变后白天暴露在阳光下会燃烧（戴头盔先消耗头盔耐久，损坏后清空头盔栏）；雪傀儡形变在 `snow_golem_melts` 群系持续受到 1 点火焰伤害；蝙蝠形变获得夜视效果。创造模式、旁观与死亡状态不触发燃烧与高温伤害。
- AI 同类免战：形变成某种生物后，同类型的生物不会主动把玩家选作攻击目标，已在追击的也会放弃；玩家对任意生物造成伤害（近战、弓箭、三叉戟等）后进入 15 秒敌意状态，期间所有敌对生物恢复主动攻击。
- `V` 键释放当前形变生物的技能：苦力怕同款爆炸（破坏方块，受 mobGriefing 规则控制）、末影人瞬移到准星位置、末影螨随机瞬移、烈焰人/恶魂火球、唤魔者尖牙、女巫喷溅药水、雪傀儡雪球连射、羊驼/行商羊驼吐口水、监守者音爆、牛挤奶（手持空铁桶）；冷却中动作栏提示剩余秒数。
- 形变状态下第一人称空手抬手：显示形变生物的手部模型（人形取左右手臂，四足/羊驼/豹猫/劫掠兽取前腿，灾厄村民与铁傀儡取手臂，鱿鱼取触手，烈焰人取短棒；其余没有手部部件的生物第一人称隐藏手臂），走该生物渲染器自己的渲染层，持物品时照常渲染物品。
- 形变状态下打开原版物品栏 / 创造模式物品栏：玩家模型预览也显示为形变后的生物，同样跟随鼠标转头并按体型自适应缩放；预览里模型自带的上下浮动按体型衰减（体型相对 1.8 格的比例平方，下限 0.10：悦灵等小体型只保留轻微浮动，人类体型及以上保持原版幅度，世界里不受影响）。
- 代价不足、未收录等操作会在动作栏给出提示；创造模式下无视代价直接形变（提示框显示「无消耗」）。
- 创造模式的额外便利：在「图鉴」页里，任何有形变定义的生物卡片都不再显示剪影，直接左键就能形变，无需先击杀收录；击杀仍照常把该生物收录进「形变」页（未收录的不能右键收藏）。

## 数据包 JSON

路径：`data/<命名空间>/transformation/morph/<名称>.json`（注册表 key 为 `transformation:morph`，本模组内置 80 个原版生物定义位于 `data/transformation/transformation/morph/`）。

**内置数据代价规则**：41 个生物（`category: "animal"`）统一 `xp_points: 100`；39 个怪物（`category: "monster"`）统一 `xp_levels: 1`。不写任何代价字段就是免费形变；`xp_levels`、`xp_points`、`items` 可以同时写，会全部检查并一起扣除。

通用字段：

```json
{
  "entity": "minecraft:creeper",      // 必填，实体类型
  "name": "自爆虫",                    // 可选，自定义显示名；不写则自动读取实体本地化名
  "name_color": "#7CFC8A",            // 可选，名字颜色（#RRGGBB）
  "category": "monster",              // 可选，animal（界面显示“生物”）/ monster；不写则自动归类（实现 Enemy 的算怪物）
  "xp_levels": 1,                     // 可选，形变消耗的经验等级
  "xp_points": 100,                   // 可选，形变消耗的经验值
  "items": [                          // 可选，形变消耗的物品
    { "item": "minecraft:gunpowder", "count": 2 }
  ],
  "attributes": { "max_health": 20.0 }, // 可选，覆盖自动继承的属性目标值（绝对值）
  "ability": "creeper_explode"        // 可选，技能 id 或对象；不写按生物类型回退默认技能，"none" 关闭技能
}
```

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
- `attributes` 默认从生物类型默认属性自动继承（不含 `scale` 与 `movement_speed`），写了的键以 JSON 为准；可用键：`max_health`、`movement_speed`、`attack_damage`、`attack_speed`、`attack_knockback`、`armor`、`armor_toughness`、`knockback_resistance`、`step_height`、`scale`、`jump_strength`、`entity_interaction_range`、`block_interaction_range`、`safe_fall_distance`、`fall_damage_multiplier`、`gravity`、`luck`。

**技能 ability**：形变生物的 V 键技能由 JSON 决定，字段里写技能 id，内部按 id 找处理器调用，参数和冷却也在 JSON 里配。

```json
// 写法 1：只写技能 id
{ "entity": "minecraft:creeper", "ability": "creeper_explode" }
```

```json
// 写法 2：对象写法，可覆盖冷却刻数并传参数（内置 ghast.json 就是这种）
{
  "entity": "minecraft:ghast",
  "ability": {
    "type": "ghast_fireball",
    "cooldown_ticks": 60,
    "params": { "explosion_power": 1 }
  }
}
```

```json
// 写法 3：明确关闭技能，不再回退到按生物类型的默认技能
{ "entity": "minecraft:cow", "ability": "none" }
```

内置技能 id 与可配参数如下（参数写在 `params` 里，不写用默认值；`cooldown_ticks` 不写用默认冷却）：

- `creeper_explode`：默认冷却 200 刻（10 秒）；参数 `power`（3.0）、`fire`（false）、`break_blocks`（true）；原地引发与苦力怕相同的爆炸，受 mobGriefing 规则控制是否破坏方块，`break_blocks` 写 false 则只炸不毁方块
- `enderman_teleport`：默认冷却 40 刻（2 秒）；参数 `range`（32）；瞬移到准星位置并自动找安全落点
- `endermite_teleport`：默认冷却 80 刻（4 秒）；参数 `range`（8）、`vertical_range`（8）、`attempts`（16）；周围随机瞬移
- `blaze_fireball`：默认冷却 30 刻（1.5 秒）；无参数；小火球
- `ghast_fireball`：默认冷却 60 刻（3 秒）；参数 `explosion_power`（1）；大火球
- `evoker_fangs`：默认冷却 100 刻（5 秒）；参数 `count`（8）；沿视线生成一排尖牙
- `witch_potion`：默认冷却 60 刻（3 秒）；参数 `speed`（0.75）；随机减益喷溅药水
- `snowball_volley`：默认冷却 30 刻（1.5 秒）；参数 `count`（10）、`spread`（10）、`speed`（1.5）；扇形雪球连射
- `llama_spit`：默认冷却 40 刻（2 秒）；参数 `speed`（1.5）；吐口水
- `sonic_boom`：默认冷却 200 刻（10 秒）；参数 `range`（15）、`damage`（10）、`knockback`（2）；音爆射线并击退
- `cow_milk`：默认冷却 100 刻（5 秒）；参数 `hunger_ticks`（200）；手持空铁桶挤奶

- 内置 12 个带技能的生物（creeper、enderman、endermite、blaze、ghast、evoker、witch、snow_golem、llama、trader_llama、warden、cow）的 JSON 里已经写了 `ability`，其余生物没写也没有默认技能。
- 没写 `ability` 的旧数据包会回退到按生物类型的默认技能（和改之前一致）；写了未登记的技能 id 时只打一次警告并按无技能处理，不影响数据包加载。

## 兼容其他模组与数据包

- **被动特性标签化**：内置判断改为读实体类型标签，其他模组/数据包可以往同名标签里追加自己的生物（`data/transformation/tags/entity_type/<标签>.json`，`replace` 用 `false`）：
  - `transformation:burns_in_daylight`（默认：skeleton、stray、zombie、zombie_villager、drowned、phantom）——白天阳光燃烧。
  - `transformation:water_sensitive`（默认：blaze、enderman、strider、snow_golem）——接触水受伤。
  - `transformation:melts_in_hot_biome`（默认：snow_golem）——在 `snow_golem_melts` 群系持续受伤。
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

