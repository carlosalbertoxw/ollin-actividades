package com.carlosalbertoxw.ollin.actividades.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.carlosalbertoxw.ollin.actividades.data.db.Ambito
import com.carlosalbertoxw.ollin.actividades.data.db.Categoria
import com.carlosalbertoxw.ollin.actividades.di.Contenedor
import com.carlosalbertoxw.ollin.actividades.domain.model.Tiempo
import com.carlosalbertoxw.ollin.actividades.ui.components.AyudaDePantalla
import com.carlosalbertoxw.ollin.actividades.ui.components.Punto
import com.carlosalbertoxw.ollin.actividades.ui.components.Tutorial
import com.carlosalbertoxw.ollin.actividades.ui.components.iconoDe
import com.carlosalbertoxw.ollin.actividades.ui.recuerdaVm
import com.carlosalbertoxw.ollin.actividades.ui.theme.LocalColoresOllin
import com.carlosalbertoxw.ollin.actividades.ui.theme.colorDeCategoria

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoriasPantalla(contenedor: Contenedor, alCerrar: () -> Unit) {
    val vm = recuerdaVm("categorias") { CategoriasVm(contenedor.repositorio) }
    val categorias by vm.categorias.collectAsStateWithLifecycle()
    val ambitos by vm.ambitos.collectAsStateWithLifecycle()
    val colores = LocalColoresOllin.current

    var editando by remember { mutableStateOf<Categoria?>(null) }
    var editandoAmbito by remember { mutableStateOf<Ambito?>(null) }
    var aviso by remember { mutableStateOf<String?>(null) }

    // Las que quedaron sin ambito —porque se borro el suyo— van al final.
    val idsDeAmbitos = ambitos.mapTo(HashSet()) { it.id }
    val sinAmbito = categorias.filter { it.ambitoId == null || it.ambitoId !in idsDeAmbitos }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Categorías") },
                navigationIcon = {
                    IconButton(onClick = alCerrar) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                }
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    editando = Categoria(
                        nombre = "",
                        ambitoId = ambitos.firstOrNull()?.id,
                        colorHex = PALETA.first(),
                        orden = categorias.size
                    )
                },
                // La descripcion va en el icono: el boton extendido borra la
                // semantica de su contenido. Ver la misma nota en OllinRaiz.
                icon = { Icon(Icons.Filled.Add, contentDescription = "Nueva categoría") },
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
                AyudaDePantalla(
                    contenedor,
                    Tutorial.CATEGORIAS,
                    Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 4.dp)
                )
            }

            // Todos los ambitos, tambien los que aun no tienen categorias: si
            // no se vieran no habria donde tocarlos para editarlos.
            ambitos.forEach { ambito ->
                val delAmbito = categorias.filter { it.ambitoId == ambito.id }

                item(key = "ambito-${ambito.id}") {
                    EncabezadoAmbito(ambito) { editandoAmbito = ambito }
                }

                if (delAmbito.isEmpty()) {
                    item(key = "vacio-${ambito.id}") {
                        Text(
                            "Sin categorías",
                            style = MaterialTheme.typography.bodySmall,
                            color = colores.textoTenue,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }
                }

                items(delAmbito, key = { it.id }) { categoria ->
                    RenglonCategoria(categoria, colores.de(ambito)) { editando = categoria }
                }
            }

            if (sinAmbito.isNotEmpty()) {
                item(key = "sin-ambito") {
                    EncabezadoAmbito(null, alTocar = null)
                }
                items(sinAmbito, key = { it.id }) { categoria ->
                    RenglonCategoria(categoria, colores.de(null)) { editando = categoria }
                }
            }

            item(key = "nuevo-ambito") {
                TextButton(
                    onClick = { editandoAmbito = Ambito(nombre = "", colorHex = PALETA[8]) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) { Text("Nuevo ámbito") }
            }
        }
    }

    editando?.let { categoria ->
        DialogoCategoria(
            inicial = categoria,
            ambitos = ambitos,
            alGuardar = {
                vm.guarda(it)
                editando = null
            },
            alEliminar = if (categoria.id == 0L) {
                null
            } else {
                {
                    vm.elimina(categoria)
                    editando = null
                }
            },
            alCerrar = { editando = null }
        )
    }

    editandoAmbito?.let { ambito ->
        DialogoAmbito(
            inicial = ambito,
            categoriasDelAmbito = categorias.count { it.ambitoId == ambito.id && ambito.id != 0L },
            alGuardar = { propuesta ->
                vm.guardaAmbito(
                    propuesta,
                    alLograr = { editandoAmbito = null },
                    alFallar = { aviso = it }
                )
            },
            alEliminar = if (ambito.id == 0L) {
                null
            } else {
                {
                    vm.eliminaAmbito(ambito)
                    editandoAmbito = null
                }
            },
            alCerrar = { editandoAmbito = null }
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

/** El nombre del ambito sobre sus categorias. Tocarlo lo edita. */
@Composable
private fun EncabezadoAmbito(ambito: Ambito?, alTocar: (() -> Unit)?) {
    val colores = LocalColoresOllin.current
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(enabled = alTocar != null) { alTocar?.invoke() }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            iconoDe(ambito),
            contentDescription = null,
            tint = colores.de(ambito),
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            ambito?.nombre ?: "Sin ámbito",
            style = MaterialTheme.typography.labelLarge,
            color = colores.textoTenue,
            modifier = Modifier.weight(1f)
        )
        ambito?.metaMinutos?.let { meta ->
            Text(
                "Meta: ${Tiempo.duracion(meta)}",
                style = MaterialTheme.typography.labelSmall,
                color = colores.textoTenue
            )
        }
    }
}

@Composable
private fun RenglonCategoria(categoria: Categoria, colorDelAmbito: Color, alTocar: () -> Unit) {
    val colores = LocalColoresOllin.current
    Row(
        Modifier
            .fillMaxWidth()
            .clickable(onClick = alTocar)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Punto(colorDeCategoria(categoria.colorHex, colorDelAmbito), 12)
        Spacer(Modifier.width(12.dp))
        Text(categoria.nombre, Modifier.weight(1f))
        if (categoria.archivada) {
            Text(
                "Archivada",
                style = MaterialTheme.typography.labelSmall,
                color = colores.textoTenue
            )
        }
    }
    HorizontalDivider(color = colores.trazoSuave)
}
