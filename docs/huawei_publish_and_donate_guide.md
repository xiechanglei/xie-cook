# Android 应用上架华为应用市场 + 「打赏」功能开发说明

> 来源：「我的厨房」（包名 `com.xiechanglei.xie_cook`，versionCode 9 / versionName 1.8）的真实实现记录。
> 用途：本文可作为另一个项目的开发说明书，整篇丢给 AI 即可按同样方式复现上架流程与打赏功能。
> 注意：文中涉及的签名密码、证书指纹等敏感/项目专属信息用占位符表示，使用前替换成你自己项目的值，且**不要写进仓库和文档**。

---

## 第一部分：上架华为 AppGallery Connect（AGC）全流程

### 1. 账号与资质前置（第一次上传前先办）

| 项目 | 说明 |
| --- | --- |
| 华为开发者联盟账号 | 注册并完成实名认证（个人开发者即可上架）；需要绑定银行卡用于开发者分成/实名校验 |
| 工信部 App 备案 | 国内应用市场强制要求，华为后台有「应用备案」入口，需要身份证信息、App 名称、隐私政策等；**周期最长，务必提前办** |
| 软件著作权 / 电子版权认证 | 部分类目会被要求提供，个人开发者可用电子版权认证（如易版权等第三方）或软著；应用内涉及内容生态/BBS 时更容易要求 |
| 隐私政策公网 URL | 必须是 HTTPS、未登录可直接打开全文，见 3 |
| 内容分级问卷 | 上传时填写，生活/工具类一般选低龄向 |

### 2. 在 AGC 创建应用

1. 进入 AppGallery Connect →「我的应用」→「新建应用」。
2. 关键字段：
   - 应用名称：与 `AndroidManifest` 的 `android:label` 一致
   - 包名：**必须与 `applicationId` 完全一致**（本项目 `com.xiechanglei.xie_cook`），提交后不可更改
   - 支持设备（手机/平板）、默认语言、应用分类（生活/美食等）
3. 创建后在「应用信息」里完善图标、简介、截图、隐私政策链接等（见 7）。

### 3. 打包前的代码合规改造（审核硬门槛）

国内商店现在都要求**首次启动弹出隐私政策，同意前不采集任何信息、不初始化 SDK/数据库/网络、不申请权限**。本项目做法：

1. **隐私门禁**
   - `util/PrivacyPolicy.java`：`VERSION = 1`，`SharedPreferences("xiecook_prefs")` 里存 `privacy_agreed_version`，提供 `isAgreed(ctx)` / `setAgreed(ctx)` / `showDialog(act, onAgree)`。
   - `res/layout/dialog_privacy.xml`：MaterialAlertDialog 自定义布局，含标题、摘要、「查看《隐私政策》全文 ›」链接、`不同意`（`finishAffinity()`）和 `同意并继续` 两个按钮；`setCancelable(false)`。
   - `MainActivity.onCreate` 末尾：
     ```java
     if (PrivacyPolicy.isAgreed(this)) {
         startAfterConsent();          // 展示首页 + 初始化业务
     } else {
         PrivacyPolicy.showDialog(this, this::startAfterConsent);
     }
     ```
     `startAfterConsent()` 才 `showTab(TAB_HOME)`、`askChefSetup()`（起名号、申请局域网权限、启动 `LanShareManager`）。
   - `MainActivity.onResume` 开头加守卫：`if (!privacyReady) return;`，避免未同意时触发刷新/弹窗。
   - `App.onCreate` 只保留 `super.onCreate();`，**DB 初始化、局域网监听启动全部挪到同意之后**。
2. **应用内隐私政策全文页**
   - 新建 `PrivacyActivity` + `res/layout/activity_privacy.xml` + `res/raw/privacy_policy.html`（纯本地 HTML，用 `Html.fromHtml(str, Html.FROM_HTML_MODE_LEGACY)` 渲染）。
   - 首页底部放一个常驻入口「隐私政策与数据说明」→ 打开 `PrivacyActivity`。
   - `AndroidManifest.xml` 注册 `<activity android:name=".PrivacyActivity"/>`。
