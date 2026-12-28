# 项目规则（LWJGL_First）

本文件是这个基于 LWJGL 的仿 Unity 引擎及其示例游戏的开发约束与约定。后续所有引擎改动和游戏实现都必须遵守；部分条目属于“目标规范”，现状尚未完全满足的会在文中标注“待改进”。

## 1. 项目定位

- 技术栈：Java 21、LWJGL 3.4.3（GLFW / OpenGL 3.3 Core）、JOML、STB、FreeType、ImGui（调试）。
- 目标：做一个轻量、易用、具有 Unity 风格的组件式 2D/3D 游戏引擎。
- 核心特征：所有游戏物体继承或直接使用 `GameObject`，通过挂载组件（`Component`）扩展内容与行为，优先组合而不是继承。
- 引擎层代码在 `com.azathorpe` 包下，具体游戏实现在 `org.impl.azathorpe` 包下。
- 引擎 API 应让使用者写游戏逻辑时尽量不接触 OpenGL 细节；常见操作应直观、短小、可链式调用。

## 2. 包结构与分层

引擎代码（`src/main/java/com/azathorpe`）：

- `game.manage.game`：`Game`、`IGame`、`Scene`、`SceneManager`、`Window`、`Input`、`RenderQueue`、`RenderItem`。
- `game.manage`：`MousePicker`、`Prefab`；`game.manage.debugger`：`DebugRenderer`。
- `game.gameobj`：`GameObject`、`Component`。
  - `game.gameobj.components.base`：`Transform`、`Mesh`、`Material`。
  - `game.gameobj.components`：`BoxCollider2D`、`UpdateComponent`、`MouseInteractive`、`Camera`。
- `game.opengl`：`VAO`、`VBO`、`EBO`、`Geometry`、`GeometryCache`、`MeshFactory`、`VertexFormat`、`VertexAttribPointer`；`game.opengl.shader`：`Shader`、`VertexShader`、`FragmentShader`、`Program`、`ProgramCache`、`Texture`。
- `game.system`：`PhysicsSystem`、`CollisionPair`、`CameraSystem`。
- `game.system.audio`：`AudioSystem`、`AudioClip`、`AudioHandle`、`AudioDecoder`、`WavDecoder`、`OggDecoder`、`Mp3Decoder`。
- `game.system.ui`：`UISystem`、`UIRenderer`、`UIElement`、`UILayer`、`UIInput`、`UIInputEvent`、`UIMouseType`。
  - `game.system.ui.uis`：`UIButton`、`UILabelButton`、`UIImage`、`UIText`、`UIPanel`、`UIProgressBar`、`UISlider`、`UIToggle`、`UIInputField`。
  - `game.system.ui.font`：`Font`、`Glyph`。
  - `game.system.ui.debug`：`DebugUI`。

工具代码（`src/main/java/com/azathorpe/utils`）：

- `io`：`Resources`（统一资源入口）、`TextureLoader`、`ObjectLoader`。
- `struct.color`：`Farbe`（0-255）、`FarbeN`（归一化）、`Pal`（调色板）。
- `struct.list`：`SkipList`、`FloatArray`、`IntArray`、`Pair`。

游戏实现（`src/main/java/org/impl/azathorpe/<game>`）：

- 每个游戏独立子包，如 `arkanoid`、`pong`，内部按 `scene`、`entities`、`prefab`、`utils`、`level` 组织。
- 引擎包不得引用 `org.impl` 下的任何类；游戏实现只通过引擎公开 API 和 `com.azathorpe.utils` 编写逻辑。
- 游戏专属资源与代码不得放回引擎包或 `com.azathorpe` 包。

## 3. GameObject 与组件规范

