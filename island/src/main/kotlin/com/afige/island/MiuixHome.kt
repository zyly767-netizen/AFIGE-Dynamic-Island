package com.afige.island

import android.content.Context
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.theme.MiuixTheme
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner

/**
 * miuix 风格主页：实底卡片、无任何液态玻璃。
 * 目前用 HyperOS 视觉手写 Compose（Miuix 组件的混淆签名需逐个验证，
 * 先用等价视觉落地，后续可平滑替换为 Miuix 的 Card/Switch）。
 */
object MiuixHome {

    interface Cb {
        fun onToggle(key: String, on: Boolean)
        fun onSize(w: Int, h: Int)
        fun onAlign(v: Int)
        fun onTextOffset(v: Int)
        fun onIconSide(v: Int)
        fun onIconOffset(v: Int)
        fun onPickApps()
        fun onAccAuto(v: Boolean)
        fun onRestoreAcc()
        fun onNotifyToggle(key: String, on: Boolean)
        fun onUiStyle(legacyMiuix: Boolean)
        fun onDark(v: Boolean)
        fun onFollowSystem(v: Boolean)
        fun onAction(kind: String)
    }

    @JvmStatic
    fun create(
        ctx: Context,
        dark: Boolean,
        running: Boolean,
        vol: Boolean,
        power: Boolean,
        music: Boolean,
        glass0: Boolean,
        siri0: Boolean,
        lock0: Boolean,
        auto0: Boolean,
        land0: Boolean,
        allApps0: Boolean,
        cancel0: Boolean,
        ver: String,
        w0: Int,
        h0: Int,
        accent: Int,
        cb: Cb
    ): View {
        val v = ComposeView(ctx)
        // 先铺底色，避免 Compose 首帧前闪白
        v.setBackgroundColor(if (dark) 0xFF000000.toInt() else 0xFFF5F5F5.toInt())
        val lo = ComposeOwner()
        v.setViewTreeLifecycleOwner(lo)
        v.setViewTreeViewModelStoreOwner(lo)
        v.setViewTreeSavedStateRegistryOwner(lo)
        v.setContent { Body(dark, running, vol, power, music, glass0, siri0, lock0, auto0, land0, allApps0, cancel0, ver, w0, h0, accent, cb) }
        return v
    }

