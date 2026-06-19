package com.sis104.upunto

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import com.bumptech.glide.Glide
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.OnMapReadyCallback
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.MarkerOptions
import com.google.android.material.card.MaterialCardView
import com.google.android.material.imageview.ShapeableImageView
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.sis104.upunto.databinding.ActivitySaludBinding

data class CentroData(val id: String, val nombre: String, val imagenUrl: String)

class SaludActivity : AppCompatActivity(), OnMapReadyCallback {

    private lateinit var binding: ActivitySaludBinding
    private val db = FirebaseFirestore.getInstance()
    private var mMap: GoogleMap? = null
    private var saludListener: ListenerRegistration? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySaludBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val mapFragment = supportFragmentManager.findFragmentById(R.id.map_global) as SupportMapFragment
        mapFragment.getMapAsync(this)

        setupFirestoreListener()
    }

    override fun onMapReady(googleMap: GoogleMap) {
        mMap = googleMap
        val sucre = LatLng(-19.033329, -65.26274)
        mMap?.moveCamera(CameraUpdateFactory.newLatLngZoom(sucre, 14f))

        mMap?.setOnMarkerClickListener { marker ->
            val data = marker.tag as? CentroData
            if (data != null) {
                binding.cardMarkerInfo.visibility = View.VISIBLE
                binding.tvMarkerName.text = data.nombre
                Glide.with(this).load(data.imagenUrl).placeholder(android.R.drawable.ic_menu_gallery).into(binding.ivMarkerImg)
                binding.cardMarkerInfo.setOnClickListener {
                    startActivity(Intent(this, SaludDetailActivity::class.java).putExtra("CENTRO_ID", data.id))
                }
            }
            false
        }
        mMap?.setOnMapClickListener { binding.cardMarkerInfo.visibility = View.GONE }
    }

    private fun setupFirestoreListener() {
        saludListener?.remove()
        saludListener = db.collection("centros_salud").addSnapshotListener { snapshot, e ->
            if (e != null) return@addSnapshotListener
            binding.listContainer.removeAllViews()
            mMap?.clear()

            snapshot?.documents?.forEach { doc ->
                val nombre = doc.getString("nombre") ?: "Centro de Salud"
                val imagenUrl = doc.getString("imagen_url") ?: doc.getString("imagenUrl") ?: ""
                val lat = doc.getDouble("latitud") ?: doc.getDouble("lat") ?: 0.0
                val lng = doc.getDouble("longitud") ?: doc.getDouble("lng") ?: 0.0

                val data = CentroData(doc.id, nombre, imagenUrl)
                binding.listContainer.addView(createListCard(data))

                if (lat != 0.0) {
                    mMap?.addMarker(MarkerOptions().position(LatLng(lat, lng)).title(nombre))?.tag = data
                }
            }
        }
    }

    private fun createListCard(data: CentroData): MaterialCardView {
        val card = MaterialCardView(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { setMargins(0, 0, 0, 16.toPx()) }
            radius = 12.toPx().toFloat()
            setCardBackgroundColor(Color.WHITE)
            strokeColor = Color.parseColor("#F1F5F9")
            strokeWidth = 1.toPx()
            setOnClickListener {
                startActivity(Intent(context, SaludDetailActivity::class.java).putExtra("CENTRO_ID", data.id))
            }
        }

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
            setPadding(12.toPx(), 12.toPx(), 12.toPx(), 12.toPx())
        }

        val iv = ShapeableImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(60.toPx(), 60.toPx())
            scaleType = ImageView.ScaleType.CENTER_CROP
            shapeAppearanceModel = shapeAppearanceModel.toBuilder().setAllCornerSizes(8.toPx().toFloat()).build()
        }
        Glide.with(this).load(data.imagenUrl).placeholder(android.R.drawable.ic_menu_gallery).into(iv)

        val tv = TextView(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = 16.toPx() }
            text = data.nombre
            setTextColor(Color.parseColor("#0F172A"))
            textSize = 16f
            typeface = Typeface.DEFAULT_BOLD
        }

        layout.addView(iv)
        layout.addView(tv)
        card.addView(layout)
        return card
    }

    override fun onDestroy() {
        saludListener?.remove()
        super.onDestroy()
    }

    private fun Int.toPx(): Int = (this * resources.displayMetrics.density).toInt()
}