- 所有物体要么是 `GameObject` 的实例，要么继承 `GameObject`；实体类负责在构造时用 `addComponent(...)` 组装组件。
- 行为与数据优先放进组件：
  - `Transform`：局部位置、旋转、缩放；`getModel()` 沿带 `Transform` 的父链累加生成世界模型矩阵，`getWorldPosition(...)` 获取世界坐标；没有父 `Transform` 时局部坐标等同世界坐标。
  - `Mesh`：VAO/VBO/顶点数等几何数据。
  - `Material`：`Program` 与可选 `Texture`，支持纹理或纯色。
  - `UpdateComponent`：每帧逻辑回调 `input(Game)`。
  - `BoxCollider2D`：AABB 2D 碰撞与回调；实现 `MouseInteractive`。
- 同一 `GameObject` 允许挂载多个同类组件；组件通过 `getComponent(Class)`（不存在抛异常）或 `getComponentSafely(Class)`（返回 `Optional`）获取。
- 主循环/渲染高频路径不要分配临时对象：组件查询用 `getComponentOrNull(Class)`（不分配 `Optional`），遍历物体用 `Scene.getGameObjectList()` 只读视图（`getGameObject()` 会拷贝数组），循环中的临时数组、集合、向量应复用为成员字段。
- 新组件应继承 `Component`，并利用 `getOwner()` 访问宿主。
- 父子层级通过 `setParent` / `addChild` 维护；`setParent` 会自动从旧父移除、去重并检测循环引用；`Scene` 中的物体通常 `setParent(game)`，让 `getRoot()` 能找到 `Game` 实例。
- 场景物体列表仍是平铺的，父子关系会影响 `Transform` 世界矩阵、物理世界坐标与摄像机姿态；子物体仍需加入 `Scene` 才会执行 `UpdateComponent`、渲染与碰撞，不会自动递归遍历子物体。
- 复用对象集合用 `Prefab` 组织，再通过 `Scene.addGameObject(...)` 放入场景。
- `Scene.update` 会遍历并执行每个物体挂载的全部 `UpdateComponent`，同时驱动 `AudioSource` 组件；物理与摄像机系统在逻辑更新后统一更新。

## 4. 场景、Game 与生命周期

- 游戏入口继承 `Game` 并实现 `init()`，在 `init()` 里创建场景；由 `Game.initGame()` 完成窗口/GL/输入/UI/字体初始化并进入主循环，不要手动调用 `loop()`。
- 窗口标题、初始尺寸、可见性、UI 字体路径与字号通过覆写 `Game` 的 `getWindowTitle()`、`getWindowWidth()`、`getWindowHeight()`、`isWindowVisible()`、`getFontPath()`、`getFontSize()` 配置；不要在业务代码里自行创建 GLFW 窗口或硬编码字体路径。
- 场景继承 `Scene`，在 `putGameObject(Game)` 里放置物体、在 `putGameSceneUI(Game)` 里放置场景 UI。
- 场景切换统一通过 `SceneManager`，旧场景会被自动释放，不需要业务代码手动调用 `dispose`：
  - `switchScene(scene)` 在帧末切换到新场景，自动释放旧场景并触发新场景 `onEnter`；
  - `setScene(scene)` 立即切换，同样自动释放旧场景；
  - 不要在帧中途直接替换当前场景。
- 场景生命周期钩子：`onEnter(Game)` 进入场景时调用；`onExit(Game)` 离开场景时调用；`onDispose(Game)` 自定义清理时调用。`Scene.dispose(Game)` 是幂等的统一清理入口，负责释放物体自持 `Mesh`、渲染队列动态合批缓冲、摄像机系统与调试渲染器，清理物体、UI、按键回调。
- 销毁物体使用 `Scene.disposeGameObject(...)`，在帧末统一移除；不要直接修改正在遍历的列表。
- 程序退出由 `Game.quit()` 统一回收当前/待切换场景以及共享几何体、Program、纹理和音频资源。

## 5. 渲染与资源

