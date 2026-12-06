package com.afige.island

/** 全局强调色：由 MainActivity 按「主题色」设置写入，供 Compose 组件读取 */
object UiTheme {
    @Volatile
    var accent: Int = 0xFF2F6B4F.toInt()
}
