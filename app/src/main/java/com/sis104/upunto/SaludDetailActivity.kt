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
import com.google.firebase.firestore.FirebaseFirestore
import com.sis104.upunto.databinding.ActivitySaludDetailBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URL

class SaludDetailActivity : AppCompatActivity(), OnMapReadyCallback {

    private lateinit var binding: ActivitySaludDetailBinding
    private val db = FirebaseFirestore.getInstance()
    private var centroId: String? = null
    private var centroLat: Double? = null
    private var centroLng: Double? = null
    private var centroNombre: String = ""
    private var mMap: GoogleMap? = null
    private var isMapExpanded = false

    companion object {
        private const val LOCATION_PERMISSION_REQUEST_CODE = 1001
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySaludDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)

        centroId = intent.getStringExtra("CENTRO_ID")
        if (centroId == null) {
            Toast.makeText(this, "Error: Centro de salud no identificado", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        val mapFragment = supportFragmentManager.findFragmentById(R.id.map_fragment) as SupportMapFragment
        mapFragment.getMapAsync(this)

        binding.btnBack.setOnClickListener { finish() }

        binding.btnComoLlegar.setOnClickListener {
            handleDirections()
        }

        binding.btnExpandMap.setOnClickListener {
            toggleMapExpansion()
        }

        setupCentroDetailsListener()
    }

    private fun toggleMapExpansion() {
        isMapExpanded = !isMapExpanded
        val params = binding.mapFragment.layoutParams
        
        params.height = if (isMapExpanded) {
            (500 * resources.displayMetrics.density).toInt()
        } else {
            (200 * resources.displayMetrics.density).toInt()
        }
        
        binding.mapFragment.layoutParams = params
        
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
        val latDest = centroLat ?: 0.0
        val lngDest = centroLng ?: 0.0

        if (isValidLocation(latDest, lngDest)) {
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
            Toast.makeText(this, "Ubicación no disponible para este centro", Toast.LENGTH_SHORT).show()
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
                        mMap?.addMarker(MarkerOptions().position(dest).title(centroNombre))
                        mMap?.addPolyline(PolylineOptions().addAll(path).color(Color.BLUE).width(12f))
                        
                        val bounds = LatLngBounds.Builder().include(origin).include(dest).build()
                        mMap?.animateCamera(CameraUpdateFactory.newLatLngBounds(bounds, 150))
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@SaludDetailActivity, "Error al trazar ruta", Toast.LENGTH_SHORT).show()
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

    override fun onMapReady(googleMap: GoogleMap) {
        mMap = googleMap
        mMap?.uiSettings?.apply {
            isZoomControlsEnabled = true
            isCompassEnabled = true
            isMapToolbarEnabled = true
            isScrollGesturesEnabled = true
            isZoomGesturesEnabled = true
        }
        updateMapWithCentroLocation()
        if (hasLocationPermission()) {
            try {
                mMap?.isMyLocationEnabled = true
            } catch (e: SecurityException) { }
        }
    }

    private fun setupCentroDetailsListener() {
        centroId?.let { id ->
            db.collection("centros_salud").document(id)
                .addSnapshotListener { snapshot, _ ->
                    if (snapshot != null && snapshot.exists()) {
                        centroNombre = snapshot.getString("nombre") ?: "Centro de Salud"
                        val especialidad = snapshot.getString("especialidad") ?: ""
                        val descripcion = snapshot.getString("descripcion") ?: ""
                        val ubicacionDetalle = snapshot.getString("ubicacion_detalle") ?: ""
                        val horarioSemana = snapshot.getString("horario_semana") ?: "Horario no disponible"
                        val imageUrl = snapshot.getString("imagen_url") ?: ""
                        
                        centroLat = snapshot.getDouble("latitud") ?: 0.0
                        centroLng = snapshot.getDouble("longitud") ?: 0.0

                        binding.tvDetailTitle.text = if (especialidad.isNotEmpty()) "$centroNombre - $especialidad" else centroNombre
                        binding.tvDetailDesc.text = if (ubicacionDetalle.isNotEmpty()) "$descripcion\n\nDirección: $ubicacionDetalle" else descripcion
                        binding.tvHoursWeek.text = horarioSemana

                        Glide.with(this).load(imageUrl)
                            .placeholder(android.R.drawable.ic_menu_gallery)
                            .error(android.R.drawable.ic_menu_report_image)
                            .into(binding.ivCentroFoto)

                        updateMapWithCentroLocation()
                    }
                }
        }
    }

    private fun updateMapWithCentroLocation() {
        val map = mMap ?: return
        val lat = centroLat ?: return
        val lng = centroLng ?: return
        
        if (!isValidLocation(lat, lng)) return
        
        val location = LatLng(lat, lng)
        map.clear()
        map.addMarker(MarkerOptions().position(location).title(centroNombre))
        map.moveCamera(CameraUpdateFactory.newLatLngZoom(location, 16f))
    }

    private fun isValidLocation(lat: Double, lng: Double): Boolean {
        return lat != 0.0 && lng != 0.0 && lat > -80 && lat < 80
    }
}