3. **权限最小化**
   - 只在 `AndroidManifest.xml` 声明实际使用的权限：`INTERNET`、`ACCESS_NETWORK_STATE`、`ACCESS_WIFI_STATE`、`CHANGE_WIFI_MULTICAST_STATE`、`ACCESS_LOCAL_NETWORK`（Android 17+ 局域网权限，运行时申请）。
   - 拍照、相册优先用系统 `PickVisualMedia` / 系统相机 Intent，**不要申请 WRITE_EXTERNAL_STORAGE**。
   - 应用内不集成第三方统计/广告 SDK；如接入，必须在隐私政策中列明 SDK 清单及收集项。
4. **隐私政策网页公网化**（上传到华为后台用）
   - 把整理好的独立 HTML（本项目 `store/privacy_policy.html`，含样式、移动端适配）托管到任意可公网访问的 HTTPS 地址：
     - 语雀公开文档（最快，注意关闭"需登录"）
     - 微信公众号文章（稳定，但样式受限）
     - GitHub Pages / Gitee Pages / 阿里云 OSS 静态托管（最可控，推荐长期用）
   - 验证方法：手机浏览器**无痕模式**打开链接，无需登录、无需跳 App、能看完正文。
   - 隐私政策正文要包含：收集哪些信息（纯本地应用写"不收集不上传"）、每项权限用途、局域网分享说明、本地存储与删除方式、未成年人条款、政策更新机制、联系方式。有打赏功能时补充一条：赞赏码为静态图片，支付在微信内完成，应用不接触支付信息。

### 4. 签名配置（keystore）

**首次生成**（只做一次，妥善备份）：

```bash
keytool -genkeypair -v \
  -keystore xiecook-release.jks \
  -alias xiecook \
  -keyalg RSA -keysize 2048 -validity 10000 \
  -storetype PKCS12
```

**项目根目录 `keystore.properties`**（不入库）：

```properties
storeFile=xiecook-release.jks
storePassword=你的store密码
keyAlias=xiecook
keyPassword=你的key密码
```

**`app/build.gradle.kts` 签名配置**：

```kotlin
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
}

val keystoreProps = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

android {
    namespace = "com.xiechanglei.xie_cook"
    compileSdk { version = release(37) }

    defaultConfig {
        applicationId = "com.xiechanglei.xie_cook"
        minSdk = 29
        targetSdk = 37
        versionCode = 9
        versionName = "1.8"
    }

    signingConfigs {
        create("release") {
            storeFile = rootProject.file(keystoreProps.getProperty("storeFile"))
            storePassword = keystoreProps.getProperty("storePassword")
            keyAlias = keystoreProps.getProperty("keyAlias")
            keyPassword = keystoreProps.getProperty("keyPassword")
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.getByName("release")
        }
    }
}
```

**`.gitignore` 必须包含**：

```gitignore
keystore.properties
*.jks
store/*sign*.zip
```

⚠️ 注意点：
- 证书一经上架**不能更换**（除非走平台的签名托管迁移流程），keystore + 密码必须离线备份。
- 不要把 `.jks`、`keystore.properties`、加密签名 zip 提交到 Git（曾发生过误提交 `store/xiecook-sign.zip`，需 `git rm --cached` 并改写提交）。
- 查看证书信息/指纹：
  ```bash
  keytool -list -v -keystore xiecook-release.jks -alias xiecook
  ```
- 导出公开证书（平台只要求"签名证书"时上传）：
  ```bash
  keytool -exportcert -rfc -keystore xiecook-release.jks -alias xiecook -file cert.pem   # PEM
  keytool -exportcert -storetype PKCS12 -keystore xiecook-release.jks -alias xiecook -file cert.cer  # DER
  ```

### 5. 华为要求上传「签名密钥」（pepk 加密打包）

华为 AGC「应用签名」页给出的说明就是 pepk 流程：

1. 下载 pepk.jar（官方源）：
   ```bash
   curl -L -o pepk.jar "https://www.gstatic.com/play-apps-publisher-rapid/signing-tool/prod/pepk.jar"
   ```
