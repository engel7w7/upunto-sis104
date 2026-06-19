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
import android.widget.Toast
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
import com.sis104.upunto.databinding.ActivityPensionesBinding

internal data class PensionData(
    val id: String,
    val nombre: String,
    val detalles: String,
    val precio: String,
    val imagenUrl: String,
    val lat: Double,
    val lng: Double
)

class PensionesActivity : AppCompatActivity(), OnMapReadyCallback {

    private lateinit var binding: ActivityPensionesBinding
    private val db = FirebaseFirestore.getInstance()
    private var mMap: GoogleMap? = null
    private var pensionesListener: ListenerRegistration? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityPensionesBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val mapFragment = supportFragmentManager
            .findFragmentById(R.id.map_pensiones) as SupportMapFragment
        mapFragment.getMapAsync(this)

        binding.btnBack.setOnClickListener {
            finish()
        }
    }

    override fun onMapReady(googleMap: GoogleMap) {
        mMap = googleMap

        val sucreCenter = LatLng(-19.0435, -65.2595)
        mMap?.moveCamera(CameraUpdateFactory.newLatLngZoom(sucreCenter, 15f))
        setupFirestoreListener()

        mMap?.setOnMarkerClickListener { marker ->
            val pension = marker.tag as? PensionData
            if (pension != null) {
                showPensionPopup(pension)
            }
            false
        }
        mMap?.setOnMapClickListener {
            binding.cardPensionInfo.visibility = View.GONE
        }
    }

    private fun setupFirestoreListener() {
        pensionesListener?.remove()
        pensionesListener = db.collection("pensiones").addSnapshotListener { snapshot, error ->
            if (error != null) return@addSnapshotListener

            binding.pensionesListContainer.removeAllViews()
            mMap?.clear()

            snapshot?.documents?.forEach { doc ->
                val id = doc.id
                val nombre = doc.getString("nombre") ?: "Pensión"
                val detalles = doc.getString("detalles") ?: ""
                val precio = doc.getString("precio_promedio") ?: "Bs. --"
                val imagenUrl = doc.getString("imagen_url") ?: ""
                val lat = doc.getDouble("latitud") ?: -19.0435
                val lng = doc.getDouble("longitud") ?: -65.2595

                val pensionObj = PensionData(id, nombre, detalles, precio, imagenUrl, lat, lng)

                val markerPos = LatLng(lat, lng)
                val marker = mMap?.addMarker(
                    MarkerOptions()
                        .position(markerPos)
                        .title(nombre)
                )
                marker?.tag = pensionObj

                binding.pensionesListContainer.addView(createPensionListCard(pensionObj))
            }
        }
    }

    private fun showPensionPopup(pension: PensionData) {
        binding.cardPensionInfo.visibility = View.VISIBLE
        binding.tvPensionPopName.text = pension.nombre
        binding.tvPensionPopPrice.text = "Precio promedio: ${pension.precio}"

        Glide.with(this)
            .load(pension.imagenUrl)
            .placeholder(R.mipmap.ic_launcher)
            .error(R.mipmap.ic_launcher)
            .into(binding.ivPensionPopImg)

        binding.cardPensionInfo.setOnClickListener {
            val intent = Intent(this, PensionDetailActivity::class.java)
            intent.putExtra("NOMBRE", pension.nombre)
            intent.putExtra("PRECIO", pension.precio)
            intent.putExtra("DETALLES", pension.detalles)
            intent.putExtra("IMAGEN_URL", pension.imagenUrl)
            intent.putExtra("LATITUD", pension.lat)
            intent.putExtra("LONGITUD", pension.lng)
            startActivity(intent)
        }
    }

    private fun createPensionListCard(pension: PensionData): MaterialCardView {
        val card = MaterialCardView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, 16.toPx()) }

            radius = 12.toPx().toFloat()
            setCardBackgroundColor(Color.WHITE)
            strokeColor = Color.parseColor("#F1F5F9")
            strokeWidth = 1.toPx()

            setOnClickListener {
                val pos = LatLng(pension.lat, pension.lng)
                mMap?.animateCamera(CameraUpdateFactory.newLatLngZoom(pos, 17f))
                showPensionPopup(pension)
            }
        }

        val horizontalLayout = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
            setPadding(12.toPx(), 12.toPx(), 12.toPx(), 12.toPx())
        }

        val ivImage = ShapeableImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(60.toPx(), 60.toPx())
            scaleType = ImageView.ScaleType.CENTER_CROP
            shapeAppearanceModel = shapeAppearanceModel.toBuilder()
                .setAllCornerSizes(8.toPx().toFloat()).build()
            
            setOnClickListener {
                val intent = Intent(context, PensionDetailActivity::class.java)
                intent.putExtra("NOMBRE", pension.nombre)
                intent.putExtra("PRECIO", pension.precio)
                intent.putExtra("DETALLES", pension.detalles)
                intent.putExtra("IMAGEN_URL", pension.imagenUrl)
                intent.putExtra("LATITUD", pension.lat)
                intent.putExtra("LONGITUD", pension.lng)
                context.startActivity(intent)
            }
        }
        Glide.with(this).load(pension.imagenUrl).placeholder(R.mipmap.ic_launcher).into(ivImage)

        val textLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = 16.toPx()
            }
        }

        val tvName = TextView(this).apply {
            text = pension.nombre
            setTextColor(Color.parseColor("#0F172A"))
            textSize = 16f
            typeface = Typeface.DEFAULT_BOLD
        }

        val tvPrice = TextView(this).apply {
            text = "Menú desde: ${pension.precio}"
            setTextColor(Color.parseColor("#2563EB"))
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = 4.toPx() }
        }

        textLayout.addView(tvName)
        textLayout.addView(tvPrice)
        horizontalLayout.addView(ivImage)
        horizontalLayout.addView(textLayout)
        card.addView(horizontalLayout)

        return card
    }

    override fun onDestroy() {
        pensionesListener?.remove()
        super.onDestroy()
    }

    private fun Int.toPx(): Int = (this * resources.displayMetrics.density).toInt()
}
