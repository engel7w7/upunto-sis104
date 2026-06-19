package com.sis104.upunto

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.bumptech.glide.Glide
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.OnMapReadyCallback
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.MarkerOptions
import com.sis104.upunto.databinding.ActivityBibliotecasDetailBinding

class BibliotecasDetailActivity : AppCompatActivity(), OnMapReadyCallback {

    private lateinit var binding: ActivityBibliotecasDetailBinding
    private var mMap: GoogleMap? = null
    private var latDest: Double = 0.0
    private var lngDest: Double = 0.0
    private var nombre: String = ""

    companion object {
        private const val LOCATION_PERMISSION_REQUEST_CODE = 1004
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityBibliotecasDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)

        nombre = intent.getStringExtra("NOMBRE") ?: "Biblioteca"
        latDest = intent.getDoubleExtra("LATITUD", 0.0)
        lngDest = intent.getDoubleExtra("LONGITUD", 0.0)

        binding.tvDetailName.text = nombre
        binding.tvDetailRooms.text = intent.getStringExtra("SALAS")
        binding.tvDetailDesc.text = intent.getStringExtra("DETALLES")

        Glide.with(this)
            .load(intent.getStringExtra("IMAGEN_URL"))
            .placeholder(android.R.drawable.ic_menu_gallery)
            .into(binding.ivDetailImg)

        val mapFragment = supportFragmentManager.findFragmentById(R.id.map_biblioteca) as SupportMapFragment
        mapFragment.getMapAsync(this)

        binding.fabBack.setOnClickListener { finish() }

        binding.btnComoLlegar.setOnClickListener {
            handleDirections()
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

        if (latDest != 0.0 && lngDest != 0.0) {
            mMap?.let { map ->
                try {
                    map.isMyLocationEnabled = true
                    map.uiSettings.isMyLocationButtonEnabled = true
                    val destino = LatLng(latDest, lngDest)
                    map.animateCamera(CameraUpdateFactory.newLatLngZoom(destino, 17f))
                    Toast.makeText(this, "Centrando destino en el mapa", Toast.LENGTH_SHORT).show()
                } catch (e: SecurityException) {
                    Toast.makeText(this, "Error de permisos de ubicación", Toast.LENGTH_SHORT).show()
                }
            }
        } else {
            Toast.makeText(this, "Ubicación no disponible", Toast.LENGTH_SHORT).show()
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
                handleDirections()
            } else {
                Toast.makeText(this, "Permiso de ubicación denegado", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onMapReady(map: GoogleMap) {
        mMap = map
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
