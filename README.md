# Transformation（化形）— Minecraft 1.21.1 / NeoForge

击杀生物收录其形变，按 `O` 打开「形变 / 图鉴」界面，消耗配置好的代价切换形态。
所有形变由 JSON 数据包定义；代码按 API / 数据 / 网络 / 客户端分层，便于二次开发与附加包扩展。

## 玩法

- 首次击杀生物：收录该形变（`requireKillToUnlock` 可关），生物模型化作半透明魂魄、从死亡位置直线飘向击杀者并淡出；重复击杀不再播放。
- `O` 键打开界面：
  - 顶部页签：**形变**（已收录，可切换） / **图鉴**（游戏内所有生物，未收录显示剪影）。
  - 左侧分类：**生物** / **怪物** / **Boss**（形变页在 Boss 下方多一个 **收藏**）。末影龙与凋灵归在 Boss 分类。
  - 卡片：生物模型、名字、血量；模型朝向跟随鼠标视角（转角按体型自适应：限制最宽处横向摆动 ≤6px，最大转角 15°~60°，俯仰 ≤±20°；宽长体型如蜘蛛转得小、窄高体型转得多）；左键形变为该生物（当前形态则取消形变），右键收藏 / 取消收藏；滚轮按行翻页，也可按住右侧滚动条上下拖拽；关闭界面后再次按 `O` 打开会恢复到上次的页签、分类与滚动位置。
  - 卡片悬停提示：除生命值、收录状态、代价与操作提示外，还会显示该生物拥有技能/被动的提示与击杀计数；击杀计数按形变分别累计、重复击杀也会增加，超过 10000 显示为 `10000+`。按住 `Shift` 悬停会显示精确击杀计数，并展开「主动技能：…」与「被动：…」详细说明（被动由实际生效的特性自动推导，也可在 JSON 里补充，见下文）。