2. 用平台给出的**固定公钥**加密打包（不要自行修改 `encryptionkey`）：
   ```bash
   java -jar pepk.jar \
     --keystore xiecook-release.jks \
     --alias xiecook \
     --output=xiecook-sign.zip \
     --encryptionkey=034200041E224EE22B45D19B23DB91BA9F52DE0A06513E03A5821409B34976FDEED6E0A47DBA48CC249DD93734A6C5D9A0F43461F9E140F278A5D2860846C2CF5D2C3C02 \
     --include-cert \
     --keystore-pass '你的store密码' \
     --key-pass '你的key密码'
   ```
3. 上传生成的 `xiecook-sign.zip`。
4. 自检：解压 zip 里的 `certificate.pem`，与 APK 签名证书 SHA-256 对比应一致：
   ```bash
   unzip -o xiecook-sign.zip -d verify
   openssl x509 -in verify/certificate.pem -noout -fingerprint -sha256 -subject
   ```
   若平台只是让填「签名证书指纹」，直接填 `keytool -list -v` 输出的 MD5 / SHA-1 / SHA-256（华为通常要 SHA-256 + 公钥）；不要上传原始 `.jks`，除非平台明确要。

### 6. 打包与自检

```bash
# targetSdk 37 / AGP 9.x 若受代理影响，可清空代理参数打包
./gradlew assembleRelease --no-configuration-cache \
  -Dhttps.proxyHost= -Dhttps.proxyPort= -Dhttp.proxyHost= -Dhttp.proxyPort=
```

产物：`app/build/outputs/apk/release/app-release.apk`

```bash
# 校验包信息
"$(ls -d $ANDROID_HOME/build-tools/* | tail -1)/aapt2" dump badging app/build/outputs/apk/release/app-release.apk | head -2
# 校验签名
"$(ls -d $ANDROID_HOME/build-tools/* | tail -1)/apksigner" verify -v app/build/outputs/apk/release/app-release.apk
```

- `versionCode` 每次上传必须递增；`versionName` 同步语义化版本。
- `minSdk 29`（Android 10）覆盖面较广；`targetSdk` 需满足华为当期最低要求（当前 37）。

### 7. 上架素材准备

| 素材 | 华为要求（参考） | 本项目做法 |
| --- | --- | --- |
| 应用图标 | 512×512 PNG，≤2MB | 用 1024 原图 Pillow `resize((512,512), Image.LANCZOS)` 生成 `ic_launcher_512.png`；另生成 216×216 备用 |
| 应用截图 | 至少 3 张，9:16，建议 450×800；PNG/JPG ≤2MB 或 WEBP ≤100KB | 真机截图 1236×2750，按 9:16 裁剪后 resize 到 450×800（JPG quality 95、subsampling=0） |
| 隐私政策链接 | HTTPS 公网可访问 | 见 3-4 |
| 应用简介/详细描述 | 文字 | 不要写"付费/解锁/充值"，写"纯自愿赞赏"容易被理解成诱导付费，描述里干脆不写打赏 |
| 更新说明 | 版本变更 | 简短列出新功能 |

**截图裁剪思路**（复用性高）：原图 1236×2750，目标 9:16 → 目标高 = 1236×16/9 ≈ 2197，需裁掉约 553px。用 numpy 找背景色（如奶油色 RGB 251,247,240）整行空白带，优先压缩中间大片空白区以同时保留顶部导航和底部 Tab；首页无空白带时可顶部对齐裁底部。裁剪后统一 `resize((450,800), LANCZOS)` 保存 JPG。

### 8. 审核常见驳回点与规避