- 场景物体渲染需同时具备 `Transform`、`Mesh`、`Material`，三者缺一不渲染。
- 场景渲染统一走 `RenderQueue`：按 Program → Texture → 合批键排序绘制，缓存 GL 状态；非透明物体先绘制，透明物体（`Material.setTransparent(true)` + `setOpacity(...)`）开启混合、关闭深度写入并按与摄像机距离由远到近逐个绘制；不要绕过队列直接提交绘制。
- 世界渲染 pass 由 `Scene.render()` 显式开启深度测试（`GL_DEPTH_TEST` + `glDepthFunc(GL_LEQUAL)`）；3D 场景可调用 `Scene.setCullFaceEnabled(true)` 启用背面剔除（默认关闭，世界 pass 结束后自动关闭），不要依赖 UI pass 遗留的 GL 状态。
- 剔除支持局部 2D 包围盒与 3D AABB：`Geometry.setBounds3D(...)` 或 `Geometry.computeBounds3D()`（OBJ 加载时自动计算，`MeshFactory.cube/circle/quad` 已带 bounds）；3D 物体优先使用 `CameraSystem` 缓存的视锥平面判断可见性，没有摄像机上下文时回退到裁剪空间 8 角测试。
- 共享几何体通过 `GeometryCache` / `MeshFactory` 获取（内置 `quad`、`circle`、`cube`、`planeXZ`、`box`、`grid`），顶点属性统一使用 `VertexFormat` 约定（location 0 位置、1 UV/顶点色、2 法线、3 切线；实例属性 2-6）；`MeshFactory.ribbon(points, width)` 返回独立的 3D 带状几何体，归调用方所有（用 `new Mesh(geometry, true)` 释放）。
- 动态几何体使用 `new VBO(target, GL_DYNAMIC_DRAW, attribs...)` 声明属性，配合 `Geometry.updateVertices(...)`、`Geometry.updateVertexData(...)`、`Geometry.updateIndices(...)` 重建顶点/索引并自动刷新 3D 包围盒；`GL_DYNAMIC_DRAW` 等非静态 VBO 不参与动态合批，直接按物体绘制。
- 绘制路径：普通索引绘制、GPU 实例化（Program 通过 `ProgramCache.registerInstancedVariant` 注册变体，按 Geometry+Program+Texture 分组）、动态合批（无 `MODEL` uniform、静态 VBO、同一顶点布局的物体合并到动态 VBO；支持索引几何体，合并索引时自动加顶点基址；法线/切线使用模型矩阵逆转置变换；非透明物体才合批）。单个物体绘制会上传 `NORMAL_MATRIX`（mat3，逆转置）供法线/切空间着色器使用。
- `Farbe` 是 0-255 整数色，上传给 `baseColor` 前必须除以 255 归一化到 0-1。
- 摄像机使用独立系统：场景中的摄像机必须是挂载了 `Camera` 组件（同时有 `Transform`）的 `GameObject`，通过 `Scene.getCameraSystem()` 查询与转换坐标；不要绕过系统直接保存或修改 view/projection 矩阵。
- `Camera` 组件只保存配置与优先级，姿态由所属物体的 `Transform`（含父子层级后的世界变换）驱动：2D 正交使用世界位置的 x/y、世界旋转 z 与 `Camera.zoom`；3D 透视默认使用世界位置 + 世界旋转，也可用 `Camera.lookAt(...)` 覆盖朝向；启用 `lookAt` 时相机世界的 forward/up 由实际视图矩阵同步反算，供音频监听器等系统使用。
- `CameraSystem.update(scene)` 在 `Scene.update` 的逻辑/物理更新之后、渲染之前调用；自动正交（`setOrthographicSize`）与自动透视（`setPerspective`）按各摄像机实际视口的帧缓冲像素宽高比自动计算，固定正交使用 `setOrthographicBounds`。
- 必须区分逻辑窗口尺寸（`setViewportSize`，用于鼠标屏幕坐标与归一化视口换算）与帧缓冲像素尺寸（`setFramebufferSize`，用于 `glViewport`/`glScissor` 与投影宽高比）：`Scene.render` 只能使用 `CameraSystem.getFramebufferWidth/Height()` 做像素级视口映射；`Game` 的 framebuffer 回调同步帧缓冲尺寸，window 尺寸回调同步逻辑窗口尺寸，避免 HiDPI/缩放屏画面只占窗口一角。
- 派生矩阵只通过 `CameraSystem.getViewProjection(dest)` 等复制接口读取；世界鼠标拾取统一使用 `CameraSystem.screenToWorld(...)`，不要从外部直接改投影矩阵。
- 3D 拾取使用 `CameraSystem.screenRay(screenX, screenY, origin, direction)` 获取世界空间射线，使用 `screenToWorldOnPlaneY(screenX, screenY, planeY, dest)` 求屏幕射线与水平高度层的交点，不要自行反算矩阵。
- 纯 UI 场景可以不创建摄像机，此时 `Scene.render` 跳过世界渲染；UI 仍由 `UISystem` 独立渲染。
- 音频系统为全局独立系统，由 `Game` 持有并通过 `game.getAudioSystem()` 调用；支持 WAV、OGG Vorbis、MP3（JLayer），音频资源放在 `music/`、`sounds/` 等目录下；设备不可用时自动降级为无操作，不得让游戏崩溃。
- 音效按需整段缓存为共享 `AudioClip`；背景音乐使用后台线程分块解码（`MusicStream` + OpenAL queued buffers）流式播放，禁止把整首 BGM 一次性解码到内存；解码线程不直接调用 OpenAL，buffer 上传与队列维护在主线程 `AudioSystem.update()` 完成。
- 场景事件音效使用 `playSceneSound(scene, ...)` / `playSceneLoop(...)` 注册归属，`Scene.dispose` 会自动调用 `stopSceneAudio(this)`；物体持续音效优先挂载 `AudioSource` 组件（`clipPath`、`volume`、`pitch`、`looping`、`spatial`、`playOnStart`、`referenceDistance`、`rolloffFactor`、`maxDistance`）。
- 3D 定位音源使用 `AudioSystem.playSpatial(...)` 或 `AudioSource.spatial = true`；`Game` 每帧通过 `AudioSystem.updateListener(CameraSystem)` 使用当前活动摄像机的位置/朝向同步 OpenAL 监听器。
- 音量设置（master/sfx/music/muted）会持久化到用户目录下的 `.azathorpe-lwjgl/audio.properties`，`reloadSettings()` 可在运行时重新加载；不要绕过 `AudioSystem` setter 修改音量而跳过持久化。
- `Game.quit()` 负责调用 `AudioSystem.shutdown()` 释放 OpenAL source、buffer、context 与 device；业务层不要自行绕过系统释放音频资源。
- 调试面板 `DebugUI`/ImGui 只在首次开启调试模式时延迟初始化，关闭调试时不得加载 ImGui 原生库；`pom.xml` 通过 Maven os profile 自动切换 LWJGL 与 ImGui 的平台原生库（默认 Linux，Windows/macOS 自动生效），其他平台的使用方需声明对应平台的 LWJGL/ImGui 原生依赖。
- 资源统一放在 `src/main/resources/` 下，代码中只使用相对 classpath 根的路径，例如：
  - `img/brick.png`、`img/start.png`
  - `font/advent.ttf`
  - `music/bgm.mp3`、`sounds/huh.mp3`
  - `VertexShader/...`、`FragmentShader/...`、`shaders/...`
  - `img/kraken.obj`