- 被动特性：火焰免疫类生物（烈焰人、岩浆怪、炽足兽等）免疫火焰与岩浆；水生生物（鱼、鱿鱼、溺尸、守卫者等）可在水下呼吸；烈焰人、末影人、炽足兽、雪傀儡接触水会受伤；鸡形变获得缓降效果，下落速度受限且落地不摔伤，下落时鸡模型的左右翅膀会像原版鸡一样扇动；原本能飞的生物（悦灵、蝙蝠、蜜蜂、烈焰人、恶魂、鹦鹉、幻翼、恼鬼、旋风人等）形变后保留飞行能力，双击空格切换飞行，取消形变自动收回；犰狳形变按住潜行会像原版犰狳一样蜷缩成球（模型切蜷缩壳、播放蜷缩/展开音效），受到的伤害按原版公式变为 (伤害-1)/2 且不低于 0，但蜷缩期间不能自主移动（潜行解除后恢复）；蜜蜂形变攻击命中时 30% 概率使目标中毒 30 秒，成功时自身扣半颗心；骆驼形变每游戏刻有 1/900 概率回复半颗心；猫与豹猫形变会驱赶附近的苦力怕与幻翼、看见隐身生物，步行速度 +25%、疾跑速度 +75%。
- 音效：形变后受伤、死亡、落地音效与脚步声改用形变生物自己的音效（通过假实体调用生物音效逻辑，脚步声按玩家位置播放）；有环境音的生物按环境音间隔随机播放环境音。
- 环境与温度：骷髅、沼骸、流浪者、僵尸、僵尸村民、溺尸、幻翼形变后白天暴露在阳光下会燃烧（戴头盔先消耗头盔耐久，损坏后清空头盔栏）；雪傀儡形变在 `snow_golem_melts` 群系持续受到 1 点火焰伤害；蝙蝠形变获得夜视效果。创造模式、旁观与死亡状态不触发燃烧与高温伤害。
- AI 同类免战：形变成某种生物后，同类型的生物不会主动把玩家选作攻击目标，已在追击的也会放弃；玩家对任意生物造成伤害（近战、弓箭、三叉戟等）后进入 15 秒敌意状态，期间所有敌对生物恢复主动攻击。
- `V` 键释放当前形变生物的技能：苦力怕同款爆炸（破坏方块，受 mobGriefing 规则控制，不会伤到释放者自己）、末影人瞬移到准星位置、末影螨随机瞬移、烈焰人蓄力 3 秒后像原版一样每 0.3 秒逐颗吐出 3~5 颗小火球（冷却 9 秒）、恶魂火球、骷髅/沼骸/流浪者射出一支箭矢（冷却 1 秒）、旋风人召唤风弹（冷却 2 秒）、远古守卫者从眼睛射出激光锁定视线目标持续 5 秒且伤害每秒增加 5 点（冷却 10 秒）、守卫者从眼睛射出激光持续 3 秒且伤害每秒增加 4 点（冷却 10 秒）、幻术师制造 4 个分身并使本体隐身 10 秒（冷却 20 秒）、潜影贝向准星目标发射自动追踪的漂浮子弹（冷却 2 秒）、凋灵沿视线发射一颗凋零头（冷却 2 秒）、末影龙吐出一颗龙息弹并在命中处留下龙息云（冷却 10 秒）、唤魔者尖牙、女巫喷溅药水、雪傀儡雪球连射、羊驼/行商羊驼吐口水、监守者音爆、牛挤奶（手持空铁桶）、鸡在脚下生成一个鸡蛋（不直接进背包，冷却 6 分钟）、美西螈水下呼吸（1 分钟，期间陆地也不会窒息，冷却 1 分 10 秒）、海豚给予自身 30 秒海豚的恩惠 I（冷却 1 分钟）、哞菇直接得到一碗蘑菇煲并使自身短暂饥饿（无需手持桶或碗，冷却 5 秒）、山羊向前冲撞（伤害等于手持物品攻击伤害，撞到指定方块掉山羊角，冷却 10 秒）、羊手持剪刀剪下一团羊毛（冷却 6 分钟）、嗅探兽站在可嗅探泥土上按技能键嗅探并挖出随机战利品（嗅探期间无法移动，冷却 6 分钟）；冷却中动作栏提示剩余秒数。
- 动作与姿态复刻：假实体直接复制玩家的行走动画相位（四肢、翅膀摆动跟手），美西螈在水中快速游动且不消耗氧气（水中不显示氧气条），上岸后爬行较慢并像原版美西螈一样持续消耗氧气（陆地显示氧气条，约 15 秒耗尽后按干涸每秒受到 1 颗心伤害）；鸡与鹦鹉按离地状态扇动翅膀；蝙蝠离地切换飞行/待机动画；骆驼潜行会像原版一样卧下（播放卧下动画与音效、体型与眼高降低 1.43 格、卧下期间不能移动，松开后播起立动画）；狼、鹦鹉潜行会坐下；猫潜行趴下（原版趴睡动作）；狐狸潜行蹲伏压低身体，手持物品时第三人称用原版狐狸渲染层叼在嘴里，行走时尾巴左右摇摆；青蛙陆地慢走并同步慢速动画，腮部每 10 秒鼓动一次，潜行时伸出舌头；熊猫潜行坐下；北极熊潜行站立；美西螈潜行侧躺装死；潜影贝潜行合上壳；监守者与嗅探兽潜行会循环播放原版嗅探动作（以上潜行动作均为外观姿态，不改变移动与碰撞箱）；河豚、鳕鱼、鲑鱼、热带鱼、蝌蚪形变在陆地会按各自原版音效扑腾乱蹦；鱿鱼与发光鱿鱼的触手摆动和身体倾斜按原版游动动画推进。
- 悦灵形变：手持物品时第三人称按原版悦灵的渲染层把物品渲染在双手抱着（双手抬起动画同步原版插值）；10 格内有唱片机正在播放唱片时自动播放原版悦灵的跳舞动作，唱片播完或离开范围后停止（客户端通过原版 1010/1011 level event 跟踪播放状态，已加载区块的唱片机插唱片也能触发）。狐狸形变同样用原版渲染层把手持物品叼在嘴里，并在行走时摇摆尾巴。卡片悬停会显示「该生物拥有额外动作」，按住 Shift 展开具体说明。
- 其他形变被动：鹦鹉形变在附近唱片机开始播放唱片时跳舞，且不能吃曲奇——吃下会获得 45 秒中毒 V；兔子形变持续获得跳跃提升 III；雪傀儡形变像原版雪傀儡一样，走过的地方会留下真实雪层（受 mobGriefing 规则控制）；炽足兽形变离开岩浆会打寒颤并切换冷色发紫纹理，熔岩外移速降低 50%、岩浆内移速正常；村民形变与村民/流浪商人交易价格降低 20%，流浪商人形变则提高 10%；蜘蛛与洞穴蜘蛛形变可贴墙攀爬，洞穴蜘蛛攻击生物时必定使其中毒 30 秒；旋风人形变不受除风弹以外的任何弹射物直接伤害；疣猪兽与僵尸疣猪兽形变攻击时把生物抛向空中约 4 格高并击退约 4 格，且自带 60% 击退抗性（继承原版属性值）；尸壳形变攻击生物时使其获得 30 秒饥饿；劫掠兽形变攻击生物时将其击退约 6 格；潜影贝形变免疫弹射物直接伤害，受伤后有 25% 概率随机瞬移到附近；骷髅马形变夜晚移速提升 40%；凋零骷髅形变攻击生物施加 10 秒凋零 I；末影龙形变带原版扑翼与躯干摆动动画（悬停/落地时慢速摆翼，避免静止狂扇），碰撞箱按原版龙身核心部位调整为 4×3（原版 16×8 仅作整体包围且主实体无物理，直接套用会被地形卡住），开启飞行时按玩家碰撞箱扫过的前方通道撞破硬度低于黑曜石（50）的方块（通道宽度与高度匹配碰撞箱，受 mobGriefing 与保护规则控制，不掉落物品，遇到黑曜石等龙免疫方块即停止不穿透）；凋灵形变沿用原版飞行惯性（0.02 水平加速度与 0.6 竖直阻尼），身体朝速度方向平滑转向（静止时缓慢跟随视角），三个头颅相对身体最多偏转 ±50° 并按原版速率追踪，攻击生物施加 10 秒凋零 II。以上除疣猪兽击退抗性外均通过 `transformation:*` 实体标签驱动，按住 Shift 在卡片详情查看说明。
- 形变状态下第一人称空手抬手：显示形变生物的手部模型（人形取左右手臂，四足/羊驼/豹猫/劫掠兽取前腿，灾厄村民与铁傀儡取手臂，鱿鱼取触手，烈焰人取短棒；其余没有手部部件的生物第一人称隐藏手臂），走该生物渲染器自己的渲染层，持物品时照常渲染物品。
- 形变状态下打开原版物品栏 / 创造模式物品栏：玩家模型预览也显示为形变后的生物，同样跟随鼠标转头并按体型自适应缩放；预览里模型自带的上下浮动按体型衰减（体型相对 1.8 格的比例平方，下限 0.10：悦灵等小体型只保留轻微浮动，人类体型及以上保持原版幅度，世界里不受影响）。
- 代价不足、未收录等操作会在动作栏给出提示；创造模式下无视代价直接形变（提示框显示「无消耗」）。
- 创造模式的额外便利：在「图鉴」页里，任何有形变定义的生物卡片都不再显示剪影，直接左键就能形变，无需先击杀收录；「形变」页仍和生存模式一样只显示已收录的形变，不会因创造模式全解锁；击杀仍照常把该生物收录进「形变」页（未收录的不能右键收藏）。

