# Android 实验 4 · Intent

## 1. 实验目标与环境

### 1.1 实验要求

| 实验 | 要求 | 可观察的结果 |
| --- | --- | --- |
| 实验一 · 图片选择与预览 | 调用系统照片选择器，选择单张图片并接收返回结果 | 初始显示「暂无图片」，选图后显示预览，再选一张时替换预览 |
| 实验二 · Intent 工具箱 | 用不同的操作、数据和类型匹配设备上的应用 | 从七个按钮进入网页、拨号、短信、地图、邮件、分享和设置，缺少接收应用时给出提示 |

## 2. 整体设计

| 组成 | 职责 |
| --- | --- |
| [MainActivity.java](app/src/main/java/com/mobleapp/exp_04/MainActivity.java) | 承载图片选择页，注册选图回调，从返回的 URI 解码图片并管理预览状态 |
| [IntentToolboxActivity.java](app/src/main/java/com/mobleapp/exp_04/IntentToolboxActivity.java) | 将七个按钮映射为对应的 Intent，集中处理目标应用缺失 |
| [AndroidManifest.xml](app/src/main/AndroidManifest.xml) | 注册两个 Activity，声明桌面入口并限制工具箱的外部访问 |
| [activity_main.xml](app/src/main/res/layout/activity_main.xml) 与 [activity_intent_toolbox.xml](app/src/main/res/layout/activity_intent_toolbox.xml) | 定义预览、按钮、工具栏和可滚动的工具箱列表 |
| [SystemBarInsets.java](app/src/main/java/com/mobleapp/exp_04/SystemBarInsets.java) 与 [strings.xml](app/src/main/res/values/strings.xml) | 统一系统栏和屏幕挖孔的留白，将界面提示及示例内容放在字符串资源中 |

桌面启动器通过 `ACTION_MAIN` 和 `CATEGORY_LAUNCHER` 找到 `MainActivity`。图片选择页收到工具栏点击后，用 `new Intent(this, IntentToolboxActivity.class)` 指定工具箱类。工具箱在清单中设置为 `android:exported="false"`，供应用内部打开。工具箱的工具栏返回按钮调用 `finish()`，系统返回键也会回到图片选择页。这个页面切换使用显式 Intent，工具箱调用外部功能时则交给 Android 解析隐式 Intent。

![图 1 Android Studio 中的 AndroidManifest.xml，主页面和工具箱的 Activity 声明](img/01-manifest.png)

*图 1 · `AndroidManifest.xml` 中两个 Activity 的注册、导出状态和桌面入口。*

## 3. 实验一 · Photo Picker 图片选择与预览

### 3.1 设计思路

图片选择页有三个可见状态。初次打开时，预览区域显示「暂无图片」以及「选择图片」按钮。收到图片 URI 后，按钮短暂显示「正在加载…」，此时暂停发起新的选择。解码成功后，`ImageView` 显示图片，按钮改为「重新选择」。使用 `fitCenter` 保留横图和竖图的比例。

| 用户操作或系统事件 | 状态变化 |
| --- | --- |
| 点击「选择图片」或「重新选择」 | 启动系统照片选择器，筛选图片并允许选择一张 |
| 确认选图 | 系统返回 URI，应用在后台解码，成功后更新预览 |
| 在选择器中取消 | 回调没有 URI，页面保留此前的空状态或图片 |
| 选中的资源失去访问权限或解码失败 | 提示「无法预览这张图片」。当前已有可显示的图片时保留它 |
| 屏幕旋转导致 Activity 重建 | 从保存的 URI 恢复待加载或已显示的图片，资源仍可访问时重新解码 |

### 3.2 启动选择器和接收结果

