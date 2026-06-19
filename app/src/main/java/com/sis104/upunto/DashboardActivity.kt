package com.sis104.upunto

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import com.google.firebase.auth.FirebaseAuth
import com.sis104.upunto.databinding.ActivityDashboardBinding
import android.text.Editable
import android.text.TextWatcher

class DashboardActivity : AppCompatActivity() {

    private lateinit var binding: ActivityDashboardBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityDashboardBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupUserUI()
        setupListeners()
    }

    private fun setupUserUI() {
        val user = FirebaseAuth.getInstance().currentUser
        val displayName = user?.displayName ?: "Usuario"

        binding.tvUserName.text = displayName
        binding.tvUserInitials.text = getInitials(displayName)
    }

    private fun setupListeners() {
        binding.cardSalud.setOnClickListener {
            startActivity(Intent(this, SaludActivity::class.java))
        }

        binding.cardFotocopias.setOnClickListener {
            startActivity(Intent(this, FotocopiasActivity::class.java))
        }

        binding.cardBibliotecas.setOnClickListener {
            startActivity(Intent(this, BibliotecasActivity::class.java))
        }

        binding.cardPensiones.setOnClickListener {
            startActivity(Intent(this, PensionesActivity::class.java))
        }

        binding.tvVerTodo.setOnClickListener {
            binding.bottomNav.selectedItemId = R.id.nav_agenda
        }

        binding.btnCerrarSesion.setOnClickListener {
            FirebaseAuth.getInstance().signOut()
            val intent = Intent(this, LoginActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            startActivity(intent)
            finish()
        }

        binding.etSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                val query = s.toString().lowercase().trim()
                filtrarModulos(query)
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        binding.bottomNav.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_home -> {
                    showDashboardContent(true)
                    true
                }
                R.id.nav_agenda -> {
                    showDashboardContent(false)
                    replaceFragment(AgendaFragment())
                    true
                }
                R.id.nav_perfil -> {
                    showDashboardContent(false)
                    replaceFragment(ProfileFragment()) 
                    true
                }
                else -> false
            }
        }
    }

    private fun showDashboardContent(show: Boolean) {
        if (show) {
            binding.scrollContent.visibility = View.VISIBLE
            binding.container.visibility = View.GONE
            binding.searchContainer.visibility = View.VISIBLE
        } else {
            binding.scrollContent.visibility = View.GONE
            binding.container.visibility = View.VISIBLE
            binding.searchContainer.visibility = View.GONE
        }
    }

    private fun replaceFragment(fragment: Fragment) {
        supportFragmentManager.beginTransaction()
            .replace(R.id.container, fragment)
            .commit()
    }

    private fun getInitials(name: String): String {
        val parts = name.trim().split("\\s+".toRegex())
        return when {
            parts.size >= 2 -> "${parts[0][0]}${parts[1][0]}".uppercase()
            parts.isNotEmpty() && parts[0].length >= 2 -> parts[0].substring(0, 2).uppercase()
            parts.isNotEmpty() -> parts[0].substring(0, 1).uppercase()
            else -> "U"
        }
    }

    private fun filtrarModulos(query: String) {
        val modulos = listOf(
            binding.cardSalud to "salud",
            binding.cardFotocopias to "fotocopias",
            binding.cardBibliotecas to "bibliotecas",
            binding.cardPensiones to "pensiones"
        )

        modulos.forEach { (card, tag) ->
            if (tag.contains(query)) {
                card.visibility = View.VISIBLE
                card.animate().alpha(1f).setDuration(200).start()
            } else {
                card.animate().alpha(0f).setDuration(200).withEndAction {
                    card.visibility = View.GONE
                }.start()
            }
        }
    }
}
