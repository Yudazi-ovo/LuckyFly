# LuckyFly 1.0.0

独立 Fabric 服务端模组。MC 1.21.1、Loader 0.19.1、Fabric API 0.116.19+1.21.1、Java 21。权限由 LuckPerms Fabric 判定，购买或续费后由商城执行授权命令，本模组不处理支付。

```text
LuckyFly/
├── README.md
├── build.gradle
├── gradle.properties
├── settings.gradle
├── gradlew
├── gradlew.bat
├── gradle/wrapper/
│   ├── gradle-wrapper.jar
│   └── gradle-wrapper.properties
└── src/main/
    ├── java/dev/luckyfly/
    │   ├── LuckyFly.java
    │   └── FlyConfig.java
    └── resources/fabric.mod.json
```

## 构建与安装

使用 JDK 21，设置 JAVA_HOME 并在工程根目录执行 Windows PowerShell `./gradlew.bat build` 或 Linux/macOS `sh gradlew build`。首次构建需要访问 Gradle、Fabric、Maven Central 和 Mojang。Gradle 8.14.5、Loom 1.11.8、官方 Mojang mappings。工程构建目标为 Fabric Loader 0.19.1；安装 `build/libs/luckyfly-1.0.0.jar`，不要安装 sources 或 dev 包。

1. 停服，在服务端 mods/ 放入 LuckyFly、[Fabric API](https://modrinth.com/mod/fabric-api/versions?g=1.21.1) 和 [LuckPerms Fabric](https://luckperms.net/download) 对应版本。权限兼容层已经内嵌。
2. 启动独立服务端。客户端无需安装；即使放入客户端 mods/，server 环境声明也会使其被忽略。单人内置服务器不加载本模组。
3. 首次启动生成 config/luckyfly.json。改动后重启。不要与其他同时管理 mayfly 的模组叠用。

```json
{
  "allowOpFallback": true,
  "fallbackOpLevel": 2,
  "disableOnQuit": true,
  "disableOnDeath": true,
  "requireFlyNode": false
}
```

`allowOpFallback` 仅对无 LP 且权限 API 返回 DEFAULT 生效。`fallbackOpLevel` 为 1 至 4。生产服可关闭回退，避免 LP 缺失时 OP 获得能力。`disableOnQuit` 和 `disableOnDeath` 分别控制离线和死亡清除；设为 false 时保留开关，重新登录或重生后复查资格。UUID 开关不跨服务端重启，永久购买的是资格。

## 权限与命令

```mcfunction
/lp user <玩家> permission set luckyfly.flyme true
/lp user <玩家> permission settemp luckyfly.flyme true 30d
/lp user <玩家> permission unset luckyfly.flyme
/lp user <玩家> permission unsettemp luckyfly.flyme
/lp group admin permission set luckyfly.flyme.others true
```

永久和临时授权是两种方案，撤销时分别使用 unset 和 unsettemp。若权限还来自组，使用 `/lp user <玩家> permission check luckyfly.flyme` 查看有效权限。控制台执行时去掉开头斜杠。

- `/flyme` 需要 luckyfly.flyme。开启后双击跳跃键起飞，再次执行关闭。无权限提示：“你还没有飞行权限，请联系腐竹购买”。
- `/flyme <在线玩家>` 操作者需要 luckyfly.flyme.others；开启时目标也要有飞行资格。管理员只需管理节点即可操作他人。指定自己也检查自身资格。
- 严格模式：将 requireFlyNode 设为 true，飞行资格同时要求 luckyfly.flyme 和 luckyfly.fly。另执行 `/lp user <玩家> permission set luckyfly.fly true`，限时销售时两个节点都可设为同一期限。默认关闭严格模式以兼容单节点售卖。
- 每 20 个服务端 tick 复查在线已开启者。LP 生效后下次检查取消失效资格；高空关闭或到期会坠落，适用原版摔落伤害。创造和旁观不写入能力，切回生存或冒险后按开关恢复。

## API 对照与验收

Fabric API 本体之外，使用 [fabric-permissions-api](https://github.com/lucko/fabric-permissions-api) 0.3.1 的 `me.lucko.fabric.api.permissions.v0.Permissions.getPermissionValue(source, node)` 查询事件后端。TRUE 放行、FALSE 拒绝；检测到 luckperms 时 DEFAULT 也拒绝，不因 OP 身份放行。若 LP 已装却无响应，用 `/lp verbose on`、执行命令、再 `/lp verbose off` 核对事件；检查 LP Fabric 版本、服务端加载日志和节点上下文。只安装兼容层不会创建权限数据。

Mojang 1.21.1 对应 Yarn ServerPlayerEntity 与 sendAbilitiesUpdate() 的名称为 `ServerPlayer` 与 `onUpdateAbilities()`。开启只赋予 mayfly，关闭同时清除 mayfly 和 flying，走原版同步。

建议先在测试服使用非 OP 玩家验证：无节点提示、授权起飞、再次执行立即停止、飞行中撤权、短期节点到期、死亡重生、重连、切换四种模式；另用只有管理节点的账号验证指定玩家命令。最后在无 LP 测试服分别测试 OP 等级 1/2 和禁用回退。
