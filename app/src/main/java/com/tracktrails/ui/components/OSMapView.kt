package com.tracktrails.ui.components

import android.content.Context
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.compass.CompassOverlay
import org.osmdroid.views.overlay.mylocation.GpsMyLocationProvider
import org.osmdroid.views.overlay.mylocation.MyLocationNewOverlay

@Composable
fun OSMMapView(
    initialLocation: GeoPoint? = null,
    onMapTap: (Double, Double) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    var mapView by remember { mutableStateOf<MapView?>(null) }

    val defaultZoom = remember { 20.0 }

    LaunchedEffect(Unit) {
        Configuration.getInstance().load(
            context,
            context.getSharedPreferences("osmdroid", Context.MODE_PRIVATE)
        )
        Configuration.getInstance().userAgentValue = "TrackTrails-App/1.0"
    }

    LaunchedEffect(initialLocation) {
        if (initialLocation != null && mapView != null) {
            mapView?.controller?.animateTo(initialLocation)
            mapView?.controller?.setZoom(defaultZoom)
            mapView?.invalidate()
        }
    }

    AndroidView(
        factory = { context ->
            MapView(context).apply {
                setTileSource(TileSourceFactory.MAPNIK)
                setMultiTouchControls(true)

                if (initialLocation != null) {
                    controller.setZoom(defaultZoom)
                    controller.setCenter(initialLocation)
                } else {
                    controller.setZoom(defaultZoom)
                    controller.setCenter(GeoPoint(40.1747281, -0.0415713))
                }

                val locationOverlay = MyLocationNewOverlay(GpsMyLocationProvider(context), this)
                locationOverlay.enableMyLocation()
                locationOverlay.enableFollowLocation()
                overlays.add(locationOverlay)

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

                mapView = this
            }
        },
        modifier = Modifier.fillMaxSize()
    )
}