| 驳回原因 | 规避 |
| --- | --- |
| 隐私政策链接打不开 / 需登录 | 无痕浏览器验证；用 GitHub Pages 等稳定托管 |
| 首次启动未弹隐私政策，或弹窗可点外面/返回跳过 | `setCancelable(false)`，无退路，只能同意或退出 |
| 同意前就初始化 SDK/DB/弹权限 | `App.onCreate` 置空，业务初始化全部挪到同意后 |
| 权限申请无场景说明 | 申请前弹自定义说明；权限说明写进隐私政策 |
| 应用内收集信息未告知 | 纯本地应用在隐私政策明确"不收集、不上传、无第三方 SDK" |
| 打赏被判定诱导付费 | 入口写"喜欢的话请作者喝杯咖啡"，弹窗写"纯自愿，不影响任何功能"，必须有"关闭"按钮，不能解锁任何功能 |
| 包名/签名不一致 | 用同一 keystore 签所有版本；applicationId 与 AGC 一致 |
| 未完成 App 备案 | 提前办 |
| 截图尺寸/比例不符 | 严格 9:16、450×800 |

---

## 第二部分：打赏功能开发说明（可在其他项目复现）

### 2.1 方案选型结论

**用静态微信赞赏码 + 保存到相册，不接入微信支付 SDK。**

- 微信 App 支付需要：微信支付商户号（个人难以申请，通常要企业/个体工商户）+ 微信开放平台移动应用 + 签约「APP 支付」+ **服务端统一下单与签名**；纯本地无服务端 App 做不了也不值得做。
- 静态赞赏码：零 SDK、零权限（Android 10+ 保存相册也不需要存储权限）、零服务器，审核风险最低。
- 若未来真要唤起支付，必须补：服务端下单接口 + 微信 SDK + `WXPayEntryActivity` 回调；演进路径清晰但要先解决商户资质问题。

### 2.2 交互设计

- 底部导航 5 个 Tab：**储备 / 食谱 / 主页（居中，默认）/ 采购 / 打赏**。
- 点「打赏」**不切换页面**：用 `OnItemSelectedListener` 拦截，弹窗展示赞赏码，返回 `false` 保持原 Tab 选中态。
- 弹窗操作：`关闭`（可取消）、`保存到相册`（MediaStore 写入 `Pictures/我的厨房/`）→ 关闭弹窗 → Toast 提示去微信扫一扫 → 触发**比心动画**（全屏透明层，中央"比心 ❤️ 谢谢你的喜欢"弹出上飘淡出，16 个彩色 emoji 爱心从屏幕下方中央随机散开上升旋转缩放淡出，约 2 秒，2.6 秒兜底清理）。
- 保存失败：Toast 提示"截个图也能扫"，不播动画。

### 2.3 文件清单

| 文件 | 说明 |
| --- | --- |
| `app/src/main/res/drawable-nodpi/donate_qr.jpg` | 赞赏码原图（`drawable-nodpi` 防止系统按密度缩放导致码模糊） |
| `app/src/main/res/drawable/ic_heart.xml` | 打赏 Tab 心形矢量图标 |
| `app/src/main/res/menu/bottom_nav.xml` | 底部 5 项菜单（主页居中、文案"储备/食谱/主页/采购/打赏"） |
| `app/src/main/res/layout/dialog_donate.xml` | 赞赏弹窗布局 |
| `app/src/main/java/.../util/DonatePrompt.java` | 弹窗 + 保存相册逻辑 |
| `app/src/main/java/.../util/HeartBurst.java` | 比心动画 |
| `MainActivity.java` | 底部导航点击拦截（打赏不切页） |
| `res/raw/privacy_policy.html`、`store/privacy_policy.html` | 隐私政策补充打赏条款 |

### 2.4 关键代码（可直接复制，改包名/资源名即可）

**`res/menu/bottom_nav.xml`**

```xml
<?xml version="1.0" encoding="utf-8"?>
<menu xmlns:android="http://schemas.android.com/apk/res/android">
    <item android:id="@+id/nav_stock" android:icon="@drawable/ic_inventory" android:title="储备"/>
    <item android:id="@+id/nav_recipes" android:icon="@drawable/ic_book" android:title="食谱"/>
    <item android:id="@+id/nav_home" android:icon="@drawable/ic_home" android:title="主页"/>
    <item android:id="@+id/nav_shopping" android:icon="@drawable/ic_cart" android:title="采购"/>
    <item android:id="@+id/nav_donate" android:icon="@drawable/ic_heart" android:title="打赏"/>
</menu>
```

**`res/drawable/ic_heart.xml`**

