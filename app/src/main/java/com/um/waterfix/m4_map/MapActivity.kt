package com.um.waterfix.m4_map

import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker

class MapActivity : AppCompatActivity() {

    private lateinit var map: MapView
    private val db = FirebaseFirestore.getInstance()
    private var reportsListener: ListenerRegistration? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Configuration.getInstance().userAgentValue = packageName

        map = MapView(this).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            controller.setZoom(16.5)
            controller.setCenter(GeoPoint(3.1209, 101.6538))
        }
        setContentView(map)
        loadReportMarkers()
    }

    private fun loadReportMarkers() {
        reportsListener = db.collection("reports").addSnapshotListener { snapshots, _ ->
            map.overlays.clear()
            snapshots?.forEach { doc ->
                val lat = doc.getDouble("latitude") ?: return@forEach
                val lng = doc.getDouble("longitude") ?: return@forEach
                val category = doc.getString("category") ?: "Water Issue"
                val status = doc.getString("status") ?: "Pending"

                val marker = Marker(map).apply {
                    position = GeoPoint(lat, lng)
                    title = "$category ($status)"
                    icon = createStatusPin(status)
                    setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_CENTER)
                    setOnMarkerClickListener { _, _ ->
                        startActivity(
                            Intent(this@MapActivity, TrackingActivity::class.java)
                                .putExtra("REPORT_ID", doc.id)
                        )
                        true
                    }
                }
                map.overlays.add(marker)
            }
            map.invalidate()
        }
    }

    private fun createStatusPin(status: String): GradientDrawable {
        val color = when (status) {
            "Resolved" -> Color.parseColor("#2E7D32")    // 绿
            "In Progress" -> Color.parseColor("#F57C00") // 橙
            else -> Color.parseColor("#C62828")          // 红
        }
        return GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(color)
            setStroke(6, Color.WHITE)
            setSize(48, 48)
        }
    }

    override fun onResume() { super.onResume(); map.onResume() }
    override fun onPause() { super.onPause(); map.onPause() }

    override fun onDestroy() {
        reportsListener?.remove()
        reportsListener = null
        map.onDetach()
        super.onDestroy()
    }
}
