package com.sis104.upunto

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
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
import com.sis104.upunto.databinding.ActivityFotocopiasDetailBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URL

class FotocopiasDetailActivity : AppCompatActivity(), OnMapReadyCallback {

    private lateinit var binding: ActivityFotocopiasDetailBinding
    private val db = FirebaseFirestore.getInstance()
    private var mMap: GoogleMap? = null
    private var shopId: String? = null
    private var shopName: String = ""
    private var shopLat: Double? = null
    private var shopLng: Double? = null
    private var isMapExpanded = false

    companion object {
        private const val LOCATION_PERMISSION_REQUEST_CODE = 1001
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityFotocopiasDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)

        shopId = intent.getStringExtra("SHOP_ID")
        if (shopId == null) {
            Toast.makeText(this, "Error: Local no identificado", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        val mapFragment = supportFragmentManager.findFragmentById(R.id.map_shop) as SupportMapFragment
        mapFragment.getMapAsync(this)

        binding.btnBack.setOnClickListener { finish() }

        binding.btnComoLlegar.setOnClickListener {
            handleDirections()
        }

        binding.btnExpandMap.setOnClickListener {
            toggleMapExpansion()
        }

        setupShopDetailsListener()
        setupLibrosListener()
    }

    private fun toggleMapExpansion() {
        isMapExpanded = !isMapExpanded
        val params = binding.mapShop.layoutParams
        params.height = if (isMapExpanded) (500 * resources.displayMetrics.density).toInt()
        else (200 * resources.displayMetrics.density).toInt()
        binding.mapShop.layoutParams = params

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
        val lat = shopLat ?: 0.0
        val lng = shopLng ?: 0.0

        if (lat != 0.0 && lng != 0.0) {
            try {
                mMap?.isMyLocationEnabled = true
                fusedLocationClient.lastLocation.addOnSuccessListener { location ->
                    if (location != null) {
                        val origin = LatLng(location.latitude, location.longitude)
                        val destination = LatLng(lat, lng)
                        drawRoute(origin, destination)
                    } else {
                        Toast.makeText(this, "No se pudo obtener tu ubicación actual", Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (e: SecurityException) {
                Toast.makeText(this, "Error de permisos", Toast.LENGTH_SHORT).show()
            }
        } else {
            Toast.makeText(this, "Ubicación de la fotocopiadora no disponible", Toast.LENGTH_SHORT).show()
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
                        mMap?.addMarker(MarkerOptions().position(dest).title(shopName))
                        mMap?.addPolyline(PolylineOptions().addAll(path).color(Color.BLUE).width(12f))
                        
                        val bounds = LatLngBounds.Builder().include(origin).include(dest).build()
                        mMap?.animateCamera(CameraUpdateFactory.newLatLngBounds(bounds, 150))
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@FotocopiasDetailActivity, "Error al trazar ruta", Toast.LENGTH_SHORT).show()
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
        updateMap()
        if (hasLocationPermission()) {
            try {
                mMap?.isMyLocationEnabled = true
            } catch (e: SecurityException) { }
        }
    }

    private fun setupShopDetailsListener() {
        shopId?.let { id ->
            db.collection("fotocopiadoras").document(id)
                .addSnapshotListener { snapshot, _ ->
                    if (snapshot != null && snapshot.exists()) {
                        shopName = snapshot.getString("nombre") ?: "Fotocopiadora"
                        val ubicacion = snapshot.getString("ubicacion_detalle")
                        val imageUrl = snapshot.getString("imagen_url")
                        
                        val geoPoint = snapshot.getGeoPoint("ubicacion") ?: snapshot.getGeoPoint("posicion")
                        shopLat = geoPoint?.latitude ?: snapshot.getDouble("latitud") ?: snapshot.getDouble("lat")
                        shopLng = geoPoint?.longitude ?: snapshot.getDouble("longitud") ?: snapshot.getDouble("lng")

                        binding.tvShopName.text = shopName
                        binding.tvShopLocation.text = ubicacion ?: "Sin dirección"

                        Glide.with(this).load(imageUrl)
                            .placeholder(android.R.drawable.ic_menu_gallery)
                            .error(android.R.drawable.ic_menu_report_image)
                            .into(binding.ivShopImg)

                        updateMap()
                    }
                }
        }
    }

    private fun setupLibrosListener() {
        shopId?.let { id ->
            db.collection("fotocopiadoras").document(id).collection("libros")
                .addSnapshotListener { snapshot, _ ->
                    binding.librosContainer.removeAllViews()
                    snapshot?.documents?.forEach { doc ->
                        val titulo = doc.getString("titulo") ?: "Sin título"
                        val disponible = doc.getBoolean("disponible") ?: false
                        binding.librosContainer.addView(createBookRow(titulo, disponible))
                    }
                }
        }
    }

    private fun updateMap() {
        val map = mMap ?: return
        val lat = shopLat ?: return
        val lng = shopLng ?: return
        val location = LatLng(lat, lng)
        map.clear()
        map.addMarker(MarkerOptions().position(location).title(shopName))
        map.moveCamera(CameraUpdateFactory.newLatLngZoom(location, 16f))
    }

    private fun createBookRow(titulo: String, disponible: Boolean): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { setMargins(0, 0, 0, 12.toPx()) }
            gravity = android.view.Gravity.CENTER_VERTICAL
        }
        val tvTitulo = TextView(this).apply {
            text = titulo
            textSize = 15f
            setTextColor(Color.parseColor("#334155"))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val tvStatus = TextView(this).apply {
            textSize = 11f
            typeface = Typeface.DEFAULT_BOLD
            setPadding(10.toPx(), 4.toPx(), 10.toPx(), 4.toPx())
            text = if (disponible) "Disponible" else "Agotado"
            setTextColor(Color.parseColor(if (disponible) "#10B981" else "#EF4444"))
            background = GradientDrawable().apply {
                cornerRadius = 16.toPx().toFloat()
                setColor(Color.parseColor(if (disponible) "#E2FBF0" else "#FEE2E2"))
            }
        }
        row.addView(tvTitulo)
        row.addView(tvStatus)
        return row
    }

    private fun Int.toPx(): Int = (this * resources.displayMetrics.density).toInt()
}