- 禁止写死 `/home/...` 等绝对路径；所有资源读取必须经过 `Resources`（文本/字节/流/直接缓冲区）。
- 资源加载实现约定：
  - 图片用 STB 内存加载（`stbi_load_from_memory`），不要依赖临时文件；
  - 字体用 FreeType 内存加载（`FT_New_Memory_Face`），并保持字体数据引用避免被 GC；
  - OBJ 用流解析；
  - 着色器用 `Resources.readText`。
- 纹理按归一化路径缓存，同一路径只上传一次；不要绕过缓存直接 `glGenTextures` 创建同类资源。
- 着色器代码同样作为资源放在 `src/main/resources` 并走 `Resources`。
- 颜色使用 `Farbe`（0-255）或 `FarbeN`（0-1），常用颜色取 `Pal`。
- 引擎内部组件/材质必须通过 `ProgramCache` 共享 `Program`；业务代码不要为每个实体重复创建或手写着色器逻辑。
- 清理资源时由所属管理器统一释放（`Game.quit` 释放当前场景、`GeometryCache.disposeAll`、`ProgramCache.clear`、`TextureLoader.disposeAll`、`UIRenderer.dispose`、`Font.dispose` 等），不要重复释放被共享/缓存的资源。

## 6. UI 规范

- UI 分层：`UISystem` 管理全局层（跨场景）与场景层（随场景生命周期）；层用 `priority` 升序渲染，同优先级时场景层在下、全局层在上。
- 命中检测必须与渲染顺序严格相反（从最上层往下找）。
- `UIElement`：
  - `visible`、`enabled` 控制显示与可用性；
  - `interactive` 默认为 `false`，只有可交互控件（按钮等）才参与鼠标命中，普通图片/文字不得拦截点击；
  - 只有可交互元素才接收 `MOUSE_DOWN` / `MOUSE_UP` / `CLICK`。