```xml
<?xml version="1.0" encoding="utf-8"?>
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="24dp" android:height="24dp"
    android:viewportWidth="24" android:viewportHeight="24">
    <path android:fillColor="#FF000000"
        android:pathData="M12,21.35l-1.45,-1.32C5.4,15.36 2,12.28 2,8.5 2,5.42 4.42,3 7.5,3c1.74,0 3.41,0.81 4.5,2.09C13.09,3.81 14.76,3 16.5,3 19.58,3 22,5.42 22,8.5c0,3.78 -3.4,6.86 -8.55,11.54L12,21.35z"/>
</vector>
```

**`res/layout/dialog_donate.xml`**（圆角卡片可用项目已有的 `bg_search` 或自定义 shape）

```xml
<?xml version="1.0" encoding="utf-8"?>
<LinearLayout xmlns:android="http://schemas.android.com/apk/res/android"
    android:layout_width="match_parent"
    android:layout_height="wrap_content"
    android:gravity="center_horizontal"
    android:orientation="vertical"
    android:paddingLeft="24dp"
    android:paddingTop="22dp"
    android:paddingRight="24dp"
    android:paddingBottom="8dp">

    <TextView
        android:layout_width="wrap_content"
        android:layout_height="wrap_content"
        android:text="☕"
        android:textSize="34sp"/>

    <TextView
        android:layout_width="wrap_content"
        android:layout_height="wrap_content"
        android:layout_marginTop="6dp"
        android:text="请作者喝杯咖啡"
        android:textColor="@color/text_primary"
        android:textSize="20sp"
        android:textStyle="bold"/>

    <TextView
        android:layout_width="match_parent"
        android:layout_height="wrap_content"
        android:layout_marginTop="8dp"
        android:gravity="center"
        android:lineSpacingExtra="3dp"
        android:text="如果这个 App 帮到了你，\n欢迎请作者喝杯咖啡～纯自愿，不影响任何功能。"
        android:textColor="@color/text_secondary"
        android:textSize="13sp"/>

    <FrameLayout
        android:layout_width="wrap_content"
        android:layout_height="wrap_content"
        android:layout_marginTop="14dp"
        android:background="@drawable/bg_search"
        android:padding="10dp">

        <ImageView
            android:id="@+id/ivDonateQr"
            android:layout_width="220dp"
            android:layout_height="220dp"
            android:contentDescription="作者微信赞赏码"
            android:scaleType="fitCenter"
            android:src="@drawable/donate_qr"/>
    </FrameLayout>

    <TextView
        android:layout_width="match_parent"
        android:layout_height="wrap_content"
        android:layout_marginTop="12dp"
        android:gravity="center"
        android:lineSpacingExtra="2dp"
        android:text="先点「保存到相册」，再打开微信「扫一扫」\n右上角选相册，挑出这张图就能赞赏啦"
        android:textColor="@color/text_secondary"
        android:textSize="12sp"/>
</LinearLayout>
```

**`DonatePrompt.java`**

