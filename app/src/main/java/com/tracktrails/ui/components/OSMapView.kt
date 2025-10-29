package com.tracktrails.ui.components

import android.content.Context
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.compass.CompassOverlay

@Composable
fun OSMMapView(
    onMapTap: (Double, Double) -> Unit = { _, _ -> } // lat, lon
) {
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        Configuration.getInstance().load(
            context,
            context.getSharedPreferences("osmdroid", Context.MODE_PRIVATE)
        )
        Configuration.getInstance().userAgentValue = "TrackTrails-App/1.0"
    }

    AndroidView(
        factory = { context ->
            MapView(context).apply {
                setTileSource(TileSourceFactory.MAPNIK)
                setMultiTouchControls(true)

                controller.setZoom(15.0)
                controller.setCenter(GeoPoint(40.7128, -74.0060))

                val tapOverlay = object : CompassOverlay(context, this) {
                    override fun onSingleTapConfirmed(
                        e: android.view.MotionEvent?,
                        mapView: MapView?
                    ): Boolean {
                        if (e != null && mapView != null) {
                            val geoPoint = mapView.projection.fromPixels(e.x.toInt(), e.y.toInt())
                            onMapTap(geoPoint.latitude, geoPoint.longitude)
                            return true
                        }
                        return false
                    }
                }
                overlays.add(tapOverlay)
            }
        },
        modifier = Modifier.fillMaxSize()
    )
}