`MainActivity` 创建 `ActivityResultLauncher<PickVisualMediaRequest>`，用 `registerForActivityResult(new PickVisualMedia(), …)` 注册一次回调。回调先判断 `uri != null`，收到图片 URI 后再调用 `loadPreview(uri)`。因此取消操作不会走解码流程，也不会覆盖已显示的结果。图 2 的下半部分还展示了进入 Intent 工具箱的显式 Intent。 [Activity Result API](https://developer.android.com/training/basics/intents/result)

![图 2 Android Studio 中注册 Photo Picker 回调及从主页面进入工具箱的代码](img/02-picker-callback.png)

*图 2 · `MainActivity.java` 中的选图结果回调（第 33–39 行）和工具箱菜单监听（第 53–60 行）。*

`openPhotoPicker()` 构造 `ImageOnly` 请求并调用 `photoPicker.launch(request)`。如果设备无法启动选择器，应用捕获 `ActivityNotFoundException` 并显示提示。正常选图时，系统按选中的媒体提供 URI 读取访问，应用通过 `ContentResolver` 读取该资源。清单没有声明全量相册读取权限。 [Android Photo Picker](https://developer.android.com/training/data-storage/shared/photo-picker)

![图 3 Android Studio 中的单张图片请求、启动异常处理和保存状态读取](img/03-picker-request-and-restore.png)

*图 3 · `MainActivity.java` 中的 URI 恢复逻辑（第 67–75 行）与 `ImageOnly` 请求（第 78–87 行）。*

### 3.3 后台解码、界面更新与恢复

1. **按预览需求限制位图大小。** `loadPreview()` 取预览视图宽高的较大值，并用 2,048 像素作为解码最长边上限。视图尚未完成测量时使用该上限。若原图最长边超过目标值，`ImageDecoder` 按同一个比例计算目标宽、高，并通过 `setTargetSize()` 设置解码尺寸。这样可以处理大图并控制预览位图的内存占用。
2. **把耗时处理放到后台。** `previewExecutor` 在单线程执行器中进行 URI 读取和解码，完成后通过 `runOnUiThread()` 将结果交回主线程。解码遇到 `IOException` 或 `SecurityException` 时返回失败结果。
3. **只接受当前加载的结果。** `finishPreviewLoad()` 首先检查 Activity 是否已经销毁，以及完成的 URI 是否与 `loadingUri` 一致。成功时写入 `previewUri`、设置位图并隐藏占位文字。失败时显示提示，按当时的画面状态保留现有位图或尝试加载上次有效 URI，之后恢复按钮的可用状态。
4. **保存轻量状态。** `onSaveInstanceState()` 保存上次成功的 URI 和正在加载的 URI 字符串。重建时优先继续待加载项，然后才恢复已选项。保存内容是界面状态，读图仍依赖该 URI 的可访问性。`onDestroy()` 关闭旧 Activity 的解码执行器。

![图 4 Android Studio 中后台解码及按比例设置目标尺寸的代码](img/04-preview-decoder.png)

*图 4 · `MainActivity.java` 中单线程解码、主线程回调及 `ImageDecoder` 的尺寸计算（第 92–119 行）。*

![图 5 Android Studio 中预览更新、失败回退和 URI 状态保存的代码](img/05-preview-state.png)

*图 5 · `MainActivity.java` 中的位图更新、读取失败后的界面处理、URI 保存与线程清理（第 127–158 行）。*

### 3.4 运行步骤与截图

首次打开显示空状态。点击「选择图片」，在系统照片选择器中点选 PHOTO A 并确认，应用返回原页显示横图。点击「重新选择」并确认 PHOTO B，预览替换成竖图，原有按钮仍可再次使用。

<p align="center">
  <img src="img/01-photo-empty.png" alt="图 6 图片选择页的暂无图片状态" width="240">
  <img src="img/02-system-photo-picker.png" alt="图 7 系统照片选择器显示两张测试图片" width="240">
  <img src="img/03-photo-first-preview.png" alt="图 8 返回后显示 PHOTO A 横图" width="240">
</p>

*图 6–8 · 初始页面、系统照片选择器、首次选择 PHOTO A 的结果。PHOTO A 原始尺寸为 1,600 × 1,000。*

<p align="center">
  <img src="img/04-photo-reselection.png" alt="图 9 重选后显示 PHOTO B 竖图" width="240">
  <img src="img/05-photo-rotation.png" alt="图 10 旋转屏幕后保留 PHOTO B 预览" width="495">
</p>
*图 9–10 · 重选后的 PHOTO B 预览与横屏恢复效果。PHOTO B 原始尺寸为 4,500 × 6,000。*

## 4. 实验二 · 隐式 Intent 工具箱

### 4.1 设计思路与参数

工具箱采用单列按钮，页面较矮时可以滚动。每个按钮构造一个具体的 Intent，交给 `launch(Intent)` 统一启动。Android 使用 Intent 的 Action、Category、数据 URI 和 MIME 类型，与目标应用声明的 Intent Filter 做匹配。此处的拨号、短信、邮件动作只负责打开相应界面并提供示例数据，拨打或发送由用户在目标应用中发起。 [Android 常用 Intent](https://developer.android.com/guide/components/intents-common)

| 按钮 | Action、数据和附加参数 | 预期行为 |
| --- | --- | --- |
| 打开网页 | `ACTION_VIEW`、`CATEGORY_BROWSABLE`、`https://developer.android.com/guide/components/intents-common` | 在可处理网页链接的应用中打开 Android 常用 Intent 文档 |
| 打开拨号界面 | `ACTION_DIAL`、`tel:` URI、示例号码 `+12025550123` | 打开拨号盘并填入号码，停在拨号界面 |
| 编辑短信 | `ACTION_SENDTO`、`smsto:` URI、同一示例号码和 `sms_body` | 打开短信编辑界面，预填收件号码与「你好，这是 Intent 工具箱的示例短信。」 |
| 打开地图 | `ACTION_VIEW`、`geo:0,0?q=…`，编码后的查询词为「杭州西湖」 | 由地图应用按查询词搜索位置 |
| 编辑邮件 | `ACTION_SENDTO`、`mailto:` URI，地址为 `android-intent@example.com`，查询参数携带主题和正文 | 打开支持邮件协议的客户端，传入收件人、主题「Android Intent 实验」以及示例正文 |
| 分享文本 | 内层 `ACTION_SEND`、MIME `text/plain`、`Intent.EXTRA_TEXT`，由 `Intent.createChooser()` 包装 | 打开 Android 分享面板，由用户选择目标 |
| 打开系统设置 | `Settings.ACTION_SETTINGS` | 打开系统设置首页 |

### 4.2 代码实现与解释

**浏览、拨号、短信、地图与邮件。** 浏览器和地图都使用 `ACTION_VIEW`，系统通过 `https:` 与 `geo:` 区分要处理的数据。拨号用 `ACTION_DIAL` 进入拨号盘。短信和邮件共用 `ACTION_SENDTO`，由 `smsto:` 和 `mailto:` 将请求交给对应类别的应用。地图查询、邮件主题和正文都通过 `Uri.encode()` 处理，以便在 URI 中正确传递中文、空格和标点。

![图 11 Android Studio 中网页、拨号、短信、地图和邮件的 Intent 构造代码](img/06-toolbox-web-and-compose.png)

*图 11 · `IntentToolboxActivity.java` 中五个入口使用的 Action、URI 及附加参数（第 36–62 行）。*

**文本分享、系统设置与异常处理。** 分享用 `text/plain` 约束数据类型，将「这是一条来自 Android Intent 工具箱的示例消息。」放入 `EXTRA_TEXT` 并启动系统选择面板。系统设置只需要对应的 Action。`launch()` 捕获 `ActivityNotFoundException`，显示「设备上没有可以完成此操作的应用」，工具箱保持打开，用户仍可使用其他按钮。 [Android 应用可见性与启动异常处理](https://developer.android.com/training/package-visibility/use-cases)

![图 12 Android Studio 中文本分享、系统设置和目标应用缺失的处理代码](img/07-toolbox-share-and-fallback.png)

*图 12 · `IntentToolboxActivity.java` 中的文本分享、设置入口和统一启动异常处理（第 64–81 行）。*

### 4.3 运行步骤与截图

在图片选择页右上角打开「Intent 工具箱」。在模拟器中逐个点击按钮，从目标应用返回后再测试下一项。外部应用截图反映该模拟器的处理结果，实际设备上由安装的软件和默认应用设置决定目标。

<p align="center">
  <img src="img/06-intent-toolbox.png" alt="图 13 Intent 工具箱的七个入口" width="240">
  <img src="img/07-browser.png" alt="图 14 Chrome 收到目标网址并提示网络不可用" width="240">
  <img src="img/08-dialer.png" alt="图 15 拨号界面已填入示例号码" width="240">
</p>

*图 13–15 · 工具箱页面、Chrome 收到目标地址、拨号盘预填示例号码。本次模拟器网络不可用，Chrome 显示离线提示。设备测试已核对实际发出的完整 HTTPS 地址。*

<p align="center">
  <img src="img/09-sms.png" alt="图 16 短信编辑界面的示例收件号码和正文" width="240">
  <img src="img/10-map.png" alt="图 17 地图搜索杭州西湖" width="240">
  <img src="img/11-email.png" alt="图 18 邮件 Intent 唤起 Gmail 后显示首次使用页面" width="240">
</p>

*图 16–18 · 短信预填、地图搜索、邮件请求唤起 Gmail。图 17 的完整地图结果来自 2026 年 12 月 4 日对同一应用源码的运行验证。12 月 6 日复测时，地图应用已收到「杭州西湖」，受模拟器网络限制停在加载状态。Gmail 停在首次使用页，设备测试通过实际发出的 `mailto:` URI 核对了收件人、主题和正文。登录后撰写界面的预填效果尚未实测。*

<p align="center">
  <img src="img/12-share-sheet.png" alt="图 19 Android 系统分享面板的示例文本" width="240">
  <img src="img/13-system-settings.png" alt="图 20 Android 系统设置首页" width="240">
  <img src="img/14-no-handler.png" alt="图 21 设备无地图处理应用时工具箱显示提示" width="240">
</p>

*图 19–21 · 系统分享面板、设置首页和缺少目标应用时的提示。异常场景在测试模拟器中临时停用地图应用后复现，随后恢复了地图应用。*

## 5. 测试与复现

### 5.1 构建和运行

1. 用 Android Studio 打开项目根目录并完成 Gradle 同步，按项目配置准备相应的 SDK 和 Gradle JVM。
2. 选择 API 36 或更高版本的设备，运行 `app`。若设备图库为空，先导入两张易于区分的测试图片。
3. 按第 3.4 节和第 4.3 节的操作顺序复现。需要检验邮件撰写界面时，选用已配置账号的邮件客户端。

在 Windows PowerShell 中可以使用下列命令。运行仪器测试前需连接可用的模拟器或调试设备。

```powershell
.\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
.\gradlew.bat :app:connectedDebugAndroidTest
```

### 5.2 设备测试的验证方式

[IntentToolboxActivityTest.java](app/src/androidTest/java/com/mobleapp/exp_04/IntentToolboxActivityTest.java) 通过 `ActivityScenario` 启动工具箱并点击界面上的按钮，在 Activity 发起跳转时用 `Instrumentation.ActivityMonitor` 截获实际构造的 Intent。测试核对 Action、数据协议、附加参数和分享面板内部的 Intent。同时模拟设备找不到目标应用的异常，确认工具箱仍在前台，随后还能点击设置按钮。外部应用中的可见结果由第 4.3 节的模拟器截图记录。

![图 22 Android Studio 中邮件参数、分享面板和缺少目标应用的仪器测试](img/08-intent-tests.png)

*图 22 · 邮件收件人、主题、正文断言（第 74–81 行），分享与设置断言（第 84–95 行），以及找不到处理应用时的恢复验证（第 98–110 行）。*

## 6. 实验小结

两个实验都跨越了 Activity 边界。实验一需要处理**返回的数据**，重点是 URI 的访问范围、解码时机，以及取消和重建时的预览状态。实验二需要准确描述**要交给系统的动作**，同一个 `ACTION_VIEW` 会因 URI 不同而进入浏览器或地图，同一个 `ACTION_SENDTO` 会因协议不同进入短信或邮件。异常处理和仪器测试分别验证了设备缺少目标应用时的界面反馈，以及实际发出的 Intent 是否携带文档要求的数据。

## 参考资料

- Android Developers 关于系统选图及跨 Activity 返回结果的说明。[Photo Picker](https://developer.android.com/training/data-storage/shared/photo-picker) · [Activity Result API](https://developer.android.com/training/basics/intents/result)
- Android Developers 关于常见系统操作的 Intent 约定和目标应用缺失的处理方式。[Common Intents](https://developer.android.com/guide/components/intents-common) · [Package Visibility](https://developer.android.com/training/package-visibility/use-cases)