    @Composable
    private fun Body(dark: Boolean, running: Boolean, vol0: Boolean, pow0: Boolean, mus0: Boolean,
                     glass0: Boolean, siri0: Boolean, lock0: Boolean, auto0: Boolean, land0: Boolean,
                     allApps0: Boolean, cancel0: Boolean,
                     ver: String, wInit: Int, hInit: Int, accent: Int, cb: Cb) {
        var vol by remember { mutableStateOf(vol0) }
        var pow by remember { mutableStateOf(pow0) }
        var mus by remember { mutableStateOf(mus0) }

        var tab by remember { mutableIntStateOf(0) }
        val bg = if (dark) Color(0xFF000000) else Color(0xFFF5F5F5)
        val card = if (dark) Color(0xFF1C1C1E) else Color.White
        val ink = if (dark) Color(0xFFEDEDED) else Color(0xFF111111)
        val sub = if (dark) Color(0xFF8E8E93) else Color(0xFF8E8E93)
        val blue = Color(accent)

        Box(Modifier.fillMaxSize().background(if (dark) Color(0xFF000000) else Color(0xFFF5F5F5))) {
        Column(
            Modifier.fillMaxSize().background(bg)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(top = 28.dp, bottom = 84.dp)
        ) {
            if (tab == 1) {
                SettingsPage(dark, ink, sub, blue, ver, cb)
                return@Column
            }
            BasicText("灵动岛", style = TextStyle(fontSize = 30.sp, fontWeight = FontWeight.Bold, color = ink))
            Spacer(Modifier.height(16.dp))

            // 运行状态卡
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp)) {
                BasicText(if (running) "已开启" else "未开启",
                    style = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.Bold, color = ink))
                Spacer(Modifier.height(4.dp))
                BasicText(if (running) "通知、音乐、音量都会上岛" else "点这里启动灵动岛",
                    style = TextStyle(fontSize = 12.sp, color = sub))
                Spacer(Modifier.height(8.dp))
                BasicText("发送测试通知", modifier = Modifier.clickable { cb.onAction("test") }
                    .padding(vertical = 5.dp),
                    style = TextStyle(fontSize = 13.sp, color = blue))
                }
            }

            Spacer(Modifier.height(14.dp))
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp)) {
                    BasicText("权限与状态",
                        style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = ink))
                    Spacer(Modifier.height(8.dp))
                    BasicText("开启悬浮窗权限", modifier = Modifier.clickable { cb.onAction("overlay") }
                        .padding(vertical = 5.dp), style = TextStyle(fontSize = 13.sp, color = blue))
                    BasicText("开启通知使用权", modifier = Modifier.clickable { cb.onAction("notif") }
                        .padding(vertical = 5.dp), style = TextStyle(fontSize = 13.sp, color = blue))
                    BasicText("申请 Shizuku 授权", modifier = Modifier.clickable { cb.onAction("shizuku") }
                        .padding(vertical = 5.dp), style = TextStyle(fontSize = 13.sp, color = blue))
                    BasicText("锁屏显示（点这里切换）", modifier = Modifier.clickable { cb.onAction("lock") }
                        .padding(vertical = 5.dp), style = TextStyle(fontSize = 13.sp, color = blue))
                    BasicText("获取应用列表（点这里授权）", modifier = Modifier.clickable { cb.onAction("apps") }
                        .padding(vertical = 5.dp), style = TextStyle(fontSize = 13.sp, color = blue))
                    BasicText("安装未知应用权限（点这里授权）", modifier = Modifier.clickable { cb.onAction("unknown") }
                        .padding(vertical = 5.dp), style = TextStyle(fontSize = 13.sp, color = blue))
                }
            }
            Spacer(Modifier.height(14.dp))
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp)) {
                    var w by remember { mutableStateOf(wInit.toFloat()) }
                    var h by remember { mutableStateOf(hInit.toFloat()) }
                    BasicText("大小与位置", style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = ink))
                    Spacer(Modifier.height(10.dp))
                    BasicText("宽度：${w.toInt()} dp", style = TextStyle(fontSize = 12.sp, color = sub))
                    Slider(value = w, onValueChange = { w = it; cb.onSize(w.toInt(), h.toInt()) },
                        valueRange = 60f..320f)
                    BasicText("高度：${h.toInt()} dp", style = TextStyle(fontSize = 12.sp, color = sub))
                    Slider(value = h, onValueChange = { h = it; cb.onSize(w.toInt(), h.toInt()) },
                        valueRange = 20f..120f)
                }
            }
            Spacer(Modifier.height(14.dp))

            // 通知岛
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp)) {
                    var allApps by remember { mutableStateOf(allApps0) }
                    var cancelSys by remember { mutableStateOf(cancel0) }
                    BasicText("通知岛", style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = ink))
                    Spacer(Modifier.height(6.dp))
                    BasicText("选择要上岛的应用", modifier = Modifier.clickable { cb.onPickApps() }
                        .padding(vertical = 6.dp),
                        style = TextStyle(fontSize = 13.sp, color = blue))
                    Spacer(Modifier.height(2.dp))
                    MiniSwitchRow("全部应用通知上岛", allApps, ink, sub, accent = blue) {
                        allApps = it; cb.onNotifyToggle("all", it)
                    }
                    Spacer(Modifier.height(6.dp))
                    MiniSwitchRow("上岛时关闭系统横幅（需 Shizuku）", cancelSys, ink, sub, accent = blue) {
                        cancelSys = it; cb.onNotifyToggle("cancel", it)
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            // 无障碍自动恢复
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp)) {
                    var acc by remember { mutableStateOf(true) }
                    BasicText("无障碍服务", style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = ink))
                    Spacer(Modifier.height(4.dp))
                    BasicText("被关闭时自动重新开启（需 Shizuku）",
                        style = TextStyle(fontSize = 11.sp, color = sub))
                    Spacer(Modifier.height(8.dp))
                    MiniSwitchRow("自动重新开启", acc, ink, sub, accent = blue) {
                        acc = it; cb.onAccAuto(it)
                    }
                    Spacer(Modifier.height(6.dp))
                    BasicText("立即恢复无障碍（用 Shizuku）", modifier = Modifier.clickable { cb.onRestoreAcc() }
                        .padding(vertical = 6.dp),
                        style = TextStyle(fontSize = 13.sp, color = blue))
                }
            }
            Spacer(Modifier.height(10.dp))
            SwitchCard("位置固定", "开启后无法拖动灵动岛，防止误触", lock0,
                card, ink, sub, blue) { cb.onToggle("lock", it) }
            Spacer(Modifier.height(10.dp))
            SwitchCard("自动关闭应用卡片", "退出后从最近任务移除以防误划", auto0,
                card, ink, sub, blue) { cb.onToggle("autoClose", it) }
            Spacer(Modifier.height(10.dp))
            SwitchCard("横屏时自动关闭", "横屏看视频玩游戏时自动隐藏", land0,
                card, ink, sub, blue) { cb.onToggle("landscape", it) }

            Spacer(Modifier.height(14.dp))
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp)) {
                    BasicText("后台保活", style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = ink))
                    Spacer(Modifier.height(6.dp))
                    BasicText("关闭电池优化", modifier = Modifier.clickable { cb.onAction("battery") }
                        .padding(vertical = 5.dp), style = TextStyle(fontSize = 13.sp, color = blue))
                    BasicText("打开自启动设置", modifier = Modifier.clickable { cb.onAction("autostart") }
                        .padding(vertical = 5.dp), style = TextStyle(fontSize = 13.sp, color = blue))
                }
            }

            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(18.dp)) {
                    var align by remember { mutableStateOf(1) }
                    var tOff by remember { mutableStateOf(0f) }
                    var side by remember { mutableStateOf(0) }
                    var iOff by remember { mutableStateOf(0f) }
                    BasicText("文字位置", style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = ink))
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Chip("靠左", align == 0, ink, sub) { align = 0; cb.onAlign(0) }
                        Chip("居中", align == 1, ink, sub) { align = 1; cb.onAlign(1) }
                        Chip("靠右", align == 2, ink, sub) { align = 2; cb.onAlign(2) }
                    }
                    Spacer(Modifier.height(8.dp))
                    BasicText("左右偏移：${tOff.toInt()} dp", style = TextStyle(fontSize = 12.sp, color = sub))
                    Slider(value = tOff, onValueChange = { tOff = it; cb.onTextOffset(it.toInt()) },
                        valueRange = 0f..80f)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Chip("图标靠左", side == 0, ink, sub) { side = 0; cb.onIconSide(0) }
                        Chip("图标靠右", side == 1, ink, sub) { side = 1; cb.onIconSide(1) }
                    }
                    Spacer(Modifier.height(8.dp))
                    BasicText("图标偏移：${iOff.toInt()} dp", style = TextStyle(fontSize = 12.sp, color = sub))
                    Slider(value = iOff, onValueChange = { iOff = it; cb.onIconOffset(it.toInt()) },
                        valueRange = 0f..80f)
                }
            }
            Spacer(Modifier.height(14.dp))
            SwitchCard("液态玻璃白色岛", "上半浅黑、下半微透；关闭为纯黑", glass0,
                card, ink, sub, blue) { cb.onToggle("glass", it) }
            Spacer(Modifier.height(10.dp))
            SwitchCard("Apple智能效果", "彩光围绕屏幕边框", siri0,
                card, ink, sub, blue) { cb.onToggle("siri", it) }
            Spacer(Modifier.height(10.dp))
            SwitchCard("音量岛", "按音量键时显示音量条", vol, card, ink, sub, blue) {
                vol = it; cb.onToggle("volume", it)
            }
            Spacer(Modifier.height(10.dp))
            SwitchCard("省电模式岛", "开启省电模式时提示 2 秒", pow, card, ink, sub, blue) {
                pow = it; cb.onToggle("power", it)
            }
            Spacer(Modifier.height(10.dp))
            SwitchCard("音乐岛", "自动识别所有音乐应用", mus, card, ink, sub, blue) {
                mus = it; cb.onToggle("music", it)
            }
        }
        Row(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(62.dp)
                .background(if (dark) Color(0xFF1C1C1E) else Color(0xFFF7F7F7)),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.clickable { tab = 0 }.padding(horizontal = 18.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                BasicText("⌂", style = TextStyle(fontSize = 18.sp,
                    color = if (tab == 0) blue else Color(0xFF8E8E93)))
                BasicText("主页", style = TextStyle(fontSize = 11.sp,
                    color = if (tab == 0) blue else Color(0xFF8E8E93)))
            }
            Column(Modifier.clickable { tab = 1 }.padding(horizontal = 18.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally) {
                BasicText("⚙", style = TextStyle(fontSize = 18.sp,
                    color = if (tab == 1) blue else Color(0xFF8E8E93)))
                BasicText("设置", style = TextStyle(fontSize = 11.sp,
                    color = if (tab == 1) blue else Color(0xFF8E8E93)))
            }
        }
        }
    }

    @Composable
    private fun SettingsPage(dark: Boolean, ink: Color, sub: Color, blue: Color, ver: String, cb: Cb) {
        var follow by remember { mutableStateOf(true) }
        var darkMode by remember { mutableStateOf(dark) }
        BasicText("设置", style = TextStyle(fontSize = 30.sp, fontWeight = FontWeight.Bold, color = ink))
        Spacer(Modifier.height(16.dp))
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp)) {
                BasicText("界面风格", style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = ink))
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip("原生界面", false, ink, sub) { cb.onUiStyle(false) }
                    Chip("miuix", true, ink, sub) { cb.onUiStyle(true) }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp)) {
                BasicText("主题色", style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = ink))
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip("绿色", false, ink, sub) { cb.onAction("accent_green") }
                    Chip("蓝色", false, ink, sub) { cb.onAction("accent_blue") }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp)) {
                MiniSwitchRow("跟随系统深色", follow, ink, sub, blue) {
                    follow = it; cb.onFollowSystem(it)
                }
                Spacer(Modifier.height(10.dp))
                MiniSwitchRow("深色模式", darkMode, ink, sub, blue) {
                    darkMode = it; cb.onDark(it)
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(18.dp)) {
                BasicText("关于", style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = ink))
                Spacer(Modifier.height(8.dp))
                BasicText("版本：$ver", style = TextStyle(fontSize = 12.sp, color = sub))
                Spacer(Modifier.height(4.dp))
                BasicText("检查更新", modifier = Modifier.clickable { cb.onAction("checkUpdate") }
                    .padding(vertical = 5.dp),
                    style = TextStyle(fontSize = 13.sp, color = blue))
                Spacer(Modifier.height(4.dp))
                BasicText("导出运行日志", modifier = Modifier.clickable { cb.onAction("exportLog") }
                    .padding(vertical = 5.dp),
                    style = TextStyle(fontSize = 13.sp, color = blue))
                Spacer(Modifier.height(4.dp))
                BasicText("自由玲耶制作 · QQ 群 1132600154",
                    style = TextStyle(fontSize = 12.sp, color = sub))
            }
        }
    }

    @Composable
    private fun MiniSwitchRow(label: String, on0: Boolean, ink: Color, sub: Color, accent: Color, cb: (Boolean) -> Unit) {
        var on by remember { mutableStateOf(on0) }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            BasicText(label, modifier = Modifier.weight(1f),
                style = TextStyle(fontSize = 13.sp, color = ink))
            Box(
                Modifier.width(46.dp).height(28.dp)
                    .background(if (on) accent else Color(0xFFD1D1D6), RoundedCornerShape(14.dp))
                    .clickable { on = !on; cb(on) },
                contentAlignment = if (on) Alignment.CenterEnd else Alignment.CenterStart
            ) {
                Box(Modifier.padding(horizontal = 3.dp).size(22.dp)
                    .background(Color.White, RoundedCornerShape(11.dp)))
            }
        }
    }

    @Composable
    private fun Chip(label: String, on: Boolean, ink: Color, sub: Color, click: () -> Unit) {
        Box(
            Modifier
                .background(if (on) Color(0xFF3E8BFF) else Color(0xFFE5E5EA), RoundedCornerShape(16.dp))
                .clickable { click() }
                .padding(horizontal = 14.dp, vertical = 8.dp)
        ) {
            BasicText(label, style = TextStyle(fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = if (on) Color.White else Color(0xFF3C3C43)))
        }
    }

    @Composable
    private fun SwitchCard(
        title: String, desc: String, on0: Boolean,
        card: Color, ink: Color, sub: Color, accent: Color,
        onChange: (Boolean) -> Unit
    ) {
        var on by remember { mutableStateOf(on0) }
        Card(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                BasicText(title, style = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Medium, color = ink))
                Spacer(Modifier.height(3.dp))
                BasicText(desc, style = TextStyle(fontSize = 11.sp, color = sub))
            }
            // HyperOS 风格开关：实底、无玻璃
            Box(
                Modifier.width(50.dp).height(30.dp)
                    .background(
                        if (on) accent else Color(0xFFD1D1D6),
                        RoundedCornerShape(15.dp)
                    )
                    .clickable { on = !on; onChange(on) },
                contentAlignment = if (on) Alignment.CenterEnd else Alignment.CenterStart
            ) {
                Box(
                    Modifier.padding(horizontal = 3.dp).size(24.dp)
                        .background(Color.White, RoundedCornerShape(12.dp))
                )
            }
        }
        }
    }
}