```java
package com.xiechanglei.xie_cook.util;

import android.app.Activity;
import android.content.ContentValues;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Environment;
import android.provider.MediaStore;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.xiechanglei.xie_cook.R;

import java.io.OutputStream;

/** 赞赏码弹窗：纯静态二维码，保存到相册后由微信扫码，不接入任何支付 SDK */
public class DonatePrompt {
    public static void show(Activity act, Runnable onDone) {
        View v = LayoutInflater.from(act).inflate(R.layout.dialog_donate, null);
        AlertDialog dlg = new MaterialAlertDialogBuilder(act)
                .setView(v)
                .setNegativeButton("关闭", null)
                .setPositiveButton("保存到相册", null)
                .create();
        // 用 setOnShowListener 覆盖默认点击，防止点击后立刻 dismiss 而拿不到保存结果
        dlg.setOnShowListener(d -> dlg.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(x -> {
            boolean saved = saveToGallery(act);
            dlg.dismiss();
            if (saved) {
                Toast.makeText(act.getApplicationContext(),
                        "已保存到相册，打开微信扫一扫 → 相册选它就好 ☕", Toast.LENGTH_LONG).show();
                if (onDone != null) onDone.run();
            } else {
                Toast.makeText(act.getApplicationContext(),
                        "保存失败了，截个图也能扫哦 😅", Toast.LENGTH_SHORT).show();
            }
        }));
        dlg.show();
    }

    private static boolean saveToGallery(Context ctx) {
        Bitmap bmp = null;
        try {
            bmp = BitmapFactory.decodeResource(ctx.getResources(), R.drawable.donate_qr);
            if (bmp == null) return false;
            ContentValues values = new ContentValues();
            values.put(MediaStore.Images.Media.DISPLAY_NAME,
                    "donate_" + System.currentTimeMillis() + ".jpg");
            values.put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg");
            values.put(MediaStore.Images.Media.RELATIVE_PATH,
                    Environment.DIRECTORY_PICTURES + "/应用名"); // Android 10+ 免存储权限
            Uri uri = ctx.getContentResolver()
                    .insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values);
            if (uri == null) return false;
            try (OutputStream os = ctx.getContentResolver().openOutputStream(uri)) {
                if (os == null) return false;
                return bmp.compress(Bitmap.CompressFormat.JPEG, 100, os);
            }
        } catch (Exception e) {
            return false;
        } finally {
            if (bmp != null) bmp.recycle();
        }
    }
}
```

**`HeartBurst.java`**（比心动画）

