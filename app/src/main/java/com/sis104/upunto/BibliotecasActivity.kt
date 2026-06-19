package com.sis104.upunto

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationServices
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.OnMapReadyCallback
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.MarkerOptions
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.sis104.upunto.databinding.ActivityBibliotecasBinding
import com.sis104.upunto.databinding.ItemBibliotecaListBinding

class BibliotecasActivity : AppCompatActivity(), OnMapReadyCallback {

    private lateinit var binding: ActivityBibliotecasBinding
    private val db = FirebaseFirestore.getInstance()
    private var mMap: GoogleMap? = null
    private lateinit var fusedLocationClient: FusedLocationProviderClient
    private var libraryListener: ListenerRegistration? = null
    
    private val SUCRE = LatLng(-19.0435, -65.2595)

    companion object {
        private const val LOCATION_PERMISSION_REQUEST_CODE = 1
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityBibliotecasBinding.inflate(layoutInflater)
        setContentView(binding.root)

        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)

        val mapFragment = supportFragmentManager.findFragmentById(R.id.map_bibliotecas) as SupportMapFragment
        mapFragment.getMapAsync(this)

        binding.btnBack.setOnClickListener { finish() }

        checkLocationPermissionsAndFetchLibraries()
    }

    private fun checkLocationPermissionsAndFetchLibraries() {
        if (hasLocationPermission()) {
            fetchLibraries()
        } else {
            ActivityCompat.requestPermissions(
                this,
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
                LOCATION_PERMISSION_REQUEST_CODE
            )
        }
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
                fetchLibraries()
                updateLocationUI()
            } else {
                Toast.makeText(this, "Permiso denegado", Toast.LENGTH_SHORT).show()
                fetchLibraries(false)
            }
        }
    }

    override fun onMapReady(googleMap: GoogleMap) {
        mMap = googleMap
        mMap?.moveCamera(CameraUpdateFactory.newLatLngZoom(SUCRE, 14f))
        setupMapListeners()
        updateLocationUI()
    }

    private fun setupMapListeners() {
        mMap?.setOnMarkerClickListener { marker ->
            val library = marker.tag as? BibliotecaData
            if (library != null) {
                openLibraryDetail(library)
            }
            true
        }
    }

    private fun updateLocationUI() {
        if (mMap == null) return
        try {
            if (hasLocationPermission()) {
                mMap?.isMyLocationEnabled = true
                mMap?.uiSettings?.isMyLocationButtonEnabled = true
            }
        } catch (e: SecurityException) {}
    }

    private fun fetchLibraries(withLocation: Boolean = true) {
        libraryListener?.remove()
        libraryListener = db.collection("bibliotecas")
            .addSnapshotListener { snapshot, e ->
                if (e != null) return@addSnapshotListener

                val libraries = mutableListOf<BibliotecaData>()
                mMap?.clear()
                for (doc in snapshot!!) {
                    val geoPoint = doc.getGeoPoint("ubicacion") ?: doc.getGeoPoint("posicion")
                    val lat = geoPoint?.latitude ?: doc.getDouble("latitud") ?: doc.getDouble("lat") ?: 0.0
                    val lng = geoPoint?.longitude ?: doc.getDouble("longitud") ?: doc.getDouble("lng") ?: 0.0
                    
                    val library = BibliotecaData(
                        doc.id,
                        doc.getString("nombre") ?: "Sin nombre",
                        doc.getString("detalles") ?: "Sin detalles",
                        doc.getString("salas") ?: "N/A",
                        doc.getString("imagen_url") ?: doc.getString("imagenUrl") ?: "",
                        lat,
                        lng
                    )
                    libraries.add(library)
                    addMarkerToMap(library)
                }
                setupRecyclerView(libraries)
            }
    }

    private fun addMarkerToMap(library: BibliotecaData) {
        if (mMap != null && library.lat != 0.0) {
            val location = LatLng(library.lat, library.lng)
            mMap?.addMarker(MarkerOptions().position(location).title(library.nombre))?.tag = library
        }
    }

    private fun setupRecyclerView(libraries: List<BibliotecaData>) {
        binding.recyclerViewBibliotecas.layoutManager = LinearLayoutManager(this)
        binding.recyclerViewBibliotecas.adapter = BibliotecasAdapter(libraries) { library ->
            openLibraryDetail(library)
        }
    }

    private fun openLibraryDetail(library: BibliotecaData) {
        val intent = Intent(this, BibliotecaDetailActivity::class.java).apply {
            putExtra("NOMBRE", library.nombre)
            putExtra("DETALLES", library.detalles)
            putExtra("SALAS", if (library.salas.startsWith("Salas")) library.salas else "Salas: ${library.salas}")
            putExtra("IMAGEN_URL", library.imagenUrl)
            putExtra("LATITUD", library.lat)
            putExtra("LONGITUD", library.lng)
        }
        startActivity(intent)
    }

    override fun onDestroy() {
        libraryListener?.remove()
        super.onDestroy()
    }

    data class BibliotecaData(
        val id: String,
        val nombre: String,
        val detalles: String,
        val salas: String,
        val imagenUrl: String,
        val lat: Double,
        val lng: Double
    )

    class BibliotecasAdapter(private val libraries: List<BibliotecaData>, private val onItemClick: (BibliotecaData) -> Unit) : RecyclerView.Adapter<BibliotecasAdapter.BibliotecaViewHolder>() {

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): BibliotecaViewHolder {
            val binding = ItemBibliotecaListBinding.inflate(LayoutInflater.from(parent.context), parent, false)
            return BibliotecaViewHolder(binding)
        }

        override fun onBindViewHolder(holder: BibliotecaViewHolder, position: Int) {
            val library = libraries[position]
            holder.bind(library)
            holder.itemView.setOnClickListener { onItemClick(library) }
        }

        override fun getItemCount(): Int = libraries.size

        class BibliotecaViewHolder(private val binding: ItemBibliotecaListBinding) : RecyclerView.ViewHolder(binding.root) {
            fun bind(library: BibliotecaData) {
                binding.tvNombreBiblioteca.text = library.nombre
                binding.tvDetallesBiblioteca.text = library.detalles
                Glide.with(binding.ivBiblioteca.context).load(library.imagenUrl).into(binding.ivBiblioteca)
            }
        }
    }
}