- 点击语义：按下和抬起在同一元素上才触发 `CLICK`；`MOUSE_UP` 无论鼠标是否仍在控件上都必须派发，控件必须复位 pressed 状态。
- 悬停语义：`UISystem` 每帧按命中顺序计算当前交互元素，鼠标跨元素时向旧元素派发 `MOUSE_EXIT`、向新元素派发 `MOUSE_ENTER`（通过 `handleInput`），自定义控件可在 `handleInput` 中响应；`UIButton` 已同步 hover 状态。
- 组合控件（如 `UILabelButton`）必须同步自身 bounds、重写 `hitTest` 并转发 `update` 给子控件。
- 内置常用控件：`UIButton`、`UILabelButton`、`UIImage`、`UIText`、`UIPanel`、`UIProgressBar`、`UISlider`、`UIToggle`、`UIInputField`；特殊控件（滚动视图、下拉框、布局组、遮罩等）由用户基于 `UIElement` 自行扩展，不强行塞进引擎。
- 焦点由 `UISystem` 统一管理：鼠标按下命中某元素时转移焦点，点击空白处清除焦点；需要键盘输入的控件通过 `UIInput` 的 `textInput` / `backspacePressed` / `enterPressed` 读取输入，不得自行注册全局 GLFW 回调。
- 交互控件在 `update` / `handleInput` 中维护自身 hover/pressed/dragging 状态，按下后的 `MOUSE_UP` 必须在移出控件时也能正确复位状态。
- UI 渲染通过 `UIRenderer` 提交，按提交顺序合批；纹理切换或缓冲满立即 flush；禁止使用无序 Map 打乱层级顺序。
- UI 裁剪：`UIRenderer.pushClip(x, y, w, h)` / `popClip()` 使用 scissor 实现逻辑坐标裁剪并自动与父裁剪区域求交；`UILayer.setClip(...)` / `clearClip()` 同时作用于渲染与命中检测；裁剪状态变化前必须 flush，保证合批顺序不被破坏。
- 布局辅助：`UILayer.layoutHorizontal(startX, y, spacing)` 与 `layoutVertical(x, startY, spacing)` 可快速排列子元素，其他布局由业务按需扩展。
- UI 文本使用 `Font.drawText`：先收集全部字形再按页增量上传图集后提交 quad；图集支持多页自动分配，新增字形只上传脏矩形区域（`glTexSubImage2D`），不要每帧整图上传；字体图集单通道 `GL_RED` 纹理通过 swizzle 映射为 `(1,1,1,R)`，不要在着色器里硬编码特殊分支。
- UI 坐标以逻辑窗口为基准；窗口尺寸变化必须通过 `Game` 的窗口尺寸回调同步 `Window.WINDOW_WIDTH/HEIGHT` 并调用 `UISystem.resize(...)`。
- 交付前保证：文字颜色正确、不发生黑底红字；按钮在悬停/按下/移出松开后状态正确；窗口 resize 后命中与渲染一致。

