package com.tracktrails.ui.components

import android.content.Context
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.compass.CompassOverlay
import org.osmdroid.views.overlay.mylocation.GpsMyLocationProvider
import org.osmdroid.views.overlay.mylocation.MyLocationNewOverlay

@Composable
fun OSMMapView(
    initialLocation: GeoPoint? = null, // ✅ Nueva propiedad para ubicación inicial
    onMapTap: (Double, Double) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    var mapView by remember { mutableStateOf<MapView?>(null) }

    LaunchedEffect(Unit) {
        Configuration.getInstance().load(
            context,
            context.getSharedPreferences("osmdroid", Context.MODE_PRIVATE)
        )
        Configuration.getInstance().userAgentValue = "TrackTrails-App/1.0"
    }

    // ✅ Efecto para actualizar la ubicación cuando cambia
    LaunchedEffect(initialLocation) {
        if (initialLocation != null && mapView != null) {
            mapView?.controller?.animateTo(initialLocation)
            // Agregar marcador en la ubicación actual
            val marker = Marker(mapView).apply {
                position = initialLocation
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                title = "Mi ubicación"
            }
            mapView?.overlays?.add(marker)
            mapView?.invalidate()
        }
    }

    AndroidView(
        factory = { context ->
            MapView(context).apply {
                setTileSource(TileSourceFactory.MAPNIK)
                setMultiTouchControls(true)

                // ✅ Configurar ubicación inicial
                if (initialLocation != null) {
                    controller.setZoom(15.0)
                    controller.setCenter(initialLocation)

                    // Agregar marcador en la ubicación inicial
                    val marker = Marker(this).apply {
                        position = initialLocation
                        setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                        title = "Mi ubicación"
                    }
                    overlays.add(marker)
                } else {
                    // Ubicación por defecto (Nueva York) si no hay ubicación inicial
                    controller.setZoom(15.0)
                    controller.setCenter(GeoPoint(40.7128, -74.0060))
                }

                // ✅ AGREGAR CAPA DE MI UBICACIÓN EN TIEMPO REAL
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