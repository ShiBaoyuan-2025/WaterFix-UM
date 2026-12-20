package com.um.waterfix.m4_map

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView

class MapActivity : AppCompatActivity() {
    private lateinit var map: MapView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 地图"身份证"：不写这行地图会白屏
        Configuration.getInstance().userAgentValue = packageName
        map = MapView(this).apply {
            setTileSource(TileSourceFactory.MAPNIK)          // 标准街道图
            setMultiTouchControls(true)                      // 开启双指缩放
            controller.setZoom(16.5)                         // 缩放大小（数字越大越近）
            controller.setCenter(GeoPoint(3.1209, 101.6538)) // 锁定马大坐标
        }
        setContentView(map)
    }

    // 切出/切回 App 时暂停或恢复地图，省电防卡顿
    override fun onResume() {
        super.onResume()
        map.onResume()
    }

    override fun onPause() {
        super.onPause()
        map.onPause()
    }
}