## 7. 输入与交互

- 引擎层的 GLFW 调用集中在 `Window`、`Input`、`UISystem` 等基础设施中；游戏业务逻辑优先使用 `Input` 的回调注册、`Scene` 的按键回调或 `UpdateComponent` 中的输入读取。
- 键盘回调用 `Input.registerKeyCallBack`（全局）或 `Scene.sceneCallBackRegister`（场景级，场景销毁时自动注销）。
- 文本输入由 `Input` 的 GLFW char 回调统一收集，经 `UISystem` 填入 `UIInput`，供 `UIInputField` 等控件消费；业务代码不要另设一套字符输入回调与 UI 抢事件。
- 世界内鼠标交互使用 `BoxCollider2D` / `MouseInteractive` 或 `MousePicker`；UI 交互使用 `UIElement.handleInput`。
- 鼠标位置、按键状态、拖拽与滚轮统一通过 `Input` 读取：`getMouseX/Y`、`getMousePosition(dest)`、`isMouseButtonDown(button)`、`isMouseDragging(button)`、`getMouseDownPosition`、`getMouseDragDelta`、`consumeScrollDelta(dest)` 或 `registerScrollCallBack(name, handler)`；业务代码不要自行注册 GLFW 鼠标/滚轮回调。
- 简单原型中直接 `glfwGetKey` 轮询可以保留，但新功能应优先封装进 `Input`，避免业务层散落 GLFW 细节。
- 不使用已废弃的 `GameInstance` 获取 `Game`，统一通过参数传递。

## 8. 物理与碰撞

- 2D 碰撞使用 `BoxCollider2D` 的 AABB，碰撞回调为 `onEnterCollider2D` / `onStayCollider2D` / `onExitCollider2D`。
- 带碰撞信息的回调重载为 `onEnterCollider2D(other, normalX, normalY, hitTime)` / `onStayCollider2D(...)`，默认转调旧回调保持兼容；`normal` 从对方指向自身（沿该方向分离），`hitTime` 为 0..1 的连续碰撞命中时刻（0 表示静态重叠）。
- 物理系统负责检测与分发回调；实体碰撞反弹、加速、销毁等业务行为仍由具体实体/组件处理。
- `isTrigger` 用于标记“只回调不阻挡”；非触发碰撞体在至少一方挂有 `Rigidbody2D` 时，由 `PhysicsSystem` 自动执行穿透位置分离与基于质量/恢复系数的冲量响应。`Rigidbody2D` 支持 `velocity`、`mass`、`isKinematic`、`restitution`、`useGravity`、`gravityScale`，重力由 `PhysicsSystem.gravityY` 控制。
- 碰撞层通过 `BoxCollider2D.layer`（层位掩码，默认 `1`）与 `mask`（可碰撞层掩码，默认 `-1` 所有层）过滤，双方 `(a.layer & b.mask) != 0 && (b.layer & a.mask) != 0` 才检测。
- `PhysicsSystem` 使用 Sweep-and-Prune Broadphase，并通过记录碰撞体上一物理帧中心做 Swept AABB 连续检测防止高速穿透；碰撞对按碰撞体在场景中的索引排序，`enter`/`stay`/`exit` 回调顺序确定、可复现，不依赖 `identityHashCode`。
- 新增需要连续碰撞的实体时不要手动修改 `BoxCollider2D` 的上一帧位置记录；由 `PhysicsSystem` 每帧统一维护。

## 9. 时间与确定性

