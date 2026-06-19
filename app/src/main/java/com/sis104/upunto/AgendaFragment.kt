package com.sis104.upunto

import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import com.google.android.material.card.MaterialCardView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.sis104.upunto.databinding.FragmentAgendaBinding
import java.text.SimpleDateFormat
import java.util.*

class AgendaFragment : Fragment() {

    private var _binding: FragmentAgendaBinding? = null
    private val binding get() = _binding!!
    private val db = FirebaseFirestore.getInstance()
    private val auth = FirebaseAuth.getInstance()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentAgendaBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        
        setupHeaderDate()
        setupCalendarStrip()
        setupFirestoreListener()

        binding.fabAddEvent.setOnClickListener {
            showAddEventDialog()
        }
    }

    private fun setupHeaderDate() {
        val sdf = SimpleDateFormat("EEEE, d 'de' MMMM", Locale("es", "ES"))
        binding.tvAgendaDate.text = sdf.format(Date())
    }

    private fun setupCalendarStrip() {
        val calendar = Calendar.getInstance()
        val today = calendar.get(Calendar.DAY_OF_MONTH)
        
        for (i in 0 until 7) {
            val dayName = SimpleDateFormat("EEE", Locale("es", "ES")).format(calendar.time).uppercase()
            val dayNum = calendar.get(Calendar.DAY_OF_MONTH).toString()
            
            val dayView = createDayItem(dayName, dayNum, calendar.get(Calendar.DAY_OF_MONTH) == today)
            binding.daysContainer.addView(dayView)
            
            calendar.add(Calendar.DAY_OF_MONTH, 1)
        }
    }

    private fun createDayItem(name: String, num: String, isToday: Boolean): View {
        val container = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            gravity = android.view.Gravity.CENTER
            setPadding(16.toPx(), 8.toPx(), 16.toPx(), 8.toPx())
            if (isToday) {
                background = android.graphics.drawable.GradientDrawable().apply {
                    setColor(Color.parseColor("#2563EB"))
                    cornerRadius = 12.toPx().toFloat()
                }
            }
        }

        val tvName = TextView(requireContext()).apply {
            text = name
            textSize = 10f
            setTextColor(if (isToday) Color.WHITE else Color.parseColor("#94A3B8"))
            typeface = Typeface.DEFAULT_BOLD
        }

        val tvNum = TextView(requireContext()).apply {
            text = num
            textSize = 16f
            setTextColor(if (isToday) Color.WHITE else Color.parseColor("#0F172A"))
            typeface = Typeface.DEFAULT_BOLD
        }

        container.addView(tvName)
        container.addView(tvNum)
        return container
    }

    private fun setupFirestoreListener() {
        val userId = auth.currentUser?.uid ?: return
        
        db.collection("agenda")
            .whereEqualTo("userId", userId)
            .orderBy("timestamp", Query.Direction.ASCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) return@addSnapshotListener

                binding.eventsListContainer.removeAllViews()
                
                val header = TextView(requireContext()).apply {
                    text = "Próximas Actividades"
                    setTextColor(Color.parseColor("#0F172A"))
                    textSize = 16f
                    typeface = Typeface.DEFAULT_BOLD
                    setPadding(0, 0, 0, 16.toPx())
                }
                binding.eventsListContainer.addView(header)

                if (snapshot?.isEmpty == true) {
                    val emptyText = TextView(requireContext()).apply {
                        text = "No tienes actividades programadas."
                        setTextColor(Color.parseColor("#64748B"))
                        textSize = 14f
                        gravity = android.view.Gravity.CENTER
                        setPadding(0, 40.toPx(), 0, 0.toPx())
                    }
                    binding.eventsListContainer.addView(emptyText)
                    return@addSnapshotListener
                }

                snapshot?.documents?.forEach { doc ->
                    val titulo = doc.getString("titulo") ?: "Evento"
                    val hora = doc.getString("hora") ?: "--:--"
                    val tipo = doc.getString("tipo") ?: "General"
                    
                    binding.eventsListContainer.addView(createEventCard(titulo, hora, tipo))
                }
            }
    }

    private fun showAddEventDialog() {
        val builder = AlertDialog.Builder(requireContext())
        builder.setTitle("Nueva Actividad")

        val layout = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24.toPx(), 16.toPx(), 24.toPx(), 16.toPx())
        }

        val etTitulo = EditText(requireContext()).apply {
            hint = "Título de la actividad"
        }
        
        val etHora = EditText(requireContext()).apply {
            hint = "Hora (ej. 14:00)"
        }

        val spinnerTipo = Spinner(requireContext())
        val tipos = arrayOf("General", "Salud", "Biblioteca")
        spinnerTipo.adapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_dropdown_item, tipos)

        layout.addView(etTitulo)
        layout.addView(etHora)
        layout.addView(TextView(requireContext()).apply { text = "Categoría:"; setPadding(0, 8.toPx(), 0, 4.toPx()) })
        layout.addView(spinnerTipo)

        builder.setView(layout)

        builder.setPositiveButton("Guardar") { _, _ ->
            val titulo = etTitulo.text.toString()
            val hora = etHora.text.toString()
            val tipo = spinnerTipo.selectedItem.toString()
            
            if (titulo.isNotEmpty() && hora.isNotEmpty()) {
                saveEvent(titulo, hora, tipo)
            } else {
                Toast.makeText(requireContext(), "Por favor llena todos los campos", Toast.LENGTH_SHORT).show()
            }
        }
        
        builder.setNegativeButton("Cancelar", null)
        builder.show()
    }

    private fun saveEvent(titulo: String, hora: String, tipo: String) {
        val userId = auth.currentUser?.uid ?: return
        val event = hashMapOf(
            "titulo" to titulo,
            "hora" to hora,
            "tipo" to tipo,
            "userId" to userId,
            "timestamp" to System.currentTimeMillis()
        )

        db.collection("agenda").add(event)
            .addOnSuccessListener {
                Toast.makeText(requireContext(), "Actividad guardada", Toast.LENGTH_SHORT).show()
            }
            .addOnFailureListener {
                Toast.makeText(requireContext(), "Error al guardar", Toast.LENGTH_SHORT).show()
            }
    }

    private fun createEventCard(titulo: String, hora: String, tipo: String): MaterialCardView {
        val card = MaterialCardView(requireContext()).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, 12.toPx()) }
            
            radius = 12.toPx().toFloat()
            cardElevation = 0f
            strokeWidth = 1.toPx()
            strokeColor = Color.parseColor("#F1F5F9")
            setCardBackgroundColor(Color.WHITE)
        }

        val inner = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(16.toPx(), 16.toPx(), 16.toPx(), 16.toPx())
            gravity = android.view.Gravity.CENTER_VERTICAL
        }

        val indicator = View(requireContext()).apply {
            layoutParams = LinearLayout.LayoutParams(4.toPx(), 30.toPx())
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(when(tipo.lowercase()) {
                    "salud" -> Color.parseColor("#10B981")
                    "biblioteca" -> Color.parseColor("#F59E0B")
                    else -> Color.parseColor("#2563EB")
                })
                cornerRadius = 2.toPx().toFloat()
            }
        }

        val textContent = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = 12.toPx()
            }
        }

        textContent.addView(TextView(requireContext()).apply {
            text = titulo
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#0F172A"))
        })

        textContent.addView(TextView(requireContext()).apply {
            text = tipo
            textSize = 12f
            setTextColor(Color.parseColor("#64748B"))
        })

        val tvHora = TextView(requireContext()).apply {
            text = hora
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#2563EB"))
        }

        inner.addView(indicator)
        inner.addView(textContent)
        inner.addView(tvHora)
        card.addView(inner)
        
        return card
    }

    private fun Int.toPx(): Int = (this * resources.displayMetrics.density).toInt()

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
