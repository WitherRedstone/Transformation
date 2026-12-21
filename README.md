# Transformation（形变）— Minecraft 1.21.1 / NeoForge

击杀生物收录其形变，按 `O` 打开「形变 / 图鉴」界面，消耗配置好的代价切换形态。
所有形变由 JSON 数据包定义；代码按 API / 数据 / 网络 / 客户端分层，便于二次开发与附加包扩展。

## 玩法

- 首次击杀生物：收录该形变（`requireKillToUnlock` 可关），生物模型化作半透明魂魄、从死亡位置直线飘向击杀者并淡出；重复击杀不再播放。
- `O` 键打开界面：
  - 顶部页签：**形变**（已收录，可切换） / **图鉴**（游戏内所有生物，未收录显示剪影）。
  - 左侧分类：**生物** / **怪物**（形变页在怪物下方多一个 **收藏**）。
  - 卡片：生物模型、名字、血量；模型朝向跟随鼠标视角（转角按体型自适应：限制最宽处横向摆动 ≤6px，最大转角 15°~60°，俯仰 ≤±20°；宽长体型如蜘蛛转得小、窄高体型转得多）；左键形变为该生物（当前形态则取消形变），右键收藏 / 取消收藏；滚轮按行翻页，也可按住右侧滚动条上下拖拽。
- 形变状态下第一人称空手抬手：显示形变生物的手部模型（人形取左右手臂，四足/羊驼/豹猫/劫掠兽取前腿，灾厄村民与铁傀儡取手臂，鱿鱼取触手，烈焰人取短棒；其余没有手部部件的生物第一人称隐藏手臂），持物品时照常渲染物品。
- 形变状态下打开原版物品栏 / 创造模式物品栏：玩家模型预览也显示为形变后的生物，同样跟随鼠标转头并按体型自适应缩放；预览里模型自带的上下浮动按体型衰减（体型相对 1.8 格的比例平方，下限 0.10：悦灵等小体型只保留轻微浮动，人类体型及以上保持原版幅度，世界里不受影响）。
- 代价不足、未收录等操作会在动作栏给出提示；创造模式下无视代价直接形变（提示框显示「无消耗」）。
- 创造模式的额外便利：在「图鉴」页里，任何有形变定义的生物卡片都不再显示剪影，直接左键就能形变，无需先击杀收录；击杀仍照常把该生物收录进「形变」页（未收录的不能右键收藏）。

## 数据包 JSON

路径：`data/<命名空间>/transformation/morph/<名称>.json`（注册表 key 为 `transformation:morph`，本模组内置 80 个原版生物定义位于 `data/transformation/transformation/morph/`）。

```json
{
  "entity": "minecraft:creeper",      // 必填，实体类型
  "name": "自爆虫",                    // 可选，自定义显示名；不写则自动读取实体本地化名
  "name_color": "#7CFC8A",            // 可选，名字颜色（#RRGGBB）
  "category": "monster",              // 可选，animal(界面显示“生物”) / monster；不写则自动归类（实现 Enemy 的算怪物）
  "xp_levels": 2,                     // 可选，形变消耗的经验等级
  "xp_points": 100,                   // 可选，形变消耗的经验值
  "items": [                          // 可选，形变消耗的物品
    { "item": "minecraft:gunpowder", "count": 2 }
  ],
  "attributes": { "max_health": 20.0 } // 可选，形变后的玩家属性目标值（绝对值）
}
```

- `items[].item` 支持物品 id、标签（`"#minecraft:logs"`）或原版 Ingredient 写法（数组 / `{"item":...}` / `{"tag":...}`）。
- `attributes` 可用键：`max_health`、`movement_speed`、`attack_damage`、`attack_speed`、`attack_knockback`、`armor`、`armor_toughness`、`knockback_resistance`、`step_height`、`scale`、`jump_strength`、`entity_interaction_range`、`block_interaction_range`、`safe_fall_distance`、`fall_damage_multiplier`、`gravity`、`luck`。

## 配置

`config/transformation-server.toml`（服务端配置，自动同步到客户端）：

- `enableCosts`（默认 `true`）：是否扣取 JSON 里配置的代价（创造模式玩家始终跳过代价）。
- `requireKillToUnlock`（默认 `true`）：是否必须击杀后才可形变；`false` 时所有已定义形变直接可用。
- `ghostEffectEnabled`（默认 `true`）：击杀时是否播放半透明魂魄飘向击杀者的特效。

## 代码结构

```
com.chinaex123.transformation
├── Transformation / TransformationClient   通用入口 / 客户端入口（@Mod dist=CLIENT）
├── api/                                   对外 API 层
│   ├── MorphApi             门面：查询、解锁、形变、取消、收藏、代价判定、刷新
│   ├── MorphDefinition      形变定义（Codec）
│   ├── MorphCost            代价（经验等级 / 经验值 / 物品）及扣除逻辑
│   ├── MorphCategory        分类（animal / monster）
│   ├── MorphRegistry        数据包注册表访问（transformation:morph）
│   └── MorphAttributes      形变属性目标值 -> 玩家属性修饰符
├── data/                  PlayerMorphData（进度数据）、MorphAttachments（附件注册）
├── config/                MorphConfig
├── network/               MorphNetwork 与 C2S/S2C 包
├── event/                 MorphEvents（击杀收录、飘魂发包、登录/重生刷新、启动日志）
└── client/
    ├── MorphKeys / ClientMorphEvents / ClientPayloadHandlers
    ├── render/            EntityDummyPool、PlayerMorphDummies、EntityPreviewRenderer、
    │                      MorphInventoryPreview、MorphFirstPersonArm、PreviewRenderState、
    │                      SoulGhostManager、GhostRenderState
    └── gui/               MorphScreen、MorphTab、SideTab、TexturedButton、GuiTextures
mixin/                     RenderTypeMixin（飘魂渲染期间把不透明实体渲染类型切成半透明）、
                           InventoryScreenMixin（物品栏玩家预览替换为形变生物）、
                           LivingEntityRendererMixin（界面预览时按体型衰减模型上下浮动幅度）
```

资源：`assets/transformation/textures/gui/*.png`（18 张，全部界面元素贴图）、`lang/zh_cn.json`、`lang/en_us.json`、`META-INF/accesstransformer.cfg`（把第一人称形变手臂要读的生物模型部件字段放开为 public）。
贴图与内置 JSON 由工作区脚本生成（`gen_gui_textures.py` / `gen_morph_data.py`，纯 Python 标准库）。

## 构建

```
./gradlew compileJava        # 编译
./gradlew runClient          # 开发客户端
./gradlew runServer          # 开发服务端（验证数据包注册表加载，日志会打印 Loaded N morph definitions）
```
