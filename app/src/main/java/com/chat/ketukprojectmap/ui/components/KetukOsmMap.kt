package com.chat.ketukprojectmap.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.chat.ketukprojectmap.ui.theme.KetukTheme
import com.chat.ketukprojectmap.ui.theme.Terakota
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.CustomZoomButtonsController
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Marker
import java.io.File

/**
 * Pengendali eksternal untuk [KetukOsmMap] agar tombol Zoom In, Zoom Out, dan Recenter
 * di Compose dapat mengontrol instance [MapView] secara aman.
 */
class KetukOsmMapController {
    internal var mapView: MapView? = null

    fun zoomIn() {
        mapView?.controller?.zoomIn()
    }

    fun zoomOut() {
        mapView?.controller?.zoomOut()
    }

    fun recenter(latitude: Double, longitude: Double, zoomLevel: Double = 16.5) {
        val mv = mapView ?: return
        val target = GeoPoint(latitude, longitude)
        mv.controller.setZoom(zoomLevel)
        mv.controller.animateTo(target)
        mv.invalidate()
    }
}

@Composable
fun rememberKetukOsmMapController(): KetukOsmMapController = remember { KetukOsmMapController() }

/**
 * Komponen peta interaktif berbasis OpenStreetMap (OSMDroid) tanpa API key dan mendukung
 * caching tile otomatis di cache internal aplikasi untuk akses offline.
 */
@Composable
fun KetukOsmMap(
    latitude: Double,
    longitude: Double,
    markerTitle: String,
    markerSnippet: String = "",
    modifier: Modifier = Modifier,
    initialZoom: Double = 16.0,
    controller: KetukOsmMapController = rememberKetukOsmMapController()
) {
    val isPreview = LocalInspectionMode.current
    val colors = KetukTheme.colors

    if (isPreview) {
        Box(
            modifier = modifier.background(colors.cardNeutral),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(16.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Map,
                    contentDescription = null,
                    tint = Terakota,
                    modifier = Modifier.size(40.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Peta OSMDroid ($markerTitle)",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary,
                    textAlign = TextAlign.Center
                )
            }
        }
        return
    }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // Inisialisasi konfigurasi OSMDroid ke cacheDir agar aman tanpa izin storage eksternal
    val mapView = remember(context) {
        val osmdroidConfig = Configuration.getInstance()
        osmdroidConfig.userAgentValue = context.packageName
        val basePath = File(context.cacheDir, "osmdroid").apply { mkdirs() }
        val tileCache = File(basePath, "tiles").apply { mkdirs() }
        osmdroidConfig.osmdroidBasePath = basePath
        osmdroidConfig.osmdroidTileCache = tileCache

        MapView(context).apply {
            setTileSource(TileSourceFactory.MAPNIK)
            setMultiTouchControls(true)
            zoomController.setVisibility(CustomZoomButtonsController.Visibility.NEVER)
            isTilesScaledToDpi = true
            minZoomLevel = 4.0
            maxZoomLevel = 20.0
            this.controller.setZoom(initialZoom)
            this.controller.setCenter(GeoPoint(latitude, longitude))
        }
    }

    val marker = remember(mapView) {
        Marker(mapView).apply {
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
        }.also { m ->
            mapView.overlays.add(m)
        }
    }

    LaunchedEffect(latitude, longitude, markerTitle, markerSnippet) {
        val point = GeoPoint(latitude, longitude)
        marker.position = point
        marker.title = markerTitle
        marker.snippet = markerSnippet
        mapView.controller.animateTo(point)
        mapView.invalidate()
    }

    DisposableEffect(lifecycleOwner, mapView, controller) {
        controller.mapView = mapView
        mapView.onResume()

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> mapView.onResume()
                Lifecycle.Event.ON_PAUSE -> mapView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            if (controller.mapView === mapView) {
                controller.mapView = null
            }
            mapView.onPause()
            mapView.onDetach()
        }
    }

    AndroidView(
        factory = { mapView },
        modifier = modifier.fillMaxSize()
    )
}