```java
package com.xiechanglei.xie_cook.util;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.app.Activity;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.widget.FrameLayout;
import android.widget.TextView;

import java.util.Random;

/** 赞赏保存后的比心动画：全屏透明层上飘出一圈爱心 */
public class HeartBurst {
    private static final String[] HEARTS = {"❤️", "🧡", "💛", "💚", "💗", "💖", "✨"};

    public static void play(Activity act) {
        if (act == null || act.isFinishing() || act.isDestroyed()) return;
        View content = act.findViewById(android.R.id.content);
        if (!(content instanceof FrameLayout)) return;
        FrameLayout root = (FrameLayout) content;
        int w = root.getWidth();
        int h = root.getHeight();
        if (w <= 0 || h <= 0) return;

        FrameLayout layer = new FrameLayout(act);
        layer.setLayoutParams(new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        layer.setClipChildren(false);
        layer.setClickable(false);   // 不能拦截后续触摸
        layer.setFocusable(false);
        root.addView(layer);
        layer.bringToFront();

        Random rnd = new Random();

        // 中央「比心」文字
        TextView title = new TextView(act);
        title.setText("比心 ❤️ 谢谢你的喜欢");
        title.setTextSize(20);
        title.setTypeface(null, Typeface.BOLD);
        title.setTextColor(0xFF1F7A50);
        title.setBackgroundResource(com.xiechanglei.xie_cook.R.drawable.bg_search);
        int ph = Ui.dp(act, 18);
        int pv = Ui.dp(act, 10);
        title.setPadding(ph, pv, ph, pv);
        FrameLayout.LayoutParams tlp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT);
        tlp.gravity = Gravity.CENTER;
        tlp.topMargin = Ui.dp(act, 20);
        layer.addView(title, tlp);
        title.setAlpha(0f);
        title.setScaleX(0.6f);
        title.setScaleY(0.6f);
        title.animate().alpha(1f).scaleX(1.08f).scaleY(1.08f).setDuration(220)
                .setInterpolator(new DecelerateInterpolator())
                .setStartDelay(60)
                .withEndAction(() -> title.animate().scaleX(1f).scaleY(1f).setDuration(120)
                        .withEndAction(() -> title.animate().alpha(0f).translationY(-Ui.dp(act, 18))
                                .setStartDelay(900).setDuration(420)
                                .withEndAction(() -> layer.removeView(title)).start())
                        .start())
                .start();

        // 四周飘起的爱心
        float baseX = w / 2f;
        float baseY = h * 0.70f;
        int count = 16;
        for (int i = 0; i < count; i++) {
            final TextView tv = new TextView(act);
            tv.setText(HEARTS[i % HEARTS.length]);
            tv.setTextSize(20 + rnd.nextInt(18));
            tv.setAlpha(0f);
            int size = Ui.dp(act, 36);
            FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(size, size);
            lp.leftMargin = Math.round(baseX - size / 2f + (rnd.nextFloat() - 0.5f) * Ui.dp(act, 70));
            lp.topMargin = Math.round(baseY - size / 2f + (rnd.nextFloat() - 0.5f) * Ui.dp(act, 40));
            layer.addView(tv, lp);

            float dx = (rnd.nextFloat() - 0.5f) * w * 0.65f;
            float dy = -h * (0.16f + rnd.nextFloat() * 0.18f);
            float rot0 = (rnd.nextFloat() - 0.5f) * 30f;
            float rot1 = rot0 + (rnd.nextFloat() - 0.5f) * 60f;
            int dur = 900 + rnd.nextInt(500);
            int delay = i * 35 + rnd.nextInt(60);

            ObjectAnimator anim = ObjectAnimator.ofPropertyValuesHolder(tv,
                    PropertyValuesHolder.ofFloat(View.TRANSLATION_X, 0f, dx),
                    PropertyValuesHolder.ofFloat(View.TRANSLATION_Y, 0f, dy * 0.55f, dy),
                    PropertyValuesHolder.ofFloat(View.ROTATION, rot0, rot1),
                    PropertyValuesHolder.ofKeyframe(View.SCALE_X,
                            android.animation.Keyframe.ofFloat(0f, 0.2f),
                            android.animation.Keyframe.ofFloat(0.22f, 1.15f),
                            android.animation.Keyframe.ofFloat(1f, 0.8f)),
                    PropertyValuesHolder.ofKeyframe(View.SCALE_Y,
                            android.animation.Keyframe.ofFloat(0f, 0.2f),
                            android.animation.Keyframe.ofFloat(0.22f, 1.15f),
                            android.animation.Keyframe.ofFloat(1f, 0.8f)),
                    PropertyValuesHolder.ofKeyframe(View.ALPHA,
                            android.animation.Keyframe.ofFloat(0f, 0f),
                            android.animation.Keyframe.ofFloat(0.15f, 1f),
                            android.animation.Keyframe.ofFloat(0.72f, 1f),
                            android.animation.Keyframe.ofFloat(1f, 0f)));
            anim.setDuration(dur);
            anim.setStartDelay(delay);
            anim.setInterpolator(new AccelerateDecelerateInterpolator());
            anim.addListener(new AnimatorListenerAdapter() {
                @Override
                public void onAnimationEnd(Animator animation) {
                    layer.removeView(tv);
                    if (layer.getChildCount() == 0) root.removeView(layer);
                }
            });
            anim.start();
        }

        // 兜底：动画结束后清掉透明层，防止残留挡点击
        layer.postDelayed(() -> {
            if (layer.getParent() == root) root.removeView(layer);
        }, 2600);
    }
}
```

> `Ui.dp(act, n)` 是项目工具方法（`Math.round(n * density)`），其他项目可替换为自定义 dp 换算；`R.drawable.bg_search` 是圆角胶囊背景，可替换成自己的圆角 drawable。

**`MainActivity` 接入**

```java
bottomNav.setOnItemSelectedListener(item -> {
    if (item.getItemId() == R.id.nav_donate) {
        // 打赏不切换页面：展示赞赏码，保存成功后播比心动画
        DonatePrompt.show(this, () -> HeartBurst.play(this));
        return false;   // 返回 false，保持当前 Tab 选中且不切 Fragment
    }
    showTab(item.getItemId());
    return true;
});
```

菜单项需在 `activity_main.xml` 的 `BottomNavigationView` 里设置 `app:labelVisibilityMode="labeled"`，`app:menu="@menu/bottom_nav"`。

**隐私政策补充条款**（`res/raw/privacy_policy.html` 与公网版同步加）：

```html
<p>4. 本应用不提供付费功能。若你自愿通过微信赞赏码支持作者，支付在微信内完成，本应用不接触、不存储任何支付信息。</p>
```

### 2.5 踩坑与注意事项