- 主循环已提供统一时间：`Game.getDeltaTime()` 返回当前逻辑步长（秒），`Game.getFrameDeltaTime()` 返回当前渲染帧真实间隔（已做上限保护），默认使用可变步长。
- 需要固定逻辑步长时调用 `Game.setFixedTimestep(seconds)`（例如 `setFixedTimestep(1f / 60f)`）；启用后主循环按累加器执行逻辑更新，限制单帧最大步数防止死亡螺旋，日志/动画等外部逻辑通过 `getFrameDeltaTime()` 获取真实帧间隔。
- 新写的运动、动画、冷却等逻辑必须使用 `game.getDeltaTime()`，禁止再写死 `0.016f` 等帧率假设；保持 `UpdateComponent.input(Game)` 调用方式兼容。
- 示例游戏中的运动速度已按“原 60Hz 每帧位移 × 60 = 每秒速度”迁移；后续新逻辑直接使用世界单位/秒语义。
- 模拟逻辑与渲染表现分离：逻辑层只处理状态与规则，渲染组件读取状态绘制；不要在世界更新里直接操作 OpenGL。
- 随机性在需要可复现的游戏中应使用受控种子/确定性随机，避免在循环中直接 `new Random()` 或 `Math.random()`（现有示例中的临时写法仅用于原型，新功能按此规则执行）。

## 10. 代码风格与 API 约定

- Java 21，4 空格缩进，K&R 大括号；包名全小写，类名 UpperCamelCase，方法与字段 lowerCamelCase，常量 UPPER_SNAKE_CASE。
- 注释用中文；公共引擎 API 写 Javadoc；只对不显而易见的原因写注释，不给未改动代码补注释。
- 保持现有公开 API 风格：`Game` 生命周期、`putGameObject` / `putGameSceneUI`、`addComponent`、`getComponentSafely`、`Resources` 等命名习惯不要随意改名。
- 错误处理：系统边界（资源加载、文件读取、着色器编译）抛出带明确信息的 `RuntimeException`；内部可信路径不加多余判空与兜底。
- 最小改动原则：只做需求相关的修改，不顺手重构无关代码、不覆盖用户已有实现。
- 不新增不必要的依赖和抽象；工具类/基类只在至少两处真实使用时抽取。
- 不保留调试用的 `System.out.println`（示例中的交互反馈除外，正式逻辑避免）。

## 11. 测试与验证

- 每次修改后必须编译验证并运行验证，不能测试时要在回复里明确说明原因。
- 本环境没有 `mvn` 命令时，可用 `javac` 配合 `~/.m2` 中 LWJGL 3.4.3 等依赖编译 `src/main/java` 全部源码进行验证。
- 正式单元测试位于 `src/test/java`，使用 JUnit 4（`pom.xml` 中 test 作用域依赖）：覆盖 CameraSystem 数学/多摄像机/跟随、音频 WAV/MP3 解码、RenderQueue 排序与合批键、PhysicsSystem 回调/层过滤/Swept AABB/刚体解算、时间步长与 Transform 层级矩阵、Arkanoid MapLoader 关卡解析；核心逻辑测试不依赖 OpenGL 上下文，可用 `JUnitCore` 直接运行。新增引擎核心规则时应同步补充对应测试。
- Arkanoid 关卡资源位于 `src/main/resources/levels/arkanoid/*.txt`，必须通过 `MapLoader.load(...)`（或 `MapLoader.parse(...)`）解析后用 `new Map(data)` 创建砖块，网格字符约定 `0` 空、`1` 普通砖块、`2` 不可破坏砖块；`GameScene` 默认读取 `levels/arkanoid/level1.txt`。
- Arkanoid 道具效果统一在 `ItemType.apply(Game)` 中实现：`EXPAND_PADDLE` 通过 `Paddle.expand(...)` 扩展并同步碰撞箱（有上限），`MULTI_BALL` 通过 `Ball.spawnSplit(...)` 分裂且总球数上限 4，`SLOW_BALL` 通过 `Ball.mulBallSpeed(...)`，`EXTRA_LIFE` 调用 `GameScene.addLife()`；砖块掉落使用 `Block.setDropSeed(...)` 的确定性随机种子，禁止在新逻辑中使用 `Math.random()`。
- `GameScene` 负责生命值管理：球掉出底部调用 `onBallLost`，多球模式下仅移除当前球，最后一颗球丢失扣命并重新发球；`Map` 无参构造提供固定种子的默认布局以便独立运行。
- 引擎/UI 改动优先在真实显示环境（`DISPLAY=:0`）启动窗口，用 `xdotool` 模拟输入并用 `import` 截图做像素校验；涉及资源路径时用资源冒烟测试确认 classpath 与本地回退都能读取。
- 临时测试脚本、编译产物、截图放在 `/tmp`，不要提交到仓库；不在 `src/main/resources` 中放测试残留。
- 验证至少覆盖：编译通过、启动无异常、改动涉及的核心交互路径（如点击、层级、resize、文字颜色、渲染顺序）。

