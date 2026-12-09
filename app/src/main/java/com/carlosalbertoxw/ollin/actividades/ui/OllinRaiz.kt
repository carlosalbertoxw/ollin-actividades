package com.carlosalbertoxw.ollin.actividades.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.carlosalbertoxw.ollin.actividades.di.Contenedor
import com.carlosalbertoxw.ollin.actividades.domain.model.Tiempo
import com.carlosalbertoxw.ollin.actividades.ui.components.LocalAmbitos
import com.carlosalbertoxw.ollin.actividades.ui.components.LocalUnidades
import com.carlosalbertoxw.ollin.actividades.ui.nav.Destino
import com.carlosalbertoxw.ollin.actividades.ui.nav.Rutas
import com.carlosalbertoxw.ollin.actividades.ui.screens.AcercaDePantalla
import com.carlosalbertoxw.ollin.actividades.ui.screens.ActividadesPantalla
import com.carlosalbertoxw.ollin.actividades.ui.screens.AjustesPantalla
import com.carlosalbertoxw.ollin.actividades.ui.screens.AnaliticaPantalla
import com.carlosalbertoxw.ollin.actividades.ui.screens.ArchivoPantalla
import com.carlosalbertoxw.ollin.actividades.ui.screens.CapturaPantalla
import com.carlosalbertoxw.ollin.actividades.ui.screens.CategoriasPantalla
import com.carlosalbertoxw.ollin.actividades.ui.screens.HabitosPantalla
import com.carlosalbertoxw.ollin.actividades.ui.screens.HoyPantalla
import com.carlosalbertoxw.ollin.actividades.ui.screens.UnidadesPantalla
import java.time.LocalDate

@Composable
fun OllinRaiz(contenedor: Contenedor) {
    val nav = rememberNavController()
    val entrada by nav.currentBackStackEntryAsState()
    val rutaActual = entrada?.destination?.route

    val destinoActual = remember(rutaActual) {
        Destino.entries.firstOrNull { it.ruta == rutaActual }
    }
    // En Habitos manda su propio boton; dos flotantes encimados no se entienden.
    val muestraCaptura = destinoActual != null && destinoActual != Destino.HABITOS

    // Los ambitos se observan una vez aqui y bajan a todas las pantallas: casi
    // cada renglon pinta el icono y el color del suyo.
    val ambitos by contenedor.repositorio.observaAmbitos()
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val unidades by contenedor.repositorio.observaUnidades()
        .collectAsStateWithLifecycle(initialValue = emptyList())

    CompositionLocalProvider(LocalAmbitos provides ambitos, LocalUnidades provides unidades) {
        Estructura(contenedor, nav, destinoActual, muestraCaptura)
    }
}

@Composable
private fun Estructura(
    contenedor: Contenedor,
    nav: NavHostController,
    destinoActual: Destino?,
    muestraCaptura: Boolean
) {
    Scaffold(
        bottomBar = {
            if (destinoActual != null) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                    Destino.entries.forEach { destino ->
                        NavigationBarItem(
                            selected = destino == destinoActual,
                            onClick = {
                                nav.navigate(destino.ruta) {
                                    popUpTo(Destino.HOY.ruta) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(destino.icono, contentDescription = destino.titulo) },
                            label = { Text(destino.titulo) },
                            // La etiqueta se fija a mano: Material 3 cambio su color
                            // por omision al secundario, y la pestaña elegida ya se
                            // distingue por el indicador.
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer
                            )
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            AnimatedVisibility(
                visible = muestraCaptura,
                enter = scaleIn() + fadeIn(),
                exit = scaleOut() + fadeOut()
            ) {
                // La descripcion va en el icono a proposito: el boton flotante
                // extendido borra la semantica de su contenido, asi que su
                // rotulo no llega a un lector de pantalla y sin esto se
                // anunciaria como "boton" a secas.
                ExtendedFloatingActionButton(
                    onClick = { nav.navigate(Rutas.captura()) },
                    icon = { Icon(Icons.Filled.Add, contentDescription = "Registrar") },
                    text = { Text("Registrar") }
                )
            }
        }
    ) { relleno ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(relleno)
        ) {
            NavHost(navController = nav, startDestination = Destino.HOY.ruta) {
                composable(Destino.HOY.ruta) {
                    HoyPantalla(
                        contenedor = contenedor,
                        alAbrirActividad = { id -> nav.navigate(Rutas.captura(id)) },
                        alRegistrarHabito = { habitoId, dia ->
                            nav.navigate(Rutas.capturaDeHabito(habitoId, dia))
                        },
                        alAbrirAjustes = { nav.navigate(Rutas.AJUSTES) },
                        alAbrirArchivo = { nav.navigate(Rutas.ARCHIVO) }
                    )
                }

                composable(Destino.ACTIVIDADES.ruta) {
                    ActividadesPantalla(
                        contenedor = contenedor,
                        alAbrirActividad = { id -> nav.navigate(Rutas.captura(id)) }
                    )
                }

                composable(Destino.HABITOS.ruta) {
                    HabitosPantalla(
                        contenedor = contenedor,
                        alRegistrarHabito = { habitoId ->
                            nav.navigate(Rutas.capturaDeHabito(habitoId, Tiempo.hoy()))
                        }
                    )
                }

                composable(Destino.ANALITICA.ruta) {
                    AnaliticaPantalla(contenedor)
                }

                composable(
                    route = Rutas.CAPTURA,
                    arguments = listOf(
                        navArgument("id") {
                            type = NavType.LongType
                            defaultValue = 0L
                        },
                        navArgument("habito") {
                            type = NavType.LongType
                            defaultValue = 0L
                        },
                        navArgument("dia") {
                            type = NavType.LongType
                            defaultValue = Rutas.SIN_DIA
                        }
                    )
                ) { destino ->
                    val argumentos = destino.arguments
                    CapturaPantalla(
                        contenedor = contenedor,
                        actividadId = argumentos?.getLong("id")?.takeIf { it > 0L },
                        habitoId = argumentos?.getLong("habito")?.takeIf { it > 0L },
                        dia = argumentos?.getLong("dia")
                            ?.takeIf { it != Rutas.SIN_DIA }
                            ?.let(LocalDate::ofEpochDay),
                        alCerrar = { nav.popBackStack() }
                    )
                }

                composable(Rutas.CATEGORIAS) {
                    CategoriasPantalla(contenedor) { nav.popBackStack() }
                }

                composable(Rutas.UNIDADES) {
                    UnidadesPantalla(contenedor) { nav.popBackStack() }
                }

                composable(Rutas.AJUSTES) {
                    AjustesPantalla(
                        contenedor = contenedor,
                        alAbrirCategorias = { nav.navigate(Rutas.CATEGORIAS) },
                        alAbrirUnidades = { nav.navigate(Rutas.UNIDADES) },
                        alAbrirArchivo = { nav.navigate(Rutas.ARCHIVO) },
                        alAbrirAcercaDe = { nav.navigate(Rutas.ACERCA_DE) },
                        alCerrar = { nav.popBackStack() }
                    )
                }

                composable(Rutas.ARCHIVO) {
                    ArchivoPantalla(contenedor) { nav.popBackStack() }
                }

                composable(Rutas.ACERCA_DE) {
                    AcercaDePantalla(contenedor) { nav.popBackStack() }
                }
            }
        }
    }
}