1. **返回 `false` 才不切页**：`BottomNavigationView.setOnItemSelectedListener` 里对打赏项 `return false`，选中态保持原 Tab；不要用 `setSelectedItemId` 会在点击后又被改动。
2. **弹窗按钮要覆盖点击事件**：`setPositiveButton` 传入的 listener 会在触发后自动 `dismiss`，导致拿不到保存结果。必须用 `setOnShowListener` 里 `getButton(BUTTON_POSITIVE).setOnClickListener(...)`。
3. **保存相册无需权限**：`MediaStore.Images.Media.insert(EXTERNAL_CONTENT_URI 或 getContentUri(VOLUME_EXTERNAL_PRIMARY))` + `RELATIVE_PATH = Pictures/xxx`，Android 10（API 29）及以上免 `WRITE_EXTERNAL_STORAGE`。若新项目 `minSdk < 29`，低版本分支需申请存储权限或改用 `FileProvider` + 分享/保存。
4. **赞赏码资源放 `drawable-nodpi`**：放普通 `drawable` 会被系统按屏幕密度拉伸放大造成二维码边缘模糊，降低扫码成功率。原图不要过度压缩（JPG 质量 ≥90，分辨率 ≥600×600 为佳）。
5. **解码后 `compress(JPEG, 100, os)`**：避免二次压缩；`bmp.recycle()` 放 finally。
6. **动画层必须不可点**：`layer.setClickable(false); setFocusable(false);`，且每个爱心 `onAnimationEnd` 移除自己，最后一个移除 layer；再加 `postDelayed` 兜底移除，防止用户快速反复点导致多层叠加。
7. **Activity 生命周期**：播放前检查 `isFinishing() || isDestroyed()`；`android.R.id.content` 必须是 `FrameLayout`（AppCompat 默认满足）。
8. **合规文案**：入口写"请作者喝杯咖啡"之类的情感化表达，弹窗内明确"纯自愿，不影响任何功能"，必须有"关闭"按钮，不设置任何与赞赏挂钩的解锁/增值功能；商店描述不要宣传打赏。
9. **图片版权**：赞赏码用自己微信导出的官方赞赏码，不要伪造收款码或第三方码。
10. **替代实现**：若不想在弹窗里显示大图，也可做成"保存到相册 + 引导文案"的极简弹窗；若应用有"关于"页面，入口也可放那里，底部 Tab 放打赏是本次用户确认的设计（5 Tab 主页居中）。

### 2.6 给新项目 AI 的复现 Prompt（可直接复制）

```text
在当前 Android 项目里实现「打赏」功能，要求如下：
1. 底部导航改成 5 个 Tab：储备、食谱、主页（居中、默认选中）、采购、打赏；新增 ic_heart 心形矢量图标，使用 labelVisibilityMode=labeled。
2. 点击「打赏」不切换页面、不改变当前选中 Tab，只弹出赞赏码弹窗：
   - 弹窗标题「请作者喝杯咖啡」，说明「纯自愿，不影响任何功能」，中间展示 res/drawable-nodpi/donate_qr.jpg（220dp），
   - 按钮：关闭（可取消）、保存到相册；
   - 保存使用 MediaStore 写入 Pictures/<应用名>/，Android 10+ 不要申请存储权限，文件名带时间戳；
   - 保存成功 Toast 提示「打开微信扫一扫 → 相册选它」，关闭弹窗并播放比心动画；保存失败 Toast 提示可截图扫码，不播放动画。
3. 比心动画：全屏透明层（不可点击、不可聚焦），中央「比心 ❤️ 谢谢你的喜欢」弹出后上飘淡出，16 个彩色爱心 emoji 从下方中央随机散开上升、旋转、缩放、淡出，单颗 900-1400ms 错峰启动，2.6 秒后兜底移除透明层。
4. 弹窗正负按钮点击需用 OnShowListener 覆盖，以便等待保存结果再决定是否播放动画。
5. 隐私政策文案增加：本应用不提供付费功能；用户自愿通过微信赞赏码支持作者，支付在微信完成，应用不接触、不存储任何支付信息。
```