## 12. 禁止事项

- 禁止在源码和配置中写死绝对路径（如 `/home/...`）。
- 禁止引擎包依赖 `org.impl` 或具体游戏资源。
- 禁止游戏逻辑直接操作 OpenGL 对象（VAO/VBO/Shader/Program/原始 GL 调用），除非是在扩展引擎底层组件本身。
- 禁止在遍历 `gameObjects` / `children` 期间直接增删，必须使用延迟销毁或帧末处理。
- 禁止破坏 UI 已有修复：层序与命中顺序不一致、无序批次打乱绘制、按钮 pressed 状态残留、文字黑底红字、resize 后坐标错位。
- 禁止为省事绕过 `Resources`、纹理缓存、`UIRenderer` 等统一入口另起一套加载/渲染逻辑。
- 禁止在未说明的情况下大幅重构或删除现有功能；若需要重写内部模块，先说明范围并验证。

## 13. 当前待改进方向（优先级参考）

### P0（优先处理）
1. **UI 裁剪适配 HiDPI**：`UIRenderer.pushClip/popClip` 的 `glScissor` 需区分逻辑坐标与帧缓冲像素尺寸，避免缩放下裁剪区域偏移/缩放错误。
2. **UI 响应式布局**：菜单等 UI 不应写死初始 800×600 坐标；增加锚点/居中布局并在窗口 resize 时重新布局，保证放大/缩放后控件保持正确位置。
3. **Arkanoid 关卡流程闭环**：支持关卡列表与 `level2.txt` 等后续关卡加载、可破坏砖块清空后自动切关、分数与生命 HUD；砖块尺寸/碰撞箱应跟随 `Map` 的格尺寸，避免切换不同尺寸关卡时重叠或留缝。

### P1（渲染与工程化）
4. **RenderQueue 热路径去分配**：缓存 `Geometry` 的动态合批布局键，避免每帧构造数组/`StringBuilder`/字符串；检查其他每帧字符串或临时集合分配。
5. **3D 光照与实例化属性统一**：主着色器接入法线/切线光照；实例化路径支持法线/切线变换，并明确透明物体与实例化变体的配合策略。
6. **集成测试补强**：将 UI 图集上传/裁剪、音频持久化与 3D 监听器、资源热重载、渲染合批等冒烟验证整理为可重复运行的自动化测试；提供统一测试脚本或 Maven Wrapper，降低环境依赖。

### P2（长期扩展）
7. **游戏循环增强**：暂停、时间缩放、固定步长渲染插值、场景异步加载/切换过渡。
8. **输入与 UI 增强**：动作映射、手柄输入、UI 键盘焦点导航、文本换行与更多布局容器。
9. **系统解耦与资源扩展**：音频监听器通过数据提供者接口与摄像机系统解耦；资源热重载扩展到几何体等更多资源类型。

