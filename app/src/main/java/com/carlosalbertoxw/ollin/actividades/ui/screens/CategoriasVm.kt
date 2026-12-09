package com.carlosalbertoxw.ollin.actividades.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.carlosalbertoxw.ollin.actividades.data.db.Ambito
import com.carlosalbertoxw.ollin.actividades.data.db.Categoria
import com.carlosalbertoxw.ollin.actividades.data.repo.ActividadesRepositorio
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class CategoriasVm(private val repo: ActividadesRepositorio) : ViewModel() {

    val categorias: StateFlow<List<Categoria>> = repo.observaTodasLasCategorias()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val ambitos: StateFlow<List<Ambito>> = repo.observaAmbitos()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun guarda(categoria: Categoria) {
        viewModelScope.launch { repo.guardaCategoria(categoria) }
    }

    fun elimina(categoria: Categoria) {
        viewModelScope.launch { repo.eliminaCategoria(categoria) }
    }

    fun guardaAmbito(ambito: Ambito, alLograr: () -> Unit, alFallar: (String) -> Unit) {
        viewModelScope.launch {
            val choque = repo.guardaAmbito(ambito)
            if (choque == null) {
                alLograr()
            } else {
                alFallar("Ya existe un ámbito llamado \"${choque.nombre}\". Usa otro nombre.")
            }
        }
    }

    fun eliminaAmbito(ambito: Ambito) {
        viewModelScope.launch { repo.eliminaAmbito(ambito) }
    }
}
