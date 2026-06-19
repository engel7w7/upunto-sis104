package com.sis104.upunto

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import com.google.android.gms.location.LocationServices
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.OnMapReadyCallback
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.android.gms.maps.model.MarkerOptions
import com.google.android.gms.maps.model.PolylineOptions
import com.sis104.upunto.databinding.ActivityPensionDetailBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URL

class PensionDetailActivity : AppCompatActivity(), OnMapReadyCallback {

    private lateinit var binding: ActivityPensionDetailBinding
    private var mMap: GoogleMap? = null
    private var latDest: Double = 0.0
    private var lngDest: Double = 0.0
    private var nombre: String = ""
    private var isMapExpanded = false

    companion object {
        private const val LOCATION_PERMISSION_REQUEST_CODE = 1002
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityPensionDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)

        nombre = intent.getStringExtra("NOMBRE") ?: "Pensión"
        latDest = intent.getDoubleExtra("LATITUD", 0.0)
        lngDest = intent.getDoubleExtra("LONGITUD", 0.0)

        binding.tvDetailName.text = nombre
        binding.tvDetailPrice.text = "Bs. ${intent.getStringExtra("PRECIO")}"
        binding.tvDetailDesc.text = intent.getStringExtra("DETALLES")

        Glide.with(this)
            .load(intent.getStringExtra("IMAGEN_URL"))
            .placeholder(android.R.drawable.ic_menu_gallery)
            .into(binding.ivDetailImg)

        val mapFragment = supportFragmentManager.findFragmentById(R.id.map_pension) as SupportMapFragment
        mapFragment.getMapAsync(this)

        binding.fabBack.setOnClickListener { finish() }

        binding.btnComoLlegar.setOnClickListener {
            handleDirections()
        }

        binding.btnExpandMap.setOnClickListener {
            toggleMapExpansion()
        }
    }

    private fun toggleMapExpansion() {
        isMapExpanded = !isMapExpanded
        val params = binding.mapPension.layoutParams
        
        params.height = if (isMapExpanded) {
            (500 * resources.displayMetrics.density).toInt()
        } else {
            (200 * resources.displayMetrics.density).toInt()
        }
        
        binding.mapPension.layoutParams = params
        
        binding.ivExpandIcon.setImageResource(
            if (isMapExpanded) android.R.drawable.ic_menu_close_clear_cancel 
            else android.R.drawable.ic_menu_zoom
        )

        if (isMapExpanded) {
            binding.nestedScrollView.post {
                binding.nestedScrollView.smoothScrollTo(0, binding.mapContainer.top)
            }
        }
    }

    private fun handleDirections() {
        if (!hasLocationPermission()) {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
                LOCATION_PERMISSION_REQUEST_CODE
            )
            return
        }

        val fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        if (latDest != 0.0 && lngDest != 0.0) {
            try {
                mMap?.isMyLocationEnabled = true
                fusedLocationClient.lastLocation.addOnSuccessListener { location ->
                    if (location != null) {
                        val origin = LatLng(location.latitude, location.longitude)
                        val destination = LatLng(latDest, lngDest)
                        drawRoute(origin, destination)
                    } else {
                        Toast.makeText(this, "No se pudo obtener tu ubicación actual", Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (e: SecurityException) {
                Toast.makeText(this, "Error de permisos", Toast.LENGTH_SHORT).show()
            }
        } else {
            Toast.makeText(this, "Ubicación de la pensión no disponible", Toast.LENGTH_SHORT).show()
        }
    }

    private fun drawRoute(origin: LatLng, dest: LatLng) {
        val apiKey = "AIzaSyDzCf2dL00U8N3ImPAHbpz0PBgqPHahRX0"
        val url = "https://maps.googleapis.com/maps/api/directions/json?origin=${origin.latitude},${origin.longitude}&destination=${dest.latitude},${dest.longitude}&key=$apiKey"

        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val response = URL(url).readText()
                val jsonResponse = JSONObject(response)
                val routes = jsonResponse.getJSONArray("routes")
                
                if (routes.length() > 0) {
                    val points = routes.getJSONObject(0).getJSONObject("overview_polyline").getString("points")
                    val path = decodePolyline(points)

                    withContext(Dispatchers.Main) {
                        mMap?.clear()
                        mMap?.addMarker(MarkerOptions().position(dest).title(nombre))
                        mMap?.addPolyline(PolylineOptions().addAll(path).color(Color.BLUE).width(12f))
                        
                        val bounds = LatLngBounds.Builder().include(origin).include(dest).build()
                        mMap?.animateCamera(CameraUpdateFactory.newLatLngBounds(bounds, 150))
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@PensionDetailActivity, "Error al trazar ruta", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun decodePolyline(encoded: String): List<LatLng> {
        val poly = ArrayList<LatLng>()
        var index = 0
        val len = encoded.length
        var lat = 0
        var lng = 0
        while (index < len) {
            var b: Int
            var shift = 0
            var result = 0
            do {
                b = encoded[index++].code - 63
                result = result or (b and 0x1f shl shift)
                shift += 5
            } while (b >= 0x20)
            val dlat = if (result and 1 != 0) (result shr 1).inv() else result shr 1
            lat += dlat
            shift = 0
            result = 0
            do {
                b = encoded[index++].code - 63
                result = result or (b and 0x1f shl shift)
                shift += 5
            } while (b >= 0x20)
            val dlng = if (result and 1 != 0) (result shr 1).inv() else result shr 1
            lng += dlng
            poly.add(LatLng(lat.toDouble() / 1E5, lng.toDouble() / 1E5))
        }
        return poly
    }

    private fun hasLocationPermission(): Boolean {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
               ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == LOCATION_PERMISSION_REQUEST_CODE) {
            val granted = grantResults.isNotEmpty() && grantResults.any { it == PackageManager.PERMISSION_GRANTED }
            if (granted) {
                handleDirections()
            } else {
                Toast.makeText(this, "Permiso de ubicación denegado", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onMapReady(map: GoogleMap) {
        mMap = map
        mMap?.uiSettings?.apply {
            isZoomControlsEnabled = true
            isCompassEnabled = true
            isMapToolbarEnabled = true
            isScrollGesturesEnabled = true
            isZoomGesturesEnabled = true
        }
        val pos = LatLng(latDest, lngDest)
        mMap?.addMarker(MarkerOptions().position(pos).title(nombre))
        mMap?.moveCamera(CameraUpdateFactory.newLatLngZoom(pos, 15f))
        
        if (hasLocationPermission()) {
            try {
                mMap?.isMyLocationEnabled = true
            } catch (e: SecurityException) { }
        }
    }
}
