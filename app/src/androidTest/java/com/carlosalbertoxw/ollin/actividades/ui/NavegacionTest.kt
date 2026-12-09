package com.carlosalbertoxw.ollin.actividades.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.carlosalbertoxw.ollin.actividades.ui.theme.TemaOllin
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Que todo lo que la app ofrece se pueda alcanzar con el dedo.
 *
 * Es la prueba que protege contra la peor clase de regresion: una pantalla que
 * sigue compilando y sigue existiendo, pero a la que ya no lleva ningun camino.
 */
@RunWith(AndroidJUnit4::class)
class NavegacionTest {

    @get:Rule(order = 0)
    val banco = BancoDePruebas()

    @get:Rule(order = 1)
    val compose = createComposeRule()

    private fun montaRaiz() {
        compose.setContent { TemaOllin(oscuro = true) { OllinRaiz(banco.contenedor) } }
        compose.esperaTexto("Qué estás haciendo")
    }

    @Test
    fun `las_cuatro_pestanas_estan_y_se_puede_entrar_a_cada_una`() {
        montaRaiz()

        listOf("Hoy", "Registro", "Hábitos", "Analítica").forEach { nombre ->
            compose.onNode(pestana(nombre)).assertIsDisplayed()
        }

        compose.onNode(pestana("Registro")).performClick()
        compose.esperaTexto("Buscar por título o nota")

        compose.onNode(pestana("Analítica")).performClick()
        compose.esperaTexto("Todavía no hay qué graficar")

        compose.onNode(pestana("Hábitos")).performClick()
        compose.esperaTexto("Sin hábitos todavía")

        compose.onNode(pestana("Hoy")).performClick()
        compose.esperaTexto("Qué estás haciendo")
    }

    @Test
    fun `el_boton_de_registrar_abre_la_captura_y_se_puede_cerrar`() {
        montaRaiz()

        compose.onNodeWithContentDescription("Registrar").performClick()
        compose.esperaTexto("Nueva actividad")

        compose.onNodeWithContentDescription("Cerrar").performClick()
        compose.esperaTexto("Qué estás haciendo")
    }

    /**
     * En Habitos manda su propio boton flotante. Dos botones encimados no se
     * entienden, asi que el de Registrar tiene que retirarse.
     */
    @Test
    fun `en_habitos_se_retira_el_boton_de_registrar`() {
        montaRaiz()

        compose.onNode(pestana("Hábitos")).performClick()
        compose.esperaDescripcion("Nuevo hábito")
        compose.espera("se retira el boton de registrar") { !compose.hayDescripcion("Registrar") }
    }

    @Test
    fun `desde_hoy_se_llega_a_ajustes_y_de_ahi_a_categorias_archivo_y_acerca_de`() {
        montaRaiz()

        compose.onNodeWithContentDescription("Ajustes").performClick()
        compose.esperaTexto("Registro rápido")

        compose.onNodeWithText("Categorías y ámbitos").performScrollTo().performClick()
        compose.esperaDescripcion("Nueva categoría")
        compose.esperaTexto("Nuevo ámbito")
        compose.onNodeWithContentDescription("Volver").performClick()
        compose.esperaTexto("Registro rápido")

        compose.onNodeWithText("Unidades de medida").performScrollTo().performClick()
        compose.esperaDescripcion("Nueva unidad")
        compose.onNodeWithContentDescription("Volver").performClick()
        compose.esperaTexto("Registro rápido")

        compose.onNodeWithText("Archivo").performScrollTo().performClick()
        compose.esperaTexto("Importar")
        compose.onNodeWithContentDescription("Volver").performClick()
        compose.esperaTexto("Registro rápido")

        compose.onNodeWithText("Acerca de Ollin").performScrollTo().performClick()
        compose.esperaTexto("Qué quiere decir Ollin")
    }
}
