package com.sis104.upunto

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.bumptech.glide.Glide
import com.google.android.material.card.MaterialCardView
import com.google.android.material.imageview.ShapeableImageView
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.sis104.upunto.databinding.ActivityFotocopiasBinding

class FotocopiasActivity : AppCompatActivity() {

    private lateinit var binding: ActivityFotocopiasBinding
    private val db = FirebaseFirestore.getInstance()
    private var fotocopiasListener: ListenerRegistration? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityFotocopiasBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnBack.setOnClickListener { finish() }

        setupFirestoreListener()
    }

    private fun setupFirestoreListener() {
        fotocopiasListener?.remove()
        fotocopiasListener = db.collection("fotocopiadoras").addSnapshotListener { snapshot, error ->
            if (error != null) return@addSnapshotListener

            binding.fotocopiasContainer.removeAllViews()

            snapshot?.documents?.forEach { document ->
                val nombre = document.getString("nombre") ?: "Local"
                val ubicacion = document.getString("ubicacion_detalle") ?: "Sin dirección"
                val imagenUrl = document.getString("imagen_url") ?: ""

                val card = createShopCard(nombre, ubicacion, imagenUrl) {
                    val intent = Intent(this, FotocopiasDetailActivity::class.java)
                    intent.putExtra("SHOP_ID", document.id)
                    startActivity(intent)
                }

                binding.fotocopiasContainer.addView(card)
            }
        }
    }

    private fun createShopCard(nombre: String, ubicacion: String, imagenUrl: String, onClick: () -> Unit): MaterialCardView {
        val card = MaterialCardView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, 16.toPx()) }

            radius = 16.toPx().toFloat()
            cardElevation = 2.toPx().toFloat()
            setCardBackgroundColor(Color.WHITE)
            strokeColor = Color.parseColor("#F1F5F9")
            strokeWidth = 1.toPx()

            setOnClickListener { onClick() }
        }

        val horizontalLayout = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = android.view.Gravity.CENTER_VERTICAL
            setPadding(12.toPx(), 12.toPx(), 12.toPx(), 12.toPx())
        }

        val ivImage = ShapeableImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(80.toPx(), 80.toPx())
            scaleType = ImageView.ScaleType.CENTER_CROP
            shapeAppearanceModel = shapeAppearanceModel.toBuilder()
                .setAllCornerSizes(12.toPx().toFloat()).build()
        }
        
        Glide.with(this)
            .load(imagenUrl)
            .placeholder(R.mipmap.ic_launcher)
            .into(ivImage)

        val textLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = 16.toPx()
            }
        }

        textLayout.addView(TextView(this).apply {
            text = nombre
            setTextColor(Color.parseColor("#0F172A"))
            textSize = 17f
            typeface = Typeface.DEFAULT_BOLD
        })

        textLayout.addView(TextView(this).apply {
            text = ubicacion
            setTextColor(Color.parseColor("#64748B"))
            textSize = 13f
            maxLines = 2
            ellipsize = android.text.TextUtils.TruncateAt.END
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = 4.toPx() }
        })

        horizontalLayout.addView(ivImage)
        horizontalLayout.addView(textLayout)
        card.addView(horizontalLayout)
        
        return card
    }

    override fun onDestroy() {
        fotocopiasListener?.remove()
        super.onDestroy()
    }

    private fun Int.toPx(): Int = (this * resources.displayMetrics.density).toInt()
}
