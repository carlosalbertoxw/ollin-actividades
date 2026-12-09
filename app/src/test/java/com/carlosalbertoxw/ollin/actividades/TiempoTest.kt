package com.carlosalbertoxw.ollin.actividades

import com.carlosalbertoxw.ollin.actividades.data.db.Unidad
import com.carlosalbertoxw.ollin.actividades.domain.model.DiasSemana
import com.carlosalbertoxw.ollin.actividades.domain.model.Tiempo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate

class TiempoTest {

    @Test
    fun `el ano solo aparece cuando no es este`() {
        val esteAno = LocalDate.of(Tiempo.hoy().year, 3, 5)
        val otroAno = esteAno.plusYears(1)

        assertEquals(Tiempo.fechaCorta(esteAno), Tiempo.fechaCortaConAnio(esteAno))
        assertEquals(
            "Sin el ano, un habito anual se anuncia como si fuera esta semana",
            "${Tiempo.fechaCorta(otroAno)} ${otroAno.year}",
            Tiempo.fechaCortaConAnio(otroAno)
        )
    }

    @Test
    fun `los meses abreviados no dependen de los datos de idioma del telefono`() {
        assertEquals("5 sep", Tiempo.fechaCorta(LocalDate.of(2026, 9, 5)))
        assertEquals("13 oct", Tiempo.fechaCorta(LocalDate.of(2026, 10, 13)))
    }

    @Test
    fun `la duracion se lee en horas y minutos`() {
        assertEquals("0 min", Tiempo.duracion(0))
        assertEquals("45 min", Tiempo.duracion(45))
        assertEquals("1 h", Tiempo.duracion(60))
        assertEquals("2 h 05", Tiempo.duracion(125))
    }

    @Test
    fun `la fecha larga solo lleva el ano cuando no es este`() {
        val esteAno = LocalDate.of(Tiempo.hoy().year, 10, 13)
        val otroAno = esteAno.minusYears(1)

        assertFalse(Tiempo.fechaLarga(esteAno).endsWith("${esteAno.year}"))
        assertTrue(Tiempo.fechaLarga(otroAno).endsWith(" de ${otroAno.year}"))
    }

    @Test
    fun `la duracion larga concuerda en singular`() {
        assertEquals("1 minuto", Tiempo.duracionLarga(1))
        assertEquals("45 minutos", Tiempo.duracionLarga(45))
        assertEquals("1 hora", Tiempo.duracionLarga(60))
        assertEquals("2 horas 5 min", Tiempo.duracionLarga(125))
    }

    @Test
    fun `el cronometro pasa a horas cuando hace falta`() {
        assertEquals("00:30", Tiempo.cronometro(30))
        assertEquals("05:00", Tiempo.cronometro(300))
        assertEquals("1:00:01", Tiempo.cronometro(3_601))
    }

    @Test
    fun `los minutos entre dos instantes se redondean al mas cercano`() {
        val inicio = Instant.ofEpochMilli(0)
        // 89 segundos estan mas cerca de dos minutos que de uno.
        assertEquals(1, Tiempo.minutosEntre(inicio, inicio.plusSeconds(80)))
        assertEquals(2, Tiempo.minutosEntre(inicio, inicio.plusSeconds(100)))
        assertEquals(30, Tiempo.minutosEntre(inicio, inicio.plusSeconds(1_800)))
    }

    @Test
    fun `un fin anterior al inicio no produce minutos negativos`() {
        val inicio = Instant.ofEpochMilli(60_000)
        assertEquals(0, Tiempo.minutosEntre(inicio, Instant.ofEpochMilli(0)))
    }

    @Test
    fun `la mascara de dias reconoce entre semana`() {
        val entreSemana = DayOfWeek.entries
            .filter { it.value <= 5 }
            .fold(0) { acc, dia -> DiasSemana.alterna(acc, dia) }

        assertEquals("Entre semana", DiasSemana.etiqueta(entreSemana))
        assertEquals("Todos los días", DiasSemana.etiqueta(DiasSemana.TODOS))
        assertEquals(true, DiasSemana.contiene(entreSemana, DayOfWeek.WEDNESDAY))
        assertEquals(false, DiasSemana.contiene(entreSemana, DayOfWeek.SUNDAY))
    }

    @Test
    fun `la unidad formatea sin decimales sobrantes`() {
        val kilometros = Unidad(nombre = "Kilómetros", abreviatura = "km", decimales = 2)
        val repeticiones = Unidad(nombre = "Repeticiones", abreviatura = "reps")
        assertEquals("5 km", kilometros.formatea(5.0))
        assertEquals("5.25 km", kilometros.formatea(5.25))
        assertEquals("30 reps", repeticiones.formatea(30.4))
        assertEquals("Sin abreviatura va sola", "12", Unidad(nombre = "Libros").formatea(12.0))
    }
}
