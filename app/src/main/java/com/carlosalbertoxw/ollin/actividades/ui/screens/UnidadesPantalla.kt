package com.carlosalbertoxw.ollin.actividades.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.carlosalbertoxw.ollin.actividades.data.db.Unidad
import com.carlosalbertoxw.ollin.actividades.data.repo.ActividadesRepositorio
import com.carlosalbertoxw.ollin.actividades.di.Contenedor
import com.carlosalbertoxw.ollin.actividades.ui.recuerdaVm
import com.carlosalbertoxw.ollin.actividades.ui.theme.LocalColoresOllin
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class UnidadesVm(private val repo: ActividadesRepositorio) : ViewModel() {

    val unidades: StateFlow<List<Unidad>> = repo.observaUnidades()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun guarda(unidad: Unidad, alLograr: () -> Unit, alFallar: (String) -> Unit) {
        viewModelScope.launch {
            val choque = repo.guardaUnidad(unidad)
            if (choque == null) {
                alLograr()
            } else {
                alFallar("Ya existe una unidad llamada \"${choque.nombre}\". Usa otro nombre.")
            }
        }
    }

    /** Cuantas actividades se miden en ella, para decirlo antes de borrarla. */
    suspend fun enUso(unidad: Unidad): Int = repo.cuantasActividadesConUnidad(unidad.id)

    fun elimina(unidad: Unidad) {
        viewModelScope.launch { repo.eliminaUnidad(unidad) }
    }
}

/**
 * Las unidades en que se mide lo que el reloj no ve. Hasta la version 3 eran
 * nueve fijas; aqui se crean las que hagan falta —brazadas, libros, litros— y
 * se corrige su abreviatura o sus decimales.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UnidadesPantalla(contenedor: Contenedor, alCerrar: () -> Unit) {
    val vm = recuerdaVm("unidades") { UnidadesVm(contenedor.repositorio) }
    val unidades by vm.unidades.collectAsStateWithLifecycle()
    val colores = LocalColoresOllin.current

    var editando by remember { mutableStateOf<Unidad?>(null) }
    var aviso by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Unidades de medida") },
                navigationIcon = {
                    IconButton(onClick = alCerrar) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { editando = Unidad(nombre = "") },
                icon = { Icon(Icons.Filled.Add, contentDescription = "Nueva unidad") },
                text = { Text("Nueva") }
            )
        }
    ) { relleno ->
        LazyColumn(
            Modifier
                .fillMaxSize()
                .padding(relleno),
            contentPadding = PaddingValues(bottom = 96.dp)
        ) {
            item(key = "ayuda") {
                Text(
                    "La medida es opcional y acompaña al tiempo: los 5 km de una carrera, las " +
                        "30 páginas de una lectura. La analítica suma cada unidad por su lado.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colores.textoTenue,
                    modifier = Modifier.padding(16.dp)
                )
            }
            if (unidades.isEmpty()) {
                item(key = "vacio") {
                    Text(
                        "No hay unidades. Toca Nueva para crear la primera.",
                        color = colores.textoTenue,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
            items(unidades, key = { it.id }) { unidad ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { editando = unidad }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(unidad.nombre, Modifier.weight(1f))
                    Text(
                        unidad.formatea(if (unidad.decimales > 0) 1.5 else 10.0),
                        style = MaterialTheme.typography.bodySmall,
                        color = colores.textoTenue
                    )
                }
                HorizontalDivider(color = colores.trazoSuave)
            }
        }
    }

    editando?.let { unidad ->
        DialogoUnidad(
            inicial = unidad,
            enUso = { vm.enUso(it) },
            alGuardar = { propuesta ->
                vm.guarda(propuesta, alLograr = { editando = null }, alFallar = { aviso = it })
            },
            alEliminar = if (unidad.id == 0L) {
                null
            } else {
                {
                    vm.elimina(unidad)
                    editando = null
                }
            },
            alCerrar = { editando = null }
        )
    }

    aviso?.let { mensaje ->
        AlertDialog(
            onDismissRequest = { aviso = null },
            title = { Text("No se pudo guardar") },
            text = { Text(mensaje) },
            confirmButton = { TextButton(onClick = { aviso = null }) { Text("Entendido") } }
        )
    }
}

@Composable
private fun DialogoUnidad(
    inicial: Unidad,
    enUso: suspend (Unidad) -> Int,
    alGuardar: (Unidad) -> Unit,
    alEliminar: (() -> Unit)?,
    alCerrar: () -> Unit
) {
    var nombre by remember { mutableStateOf(inicial.nombre) }
    var abreviatura by remember { mutableStateOf(inicial.abreviatura) }
    var decimales by remember { mutableStateOf(inicial.decimales.coerceIn(0, 2)) }
    var usos by remember { mutableStateOf<Int?>(null) }
    val colores = LocalColoresOllin.current

    if (alEliminar != null) {
        LaunchedEffect(inicial.id) { usos = enUso(inicial) }
    }

    val propuesta = inicial.copy(
        nombre = nombre.trim(),
        abreviatura = abreviatura.trim(),
        decimales = decimales
    )

    AlertDialog(
        onDismissRequest = alCerrar,
        confirmButton = {
            TextButton(
                onClick = { alGuardar(propuesta) },
                enabled = nombre.isNotBlank()
            ) { Text("Guardar") }
        },
        dismissButton = {
            Row {
                if (alEliminar != null) {
                    IconButton(onClick = alEliminar) {
                        Icon(
                            Icons.Filled.DeleteOutline,
                            contentDescription = "Eliminar",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
                TextButton(onClick = alCerrar) { Text("Cancelar") }
            }
        },
        title = { Text(if (inicial.id == 0L) "Nueva unidad" else "Editar unidad") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = nombre,
                    onValueChange = { nombre = it },
                    label = { Text("Nombre") },
                    placeholder = { Text("Kilómetros") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = abreviatura,
                    onValueChange = { abreviatura = it.take(12) },
                    label = { Text("Abreviatura") },
                    placeholder = { Text("km") },
                    supportingText = { Text("Va junto a la cifra. Vacía, la cifra va sola.") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    "Decimales",
                    style = MaterialTheme.typography.labelLarge,
                    color = colores.textoTenue
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    (0..2).forEach { n ->
                        FilterChip(
                            selected = decimales == n,
                            onClick = { decimales = n },
                            label = { Text(n.toString()) }
                        )
                    }
                }
                Text(
                    "Así se verá: ${propuesta.formatea(if (decimales > 0) 5.25 else 30.0)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colores.textoTenue
                )
                usos?.takeIf { it > 0 }?.let { n ->
                    Text(
                        (if (n == 1) "Una actividad se mide" else "$n actividades se miden") +
                            " en esta unidad. Si la borras, conservan la cifra pero sin unidad.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colores.textoTenue
                    )
                }
            }
        }
    )
}