## 数据包 JSON

路径：`data/<命名空间>/transformation/morph/<名称>.json`（注册表 key 为 `transformation:morph`，本模组内置 195 份定义位于 `data/transformation/transformation/morph/`：82 个原版生物加 113 份变体，覆盖闪电苦力怕、猫 10 色、狼 8 色、羊 15 色、马 6 色、鹦鹉 4 色、兔子 6 色、青蛙两色、雪狐、美西螈四色、蘑菇牛棕、羊驼/商队羊驼各 3 色、熊猫两型、山羊两型、热带鱼 11 种花纹、潜影贝 16 色、村民与僵尸村民各 9 种）。末影龙与凋灵也包含在内，形变后套用生物真实体型（末影龙 16×8 格、眼高约 6.8 格，会卡进狭小空间；凋灵 0.9×3.5 格），不做缩放妥协。

**名字本地化**：内置定义的 `name` 统一写 `transformation.morph.<定义文件名>`，中英文本由 `gen_morph_data.py` 写进 `assets/transformation/lang/zh_cn.json` 与 `en_us.json`；自定义数据包可写自己的本地化键，也可继续写直接文本（不含点的名字按原样显示）。

**内置数据代价规则**：41 个生物本体（`category: "animal"`）统一 `xp_points: 100`，动物变体继承同一代价（`xp_points: 100`）；40 个怪物（`category: "monster"`，含闪电苦力怕与潜影贝变色变体）统一 `xp_levels: 1`，僵尸村民等怪物变体继承同一代价；2 个 Boss（`category: "boss"`：末影龙、凋灵）统一 `xp_levels: 1`。不写任何代价字段就是免费形变；`xp_levels`、`xp_points`、`items` 可以同时写，会全部检查并一起扣除。

通用字段（示例把全部字段写齐，实际按需删掉可选字段即可）：

```json
{
  "entity": "minecraft:creeper",
  "name": "transformation.morph.creeper",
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

字段含义：

- `entity`：必填，生物类型的资源 id，例如 `minecraft:creeper`。
- `name`：可选，显示名。可写本地化键（如 `transformation.morph.creeper`）或直接文本；不写则取实体自身的本地化名。
- `name_color`：可选，名字颜色，`#RRGGBB` 格式。
- `category`：可选，分类为 `animal` / `monster` / `boss`。不写则自动归类：命中 `c:bosses` 标签算 Boss，实现 Enemy 的算怪物，其余算生物。
- `xp_levels`：可选，形变消耗的经验等级数。
- `xp_points`：可选，形变消耗的经验值点数。
- `items`：可选，形变消耗的物品列表，每项含 `item` 和 `count`。
- `attributes`：可选，形变后玩家属性的目标值（绝对值），会覆盖自动继承的属性。
- `ability`：可选，技能 id 字符串或技能对象；不写按生物类型回退默认技能，写 `"none"` 关闭技能。
- `variant`：可选，实体 NBT 片段，用于区分同一实体类型的特殊形态；写了的定义就是独立变体卡片。
- `passive`：可选，额外被动说明，字符串或字符串数组，可写本地化键或直接文本。
- `water_breathing_link`：可选，默认 `false`；开启后带水下呼吸效果时，岸上窒息形变也不会耗氧。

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

